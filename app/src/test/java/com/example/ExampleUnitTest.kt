package com.example

import androidx.compose.ui.geometry.Offset
import com.example.data.BendaharaRepository
import com.example.data.InfaqSaveResult
import com.example.data.PengurusRepository
import com.example.data.PetugasRepository
import com.example.data.SekretarisRepository
import com.example.data.local.AnggaranPosDao
import com.example.data.local.AnggaranPosEntity
import com.example.data.local.DonaturDao
import com.example.data.local.DonaturEntity
import com.example.data.local.InfaqEntryDao
import com.example.data.local.InfaqEntryEntity
import com.example.data.local.InfaqInsertOutcome
import com.example.data.local.InfaqWeekSlotEntity
import com.example.data.local.KkDao
import com.example.data.local.KkEntity
import com.example.data.local.PemasukanLainDao
import com.example.data.local.PemasukanLainEntity
import com.example.data.local.PengeluaranDao
import com.example.data.local.PengeluaranEntity
import com.example.data.local.STATUS_PENGELUARAN_DISETUJUI
import com.example.data.local.STATUS_PENGELUARAN_DITOLAK
import com.example.data.local.STATUS_PENGELUARAN_MENUNGGU
import com.example.data.local.SetoranDao
import com.example.data.local.SetoranEntity
import com.example.data.remote.DEFAULT_SYNCED_KETUA_PIN
import com.example.data.remote.ManagedPinTarget
import com.example.data.remote.MasjidWorkspace
import com.example.data.remote.OFFICER_1_ID
import com.example.data.remote.OFFICER_2_ID
import com.example.data.remote.computeOfficerCustodySummaries
import com.example.model.MosqueRole
import com.example.ui.buildPengurusUiState
import com.example.util.InfaqDurationPreset
import com.example.util.LpjPeriodFilter
import com.example.util.WEEKLY_INFAQ_RATE
import com.example.util.WeekPeriod
import com.example.util.buildSekretarisLpjReport
import com.example.util.computeCoveredWeeks
import com.example.util.decodeSignatureStrokes
import com.example.util.encodeSignatureStrokes
import com.example.util.formatCoveredPeriodSummary
import com.example.util.formatRupiah
import com.example.util.monthName
import com.example.util.terbilangRupiah
import java.util.Calendar
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun allFourMosqueRolesHaveValidDefaultPins() {
        assertEquals(4, MosqueRole.entries.size)
        MosqueRole.entries.forEach { role ->
            assertEquals(4, role.defaultPin.length)
            assertTrue(role.defaultPin.all { it.isDigit() })
        }
    }

    @Test
    fun masjidWorkspaceResolvesSyncedPinsAndFallsBackOnInvalidValues() {
        val defaultWorkspace = MasjidWorkspace(id = "m1", name = "Masjid Al-Hidayah")
        assertEquals(MosqueRole.PETUGAS.defaultPin, defaultWorkspace.resolvePinForRole(MosqueRole.PETUGAS))
        assertEquals(MosqueRole.SEKRETARIS.defaultPin, defaultWorkspace.resolvePinForRole(MosqueRole.SEKRETARIS))
        assertEquals(MosqueRole.BENDAHARA.defaultPin, defaultWorkspace.resolvePinForRole(MosqueRole.BENDAHARA))
        assertEquals(MosqueRole.PENGURUS.defaultPin, defaultWorkspace.resolvePinForRole(MosqueRole.PENGURUS))
        assertEquals(DEFAULT_SYNCED_KETUA_PIN, defaultWorkspace.resolveKetuaApprovalPin())

        val customWorkspace = MasjidWorkspace(
            id = "m2",
            name = "Masjid Al-Hidayah",
            pinPetugas = "7890",
            pinSekretaris = "2468",
            pinBendahara = "abcd", // invalid -> fallback to default
            pinPengurus = "135",   // invalid length -> fallback to default
            pinKetuaApproval = "9090"
        )
        assertEquals("7890", customWorkspace.resolvePin(ManagedPinTarget.PETUGAS))
        assertEquals("7890", customWorkspace.resolvePinForRole(MosqueRole.PETUGAS))
        assertEquals("2468", customWorkspace.resolvePinForRole(MosqueRole.SEKRETARIS))
        assertEquals(MosqueRole.BENDAHARA.defaultPin, customWorkspace.resolvePinForRole(MosqueRole.BENDAHARA))
        assertEquals(MosqueRole.PENGURUS.defaultPin, customWorkspace.resolvePinForRole(MosqueRole.PENGURUS))
        assertEquals("9090", customWorkspace.resolveKetuaApprovalPin())
    }

    @Test
    fun signatureStrokesRoundTripAccurately() {
        val original = listOf(
            listOf(Offset(0.1f, 0.2f), Offset(0.5f, 0.6f)),
            listOf(Offset(0.8f, 0.3f), Offset(0.9f, 0.9f))
        )
        val encoded = encodeSignatureStrokes(original)
        val decoded = decodeSignatureStrokes(encoded)
        assertEquals(2, decoded.size)
        assertEquals(2, decoded[0].size)
        assertEquals(0.1f, decoded[0][0].x, 0.001f)
        assertEquals(0.9f, decoded[1][1].y, 0.001f)
    }

    @Test
    fun formattersOutputIndonesianRupiahAndMonths() {
        assertEquals("Rp 50.000", formatRupiah(50_000L))
        assertEquals("Januari", monthName(1))
        assertEquals("November", monthName(11))
    }

    @Test
    fun durationPresetsMatchWeeklyRateOf20000() {
        assertEquals(20_000L, WEEKLY_INFAQ_RATE)
        assertEquals(20_000L, InfaqDurationPreset.ONE_WEEK.totalAmount)
        assertEquals(80_000L, InfaqDurationPreset.ONE_MONTH.totalAmount)
        assertEquals(160_000L, InfaqDurationPreset.TWO_MONTHS.totalAmount)
        assertEquals(240_000L, InfaqDurationPreset.THREE_MONTHS.totalAmount)
        assertEquals(960_000L, InfaqDurationPreset.ONE_YEAR.totalAmount)
    }

    @Test
    fun computeCoveredWeeksCoversFourWeeksAndRollsOverMonthsAndYears() {
        val oneMonth = computeCoveredWeeks(2026, 11, 1, 4)
        assertEquals(
            listOf(
                WeekPeriod(2026, 11, 1),
                WeekPeriod(2026, 11, 2),
                WeekPeriod(2026, 11, 3),
                WeekPeriod(2026, 11, 4)
            ),
            oneMonth
        )
        assertEquals("Minggu 1–4 November 2026 (4 minggu)", formatCoveredPeriodSummary(oneMonth))

        val crossYear = computeCoveredWeeks(2026, 12, 3, 4)
        assertEquals(
            listOf(
                WeekPeriod(2026, 12, 3),
                WeekPeriod(2026, 12, 4),
                WeekPeriod(2027, 1, 1),
                WeekPeriod(2027, 1, 2)
            ),
            crossYear
        )
    }

    @Test
    fun paying80000LocksFourWeeksAndDonaturAllowsArbitraryAmounts() = runTest {
        val repo = PetugasRepository(
            kkDao = FakeKkDao(),
            infaqEntryDao = FakeInfaqEntryDao(),
            donaturDao = FakeDonaturDao(),
            setoranDao = FakeSetoranDao()
        )
        repo.addKk(namaKk = "Bpk. Ahmad", rt = "1").getOrThrow()
        val kk = repo.kkList.first().first()
        assertEquals("01", kk.rt)

        // Bayar Rp 80.000 di Minggu 1 -> mengunci Minggu 1, 2, 3, 4
        val firstResult = repo.addInfaqEntry(
            kk = kk,
            mingguKe = 1,
            bulan = 11,
            tahun = 2026,
            jumlahSetor = 80_000L,
            petugasId = OFFICER_1_ID,
            petugasNama = "Ustadz Ahmad"
        )
        assertTrue(firstResult is InfaqSaveResult.Success)
        assertEquals(4, repo.paidWeekSlots.first().size)
        assertEquals(OFFICER_1_ID, repo.infaqEntries.first().first().petugasId)
        assertEquals("Ustadz Ahmad", repo.infaqEntries.first().first().petugasNama)

        // Coba bayar lagi di Minggu 3 -> harus ditolak karena terkunci
        val conflictResult = repo.addInfaqEntry(
            kk = kk,
            mingguKe = 3,
            bulan = 11,
            tahun = 2026,
            jumlahSetor = 20_000L,
            petugasId = OFFICER_2_ID,
            petugasNama = "Kang Dedi"
        )
        assertTrue(conflictResult is InfaqSaveResult.AlreadyPaidConflict)

        // Catat Donatur bebas Rp 2.500.000 -> berhasil dan tidak mempengaruhi kunci minggu KK
        repo.addDonatur(
            tanggalMillis = 1700000000000L,
            namaDonatur = "Hamba Allah",
            asalAlamat = "Ciloa",
            jumlahDonasi = 2_500_000L,
            keterangan = "Untuk cor dak masjid",
            petugasId = OFFICER_2_ID,
            petugasNama = "Kang Dedi"
        ).getOrThrow()
        val donaturList = repo.donaturEntries.first()
        assertEquals(1, donaturList.size)
        assertEquals(2_500_000L, donaturList.first().jumlahDonasi)
        assertEquals(OFFICER_2_ID, donaturList.first().petugasId)
        assertEquals(4, repo.paidWeekSlots.first().size)

        // Hapus transaksi KK -> kunci 4 minggu terbuka kembali
        val entryId = (firstResult as InfaqSaveResult.Success).entryId
        repo.deleteInfaqEntry(entryId).getOrThrow()
        assertEquals(0, repo.paidWeekSlots.first().size)
    }

    @Test
    fun sekretarisRepositoryTracksPemasukanLainPengeluaranAndBalances() = runTest {
        val kkDao = FakeKkDao()
        val infaqDao = FakeInfaqEntryDao()
        val donaturDao = FakeDonaturDao()
        val setoranDao = FakeSetoranDao()
        val pemasukanLainDao = FakePemasukanLainDao()
        val pengeluaranDao = FakePengeluaranDao()

        val petugasRepo = PetugasRepository(kkDao, infaqDao, donaturDao, setoranDao)
        val sekretarisRepo = SekretarisRepository(
            infaqEntryDao = infaqDao,
            donaturDao = donaturDao,
            setoranDao = setoranDao,
            pemasukanLainDao = pemasukanLainDao,
            pengeluaranDao = pengeluaranDao
        )
        val pengurusRepo = PengurusRepository(
            kkDao = kkDao,
            infaqEntryDao = infaqDao,
            donaturDao = donaturDao,
            setoranDao = setoranDao,
            pemasukanLainDao = pemasukanLainDao,
            pengeluaranDao = pengeluaranDao,
            anggaranPosDao = FakeAnggaranPosDao()
        )

        petugasRepo.addKk("Bpk. Hasan", "02").getOrThrow()
        val kk = petugasRepo.kkList.first().first()
        petugasRepo.addInfaqEntry(kk, mingguKe = 1, bulan = 11, tahun = 2026, jumlahSetor = 80_000L)
        petugasRepo.addDonatur(1700000000000L, "Hamba Allah", "Ciloa", 500_000L, "Bantu semen").getOrThrow()
        sekretarisRepo.addPemasukanLain(1700000001000L, "Kotak Amal Jum'at", 220_000L, "Pekan ke-3").getOrThrow()
        val pengId = sekretarisRepo.addPengeluaran(
            tanggalMillis = 1700000002000L,
            kategori = "Material Bangunan",
            uraian = "Semen 5 zak",
            penerima = "TB. Berkah",
            jumlah = 350_000L,
            keterangan = "Cor tiang"
        ).getOrThrow()

        // Sebelum disetujui Ketua, status harus MENUNGGU dan belum memotong saldo resmi
        val submitted = sekretarisRepo.pengeluaranEntries.first().first()
        assertEquals(STATUS_PENGELUARAN_MENUNGGU, submitted.statusPersetujuan)
        val approvedBefore = sekretarisRepo.pengeluaranEntries.first()
            .filter { it.statusPersetujuan == STATUS_PENGELUARAN_DISETUJUI }
            .sumOf { it.jumlah }
        assertEquals(0L, approvedBefore)

        // Setelah Ketua ACC, saldo resmi terpotong
        pengurusRepo.approvePengeluaran(pengId, "Disetujui untuk cor").getOrThrow()
        val approvedEntry = sekretarisRepo.pengeluaranEntries.first().first()
        assertEquals(STATUS_PENGELUARAN_DISETUJUI, approvedEntry.statusPersetujuan)
        assertEquals("Disetujui untuk cor", approvedEntry.catatanKetua)

        val totalInfaq = sekretarisRepo.infaqEntries.first().sumOf { it.jumlahSetor }
        val totalDonatur = sekretarisRepo.donaturEntries.first().sumOf { it.jumlahDonasi }
        val totalLain = sekretarisRepo.pemasukanLainEntries.first().sumOf { it.jumlah }
        val totalMasuk = totalInfaq + totalDonatur + totalLain
        val totalKeluar = sekretarisRepo.pengeluaranEntries.first()
            .filter { it.statusPersetujuan == STATUS_PENGELUARAN_DISETUJUI }
            .sumOf { it.jumlah }
        val sisaSaldo = totalMasuk - totalKeluar

        assertEquals(80_000L, totalInfaq)
        assertEquals(500_000L, totalDonatur)
        assertEquals(220_000L, totalLain)
        assertEquals(800_000L, totalMasuk)
        assertEquals(350_000L, totalKeluar)
        assertEquals(450_000L, sisaSaldo)

        // Uji tolak & kembalikan ke menunggu
        pengurusRepo.rejectPengeluaran(pengId, "Tunda minggu depan").getOrThrow()
        assertEquals(STATUS_PENGELUARAN_DITOLAK, sekretarisRepo.pengeluaranEntries.first().first().statusPersetujuan)
        pengurusRepo.resetPengeluaranToPending(pengId).getOrThrow()
        assertEquals(STATUS_PENGELUARAN_MENUNGGU, sekretarisRepo.pengeluaranEntries.first().first().statusPersetujuan)

        sekretarisRepo.deletePengeluaran(pengId).getOrThrow()
        assertEquals(0, sekretarisRepo.pengeluaranEntries.first().size)
    }

    @Test
    fun bendaharaRepositoryVerifiesSetoranAndTracksAnggaran() = runTest {
        val kkDao = FakeKkDao()
        val infaqDao = FakeInfaqEntryDao()
        val donaturDao = FakeDonaturDao()
        val setoranDao = FakeSetoranDao()
        val pemasukanLainDao = FakePemasukanLainDao()
        val pengeluaranDao = FakePengeluaranDao()
        val anggaranPosDao = FakeAnggaranPosDao()

        val petugasRepo = PetugasRepository(kkDao, infaqDao, donaturDao, setoranDao)
        val bendaharaRepo = BendaharaRepository(
            infaqEntryDao = infaqDao,
            donaturDao = donaturDao,
            setoranDao = setoranDao,
            pemasukanLainDao = pemasukanLainDao,
            pengeluaranDao = pengeluaranDao,
            anggaranPosDao = anggaranPosDao
        )

        val setoranId = petugasRepo.addSetoran(
            tanggalMillis = 1700000000000L,
            penerimaSetor = "Bendahara",
            jumlahSetor = 300_000L,
            tandaTanganPenyetor = "0.1,0.1;0.5,0.5",
            tandaTanganPenerima = "0.2,0.2;0.6,0.6",
            petugasId = OFFICER_1_ID,
            petugasNama = "Petugas 1"
        ).getOrThrow()
        assertEquals(false, bendaharaRepo.setoranHistory.first().first().verifiedByBendahara)

        bendaharaRepo.verifySetoran(setoranId, verified = true, catatan = "Uang tunai cocok").getOrThrow()
        val verifiedItem = bendaharaRepo.setoranHistory.first().first()
        assertTrue(verifiedItem.verifiedByBendahara)
        assertEquals("Uang tunai cocok", verifiedItem.catatanBendahara)

        val anggaranId = bendaharaRepo.addAnggaranPos(
            namaPos = "Pengecoran Dak",
            kategoriTerkait = "Material Bangunan",
            targetDana = 5_000_000L,
            catatan = "Tahap 1"
        ).getOrThrow()
        assertEquals(1, bendaharaRepo.anggaranPosList.first().size)
        bendaharaRepo.deleteAnggaranPos(anggaranId).getOrThrow()
        assertEquals(0, bendaharaRepo.anggaranPosList.first().size)
    }

    @Test
    fun pengurusControlStateComputesParticipationAndCustodyAccurately() {
        val kk1 = KkEntity(id = "kk1", namaKk = "Bpk. Ahmad", rt = "01")
        val kk2 = KkEntity(id = "kk2", namaKk = "Bpk. Budi", rt = "02")
        val infaq1 = InfaqEntryEntity(
            id = "inf10",
            kkId = "kk1",
            namaKk = "Bpk. Ahmad",
            rt = "01",
            mingguKe = 1,
            bulan = 11,
            tahun = 2026,
            jumlahMinggu = 2,
            keteranganPeriode = "Minggu 1–2 November 2026 (2 minggu)",
            jumlahSetor = 40_000L,
            petugasId = OFFICER_1_ID,
            petugasNama = "Petugas 1",
            recordedAtMillis = 1700000000000L
        )
        val slots = listOf(
            InfaqWeekSlotEntity(id = "slot1", entryId = "inf10", kkId = "kk1", tahun = 2026, bulan = 11, mingguKe = 1),
            InfaqWeekSlotEntity(id = "slot2", entryId = "inf10", kkId = "kk1", tahun = 2026, bulan = 11, mingguKe = 2)
        )
        val donatur = DonaturEntity(
            id = "don20",
            tanggalMillis = 1700000001000L,
            namaDonatur = "Hamba Allah",
            asalAlamat = "Ciloa",
            jumlahDonasi = 200_000L,
            keterangan = "Semen",
            petugasId = OFFICER_2_ID,
            petugasNama = "Petugas 2"
        )
        val setoran = SetoranEntity(
            id = "set30",
            tanggalMillis = 1700000002000L,
            penerimaSetor = "Bendahara",
            jumlahSetor = 140_000L,
            petugasId = OFFICER_2_ID,
            petugasNama = "Petugas 2",
            tandaTanganPenyetor = "0.1,0.1;0.5,0.5",
            tandaTanganPenerima = "0.2,0.2;0.6,0.6",
            verifiedByBendahara = true
        )
        val pengeluaran = PengeluaranEntity(
            id = "out40",
            tanggalMillis = 1700000003000L,
            kategori = "Material Bangunan",
            uraian = "Pasir",
            penerima = "TB. Berkah",
            jumlah = 90_000L,
            keterangan = "",
            statusPersetujuan = STATUS_PENGELUARAN_DISETUJUI
        )
        val pendingPengeluaran = PengeluaranEntity(
            id = "out41",
            tanggalMillis = 1700000004000L,
            kategori = "Upah Tukang",
            uraian = "Upah harian",
            penerima = "Pak Ujang",
            jumlah = 75_000L,
            keterangan = "",
            statusPersetujuan = STATUS_PENGELUARAN_MENUNGGU
        )
        val rejectedPengeluaran = PengeluaranEntity(
            id = "out42",
            tanggalMillis = 1700000005000L,
            kategori = "Perlengkapan",
            uraian = "Ember proyek",
            penerima = "Toko Jaya",
            jumlah = 25_000L,
            keterangan = "",
            statusPersetujuan = STATUS_PENGELUARAN_DITOLAK,
            catatanKetua = "Masih tersedia"
        )
        val anggaran = AnggaranPosEntity(
            id = "ang50",
            namaPos = "Pondasi",
            kategoriTerkait = "Material Bangunan",
            targetDana = 1_000_000L,
            catatan = ""
        )

        val state = buildPengurusUiState(
            currentMonth = 11,
            currentYear = 2026,
            kkList = listOf(kk1, kk2),
            infaqEntries = listOf(infaq1),
            paidWeekSlots = slots,
            donaturEntries = listOf(donatur),
            setoranHistory = listOf(setoran),
            pemasukanLainEntries = emptyList(),
            pengeluaranEntries = listOf(pengeluaran, pendingPengeluaran, rejectedPengeluaran),
            anggaranPosList = listOf(anggaran)
        )

        assertEquals(2, state.totalKkTerdaftar)
        assertEquals(1, state.kkSudahBayarBulanIni)
        assertEquals(50, state.partisipasiBulanIniPersen)
        assertEquals(240_000L, state.totalDanaTerkumpul)
        assertEquals(90_000L, state.totalPengeluaran)
        assertEquals(1, state.approvedPengeluaranCount)
        assertEquals(1, state.pendingPengeluaranCount)
        assertEquals(75_000L, state.pendingPengeluaranTotal)
        assertEquals(1, state.rejectedPengeluaranCount)
        assertEquals(150_000L, state.sisaSaldo)
        assertEquals(100_000L, state.diTanganPetugas)
        assertEquals(0L, state.menungguVerifikasiBendahara)
        assertEquals(50_000L, state.kasTerverifikasiDiBendahara)
        assertEquals(24, state.progresAnggaranPersen)
        assertEquals(6, state.timelineItems.size)
    }

    @Test
    fun computeOfficerCustodySummariesSeparatesPetugas1AndPetugas2Balances() {
        val workspace = MasjidWorkspace(
            id = "masjid_1",
            name = "Masjid Al-Hidayah",
            officer1Name = "Ustadz Ahmad",
            officer2Name = "Kang Dedi"
        )
        val infaq = listOf(
            InfaqEntryEntity(id = "i1", kkId = "k1", jumlahSetor = 80_000L, petugasId = OFFICER_1_ID, petugasNama = "Ustadz Ahmad"),
            InfaqEntryEntity(id = "i2", kkId = "k2", jumlahSetor = 120_000L, petugasId = OFFICER_2_ID, petugasNama = "Kang Dedi")
        )
        val donatur = listOf(
            DonaturEntity(id = "d1", namaDonatur = "A", jumlahDonasi = 500_000L, petugasId = OFFICER_1_ID, petugasNama = "Ustadz Ahmad")
        )
        val setoran = listOf(
            SetoranEntity(
                id = "s1",
                penerimaSetor = "Bendahara",
                jumlahSetor = 400_000L,
                petugasId = OFFICER_1_ID,
                petugasNama = "Ustadz Ahmad",
                verifiedByBendahara = true
            ),
            SetoranEntity(
                id = "s2",
                penerimaSetor = "Bendahara",
                jumlahSetor = 70_000L,
                petugasId = OFFICER_2_ID,
                petugasNama = "Kang Dedi",
                verifiedByBendahara = false
            )
        )

        val summaries = computeOfficerCustodySummaries(workspace, infaq, donatur, setoran)
        assertEquals(2, summaries.size)

        val p1 = summaries[0]
        assertEquals(OFFICER_1_ID, p1.officerId)
        assertEquals("Ustadz Ahmad", p1.officerName)
        assertEquals(580_000L, p1.totalTerkumpul)
        assertEquals(400_000L, p1.totalDisetor)
        assertEquals(400_000L, p1.totalTerverifikasi)
        assertEquals(0L, p1.menungguVerifikasi)
        assertEquals(180_000L, p1.kasDiTangan)

        val p2 = summaries[1]
        assertEquals(OFFICER_2_ID, p2.officerId)
        assertEquals("Kang Dedi", p2.officerName)
        assertEquals(120_000L, p2.totalTerkumpul)
        assertEquals(70_000L, p2.totalDisetor)
        assertEquals(0L, p2.totalTerverifikasi)
        assertEquals(70_000L, p2.menungguVerifikasi)
        assertEquals(50_000L, p2.kasDiTangan)
    }

    @Test
    fun lpjReportCarriesForwardSaldoAwalAndTracksRunningBalanceChronologically() {
        fun millisOf(year: Int, month1Based: Int, day: Int, hour: Int): Long {
            return Calendar.getInstance().apply {
                set(year, month1Based - 1, day, hour, 0, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
        }

        // Oktober 2026: Masuk Rp 500.000, Keluar Rp 150.000 -> Saldo Awal November = Rp 350.000
        val octInfaq = InfaqEntryEntity(
            id = "oct1",
            kkId = "kk1",
            namaKk = "Bpk. Ahmad",
            rt = "01",
            mingguKe = 1,
            bulan = 10,
            tahun = 2026,
            jumlahMinggu = 1,
            keteranganPeriode = "Minggu 1 Oktober 2026 (1 minggu)",
            jumlahSetor = 500_000L,
            recordedAtMillis = millisOf(2026, 10, 5, 9)
        )
        val octExpense = PengeluaranEntity(
            id = "octOut1",
            tanggalMillis = millisOf(2026, 10, 12, 10),
            kategori = "Material Bangunan",
            uraian = "Batu split",
            penerima = "TB. Maju",
            jumlah = 150_000L,
            keterangan = "",
            statusPersetujuan = STATUS_PENGELUARAN_DISETUJUI
        )

        // November 2026 (diberikan tidak berurutan untuk menguji pengurutan runtut kronologis)
        val novExpenseLate = PengeluaranEntity(
            id = "novOut3",
            tanggalMillis = millisOf(2026, 11, 20, 15),
            kategori = "Upah Tukang",
            uraian = "Upah tukang minggu 3",
            penerima = "Pak Ujang",
            jumlah = 300_000L,
            keterangan = "3 hari kerja",
            statusPersetujuan = STATUS_PENGELUARAN_DISETUJUI
        )
        val novDonatur = DonaturEntity(
            id = "novDon2",
            tanggalMillis = millisOf(2026, 11, 10, 11),
            namaDonatur = "Hamba Allah",
            asalAlamat = "Ciloa",
            jumlahDonasi = 400_000L,
            keterangan = "Untuk cor dak"
        )
        val novExpenseEarly = PengeluaranEntity(
            id = "novOut2",
            tanggalMillis = millisOf(2026, 11, 4, 8),
            kategori = "Material Bangunan",
            uraian = "Semen 10 zak",
            penerima = "TB. Berkah",
            jumlah = 600_000L,
            keterangan = "Tahap awal",
            statusPersetujuan = STATUS_PENGELUARAN_DISETUJUI
        )
        // Pengeluaran belum disetujui & ditolak tidak boleh masuk BKU/LPJ/Kwitansi
        val novExpensePending = PengeluaranEntity(
            id = "novOut4",
            tanggalMillis = millisOf(2026, 11, 21, 9),
            kategori = "Konsumsi",
            uraian = "Konsumsi lembur (belum ACC)",
            penerima = "Warung",
            jumlah = 100_000L,
            keterangan = "",
            statusPersetujuan = STATUS_PENGELUARAN_MENUNGGU
        )
        val novExpenseRejected = PengeluaranEntity(
            id = "novOut5",
            tanggalMillis = millisOf(2026, 11, 22, 9),
            kategori = "Lainnya",
            uraian = "Spanduk tambahan (ditolak)",
            penerima = "Percetakan",
            jumlah = 80_000L,
            keterangan = "",
            statusPersetujuan = STATUS_PENGELUARAN_DITOLAK,
            catatanKetua = "Tidak mendesak"
        )
        val novLain = PemasukanLainEntity(
            id = "novLain1",
            tanggalMillis = millisOf(2026, 11, 15, 13),
            sumber = "Kotak Amal Jum'at",
            jumlah = 250_000L,
            keterangan = ""
        )

        val report = buildSekretarisLpjReport(
            filter = LpjPeriodFilter.PILIH_BULAN,
            selectedMonth = 11,
            selectedYear = 2026,
            infaqEntries = listOf(octInfaq),
            donaturEntries = listOf(novDonatur),
            pemasukanLainEntries = listOf(novLain),
            pengeluaranEntries = listOf(
                novExpenseLate,
                octExpense,
                novExpenseEarly,
                novExpensePending,
                novExpenseRejected
            ),
            nowMillis = millisOf(2026, 11, 25, 12)
        )

        assertEquals("November 2026", report.periodLabel)
        assertEquals(350_000L, report.saldoAwal)
        assertEquals(650_000L, report.totalPemasukanPeriode)
        assertEquals(1_000_000L, report.totalDanaTersedia)
        assertEquals(900_000L, report.totalPengeluaranPeriode)
        assertEquals(100_000L, report.saldoAkhir)

        // Rincian penggunaan dana harus urut kronologis 1..2 (4 Nov dulu, baru 20 Nov)
        assertEquals(2, report.pengeluaranRuntut.size)
        assertEquals(1, report.pengeluaranRuntut[0].nomorUrut)
        assertEquals("Semen 10 zak", report.pengeluaranRuntut[0].uraian)
        assertEquals(600_000L, report.pengeluaranRuntut[0].kumulatifKeluar)
        assertEquals(2, report.pengeluaranRuntut[1].nomorUrut)
        assertEquals("Upah tukang minggu 3", report.pengeluaranRuntut[1].uraian)
        assertEquals(900_000L, report.pengeluaranRuntut[1].kumulatifKeluar)

        // Buku Kas Umum harus runtut dari Saldo Awal 350rb:
        // 4 Nov keluar 600rb -> -250rb
        // 10 Nov masuk 400rb -> +150rb
        // 15 Nov masuk 250rb -> +400rb
        // 20 Nov keluar 300rb -> +100rb (sama dengan saldoAkhir)
        assertEquals(4, report.mutasiKasRuntut.size)
        assertEquals(-250_000L, report.mutasiKasRuntut[0].saldoBerjalan)
        assertEquals(150_000L, report.mutasiKasRuntut[1].saldoBerjalan)
        assertEquals(400_000L, report.mutasiKasRuntut[2].saldoBerjalan)
        assertEquals(100_000L, report.mutasiKasRuntut[3].saldoBerjalan)
        assertEquals(report.saldoAkhir, report.mutasiKasRuntut.last().saldoBerjalan)

        // Baris BKU 8 kolom: Baris 1 = Saldo Awal, diikuti 4 mutasi (total 5 baris)
        assertEquals(5, report.bkuRows.size)
        assertEquals(1, report.bkuRows[0].nomorUrut)
        assertTrue(report.bkuRows[0].isSaldoAwal)
        assertEquals("-", report.bkuRows[0].noKode)
        assertEquals("-", report.bkuRows[0].noBukti)
        assertEquals("Saldo Awal", report.bkuRows[0].uraian)
        assertEquals(350_000L, report.bkuRows[0].saldo)

        // Baris 2 = Pengeluaran pertama (4 Nov: Material Bangunan 2.1, BKK-001)
        assertEquals(2, report.bkuRows[1].nomorUrut)
        assertEquals("2.1", report.bkuRows[1].noKode)
        assertEquals("BKK-001", report.bkuRows[1].noBukti)
        assertEquals(600_000L, report.bkuRows[1].pengeluaranKredit)
        assertEquals(-250_000L, report.bkuRows[1].saldo)

        // Kwitansi Otomatis harus cocok No Bukti & Terbilang
        assertEquals(4, report.kwitansiList.size)
        assertEquals("BKK-001", report.kwitansiList[0].nomorBukti)
        assertEquals("Dibayarkan Kepada", report.kwitansiList[0].pihakLabel)
        assertEquals("Enam Ratus Ribu Rupiah", report.kwitansiList[0].terbilang)
        assertEquals("BKM-001", report.kwitansiList[1].nomorBukti)
        assertEquals("Telah Terima Dari", report.kwitansiList[1].pihakLabel)
        assertEquals("Empat Ratus Ribu Rupiah", report.kwitansiList[1].terbilang)
    }

    @Test
    fun terbilangRupiahFormatsIndonesianAmountsCorrectly() {
        assertEquals("Nol Rupiah", terbilangRupiah(0L))
        assertEquals("Dua Puluh Ribu Rupiah", terbilangRupiah(20_000L))
        assertEquals("Sebelas Ribu Lima Ratus Rupiah", terbilangRupiah(11_500L))
        assertEquals("Satu Juta Dua Ratus Lima Puluh Ribu Rupiah", terbilangRupiah(1_250_000L))
    }

    private class FakeKkDao : KkDao {
        private val items = MutableStateFlow<List<KkEntity>>(emptyList())
        private var nextId = 1

        override fun observeAllKk(): Flow<List<KkEntity>> = items

        override suspend fun insertKk(kk: KkEntity): Result<String> {
            val id = "kk_${nextId++}"
            items.value = items.value + kk.copy(id = id)
            return Result.success(id)
        }

        override suspend fun deleteKkById(id: String): Result<Unit> {
            items.value = items.value.filterNot { it.id == id }
            return Result.success(Unit)
        }
    }

    private class FakeInfaqEntryDao : InfaqEntryDao {
        private val entries = MutableStateFlow<List<InfaqEntryEntity>>(emptyList())
        private val slots = MutableStateFlow<List<InfaqWeekSlotEntity>>(emptyList())
        private var nextEntryId = 1

        override fun observeAllEntries(): Flow<List<InfaqEntryEntity>> = entries

        override fun observeAllPaidWeekSlots(): Flow<List<InfaqWeekSlotEntity>> = slots

        override suspend fun getSlotsForKk(kkId: String): List<InfaqWeekSlotEntity> =
            slots.value.filter { it.kkId == kkId }

        override suspend fun insertEntryWithSlots(
            entry: InfaqEntryEntity,
            slots: List<InfaqWeekSlotEntity>
        ): Result<InfaqInsertOutcome> {
            val existing = this.slots.value.filter { it.kkId == entry.kkId }
            val conflicts = slots.mapNotNull { candidate ->
                if (existing.any {
                        it.tahun == candidate.tahun &&
                            it.bulan == candidate.bulan &&
                            it.mingguKe == candidate.mingguKe
                    }
                ) {
                    WeekPeriod(candidate.tahun, candidate.bulan, candidate.mingguKe)
                } else {
                    null
                }
            }
            if (conflicts.isNotEmpty()) {
                return Result.success(InfaqInsertOutcome.SlotConflict(conflicts))
            }

            val entryId = "infaq_${nextEntryId++}"
            entries.value = entries.value + entry.copy(id = entryId)
            val savedSlots = slots.map { slot ->
                val deterministicId = "${slot.kkId}_${slot.tahun}_${slot.bulan}_${slot.mingguKe}"
                slot.copy(id = deterministicId, entryId = entryId)
            }
            this.slots.value = this.slots.value + savedSlots
            return Result.success(InfaqInsertOutcome.Inserted(entryId))
        }

        override suspend fun deleteEntryById(id: String): Result<Unit> {
            entries.value = entries.value.filterNot { it.id == id }
            slots.value = slots.value.filterNot { it.entryId == id }
            return Result.success(Unit)
        }
    }

    private class FakeDonaturDao : DonaturDao {
        private val items = MutableStateFlow<List<DonaturEntity>>(emptyList())
        private var nextId = 1

        override fun observeAllDonatur(): Flow<List<DonaturEntity>> = items

        override suspend fun insertDonatur(donatur: DonaturEntity): Result<String> {
            val id = "donatur_${nextId++}"
            items.value = items.value + donatur.copy(id = id)
            return Result.success(id)
        }

        override suspend fun deleteDonaturById(id: String): Result<Unit> {
            items.value = items.value.filterNot { it.id == id }
            return Result.success(Unit)
        }
    }

    private class FakeSetoranDao : SetoranDao {
        private val items = MutableStateFlow<List<SetoranEntity>>(emptyList())
        private var nextId = 1

        override fun observeAllSetoran(): Flow<List<SetoranEntity>> = items

        override suspend fun insertSetoran(setoran: SetoranEntity): Result<String> {
            val id = "setoran_${nextId++}"
            items.value = items.value + setoran.copy(id = id)
            return Result.success(id)
        }

        override suspend fun updateSetoranVerification(
            id: String,
            verified: Boolean,
            verifiedAtMillis: Long?,
            catatan: String
        ): Result<Unit> {
            items.value = items.value.map { item ->
                if (item.id == id) {
                    item.copy(
                        verifiedByBendahara = verified,
                        verifiedAtMillis = verifiedAtMillis,
                        catatanBendahara = catatan
                    )
                } else {
                    item
                }
            }
            return Result.success(Unit)
        }

        override suspend fun deleteSetoranById(id: String): Result<Unit> {
            items.value = items.value.filterNot { it.id == id }
            return Result.success(Unit)
        }
    }

    private class FakePemasukanLainDao : PemasukanLainDao {
        private val items = MutableStateFlow<List<PemasukanLainEntity>>(emptyList())
        private var nextId = 1

        override fun observeAllPemasukanLain(): Flow<List<PemasukanLainEntity>> = items

        override suspend fun insertPemasukanLain(item: PemasukanLainEntity): Result<String> {
            val id = "lain_${nextId++}"
            items.value = items.value + item.copy(id = id)
            return Result.success(id)
        }

        override suspend fun deletePemasukanLainById(id: String): Result<Unit> {
            items.value = items.value.filterNot { it.id == id }
            return Result.success(Unit)
        }
    }

    private class FakePengeluaranDao : PengeluaranDao {
        private val items = MutableStateFlow<List<PengeluaranEntity>>(emptyList())
        private var nextId = 1

        override fun observeAllPengeluaran(): Flow<List<PengeluaranEntity>> = items

        override suspend fun insertPengeluaran(item: PengeluaranEntity): Result<String> {
            val id = "pengeluaran_${nextId++}"
            items.value = items.value + item.copy(id = id)
            return Result.success(id)
        }

        override suspend fun updateApprovalStatus(
            id: String,
            status: String,
            disetujuiAtMillis: Long?,
            catatan: String
        ): Result<Unit> {
            items.value = items.value.map { item ->
                if (item.id == id) {
                    item.copy(
                        statusPersetujuan = status,
                        disetujuiAtMillis = disetujuiAtMillis,
                        catatanKetua = catatan
                    )
                } else {
                    item
                }
            }
            return Result.success(Unit)
        }

        override suspend fun deletePengeluaranById(id: String): Result<Unit> {
            items.value = items.value.filterNot { it.id == id }
            return Result.success(Unit)
        }
    }

    private class FakeAnggaranPosDao : AnggaranPosDao {
        private val items = MutableStateFlow<List<AnggaranPosEntity>>(emptyList())
        private var nextId = 1

        override fun observeAllAnggaranPos(): Flow<List<AnggaranPosEntity>> = items

        override suspend fun insertAnggaranPos(item: AnggaranPosEntity): Result<String> {
            val id = "anggaran_${nextId++}"
            items.value = items.value + item.copy(id = id)
            return Result.success(id)
        }

        override suspend fun deleteAnggaranPosById(id: String): Result<Unit> {
            items.value = items.value.filterNot { it.id == id }
            return Result.success(Unit)
        }
    }
}
