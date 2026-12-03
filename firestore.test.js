const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const PETUGAS1_UID = "petugas_1_uid";
const PETUGAS2_UID = "petugas_2_uid";
const OUTSIDER_UID = "outsider_uid";
const MASJID_ID = "masjid_al_hidayah_1";
const JOIN_CODE = "ALHIDAYAH1";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(offsetMs = 5000) {
  return new Date(Date.now() - offsetMs);
}

async function seedMasjidAndUsers() {
  const petugas1Db = testEnv.authenticatedContext(PETUGAS1_UID).firestore();
  const now = pastDate(10000);

  await assertSucceeds(
    petugas1Db.collection("users").doc(PETUGAS1_UID).set({
      userId: PETUGAS1_UID,
      displayName: "Petugas Satu",
      email: "petugas1@masjid.id",
      activeMasjidId: MASJID_ID,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    petugas1Db.collection("masjids").doc(MASJID_ID).set({
      name: "Masjid Al-Hidayah Ciloa",
      joinCode: JOIN_CODE,
      ownerId: PETUGAS1_UID,
      memberUids: [PETUGAS1_UID],
      officer1Name: "Petugas 1",
      officer2Name: "Petugas 2",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    petugas1Db.collection("masjidInvites").doc(JOIN_CODE).set({
      masjidId: MASJID_ID,
      masjidName: "Masjid Al-Hidayah Ciloa",
      ownerId: PETUGAS1_UID,
      createdAt: now,
    })
  );
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated context: cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("masjids").get());
  await assertFails(unauthDb.collection("masjidInvites").doc(JOIN_CODE).get());
  await assertFails(
    unauthDb.collection("users").doc(PETUGAS1_UID).set({
      userId: PETUGAS1_UID,
      displayName: "Anon",
      createdAt: pastDate(),
      updatedAt: pastDate(),
    })
  );
});

test("User profile: owner-only PII isolation and immutable userId/createdAt", async () => {
  await seedMasjidAndUsers();
  const p1Db = testEnv.authenticatedContext(PETUGAS1_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();

  await assertSucceeds(p1Db.collection("users").doc(PETUGAS1_UID).get());
  await assertFails(outsiderDb.collection("users").doc(PETUGAS1_UID).get());
  await assertFails(
    outsiderDb.collection("users").doc(PETUGAS1_UID).update({
      displayName: "Hijacked",
      updatedAt: pastDate(1000),
    })
  );
  // Shadow/immutable attack on own profile
  await assertFails(
    p1Db.collection("users").doc(PETUGAS1_UID).update({
      createdAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );
  // Future timestamp attack
  await assertFails(
    outsiderDb.collection("users").doc(OUTSIDER_UID).set({
      userId: OUTSIDER_UID,
      displayName: "Future User",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: pastDate(),
    })
  );
});

test("Invite lookup & Join flow: Petugas 2 joins shared masjid via code, outsiders blocked", async () => {
  await seedMasjidAndUsers();
  const p1Db = testEnv.authenticatedContext(PETUGAS1_UID).firestore();
  const p2Db = testEnv.authenticatedContext(PETUGAS2_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();

  // Enumerating all invites must fail
  await assertFails(p2Db.collection("masjidInvites").get());

  // Direct lookup by joinCode succeeds
  await assertSucceeds(p2Db.collection("masjidInvites").doc(JOIN_CODE).get());

  // Non-member cannot read masjid doc or unfiltered masjids list
  await assertFails(p2Db.collection("masjids").doc(MASJID_ID).get());
  await assertFails(p2Db.collection("masjids").get());

  // Petugas 2 joins using valid action
  await assertSucceeds(
    p2Db.collection("masjids").doc(MASJID_ID).update({
      memberUids: [PETUGAS1_UID, PETUGAS2_UID],
      updatedAt: pastDate(1000),
    })
  );

  // Outsider still blocked from reading masjid or renaming officers
  await assertFails(outsiderDb.collection("masjids").doc(MASJID_ID).get());
  await assertFails(
    outsiderDb.collection("masjids").doc(MASJID_ID).update({
      officer1Name: "Hacker",
      updatedAt: pastDate(500),
    })
  );

  // Filtered query succeeds for Petugas 2 now
  await assertSucceeds(
    p2Db
      .collection("masjids")
      .where("memberUids", "array-contains", PETUGAS2_UID)
      .get()
  );

  // Member can rename officer labels
  await assertSucceeds(
    p1Db.collection("masjids").doc(MASJID_ID).update({
      officer1Name: "Ust. Ahmad",
      officer2Name: "Pak Budi",
      updatedAt: pastDate(500),
    })
  );

  // Member can update synced 4-digit role & Ketua PINs
  await assertSucceeds(
    p1Db.collection("masjids").doc(MASJID_ID).update({
      pinPetugas: "7890",
      pinKetuaApproval: "9988",
      updatedAt: pastDate(400),
    })
  );

  // Non-numeric / wrong-length PIN must fail
  await assertFails(
    p1Db.collection("masjids").doc(MASJID_ID).update({
      pinPetugas: "12ab",
      updatedAt: pastDate(300),
    })
  );
  await assertFails(
    outsiderDb.collection("masjids").doc(MASJID_ID).update({
      pinSekretaris: "4321",
      updatedAt: pastDate(300),
    })
  );
});

test("Shared Masjid collections: KK, Infaq + deterministic WeekSlot, Donatur, Setoran & verifySetoran", async () => {
  await seedMasjidAndUsers();
  const p1Db = testEnv.authenticatedContext(PETUGAS1_UID).firestore();
  const p2Db = testEnv.authenticatedContext(PETUGAS2_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();
  const now = pastDate(5000);

  // Petugas 2 joins first
  await assertSucceeds(
    p2Db.collection("masjids").doc(MASJID_ID).update({
      memberUids: [PETUGAS1_UID, PETUGAS2_UID],
      updatedAt: pastDate(4000),
    })
  );

  const masjidRef = p1Db.collection("masjids").doc(MASJID_ID);
  const p2MasjidRef = p2Db.collection("masjids").doc(MASJID_ID);
  const members = [PETUGAS1_UID, PETUGAS2_UID];

  // Create KK
  await assertSucceeds(
    masjidRef.collection("kk_list").doc("kk_1").set({
      masjidId: MASJID_ID,
      createdByUid: PETUGAS1_UID,
      memberUids: members,
      namaKk: "Bpk. Hasan",
      rt: "02",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Ghost field attack (extra `id` field) must fail
  await assertFails(
    masjidRef.collection("kk_list").doc("kk_bad").set({
      id: "kk_bad",
      masjidId: MASJID_ID,
      createdByUid: PETUGAS1_UID,
      memberUids: members,
      namaKk: "Bpk. Bad",
      rt: "01",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Filtered query aligned with rules succeeds; outsider filtered/unfiltered fails
  await assertSucceeds(
    p2MasjidRef
      .collection("kk_list")
      .where("memberUids", "array-contains", PETUGAS2_UID)
      .get()
  );
  await assertFails(
    outsiderDb
      .collection("masjids")
      .doc(MASJID_ID)
      .collection("kk_list")
      .get()
  );
  await assertFails(
    outsiderDb
      .collection("masjids")
      .doc(MASJID_ID)
      .collection("kk_list")
      .where("memberUids", "array-contains", OUTSIDER_UID)
      .get()
  );

  // Petugas 2 records Infaq + WeekSlot under Petugas 2 identity
  await assertSucceeds(
    p2MasjidRef.collection("infaq_entries").doc("infaq_1").set({
      masjidId: MASJID_ID,
      createdByUid: PETUGAS2_UID,
      memberUids: members,
      kkId: "kk_1",
      namaKk: "Bpk. Hasan",
      rt: "02",
      mingguKe: 1,
      bulan: 11,
      tahun: 2026,
      jumlahMinggu: 1,
      keteranganPeriode: "Minggu 1 November 2026 (1 minggu)",
      jumlahSetor: 20000,
      petugasId: "petugas_2",
      petugasNama: "Pak Budi",
      recordedAtMillis: Date.now() - 2000,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    p2MasjidRef.collection("infaq_week_slots").doc("kk_1_2026_11_1").set({
      masjidId: MASJID_ID,
      createdByUid: PETUGAS2_UID,
      memberUids: members,
      entryId: "infaq_1",
      kkId: "kk_1",
      tahun: 2026,
      bulan: 11,
      mingguKe: 1,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Create Donatur
  await assertSucceeds(
    masjidRef.collection("donatur_entries").doc("don_1").set({
      masjidId: MASJID_ID,
      createdByUid: PETUGAS1_UID,
      memberUids: members,
      tanggalMillis: Date.now() - 2000,
      namaDonatur: "Hamba Allah",
      asalAlamat: "Ciloa",
      jumlahDonasi: 500000,
      keterangan: "Untuk semen",
      petugasId: "petugas_1",
      petugasNama: "Ust. Ahmad",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Setoran create: must start unverified without verifiedAtMillis
  await assertFails(
    p2MasjidRef.collection("setoran_entries").doc("setor_bad").set({
      masjidId: MASJID_ID,
      createdByUid: PETUGAS2_UID,
      memberUids: members,
      tanggalMillis: Date.now() - 2000,
      penerimaSetor: "Bendahara",
      jumlahSetor: 20000,
      petugasId: "petugas_2",
      petugasNama: "Pak Budi",
      tandaTanganPenyetor: "0.1,0.1;0.5,0.5",
      tandaTanganPenerima: "0.2,0.2;0.6,0.6",
      verifiedByBendahara: true,
      catatanBendahara: "",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    p2MasjidRef.collection("setoran_entries").doc("setor_1").set({
      masjidId: MASJID_ID,
      createdByUid: PETUGAS2_UID,
      memberUids: members,
      tanggalMillis: Date.now() - 2000,
      penerimaSetor: "Bendahara",
      jumlahSetor: 20000,
      petugasId: "petugas_2",
      petugasNama: "Pak Budi",
      tandaTanganPenyetor: "0.1,0.1;0.5,0.5",
      tandaTanganPenerima: "0.2,0.2;0.6,0.6",
      verifiedByBendahara: false,
      catatanBendahara: "",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Verify setoran partial update
  await assertSucceeds(
    masjidRef.collection("setoran_entries").doc("setor_1").update({
      verifiedByBendahara: true,
      verifiedAtMillis: Date.now() - 1000,
      catatanBendahara: "Tunai cocok",
      updatedAt: pastDate(500),
    })
  );

  // Tampering jumlahSetor during verification must fail
  await assertFails(
    masjidRef.collection("setoran_entries").doc("setor_1").update({
      verifiedByBendahara: true,
      jumlahSetor: 999999,
      updatedAt: pastDate(300),
    })
  );
});

test("Pengeluaran workflow & Anggaran: must start MENUNGGU, Ketua ACC/Reject updates allowed, PemasukanLain valid", async () => {
  await seedMasjidAndUsers();
  const p1Db = testEnv.authenticatedContext(PETUGAS1_UID).firestore();
  const masjidRef = p1Db.collection("masjids").doc(MASJID_ID);
  const now = pastDate(5000);
  const members = [PETUGAS1_UID];

  await assertSucceeds(
    masjidRef.collection("pemasukan_lain").doc("lain_1").set({
      masjidId: MASJID_ID,
      createdByUid: PETUGAS1_UID,
      memberUids: members,
      tanggalMillis: Date.now() - 2000,
      sumber: "Kotak Amal Jum'at",
      jumlah: 250000,
      keterangan: "Pekan 1",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    masjidRef.collection("anggaran_pos").doc("pos_1").set({
      masjidId: MASJID_ID,
      createdByUid: PETUGAS1_UID,
      memberUids: members,
      namaPos: "Cor Dak",
      kategoriTerkait: "Material Bangunan",
      targetDana: 5000000,
      catatan: "Tahap 1",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Cannot create already DISETUJUI expense (anti-state-shortcutting)
  await assertFails(
    masjidRef.collection("pengeluaran_entries").doc("out_bad").set({
      masjidId: MASJID_ID,
      createdByUid: PETUGAS1_UID,
      memberUids: members,
      tanggalMillis: Date.now() - 2000,
      kategori: "Material Bangunan",
      uraian: "Semen",
      penerima: "TB Berkah",
      jumlah: 150000,
      keterangan: "",
      statusPersetujuan: "DISETUJUI",
      catatanKetua: "",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    masjidRef.collection("pengeluaran_entries").doc("out_1").set({
      masjidId: MASJID_ID,
      createdByUid: PETUGAS1_UID,
      memberUids: members,
      tanggalMillis: Date.now() - 2000,
      kategori: "Material Bangunan",
      uraian: "Semen 5 zak",
      penerima: "TB Berkah",
      jumlah: 350000,
      keterangan: "Cor tiang",
      statusPersetujuan: "MENUNGGU",
      catatanKetua: "",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Ketua ACC update succeeds
  await assertSucceeds(
    masjidRef.collection("pengeluaran_entries").doc("out_1").update({
      statusPersetujuan: "DISETUJUI",
      disetujuiAtMillis: Date.now() - 1000,
      catatanKetua: "ACC Ketua",
      updatedAt: pastDate(500),
    })
  );

  // Invalid status enum or tampering jumlah during approval fails
  await assertFails(
    masjidRef.collection("pengeluaran_entries").doc("out_1").update({
      statusPersetujuan: "UNKNOWN",
      updatedAt: pastDate(400),
    })
  );
  await assertFails(
    masjidRef.collection("pengeluaran_entries").doc("out_1").update({
      statusPersetujuan: "DITOLAK",
      jumlah: 1,
      updatedAt: pastDate(300),
    })
  );
});

test("Permanent Delete audit: member deletes stay removed, batch infaq+slot deletes cleanly, outsiders blocked", async () => {
  await seedMasjidAndUsers();
  const assert = require("node:assert/strict");
  const p1Db = testEnv.authenticatedContext(PETUGAS1_UID).firestore();
  const p2Db = testEnv.authenticatedContext(PETUGAS2_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();
  const now = pastDate(5000);
  const members = [PETUGAS1_UID, PETUGAS2_UID];

  await assertSucceeds(
    p2Db.collection("masjids").doc(MASJID_ID).update({
      memberUids: members,
      updatedAt: pastDate(4000),
    })
  );

  const p1Masjid = p1Db.collection("masjids").doc(MASJID_ID);
  const p2Masjid = p2Db.collection("masjids").doc(MASJID_ID);
  const outsiderMasjid = outsiderDb.collection("masjids").doc(MASJID_ID);

  // Seed 1 document in each deletable subcollection
  await assertSucceeds(
    p1Masjid.collection("kk_list").doc("kk_del").set({
      masjidId: MASJID_ID,
      createdByUid: PETUGAS1_UID,
      memberUids: members,
      namaKk: "Bpk. Uji Hapus",
      rt: "03",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    p1Masjid.collection("infaq_entries").doc("infaq_del").set({
      masjidId: MASJID_ID,
      createdByUid: PETUGAS1_UID,
      memberUids: members,
      kkId: "kk_del",
      namaKk: "Bpk. Uji Hapus",
      rt: "03",
      mingguKe: 1,
      bulan: 11,
      tahun: 2026,
      jumlahMinggu: 2,
      keteranganPeriode: "Minggu 1–2 November 2026 (2 minggu)",
      jumlahSetor: 40000,
      petugasId: "petugas_1",
      petugasNama: "Petugas 1",
      recordedAtMillis: Date.now() - 2000,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    p1Masjid.collection("infaq_week_slots").doc("kk_del_2026_11_1").set({
      masjidId: MASJID_ID,
      createdByUid: PETUGAS1_UID,
      memberUids: members,
      entryId: "infaq_del",
      kkId: "kk_del",
      tahun: 2026,
      bulan: 11,
      mingguKe: 1,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    p1Masjid.collection("donatur_entries").doc("don_del").set({
      masjidId: MASJID_ID,
      createdByUid: PETUGAS1_UID,
      memberUids: members,
      tanggalMillis: Date.now() - 2000,
      namaDonatur: "Hamba Allah",
      asalAlamat: "Ciloa",
      jumlahDonasi: 100000,
      keterangan: "Tes",
      petugasId: "petugas_1",
      petugasNama: "Petugas 1",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    p1Masjid.collection("setoran_entries").doc("setor_del").set({
      masjidId: MASJID_ID,
      createdByUid: PETUGAS1_UID,
      memberUids: members,
      tanggalMillis: Date.now() - 2000,
      penerimaSetor: "Bendahara",
      jumlahSetor: 100000,
      petugasId: "petugas_1",
      petugasNama: "Petugas 1",
      tandaTanganPenyetor: "0.1,0.1;0.4,0.4",
      tandaTanganPenerima: "0.2,0.2;0.5,0.5",
      verifiedByBendahara: false,
      catatanBendahara: "",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    p1Masjid.collection("pemasukan_lain").doc("lain_del").set({
      masjidId: MASJID_ID,
      createdByUid: PETUGAS1_UID,
      memberUids: members,
      tanggalMillis: Date.now() - 2000,
      sumber: "Kotak Amal",
      jumlah: 50000,
      keterangan: "",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    p1Masjid.collection("pengeluaran_entries").doc("out_del").set({
      masjidId: MASJID_ID,
      createdByUid: PETUGAS1_UID,
      memberUids: members,
      tanggalMillis: Date.now() - 2000,
      kategori: "Material Bangunan",
      uraian: "Pasir",
      penerima: "TB Maju",
      jumlah: 75000,
      keterangan: "",
      statusPersetujuan: "MENUNGGU",
      catatanKetua: "",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    p1Masjid.collection("anggaran_pos").doc("pos_del").set({
      masjidId: MASJID_ID,
      createdByUid: PETUGAS1_UID,
      memberUids: members,
      namaPos: "Pondasi",
      kategoriTerkait: "Material Bangunan",
      targetDana: 1000000,
      catatan: "",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Outsider cannot delete existing OR non-existent docs
  await assertFails(outsiderMasjid.collection("kk_list").doc("kk_del").delete());
  await assertFails(outsiderMasjid.collection("kk_list").doc("kk_missing").delete());
  await assertFails(outsiderMasjid.collection("infaq_entries").doc("infaq_del").delete());

  // Batch delete infaq + existing slot + missing deterministic slot (slot 2) by joined member (Petugas 2)
  const batch = p2Db.batch();
  batch.delete(p2Masjid.collection("infaq_week_slots").doc("kk_del_2026_11_1"));
  batch.delete(p2Masjid.collection("infaq_week_slots").doc("kk_del_2026_11_2"));
  batch.delete(p2Masjid.collection("infaq_entries").doc("infaq_del"));
  await assertSucceeds(batch.commit());

  // Delete remaining subcollections
  await assertSucceeds(p2Masjid.collection("kk_list").doc("kk_del").delete());
  await assertSucceeds(p2Masjid.collection("donatur_entries").doc("don_del").delete());
  await assertSucceeds(p2Masjid.collection("setoran_entries").doc("setor_del").delete());
  await assertSucceeds(p1Masjid.collection("pemasukan_lain").doc("lain_del").delete());
  await assertSucceeds(p1Masjid.collection("pengeluaran_entries").doc("out_del").delete());
  await assertSucceeds(p1Masjid.collection("anggaran_pos").doc("pos_del").delete());

  // Verify documents remain deleted (no resurrection) via filtered member query & update check
  const kkRemaining = await assertSucceeds(
    p1Masjid.collection("kk_list").where("memberUids", "array-contains", PETUGAS1_UID).get()
  );
  assert.equal(kkRemaining.size, 0);

  const infaqRemaining = await assertSucceeds(
    p2Masjid.collection("infaq_entries").where("memberUids", "array-contains", PETUGAS2_UID).get()
  );
  assert.equal(infaqRemaining.size, 0);

  const slotRemaining = await assertSucceeds(
    p2Masjid.collection("infaq_week_slots").where("memberUids", "array-contains", PETUGAS2_UID).get()
  );
  assert.equal(slotRemaining.size, 0);

  // Idempotent second delete on already-deleted doc by a valid member must not fail with PERMISSION_DENIED
  await assertSucceeds(p1Masjid.collection("donatur_entries").doc("don_del").delete());

  // memberUids sync update on an already-deleted document must fail (cannot recreate deleted doc)
  await assertFails(
    p1Masjid.collection("kk_list").doc("kk_del").update({
      memberUids: members,
      updatedAt: pastDate(100),
    })
  );
});

test("Petugas Input Infaq transaction: reading non-existent week slots before creating infaq + slots succeeds for members and fails for outsiders", async () => {
  await seedMasjidAndUsers();
  const assert = require("node:assert/strict");
  const p1Db = testEnv.authenticatedContext(PETUGAS1_UID).firestore();
  const p2Db = testEnv.authenticatedContext(PETUGAS2_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();
  const now = pastDate(5000);
  const members = [PETUGAS1_UID, PETUGAS2_UID];

  await assertSucceeds(
    p2Db.collection("masjids").doc(MASJID_ID).update({
      memberUids: members,
      updatedAt: pastDate(4000),
    })
  );

  const p1Masjid = p1Db.collection("masjids").doc(MASJID_ID);
  const p2Masjid = p2Db.collection("masjids").doc(MASJID_ID);
  const outsiderMasjid = outsiderDb.collection("masjids").doc(MASJID_ID);

  await assertSucceeds(
    p1Masjid.collection("kk_list").doc("kk_tx_1").set({
      masjidId: MASJID_ID,
      createdByUid: PETUGAS1_UID,
      memberUids: members,
      namaKk: "Bpk. Syarif",
      rt: "04",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Outsider must NOT be able to probe even non-existent slot or entry docs
  await assertFails(
    outsiderMasjid.collection("infaq_week_slots").doc("kk_tx_1_2026_11_1").get()
  );
  await assertFails(
    outsiderMasjid.collection("infaq_entries").doc("missing_entry_id").get()
  );

  // Member reading non-existent docs across subcollections (e.g., before transaction write or delete check) must succeed
  const missingSlotSnap = await assertSucceeds(
    p1Masjid.collection("infaq_week_slots").doc("kk_tx_1_2026_11_1").get()
  );
  assert.equal(missingSlotSnap.exists, false);
  const missingEntrySnap = await assertSucceeds(
    p2Masjid.collection("infaq_entries").doc("missing_entry_id").get()
  );
  assert.equal(missingEntrySnap.exists, false);

  // Exact replica of FirestoreMasjidDataSource.insertEntryWithSlots runTransaction flow
  await assertSucceeds(
    p2Db.runTransaction(async (tx) => {
      const masjidSnap = await tx.get(p2Masjid);
      assert.equal(masjidSnap.exists, true);
      const serverMembers = masjidSnap.data().memberUids;

      const slotRef = p2Masjid.collection("infaq_week_slots").doc("kk_tx_1_2026_11_1");
      const slotSnap = await tx.get(slotRef);
      assert.equal(slotSnap.exists, false);

      const entryRef = p2Masjid.collection("infaq_entries").doc("infaq_tx_1");
      const txNow = pastDate(1000);
      tx.set(entryRef, {
        masjidId: MASJID_ID,
        createdByUid: PETUGAS2_UID,
        memberUids: serverMembers,
        kkId: "kk_tx_1",
        namaKk: "Bpk. Syarif",
        rt: "04",
        mingguKe: 1,
        bulan: 11,
        tahun: 2026,
        jumlahMinggu: 1,
        keteranganPeriode: "Minggu ke-1 November 2026",
        jumlahSetor: 20000,
        petugasId: "petugas_2",
        petugasNama: "Petugas 2",
        recordedAtMillis: Date.now() - 1000,
        createdAt: txNow,
        updatedAt: txNow,
      });
      tx.set(slotRef, {
        masjidId: MASJID_ID,
        createdByUid: PETUGAS2_UID,
        memberUids: serverMembers,
        entryId: "infaq_tx_1",
        kkId: "kk_tx_1",
        tahun: 2026,
        bulan: 11,
        mingguKe: 1,
        createdAt: txNow,
        updatedAt: txNow,
      });
    })
  );
});

test("KK officer separation: create with petugasId/petugasNama, legacy create without them, reassign handler by member, block outsider/tampering", async () => {
  await seedMasjidAndUsers();
  const p1Db = testEnv.authenticatedContext(PETUGAS1_UID).firestore();
  const p2Db = testEnv.authenticatedContext(PETUGAS2_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();
  const now = pastDate(5000);
  const members = [PETUGAS1_UID, PETUGAS2_UID];

  await assertSucceeds(
    p2Db.collection("masjids").doc(MASJID_ID).update({
      memberUids: members,
      updatedAt: pastDate(4000),
    })
  );

  const p1Masjid = p1Db.collection("masjids").doc(MASJID_ID);
  const p2Masjid = p2Db.collection("masjids").doc(MASJID_ID);
  const outsiderMasjid = outsiderDb.collection("masjids").doc(MASJID_ID);

  // Create KK assigned to Petugas 2
  await assertSucceeds(
    p2Masjid.collection("kk_list").doc("kk_p2").set({
      masjidId: MASJID_ID,
      createdByUid: PETUGAS2_UID,
      memberUids: members,
      namaKk: "Bpk. Ridwan",
      rt: "05",
      petugasId: "petugas_2",
      petugasNama: "Petugas 2",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Legacy client create without petugasId/petugasNama still succeeds
  await assertSucceeds(
    p1Masjid.collection("kk_list").doc("kk_legacy").set({
      masjidId: MASJID_ID,
      createdByUid: PETUGAS1_UID,
      memberUids: members,
      namaKk: "Bpk. Legacy",
      rt: "01",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Member can reassign legacy KK from Petugas 1 to Petugas 2
  await assertSucceeds(
    p1Masjid.collection("kk_list").doc("kk_legacy").update({
      petugasId: "petugas_2",
      petugasNama: "Petugas 2",
      updatedAt: pastDate(1000),
    })
  );

  // Member can also edit namaKk and rt alongside officer assignment
  await assertSucceeds(
    p1Masjid.collection("kk_list").doc("kk_legacy").update({
      petugasId: "petugas_1",
      petugasNama: "Petugas 1",
      namaKk: "Bpk. Legacy Edit",
      rt: "02",
      updatedAt: pastDate(500),
    })
  );

  // Cannot tamper immutable createdByUid during KK edit
  await assertFails(
    p1Masjid.collection("kk_list").doc("kk_legacy").update({
      createdByUid: PETUGAS2_UID,
      namaKk: "Tampered",
      updatedAt: pastDate(400),
    })
  );

  // Outsider cannot reassign KK handler
  await assertFails(
    outsiderMasjid.collection("kk_list").doc("kk_p2").update({
      petugasId: "petugas_1",
      petugasNama: "Petugas 1",
      updatedAt: pastDate(500),
    })
  );
});

test("Member edit actions across all subcollections succeed and enforce anti-tampering invariants", async () => {
  await seedMasjidAndUsers();
  const p1Db = testEnv.authenticatedContext(PETUGAS1_UID).firestore();
  const p2Db = testEnv.authenticatedContext(PETUGAS2_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();
  const now = pastDate(10000);
  const members = [PETUGAS1_UID, PETUGAS2_UID];

  await assertSucceeds(
    p2Db.collection("masjids").doc(MASJID_ID).update({
      memberUids: members,
      updatedAt: pastDate(9000),
    })
  );

  const p1Masjid = p1Db.collection("masjids").doc(MASJID_ID);
  const p2Masjid = p2Db.collection("masjids").doc(MASJID_ID);
  const outsiderMasjid = outsiderDb.collection("masjids").doc(MASJID_ID);

  // Seed docs
  await assertSucceeds(
    p1Masjid.collection("infaq_entries").doc("infaq_e1").set({
      masjidId: MASJID_ID,
      createdByUid: PETUGAS1_UID,
      memberUids: members,
      kkId: "kk_e1",
      namaKk: "Bpk. Awal",
      rt: "01",
      mingguKe: 1,
      bulan: 11,
      tahun: 2026,
      jumlahMinggu: 1,
      keteranganPeriode: "Minggu ke-1 November 2026",
      jumlahSetor: 20000,
      petugasId: "petugas_1",
      petugasNama: "Petugas 1",
      recordedAtMillis: Date.now() - 8000,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    p1Masjid.collection("donatur_entries").doc("don_e1").set({
      masjidId: MASJID_ID,
      createdByUid: PETUGAS1_UID,
      memberUids: members,
      tanggalMillis: Date.now() - 8000,
      namaDonatur: "Hamba Allah",
      asalAlamat: "RT 01",
      jumlahDonasi: 100000,
      keterangan: "Awal",
      petugasId: "sekretaris",
      petugasNama: "Sekretaris",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    p1Masjid.collection("setoran_entries").doc("setor_e1").set({
      masjidId: MASJID_ID,
      createdByUid: PETUGAS1_UID,
      memberUids: members,
      tanggalMillis: Date.now() - 8000,
      penerimaSetor: "Bendahara",
      jumlahSetor: 20000,
      petugasId: "petugas_1",
      petugasNama: "Petugas 1",
      tandaTanganPenyetor: "0.1,0.1;0.4,0.4",
      tandaTanganPenerima: "0.2,0.2;0.5,0.5",
      verifiedByBendahara: false,
      catatanBendahara: "",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    p1Masjid.collection("pemasukan_lain").doc("lain_e1").set({
      masjidId: MASJID_ID,
      createdByUid: PETUGAS1_UID,
      memberUids: members,
      tanggalMillis: Date.now() - 8000,
      sumber: "Kotak Jumat",
      jumlah: 50000,
      keterangan: "Lama",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    p1Masjid.collection("pengeluaran_entries").doc("out_e1").set({
      masjidId: MASJID_ID,
      createdByUid: PETUGAS1_UID,
      memberUids: members,
      tanggalMillis: Date.now() - 8000,
      kategori: "Material",
      uraian: "Semen",
      penerima: "TB Jaya",
      jumlah: 150000,
      keterangan: "Tahap 1",
      statusPersetujuan: "MENUNGGU",
      catatanKetua: "",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    p1Masjid.collection("anggaran_pos").doc("pos_e1").set({
      masjidId: MASJID_ID,
      createdByUid: PETUGAS1_UID,
      memberUids: members,
      namaPos: "Pondasi",
      kategoriTerkait: "Material",
      targetDana: 1000000,
      catatan: "Awal",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Member edits Infaq, Donatur, unverified Setoran, PemasukanLain, AnggaranPos
  await assertSucceeds(
    p2Masjid.collection("infaq_entries").doc("infaq_e1").update({
      kkId: "kk_e1",
      namaKk: "Bpk. Awal",
      rt: "01",
      mingguKe: 1,
      bulan: 11,
      tahun: 2026,
      jumlahMinggu: 2,
      keteranganPeriode: "Minggu 1–2 November 2026 (2 minggu)",
      jumlahSetor: 40000,
      petugasId: "petugas_1",
      petugasNama: "Petugas 1",
      updatedAt: pastDate(3000),
    })
  );
  await assertSucceeds(
    p2Masjid.collection("donatur_entries").doc("don_e1").update({
      tanggalMillis: Date.now() - 7000,
      namaDonatur: "Hamba Allah Edit",
      asalAlamat: "RT 02",
      jumlahDonasi: 150000,
      keterangan: "Diperbarui",
      updatedAt: pastDate(3000),
    })
  );
  // Cannot reassign donatur collector role during edit
  await assertFails(
    p2Masjid.collection("donatur_entries").doc("don_e1").update({
      petugasId: "bendahara",
      namaDonatur: "Tamper Collector",
      updatedAt: pastDate(2900),
    })
  );

  // Unverified setoran can be edited
  await assertSucceeds(
    p1Masjid.collection("setoran_entries").doc("setor_e1").update({
      tanggalMillis: Date.now() - 7000,
      penerimaSetor: "Bendahara Hj. Siti",
      jumlahSetor: 40000,
      tandaTanganPenyetor: "0.1,0.1;0.6,0.6",
      tandaTanganPenerima: "0.2,0.2;0.7,0.7",
      updatedAt: pastDate(3000),
    })
  );
  // Verify setoran, then editing amount must fail
  await assertSucceeds(
    p2Masjid.collection("setoran_entries").doc("setor_e1").update({
      verifiedByBendahara: true,
      verifiedAtMillis: Date.now() - 2000,
      catatanBendahara: "OK",
      updatedAt: pastDate(2500),
    })
  );
  await assertFails(
    p1Masjid.collection("setoran_entries").doc("setor_e1").update({
      jumlahSetor: 99999,
      updatedAt: pastDate(2000),
    })
  );

  // Pemasukan Lain & Anggaran edits succeed
  await assertSucceeds(
    p2Masjid.collection("pemasukan_lain").doc("lain_e1").update({
      tanggalMillis: Date.now() - 6000,
      sumber: "Kotak Jumat Revisi",
      jumlah: 75000,
      keterangan: "Edit",
      updatedAt: pastDate(2000),
    })
  );
  await assertSucceeds(
    p2Masjid.collection("anggaran_pos").doc("pos_e1").update({
      namaPos: "Pondasi & Sloof",
      kategoriTerkait: "Material",
      targetDana: 2500000,
      catatan: "Update RAB",
      updatedAt: pastDate(2000),
    })
  );

  // Approve expense, then edit expense resetting status back to MENUNGGU cleanly
  await assertSucceeds(
    p2Masjid.collection("pengeluaran_entries").doc("out_e1").update({
      statusPersetujuan: "DISETUJUI",
      disetujuiAtMillis: Date.now() - 5000,
      catatanKetua: "ACC",
      updatedAt: pastDate(2500),
    })
  );
  await assertSucceeds(
    p1Masjid.collection("pengeluaran_entries").doc("out_e1").update({
      tanggalMillis: Date.now() - 4000,
      kategori: "Material",
      uraian: "Semen 10 zak",
      penerima: "TB Jaya",
      jumlah: 300000,
      keterangan: "Revisi jumlah",
      statusPersetujuan: "MENUNGGU",
      disetujuiAtMillis: p1Db.app.firebase.firestore.FieldValue.delete(),
      catatanKetua: "",
      updatedAt: pastDate(1500),
    })
  );
  // Cannot edit expense while keeping DISETUJUI status
  await assertFails(
    p1Masjid.collection("pengeluaran_entries").doc("out_e1").update({
      jumlah: 500000,
      statusPersetujuan: "DISETUJUI",
      catatanKetua: "",
      updatedAt: pastDate(1000),
    })
  );

  // Outsider edits fail
  await assertFails(
    outsiderMasjid.collection("donatur_entries").doc("don_e1").update({
      namaDonatur: "Hacked",
      updatedAt: pastDate(500),
    })
  );
});


