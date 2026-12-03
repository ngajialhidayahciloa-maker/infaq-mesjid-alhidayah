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
import com.example.data.remote.COLLECTOR_BENDAHARA_ID
import com.example.data.remote.COLLECTOR_PENGURUS_ID
import com.example.data.remote.COLLECTOR_PENGURUS_NAME
import com.example.data.remote.COLLECTOR_SEKRETARIS_ID
import com.example.data.remote.COLLECTOR_SEKRETARIS_NAME
import com.example.data.remote.DEFAULT_SYNCED_KETUA_PIN
import com.example.data.remote.DonaturDepositStatus
import com.example.data.remote.ManagedPinTarget
import com.example.data.remote.MasjidWorkspace
import com.example.data.remote.OFFICER_1_ID
import com.example.data.remote.OFFICER_2_ID
import com.example.data.remote.computeOfficerCustodySummaries
import com.example.data.remote.computeRoleDepositSummary
import com.example.data.remote.resolveDonaturDepositStatusMap
import com.example.model.MosqueRole
import com.example.ui.BendaharaViewModel
import com.example.ui.PetugasViewModel
import com.example.ui.buildPengurusUiState
import com.example.util.InfaqDurationPreset
import com.example.util.KkBillingFilter
import com.example.util.KkIuranStatusFilter
import com.example.util.KkOfficerFilter
import com.example.util.LpjPeriodFilter
import com.example.util.WEEKLY_INFAQ_RATE
import com.example.util.WeekPeriod
import com.example.util.buildPaidPeriodsByKkId
import com.example.util.buildSekretarisIuranKkReport
import com.example.util.buildSekretarisLpjReport
import com.example.util.calculateInfaqCoveragePlan
import com.example.util.computeCoveredWeeks
import com.example.util.currentWeekPeriod
import com.example.util.decodeSignatureStrokes
import com.example.util.encodeSignatureStrokes
import com.example.util.filterKkList
import com.example.util.formatCoveredPeriodSummary
import com.example.util.formatInfaqPeriodSummary
import com.example.util.formatRupiah
import com.example.util.monthName
import com.example.util.terbilangRupiah
import java.util.Calendar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
        assertEquals(140_000L, state.kasTerverifikasiDiBendahara)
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

        // Kwitansi Otomatis hanya untuk pengeluaran (BKK-001 & BKK-002), bukan pemasukan/KK
        assertEquals(2, report.kwitansiList.size)
        assertEquals("BKK-001", report.kwitansiList[0].nomorBukti)
        assertEquals("Dibayarkan Kepada", report.kwitansiList[0].pihakLabel)
        assertEquals("Enam Ratus Ribu Rupiah", report.kwitansiList[0].terbilang)
        assertEquals("BKK-002", report.kwitansiList[1].nomorBukti)
        assertEquals("Dibayarkan Kepada", report.kwitansiList[1].pihakLabel)
        assertEquals("Tiga Ratus Ribu Rupiah", report.kwitansiList[1].terbilang)
    }

    @Test
    fun bkuGroupsInfaqByOfficerAndDateWhileKeepingPengeluaranPerTransaction() {
        fun millisOf(year: Int, month1Based: Int, day: Int, hour: Int, minute: Int = 0): Long {
            return Calendar.getInstance().apply {
                set(year, month1Based - 1, day, hour, minute, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
        }

        val workspace = MasjidWorkspace(
            id = "m1",
            name = "Masjid Al-Hidayah",
            officer1Name = "IIS NOPITA DEWI",
            officer2Name = "SANTI"
        )

        // Hari 1 (27 Nov): IIS input 2 KK (40rb + 20rb = 60rb), SANTI input 1 KK (40rb)
        val iisKk1 = InfaqEntryEntity(
            id = "i1",
            kkId = "k1",
            namaKk = "Aceng",
            rt = "01",
            jumlahSetor = 40_000L,
            petugasId = OFFICER_1_ID,
            petugasNama = "IIS NOPITA DEWI",
            recordedAtMillis = millisOf(2026, 11, 27, 8, 10)
        )
        val iisKk2 = InfaqEntryEntity(
            id = "i2",
            kkId = "k2",
            namaKk = "Dedi",
            rt = "01",
            jumlahSetor = 20_000L,
            petugasId = OFFICER_1_ID,
            petugasNama = "IIS NOPITA DEWI",
            recordedAtMillis = millisOf(2026, 11, 27, 9, 15)
        )
        val santiKk1 = InfaqEntryEntity(
            id = "i3",
            kkId = "k3",
            namaKk = "Caca",
            rt = "02",
            jumlahSetor = 40_000L,
            petugasId = OFFICER_2_ID,
            petugasNama = "SANTI",
            recordedAtMillis = millisOf(2026, 11, 27, 10, 0)
        )
        // Hari 2 (28 Nov): IIS input 1 KK lagi (20rb) -> baris tersendiri di tanggal 28 Nov
        val iisKk3 = InfaqEntryEntity(
            id = "i4",
            kkId = "k4",
            namaKk = "Cepi",
            rt = "01",
            jumlahSetor = 20_000L,
            petugasId = OFFICER_1_ID,
            petugasNama = "IIS NOPITA DEWI",
            recordedAtMillis = millisOf(2026, 11, 28, 8, 30)
        )

        // 2 transaksi pengeluaran di hari yang sama tetap dicatat per transaksi
        val out1 = PengeluaranEntity(
            id = "p1",
            tanggalMillis = millisOf(2026, 11, 27, 13, 0),
            kategori = "Material Bangunan",
            uraian = "Pasir 1 truk",
            penerima = "TB. Maju",
            jumlah = 50_000L,
            statusPersetujuan = STATUS_PENGELUARAN_DISETUJUI
        )
        val out2 = PengeluaranEntity(
            id = "p2",
            tanggalMillis = millisOf(2026, 11, 27, 15, 0),
            kategori = "Konsumsi",
            uraian = "Kopi & gorengan kerja bakti",
            penerima = "Warung Ibu",
            jumlah = 25_000L,
            statusPersetujuan = STATUS_PENGELUARAN_DISETUJUI
        )

        val report = buildSekretarisLpjReport(
            filter = LpjPeriodFilter.PILIH_BULAN,
            selectedMonth = 11,
            selectedYear = 2026,
            infaqEntries = listOf(iisKk1, iisKk2, santiKk1, iisKk3),
            donaturEntries = emptyList(),
            pemasukanLainEntries = emptyList(),
            pengeluaranEntries = listOf(out1, out2),
            workspace = workspace,
            nowMillis = millisOf(2026, 11, 28, 12, 0)
        )

        // LPJ ringkasan tetap menghitung 4 transaksi KK total Rp 120.000
        assertEquals(4, report.infaqKkCount)
        assertEquals(120_000L, report.infaqKkTotal)
        assertEquals(75_000L, report.totalPengeluaranPeriode)
        assertEquals(45_000L, report.saldoAkhir)

        // BKU: 1 Saldo Awal + 3 batch input petugas + 2 pengeluaran per transaksi = 6 baris
        assertEquals(6, report.bkuRows.size)
        val mutasiRows = report.bkuRows.drop(1)
        assertEquals(
            "Masuk Uang Infaq KK dari Petugas a.n. IIS NOPITA DEWI (2 KK)",
            mutasiRows[0].uraian
        )
        assertEquals(60_000L, mutasiRows[0].penerimaanDebit)
        assertEquals(
            "Masuk Uang Infaq KK dari Petugas a.n. SANTI (1 KK)",
            mutasiRows[1].uraian
        )
        assertEquals(40_000L, mutasiRows[1].penerimaanDebit)
        assertTrue(mutasiRows[2].uraian.contains("Pasir 1 truk"))
        assertEquals(50_000L, mutasiRows[2].pengeluaranKredit)
        assertTrue(mutasiRows[3].uraian.contains("Kopi & gorengan kerja bakti"))
        assertEquals(25_000L, mutasiRows[3].pengeluaranKredit)
        assertEquals(
            "Masuk Uang Infaq KK dari Petugas a.n. IIS NOPITA DEWI (1 KK)",
            mutasiRows[4].uraian
        )
        assertEquals(20_000L, mutasiRows[4].penerimaanDebit)
        assertEquals(45_000L, mutasiRows.last().saldo)

        // Kwitansi hanya dibuat untuk 2 transaksi pengeluaran (BKK), tidak ada kwitansi infaq KK/pemasukan
        assertEquals(2, report.kwitansiList.size)
        assertTrue(report.kwitansiList.all { !it.isPemasukan })
        assertEquals(listOf("BKK-001", "BKK-002"), report.kwitansiList.map { it.nomorBukti })
    }

    @Test
    fun terbilangRupiahFormatsIndonesianAmountsCorrectly() {
        assertEquals("Nol Rupiah", terbilangRupiah(0L))
        assertEquals("Dua Puluh Ribu Rupiah", terbilangRupiah(20_000L))
        assertEquals("Sebelas Ribu Lima Ratus Rupiah", terbilangRupiah(11_500L))
        assertEquals("Satu Juta Dua Ratus Lima Puluh Ribu Rupiah", terbilangRupiah(1_250_000L))
    }

    @Test
    fun currentWeekPeriodMapsDaysIntoFourWeeksAndFiltersKkByOfficerAndBilling() = runTest {
        fun calOf(year: Int, month1Based: Int, day: Int): Calendar = Calendar.getInstance().apply {
            set(year, month1Based - 1, day, 10, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }

        assertEquals(WeekPeriod(2026, 11, 1), currentWeekPeriod(calOf(2026, 11, 1)))
        assertEquals(WeekPeriod(2026, 11, 1), currentWeekPeriod(calOf(2026, 11, 7)))
        assertEquals(WeekPeriod(2026, 11, 2), currentWeekPeriod(calOf(2026, 11, 8)))
        assertEquals(WeekPeriod(2026, 11, 3), currentWeekPeriod(calOf(2026, 11, 18)))
        assertEquals(WeekPeriod(2026, 11, 4), currentWeekPeriod(calOf(2026, 11, 25)))
        assertEquals(WeekPeriod(2026, 11, 4), currentWeekPeriod(calOf(2026, 11, 30)))

        val repo = PetugasRepository(
            kkDao = FakeKkDao(),
            infaqEntryDao = FakeInfaqEntryDao(),
            donaturDao = FakeDonaturDao(),
            setoranDao = FakeSetoranDao()
        )
        val kk1Id = repo.addKk("Bpk. Ahmad", "01", OFFICER_1_ID, "Petugas 1").getOrThrow()
        val kk2Id = repo.addKk("Bpk. Budi", "02", OFFICER_2_ID, "Petugas 2").getOrThrow()
        val kk3Id = repo.addKk("Bpk. Candra", "03", OFFICER_2_ID, "Petugas 2").getOrThrow()

        val allKk = repo.kkList.first()
        val kk2 = allKk.first { it.id == kk2Id }
        val activeWeek = WeekPeriod(2026, 11, 3)

        // kk2 sudah bayar Minggu 3 November 2026
        repo.addInfaqEntry(
            kk = kk2,
            mingguKe = 3,
            bulan = 11,
            tahun = 2026,
            jumlahSetor = 20_000L,
            petugasId = OFFICER_2_ID,
            petugasNama = "Petugas 2"
        )
        val paidMap = buildPaidPeriodsByKkId(repo.paidWeekSlots.first())

        // Filter pegangan petugas
        assertEquals(
            listOf(kk1Id),
            filterKkList(allKk, paidMap, activeWeek, officerFilter = KkOfficerFilter.OFFICER_1).map { it.id }
        )
        assertEquals(
            listOf(kk2Id, kk3Id),
            filterKkList(allKk, paidMap, activeWeek, officerFilter = KkOfficerFilter.OFFICER_2).map { it.id }
        )

        // Filter tagihan minggu berjalan (belum bayar) & sudah lunas
        assertEquals(
            listOf(kk1Id, kk3Id),
            filterKkList(allKk, paidMap, activeWeek, billingFilter = KkBillingFilter.DUE_CURRENT_WEEK).map { it.id }
        )
        assertEquals(
            listOf(kk2Id),
            filterKkList(allKk, paidMap, activeWeek, billingFilter = KkBillingFilter.PAID_CURRENT_WEEK).map { it.id }
        )
        // Gabungan: Pegangan Petugas 2 yang masuk tagihan minggu berjalan -> hanya kk3
        assertEquals(
            listOf(kk3Id),
            filterKkList(
                allKk,
                paidMap,
                activeWeek,
                officerFilter = KkOfficerFilter.OFFICER_2,
                billingFilter = KkBillingFilter.DUE_CURRENT_WEEK
            ).map { it.id }
        )

        // Pindah pegangan kk3 dari Petugas 2 ke Petugas 1
        repo.updateKkOfficer(kk3Id, OFFICER_1_ID, "Petugas 1").getOrThrow()
        val updatedAll = repo.kkList.first()
        assertEquals(
            listOf(kk1Id, kk3Id),
            filterKkList(updatedAll, paidMap, activeWeek, officerFilter = KkOfficerFilter.OFFICER_1).map { it.id }
        )
    }

    @Test
    fun donaturAddedBySekretarisBendaharaPengurusBypassesPetugasCustodyAndCountsInTreasury() = runTest {
        val kkDao = FakeKkDao()
        val infaqDao = FakeInfaqEntryDao()
        val donaturDao = FakeDonaturDao()
        val setoranDao = FakeSetoranDao()
        val pemasukanDao = FakePemasukanLainDao()
        val pengeluaranDao = FakePengeluaranDao()
        val anggaranDao = FakeAnggaranPosDao()

        val sekRepo = SekretarisRepository(infaqDao, donaturDao, setoranDao, pemasukanDao, pengeluaranDao)
        val benRepo = BendaharaRepository(infaqDao, donaturDao, setoranDao, pemasukanDao, pengeluaranDao, anggaranDao)
        val pengRepo = PengurusRepository(kkDao, infaqDao, donaturDao, setoranDao, pemasukanDao, pengeluaranDao, anggaranDao)

        sekRepo.addDonatur(1700000001000L, "H. Ahmad", "Ciloa", 500_000L, "Via Sekretaris").getOrThrow()
        benRepo.addDonatur(1700000002000L, "Hj. Siti", "Bandung", 1_000_000L, "Via Bendahara").getOrThrow()
        pengRepo.addDonatur(1700000003000L, "Hamba Allah", "", 250_000L, "Via Pengurus").getOrThrow()

        val allDonatur = donaturDao.observeAllDonatur().first()
        assertEquals(3, allDonatur.size)
        assertEquals(
            listOf(COLLECTOR_SEKRETARIS_ID, COLLECTOR_BENDAHARA_ID, COLLECTOR_PENGURUS_ID),
            allDonatur.map { it.petugasId }
        )

        val summaries = computeOfficerCustodySummaries(
            workspace = MasjidWorkspace(id = "m1", name = "Masjid Al-Hidayah"),
            infaqEntries = emptyList(),
            donaturEntries = allDonatur,
            setoranHistory = emptyList()
        )
        assertEquals(0L, summaries.sumOf { it.totalDonatur })
        assertEquals(0L, summaries.sumOf { it.kasDiTangan })

        val pengurusState = buildPengurusUiState(
            currentMonth = 11,
            currentYear = 2026,
            kkList = emptyList(),
            infaqEntries = emptyList(),
            paidWeekSlots = emptyList(),
            donaturEntries = allDonatur,
            setoranHistory = emptyList(),
            pemasukanLainEntries = emptyList(),
            pengeluaranEntries = emptyList(),
            anggaranPosList = emptyList()
        )
        assertEquals(1_750_000L, pengurusState.totalDonatur)
        assertEquals(1_750_000L, pengurusState.totalDanaTerkumpul)
        assertEquals(0L, pengurusState.diTanganPetugas)
        assertEquals(500_000L, pengurusState.diTanganSekretaris)
        assertEquals(250_000L, pengurusState.diTanganPengurus)
        assertEquals(1_000_000L, pengurusState.kasTerverifikasiDiBendahara)
    }

    @Test
    fun sekretarisAndPengurusSetoranToBendaharaUpdatesProofAndCustody() = runTest {
        val kkDao = FakeKkDao()
        val infaqDao = FakeInfaqEntryDao()
        val donaturDao = FakeDonaturDao()
        val setoranDao = FakeSetoranDao()
        val pemasukanDao = FakePemasukanLainDao()
        val pengeluaranDao = FakePengeluaranDao()
        val anggaranDao = FakeAnggaranPosDao()

        val sekRepo = SekretarisRepository(infaqDao, donaturDao, setoranDao, pemasukanDao, pengeluaranDao)
        val benRepo = BendaharaRepository(infaqDao, donaturDao, setoranDao, pemasukanDao, pengeluaranDao, anggaranDao)
        val pengRepo = PengurusRepository(kkDao, infaqDao, donaturDao, setoranDao, pemasukanDao, pengeluaranDao, anggaranDao)

        val sekDonaturId = sekRepo.addDonatur(1700000001000L, "H. Ahmad", "Ciloa", 500_000L, "Via Sekretaris").getOrThrow()
        val benDonaturId = benRepo.addDonatur(1700000002000L, "Hj. Siti", "Bandung", 1_000_000L, "Via Bendahara").getOrThrow()
        val pengDonaturId = pengRepo.addDonatur(1700000003000L, "Hamba Allah", "", 250_000L, "Via Pengurus").getOrThrow()

        val allDonatur = donaturDao.observeAllDonatur().first()
        val initialStatuses = resolveDonaturDepositStatusMap(emptyList(), allDonatur, emptyList())
        assertEquals(DonaturDepositStatus.UNDEPOSITED, initialStatuses[sekDonaturId])
        assertEquals(DonaturDepositStatus.DIRECT_BENDAHARA, initialStatuses[benDonaturId])
        assertEquals(DonaturDepositStatus.UNDEPOSITED, initialStatuses[pengDonaturId])

        // Sekretaris setor sebagian (200rb) & Pengurus setor penuh (250rb)
        val sekSetor1Id = sekRepo.addSetoran(
            tanggalMillis = 1700000004000L,
            penerimaSetor = "Bendahara",
            jumlahSetor = 200_000L,
            tandaTanganPenyetor = "sig_sek_1",
            tandaTanganPenerima = "sig_ben_1"
        ).getOrThrow()
        val pengSetorId = pengRepo.addSetoran(
            tanggalMillis = 1700000005000L,
            penerimaSetor = "Bendahara",
            jumlahSetor = 250_000L,
            tandaTanganPenyetor = "sig_peng_1",
            tandaTanganPenerima = "sig_ben_2"
        ).getOrThrow()

        val pendingSetoran = setoranDao.observeAllSetoran().first()
        val pendingStatuses = resolveDonaturDepositStatusMap(emptyList(), allDonatur, pendingSetoran)
        assertEquals(DonaturDepositStatus.PARTIAL_DEPOSIT, pendingStatuses[sekDonaturId])
        assertEquals(DonaturDepositStatus.PENDING_BENDAHARA_VERIFICATION, pendingStatuses[pengDonaturId])
        assertEquals(DonaturDepositStatus.DIRECT_BENDAHARA, pendingStatuses[benDonaturId])

        // Saldo petugas 1 & 2 tetap tidak tercampur setoran sekretaris/pengurus
        val officerSummaries = computeOfficerCustodySummaries(
            workspace = MasjidWorkspace(id = "m1", name = "Masjid Al-Hidayah"),
            infaqEntries = emptyList(),
            donaturEntries = allDonatur,
            setoranHistory = pendingSetoran
        )
        assertEquals(0L, officerSummaries.sumOf { it.totalDisetor })
        assertEquals(0L, officerSummaries.sumOf { it.kasDiTangan })

        // Bendahara verifikasi kedua setoran
        benRepo.verifySetoran(sekSetor1Id, verified = true, catatan = "Diterima tahap 1").getOrThrow()
        benRepo.verifySetoran(pengSetorId, verified = true, catatan = "Diterima lunas").getOrThrow()

        val afterFirstVerifySetoran = setoranDao.observeAllSetoran().first()
        val sekSummary1 = computeRoleDepositSummary(
            collectorId = COLLECTOR_SEKRETARIS_ID,
            collectorName = COLLECTOR_SEKRETARIS_NAME,
            donaturEntries = allDonatur,
            setoranHistory = afterFirstVerifySetoran
        )
        assertEquals(500_000L, sekSummary1.totalTerkumpul)
        assertEquals(200_000L, sekSummary1.totalDisetor)
        assertEquals(200_000L, sekSummary1.totalTerverifikasi)
        assertEquals(300_000L, sekSummary1.kasDiTangan)

        val pengSummary = computeRoleDepositSummary(
            collectorId = COLLECTOR_PENGURUS_ID,
            collectorName = COLLECTOR_PENGURUS_NAME,
            donaturEntries = allDonatur,
            setoranHistory = afterFirstVerifySetoran
        )
        assertEquals(250_000L, pengSummary.totalTerverifikasi)
        assertEquals(0L, pengSummary.kasDiTangan)

        val stateMid = buildPengurusUiState(
            currentMonth = 11,
            currentYear = 2026,
            kkList = emptyList(),
            infaqEntries = emptyList(),
            paidWeekSlots = emptyList(),
            donaturEntries = allDonatur,
            setoranHistory = afterFirstVerifySetoran,
            pemasukanLainEntries = emptyList(),
            pengeluaranEntries = emptyList(),
            anggaranPosList = emptyList()
        )
        assertEquals(1_450_000L, stateMid.kasTerverifikasiDiBendahara)
        assertEquals(300_000L, stateMid.diTanganSekretaris)
        assertEquals(0L, stateMid.diTanganPengurus)

        // Sekretaris lunasi sisa 300rb & diverifikasi Bendahara
        val sekSetor2Id = sekRepo.addSetoran(
            tanggalMillis = 1700000006000L,
            penerimaSetor = "Bendahara",
            jumlahSetor = 300_000L,
            tandaTanganPenyetor = "sig_sek_2",
            tandaTanganPenerima = "sig_ben_3"
        ).getOrThrow()
        benRepo.verifySetoran(sekSetor2Id, verified = true, catatan = "Pelunasan diterima").getOrThrow()

        val finalSetoran = setoranDao.observeAllSetoran().first()
        val finalStatuses = resolveDonaturDepositStatusMap(emptyList(), allDonatur, finalSetoran)
        assertEquals(DonaturDepositStatus.VERIFIED_BY_BENDAHARA, finalStatuses[sekDonaturId])
        assertEquals(DonaturDepositStatus.VERIFIED_BY_BENDAHARA, finalStatuses[pengDonaturId])

        val stateFinal = buildPengurusUiState(
            currentMonth = 11,
            currentYear = 2026,
            kkList = emptyList(),
            infaqEntries = emptyList(),
            paidWeekSlots = emptyList(),
            donaturEntries = allDonatur,
            setoranHistory = finalSetoran,
            pemasukanLainEntries = emptyList(),
            pengeluaranEntries = emptyList(),
            anggaranPosList = emptyList()
        )
        assertEquals(1_750_000L, stateFinal.kasTerverifikasiDiBendahara)
        assertEquals(0L, stateFinal.diTanganSekretaris)
        assertEquals(0L, stateFinal.diTanganPengurus)
    }

    @Test
    fun petugasEditActionsUpdateKkInfaqSlotsDonaturAndUnverifiedSetoran() = runTest {
        val kkDao = FakeKkDao()
        val infaqDao = FakeInfaqEntryDao()
        val donaturDao = FakeDonaturDao()
        val setoranDao = FakeSetoranDao()
        val repo = PetugasRepository(kkDao, infaqDao, donaturDao, setoranDao)

        val kk1Id = repo.addKk("Bpk. Rudi", "01", OFFICER_1_ID, "Petugas 1").getOrThrow()
        val kk2Id = repo.addKk("Bpk. Andi", "02", OFFICER_1_ID, "Petugas 1").getOrThrow()
        repo.updateKk(kk1Id, "Bpk. Rudi Hartono", "03", OFFICER_2_ID, "Petugas 2").getOrThrow()
        val editedKk1 = repo.kkList.first().first { it.id == kk1Id }
        assertEquals("Bpk. Rudi Hartono", editedKk1.namaKk)
        assertEquals("03", editedKk1.rt)
        assertEquals(OFFICER_2_ID, editedKk1.petugasId)

        // Transaksi 1: Minggu 1..2 Nov 2026 (40rb), Transaksi 2: Minggu 4 Nov 2026 (20rb)
        val firstSave = repo.addInfaqEntry(editedKk1, 1, 11, 2026, 40_000L, OFFICER_2_ID, "Petugas 2") as InfaqSaveResult.Success
        repo.addInfaqEntry(editedKk1, 4, 11, 2026, 20_000L, OFFICER_2_ID, "Petugas 2") as InfaqSaveResult.Success
        val originalFirst = repo.infaqEntries.first().first { it.id == firstSave.entryId }

        // Edit transaksi 1 menjadi Minggu 2..3 (overlap diri sendiri di Minggu 2, lepas Minggu 1, tambah Minggu 3) -> SUKSES
        val selfOverlapEdit = repo.updateInfaqEntry(
            existingEntry = originalFirst,
            kk = editedKk1,
            mingguKe = 2,
            bulan = 11,
            tahun = 2026,
            jumlahSetor = 40_000L
        )
        assertTrue(selfOverlapEdit is InfaqSaveResult.Success)
        val slotsAfterEdit = infaqDao.getSlotsForKk(kk1Id).map { it.mingguKe }.sorted()
        assertEquals(listOf(2, 3, 4), slotsAfterEdit)

        // Edit transaksi 1 agar menabrak Minggu 4 milik transaksi 2 -> DITOLAK (AlreadyPaidConflict)
        val updatedFirst = repo.infaqEntries.first().first { it.id == firstSave.entryId }
        val crossConflict = repo.updateInfaqEntry(
            existingEntry = updatedFirst,
            kk = repo.kkList.first().first { it.id == kk1Id },
            mingguKe = 3,
            bulan = 11,
            tahun = 2026,
            jumlahSetor = 40_000L
        )
        assertTrue(crossConflict is InfaqSaveResult.AlreadyPaidConflict)
        assertEquals(listOf(WeekPeriod(2026, 11, 4)), (crossConflict as InfaqSaveResult.AlreadyPaidConflict).conflictingWeeks)

        // Bisa pindah KK target ke kk2 saat edit
        val moveKkResult = repo.updateInfaqEntry(
            existingEntry = updatedFirst,
            kk = repo.kkList.first().first { it.id == kk2Id },
            mingguKe = 1,
            bulan = 11,
            tahun = 2026,
            jumlahSetor = 20_000L
        )
        assertTrue(moveKkResult is InfaqSaveResult.Success)
        assertEquals(listOf(4), infaqDao.getSlotsForKk(kk1Id).map { it.mingguKe })
        assertEquals(listOf(1), infaqDao.getSlotsForKk(kk2Id).map { it.mingguKe })

        // Edit Donatur & Setoran (setoran terverifikasi terkunci)
        val donId = repo.addDonatur(1700000000000L, "Hamba Allah", "RT 01", 100_000L, "Awal").getOrThrow()
        val donExisting = repo.donaturEntries.first().first { it.id == donId }
        repo.updateDonatur(
            existing = donExisting,
            tanggalMillis = donExisting.tanggalMillis,
            namaDonatur = "H. Abdullah",
            asalAlamat = donExisting.asalAlamat,
            jumlahDonasi = 150_000L,
            keterangan = donExisting.keterangan
        ).getOrThrow()
        assertEquals(150_000L, repo.donaturEntries.first().first { it.id == donId }.jumlahDonasi)

        val setorId = repo.addSetoran(1700000001000L, "Bendahara", 100_000L, "s1", "b1", OFFICER_1_ID, "Petugas 1").getOrThrow()
        val setorExisting = repo.setoranHistory.first().first { it.id == setorId }
        repo.updateSetoran(
            existing = setorExisting,
            tanggalMillis = setorExisting.tanggalMillis,
            penerimaSetor = setorExisting.penerimaSetor,
            jumlahSetor = 120_000L,
            tandaTanganPenyetor = setorExisting.tandaTanganPenyetor,
            tandaTanganPenerima = setorExisting.tandaTanganPenerima
        ).getOrThrow()
        assertEquals(120_000L, repo.setoranHistory.first().first { it.id == setorId }.jumlahSetor)

        setoranDao.updateSetoranVerification(setorId, true, 1700000002000L, "OK")
        val verifiedSetor = repo.setoranHistory.first().first { it.id == setorId }
        val lockedResult = repo.updateSetoran(
            existing = verifiedSetor,
            tanggalMillis = verifiedSetor.tanggalMillis,
            penerimaSetor = verifiedSetor.penerimaSetor,
            jumlahSetor = 999_000L,
            tandaTanganPenyetor = verifiedSetor.tandaTanganPenyetor,
            tandaTanganPenerima = verifiedSetor.tandaTanganPenerima
        )
        assertTrue(lockedResult.isFailure)
    }

    @Test
    fun sekretarisBendaharaPengurusEditActionsWorkAndPengeluaranEditResetsApproval() = runTest {
        val kkDao = FakeKkDao()
        val infaqDao = FakeInfaqEntryDao()
        val donaturDao = FakeDonaturDao()
        val setoranDao = FakeSetoranDao()
        val pemasukanDao = FakePemasukanLainDao()
        val pengeluaranDao = FakePengeluaranDao()
        val anggaranDao = FakeAnggaranPosDao()

        val sekRepo = SekretarisRepository(infaqDao, donaturDao, setoranDao, pemasukanDao, pengeluaranDao)
        val benRepo = BendaharaRepository(infaqDao, donaturDao, setoranDao, pemasukanDao, pengeluaranDao, anggaranDao)
        val pengRepo = PengurusRepository(kkDao, infaqDao, donaturDao, setoranDao, pemasukanDao, pengeluaranDao, anggaranDao)

        // Sekretaris: PemasukanLain + Pengeluaran (edit resets DISETUJUI -> MENUNGGU)
        val lainId = sekRepo.addPemasukanLain(1700000000000L, "Kotak Amal", 200_000L, "Jum'at").getOrThrow()
        val lainExisting = sekRepo.pemasukanLainEntries.first().first { it.id == lainId }
        sekRepo.updatePemasukanLain(
            existing = lainExisting,
            tanggalMillis = lainExisting.tanggalMillis,
            sumber = "Kotak Amal Jum'at",
            jumlah = 275_000L,
            keterangan = lainExisting.keterangan
        ).getOrThrow()
        assertEquals(275_000L, sekRepo.pemasukanLainEntries.first().first { it.id == lainId }.jumlah)

        val outId = sekRepo.addPengeluaran(1700000001000L, "Material Bangunan", "Semen", "Toko A", 500_000L, "").getOrThrow()
        pengRepo.setPengeluaranApproval(outId, STATUS_PENGELUARAN_DISETUJUI, "Disetujui ketua").getOrThrow()
        val approvedOut = sekRepo.pengeluaranEntries.first().first { it.id == outId }
        assertEquals(STATUS_PENGELUARAN_DISETUJUI, approvedOut.statusPersetujuan)

        sekRepo.updatePengeluaran(
            existing = approvedOut,
            tanggalMillis = approvedOut.tanggalMillis,
            kategori = approvedOut.kategori,
            uraian = "Semen 10 Sak",
            penerima = approvedOut.penerima,
            jumlah = 650_000L,
            keterangan = approvedOut.keterangan
        ).getOrThrow()
        val editedOut = sekRepo.pengeluaranEntries.first().first { it.id == outId }
        assertEquals(650_000L, editedOut.jumlah)
        assertEquals("Semen 10 Sak", editedOut.uraian)
        assertEquals(STATUS_PENGELUARAN_MENUNGGU, editedOut.statusPersetujuan)
        assertEquals(null, editedOut.disetujuiAtMillis)
        assertEquals("", editedOut.catatanKetua)

        // Bendahara: Edit Anggaran RAB
        val angId = benRepo.addAnggaranPos("Pondasi", "Material Bangunan", 10_000_000L, "Tahap 1").getOrThrow()
        val angExisting = benRepo.anggaranPosList.first().first { it.id == angId }
        benRepo.updateAnggaranPos(
            existing = angExisting,
            namaPos = "Pondasi & Sloof",
            kategoriTerkait = angExisting.kategoriTerkait,
            targetDana = 12_500_000L,
            catatan = angExisting.catatan
        ).getOrThrow()
        val editedAng = benRepo.anggaranPosList.first().first { it.id == angId }
        assertEquals(12_500_000L, editedAng.targetDana)
        assertEquals("Pondasi & Sloof", editedAng.namaPos)

        // Pengurus: Edit Donatur & Setoran belum terverifikasi
        val pengDonId = pengRepo.addDonatur(1700000002000L, "Donatur X", "Garut", 300_000L, "Awal").getOrThrow()
        val pengDon = pengRepo.donaturEntries.first().first { it.id == pengDonId }
        pengRepo.updateDonatur(
            existing = pengDon,
            tanggalMillis = pengDon.tanggalMillis,
            namaDonatur = pengDon.namaDonatur,
            asalAlamat = pengDon.asalAlamat,
            jumlahDonasi = 400_000L,
            keterangan = pengDon.keterangan
        ).getOrThrow()
        assertEquals(400_000L, pengRepo.donaturEntries.first().first { it.id == pengDonId }.jumlahDonasi)

        val pengSetorId = pengRepo.addSetoran(1700000003000L, "Bendahara", 300_000L, "s_p", "s_b").getOrThrow()
        val pengSetor = pengRepo.setoranHistory.first().first { it.id == pengSetorId }
        pengRepo.updateSetoran(
            existing = pengSetor,
            tanggalMillis = pengSetor.tanggalMillis,
            penerimaSetor = pengSetor.penerimaSetor,
            jumlahSetor = 400_000L,
            tandaTanganPenyetor = pengSetor.tandaTanganPenyetor,
            tandaTanganPenerima = pengSetor.tandaTanganPenerima
        ).getOrThrow()
        assertEquals(400_000L, pengRepo.setoranHistory.first().first { it.id == pengSetorId }.jumlahSetor)
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun petugasViewModelAddAndUpdateKkInvokeSuccessAndErrorCallbacks() {
        val dispatcher = UnconfinedTestDispatcher()
        Dispatchers.setMain(dispatcher)
        try {
            runTest(dispatcher) {
                val kkDao = FakeKkDao()
                val repo = PetugasRepository(
                    kkDao = kkDao,
                    infaqEntryDao = FakeInfaqEntryDao(),
                    donaturDao = FakeDonaturDao(),
                    setoranDao = FakeSetoranDao()
                )
                val vm = PetugasViewModel(repository = repo)

                var addSucceeded = false
                var addError: String? = null
                vm.addKk(
                    namaKk = "Bapak Ahmad",
                    rt = "03",
                    petugasId = OFFICER_1_ID,
                    onSuccess = { addSucceeded = true },
                    onError = { addError = it }
                )
                assertTrue(addSucceeded)
                assertEquals(null, addError)
                val savedKk = repo.kkList.first().single()
                assertEquals("Bapak Ahmad", savedKk.namaKk)
                assertEquals("03", savedKk.rt)

                kkDao.failWrites = true
                var failSucceeded = false
                var failError: String? = null
                vm.addKk(
                    namaKk = "Bapak Budi",
                    rt = "04",
                    petugasId = OFFICER_1_ID,
                    onSuccess = { failSucceeded = true },
                    onError = { failError = it }
                )
                assertFalse(failSucceeded)
                assertTrue(!failError.isNullOrBlank())

                kkDao.failWrites = false
                var updateSucceeded = false
                var updateError: String? = null
                vm.updateKk(
                    existing = savedKk,
                    namaKk = "Bapak Ahmad Updated",
                    rt = "05",
                    petugasId = OFFICER_2_ID,
                    onSuccess = { updateSucceeded = true },
                    onError = { updateError = it }
                )
                assertTrue(updateSucceeded)
                assertEquals(null, updateError)
                assertEquals("Bapak Ahmad Updated", repo.kkList.first().single().namaKk)

                kkDao.failWrites = true
                var updateFailSucceeded = false
                var updateFailError: String? = null
                vm.updateKk(
                    existing = savedKk,
                    namaKk = "Gagal Edit",
                    rt = "05",
                    petugasId = OFFICER_2_ID,
                    onSuccess = { updateFailSucceeded = true },
                    onError = { updateFailError = it }
                )
                assertFalse(updateFailSucceeded)
                assertTrue(!updateFailError.isNullOrBlank())

                var blankIdError: String? = null
                vm.updateKk(
                    existing = savedKk.copy(id = ""),
                    namaKk = "Tanpa ID",
                    rt = "05",
                    petugasId = OFFICER_1_ID,
                    onSuccess = {},
                    onError = { blankIdError = it }
                )
                assertEquals("ID data KK tidak valid.", blankIdError)
            }
        } finally {
            Dispatchers.resetMain()
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test
    fun verifiedCashInBendaharaIsUnaffectedByApprovedExpensesWhileSisaSaldoDecreases() {
        val dispatcher = UnconfinedTestDispatcher()
        Dispatchers.setMain(dispatcher)
        try {
            runTest(dispatcher) {
                val infaqDao = FakeInfaqEntryDao()
                val donaturDao = FakeDonaturDao()
                val setoranDao = FakeSetoranDao()
                val pemasukanDao = FakePemasukanLainDao()
                val pengeluaranDao = FakePengeluaranDao()
                val anggaranDao = FakeAnggaranPosDao()

                val petugasRepo = PetugasRepository(FakeKkDao(), infaqDao, donaturDao, setoranDao)
                val sekRepo = SekretarisRepository(infaqDao, donaturDao, setoranDao, pemasukanDao, pengeluaranDao)
                val benRepo = BendaharaRepository(infaqDao, donaturDao, setoranDao, pemasukanDao, pengeluaranDao, anggaranDao)
                val pengRepo = PengurusRepository(FakeKkDao(), infaqDao, donaturDao, setoranDao, pemasukanDao, pengeluaranDao, anggaranDao)

                val benVm = BendaharaViewModel(repository = benRepo)

                // Petugas kumpulkan 120rb dan setor ke Bendahara lalu diverifikasi
                petugasRepo.addInfaqEntry(
                    kk = KkEntity(id = "kk_1", namaKk = "Bpk. Santi", rt = "01"),
                    mingguKe = 1,
                    bulan = 11,
                    tahun = 2026,
                    jumlahSetor = 120_000L,
                    petugasId = OFFICER_2_ID,
                    petugasNama = "Santi"
                )
                val setorId = petugasRepo.addSetoran(
                    tanggalMillis = 1700000001000L,
                    penerimaSetor = "Bendahara",
                    jumlahSetor = 120_000L,
                    tandaTanganPenyetor = "sig1",
                    tandaTanganPenerima = "sig2",
                    petugasId = OFFICER_2_ID,
                    petugasNama = "Santi"
                ).getOrThrow()
                benRepo.verifySetoran(setorId, verified = true, catatan = "Diterima").getOrThrow()

                // Ada pengeluaran barang 20rb yang disetujui Ketua
                val outId = sekRepo.addPengeluaran(
                    tanggalMillis = 1700000002000L,
                    kategori = "Perlengkapan",
                    uraian = "Pembelian barang",
                    penerima = "Toko",
                    jumlah = 20_000L,
                    keterangan = ""
                ).getOrThrow()
                pengRepo.setPengeluaranApproval(outId, STATUS_PENGELUARAN_DISETUJUI, "OK").getOrThrow()

                val benState = benVm.uiState.first { it.kasTerverifikasiDiBendahara > 0L }
                assertEquals(120_000L, benState.kasTerverifikasiDiBendahara)
                assertEquals(20_000L, benState.totalPengeluaran)
                assertEquals(100_000L, benState.sisaSaldo)

                val pengState = buildPengurusUiState(
                    currentMonth = 11,
                    currentYear = 2026,
                    kkList = emptyList(),
                    infaqEntries = infaqDao.observeAllEntries().first(),
                    paidWeekSlots = emptyList(),
                    donaturEntries = emptyList(),
                    setoranHistory = setoranDao.observeAllSetoran().first(),
                    pemasukanLainEntries = emptyList(),
                    pengeluaranEntries = pengeluaranDao.observeAllPengeluaran().first(),
                    anggaranPosList = emptyList()
                )
                assertEquals(120_000L, pengState.kasTerverifikasiDiBendahara)
                assertEquals(20_000L, pengState.totalPengeluaran)
                assertEquals(100_000L, pengState.sisaSaldo)
            }
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun calculateInfaqCoveragePlanAndPeriodSummarySupportArbitraryNominals() {
        val zeroPlan = calculateInfaqCoveragePlan(0L)
        assertEquals(0, zeroPlan.weekCount)
        assertEquals(0L, zeroPlan.surplusAmount)
        assertFalse(zeroPlan.isPartialBelowWeeklyRate)

        val partialPlan = calculateInfaqCoveragePlan(15_000L)
        assertEquals(1, partialPlan.weekCount)
        assertEquals(0L, partialPlan.surplusAmount)
        assertTrue(partialPlan.isPartialBelowWeeklyRate)

        val exactPlan = calculateInfaqCoveragePlan(20_000L)
        assertEquals(1, exactPlan.weekCount)
        assertEquals(0L, exactPlan.surplusAmount)
        assertFalse(exactPlan.isPartialBelowWeeklyRate)

        val twentyTwoPlan = calculateInfaqCoveragePlan(22_000L)
        assertEquals(1, twentyTwoPlan.weekCount)
        assertEquals(2_000L, twentyTwoPlan.surplusAmount)
        assertFalse(twentyTwoPlan.isPartialBelowWeeklyRate)

        val twentyFivePlan = calculateInfaqCoveragePlan(25_000L)
        assertEquals(1, twentyFivePlan.weekCount)
        assertEquals(5_000L, twentyFivePlan.surplusAmount)
        assertFalse(twentyFivePlan.isPartialBelowWeeklyRate)

        val fiftyPlan = calculateInfaqCoveragePlan(50_000L)
        assertEquals(2, fiftyPlan.weekCount)
        assertEquals(10_000L, fiftyPlan.surplusAmount)
        assertFalse(fiftyPlan.isPartialBelowWeeklyRate)

        val oneWeek = computeCoveredWeeks(2026, 12, 1, 1)
        val twoWeeks = computeCoveredWeeks(2026, 12, 1, 2)
        assertTrue(formatInfaqPeriodSummary(oneWeek, 15_000L).contains("setor Rp 15.000"))
        assertTrue(formatInfaqPeriodSummary(oneWeek, 22_000L).contains("+ lebihan Rp 2.000"))
        assertTrue(formatInfaqPeriodSummary(twoWeeks, 50_000L).contains("+ lebihan Rp 10.000"))
        assertFalse(formatInfaqPeriodSummary(oneWeek, 20_000L).contains("lebihan"))
    }

    @Test
    fun petugasRepositoryAllowsNonMultipleAndPartialInfaqAmountsOnAddAndUpdate() = runTest {
        val kkDao = FakeKkDao()
        val infaqDao = FakeInfaqEntryDao()
        val repo = PetugasRepository(
            kkDao = kkDao,
            infaqEntryDao = infaqDao,
            donaturDao = FakeDonaturDao(),
            setoranDao = FakeSetoranDao()
        )
        repo.addKk(namaKk = "Bpk. Agus", rt = "02").getOrThrow()
        val kk = repo.kkList.first().single()

        // Nominal Rp 22.000 -> 1 minggu terkunci + nominal persis Rp 22.000 tercatat
        val res22 = repo.addInfaqEntry(
            kk = kk,
            mingguKe = 1,
            bulan = 11,
            tahun = 2026,
            jumlahSetor = 22_000L
        )
        assertTrue(res22 is InfaqSaveResult.Success)
        val entry22Id = (res22 as InfaqSaveResult.Success).entryId

        // Nominal Rp 25.000 -> 1 minggu terkunci + nominal persis Rp 25.000 tercatat
        val res25 = repo.addInfaqEntry(
            kk = kk,
            mingguKe = 2,
            bulan = 11,
            tahun = 2026,
            jumlahSetor = 25_000L
        )
        assertTrue(res25 is InfaqSaveResult.Success)

        // Nominal Rp 50.000 -> 2 minggu terkunci (Mgg 3 & 4) + nominal persis Rp 50.000 tercatat
        val res50 = repo.addInfaqEntry(
            kk = kk,
            mingguKe = 3,
            bulan = 11,
            tahun = 2026,
            jumlahSetor = 50_000L
        )
        assertTrue(res50 is InfaqSaveResult.Success)

        // Nominal di bawah Rp 20.000 (Rp 15.000) -> 1 minggu terkunci + nominal persis Rp 15.000 tercatat
        val res15 = repo.addInfaqEntry(
            kk = kk,
            mingguKe = 1,
            bulan = 12,
            tahun = 2026,
            jumlahSetor = 15_000L
        )
        assertTrue(res15 is InfaqSaveResult.Success)

        // Nominal 0 -> InvalidAmount
        val resZero = repo.addInfaqEntry(
            kk = kk,
            mingguKe = 2,
            bulan = 12,
            tahun = 2026,
            jumlahSetor = 0L
        )
        assertTrue(resZero is InfaqSaveResult.InvalidAmount)

        val entries = repo.infaqEntries.first()
        assertEquals(4, entries.size)
        assertEquals(22_000L + 25_000L + 50_000L + 15_000L, entries.sumOf { it.jumlahSetor })
        assertEquals(5, repo.paidWeekSlots.first().size)

        val entry22 = entries.first { it.id == entry22Id }
        assertTrue(entry22.keteranganPeriode.contains("lebihan Rp 2.000"))

        // Edit entry Rp 22.000 -> Rp 25.000 di minggu yang sama berhasil
        val updateRes = repo.updateInfaqEntry(
            existingEntry = entry22,
            kk = kk,
            mingguKe = 1,
            bulan = 11,
            tahun = 2026,
            jumlahSetor = 25_000L
        )
        assertTrue(updateRes is InfaqSaveResult.Success)
        val updated22 = repo.infaqEntries.first().first { it.id == entry22Id }
        assertEquals(25_000L, updated22.jumlahSetor)
        assertTrue(updated22.keteranganPeriode.contains("lebihan Rp 5.000"))
    }

    @Test
    fun buildSekretarisIuranKkReportAggregatesPerKkWithPeriodRtAndStatusFilters() = runTest {
        val kkDao = FakeKkDao()
        val infaqDao = FakeInfaqEntryDao()
        val sekRepo = SekretarisRepository(
            infaqEntryDao = infaqDao,
            donaturDao = FakeDonaturDao(),
            setoranDao = FakeSetoranDao(),
            pemasukanLainDao = FakePemasukanLainDao(),
            pengeluaranDao = FakePengeluaranDao(),
            kkDao = kkDao
        )

        val kk1 = KkEntity(id = "kk_1", namaKk = "Bpk. Ahmad", rt = "01", petugasId = OFFICER_1_ID, petugasNama = "Petugas 1")
        val kk2 = KkEntity(id = "kk_2", namaKk = "Ibu Siti", rt = "02", petugasId = OFFICER_2_ID, petugasNama = "Petugas 2")
        val kk3 = KkEntity(id = "kk_3", namaKk = "Bpk. Budi", rt = "01", petugasId = OFFICER_1_ID, petugasNama = "Petugas 1")
        kkDao.insertKk(kk1)
        kkDao.insertKk(kk2)
        kkDao.insertKk(kk3)

        val dec2026Cal = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.DECEMBER, 5, 10, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val nov2026Cal = java.util.Calendar.getInstance().apply {
            set(2026, java.util.Calendar.NOVEMBER, 12, 10, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }

        val entries = listOf(
            InfaqEntryEntity(
                id = "e1",
                kkId = "kk_1",
                namaKk = "Bpk. Ahmad",
                rt = "01",
                mingguKe = 1,
                bulan = 11,
                tahun = 2026,
                jumlahMinggu = 1,
                keteranganPeriode = "Minggu ke-1 November 2026 (+ lebihan Rp 2.000)",
                jumlahSetor = 22_000L,
                petugasId = OFFICER_1_ID,
                petugasNama = "Petugas 1",
                recordedAtMillis = nov2026Cal.timeInMillis
            ),
            InfaqEntryEntity(
                id = "e2",
                kkId = "kk_1",
                namaKk = "Bpk. Ahmad",
                rt = "01",
                mingguKe = 1,
                bulan = 12,
                tahun = 2026,
                jumlahMinggu = 1,
                keteranganPeriode = "Minggu ke-1 Desember 2026 (+ lebihan Rp 5.000)",
                jumlahSetor = 25_000L,
                petugasId = OFFICER_1_ID,
                petugasNama = "Petugas 1",
                recordedAtMillis = dec2026Cal.timeInMillis
            ),
            InfaqEntryEntity(
                id = "e3",
                kkId = "kk_2",
                namaKk = "Ibu Siti",
                rt = "02",
                mingguKe = 1,
                bulan = 12,
                tahun = 2026,
                jumlahMinggu = 2,
                keteranganPeriode = "Minggu 1–2 Desember 2026 (2 minggu)",
                jumlahSetor = 40_000L,
                petugasId = OFFICER_2_ID,
                petugasNama = "Petugas 2",
                recordedAtMillis = dec2026Cal.timeInMillis + 1000L
            )
        )

        // Semua periode, semua RT, semua status
        val fullReport = buildSekretarisIuranKkReport(
            filter = LpjPeriodFilter.SEMUA,
            selectedMonth = 12,
            selectedYear = 2026,
            kkList = sekRepo.kkList.first(),
            infaqEntries = entries
        )
        assertEquals(3, fullReport.totalKkDalamLaporan)
        assertEquals(2, fullReport.totalKkSudahBayar)
        assertEquals(1, fullReport.totalKkBelumBayar)
        assertEquals(3, fullReport.totalTransaksi)
        assertEquals(22_000L + 25_000L + 40_000L, fullReport.totalIuranMasuk)
        assertEquals(listOf("01", "02"), fullReport.availableRtList)

        val ahmadRow = fullReport.rows.first { it.namaKk == "Bpk. Ahmad" }
        assertEquals(47_000L, ahmadRow.totalIuran)
        assertEquals(2, ahmadRow.jumlahTransaksi)
        assertEquals(2, ahmadRow.totalMinggu)

        // Filter bulan Desember 2026 + RT 01 + Sudah Setor
        val decRt01Paid = buildSekretarisIuranKkReport(
            filter = LpjPeriodFilter.PILIH_BULAN,
            selectedMonth = 12,
            selectedYear = 2026,
            kkList = sekRepo.kkList.first(),
            infaqEntries = entries,
            selectedRt = "01",
            statusFilter = KkIuranStatusFilter.SUDAH_SETOR
        )
        assertEquals(1, decRt01Paid.totalKkDalamLaporan)
        assertEquals(25_000L, decRt01Paid.totalIuranMasuk)
        assertEquals("Bpk. Ahmad", decRt01Paid.rows.single().namaKk)
        assertEquals(listOf("01", "02"), decRt01Paid.availableRtList)

        // Search query by name
        val searchSiti = buildSekretarisIuranKkReport(
            filter = LpjPeriodFilter.SEMUA,
            selectedMonth = 12,
            selectedYear = 2026,
            kkList = sekRepo.kkList.first(),
            infaqEntries = entries,
            searchQuery = "Siti"
        )
        assertEquals(1, searchSiti.rows.size)
        assertEquals(40_000L, searchSiti.totalIuranMasuk)
    }

    private class FakeKkDao : KkDao {
        private val items = MutableStateFlow<List<KkEntity>>(emptyList())
        private var nextId = 1
        var failWrites: Boolean = false

        override fun observeAllKk(): Flow<List<KkEntity>> = items

        override suspend fun insertKk(kk: KkEntity): Result<String> {
            if (failWrites) return Result.failure(IllegalStateException("Koneksi terputus"))
            val id = "kk_${nextId++}"
            items.value = items.value + kk.copy(id = id)
            return Result.success(id)
        }

        override suspend fun updateKk(
            id: String,
            namaKk: String,
            rt: String,
            petugasId: String,
            petugasNama: String
        ): Result<Unit> {
            if (failWrites) return Result.failure(IllegalStateException("Koneksi terputus"))
            items.value = items.value.map { item ->
                if (item.id == id) {
                    item.copy(
                        namaKk = namaKk,
                        rt = rt,
                        petugasId = petugasId,
                        petugasNama = petugasNama
                    )
                } else {
                    item
                }
            }
            return Result.success(Unit)
        }

        override suspend fun updateKkOfficer(id: String, petugasId: String, petugasNama: String): Result<Unit> {
            items.value = items.value.map { item ->
                if (item.id == id) {
                    item.copy(petugasId = petugasId, petugasNama = petugasNama)
                } else {
                    item
                }
            }
            return Result.success(Unit)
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

        override suspend fun updateEntryWithSlots(
            entry: InfaqEntryEntity,
            slots: List<InfaqWeekSlotEntity>
        ): Result<InfaqInsertOutcome> {
            val existing = this.slots.value.filter { it.kkId == entry.kkId && it.entryId != entry.id }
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

            entries.value = entries.value.map { if (it.id == entry.id) entry else it }
            val savedSlots = slots.map { slot ->
                val deterministicId = "${slot.kkId}_${slot.tahun}_${slot.bulan}_${slot.mingguKe}"
                slot.copy(id = deterministicId, entryId = entry.id)
            }
            this.slots.value = this.slots.value.filterNot { it.entryId == entry.id } + savedSlots
            return Result.success(InfaqInsertOutcome.Inserted(entry.id))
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

        override suspend fun updateDonatur(donatur: DonaturEntity): Result<Unit> {
            items.value = items.value.map { if (it.id == donatur.id) donatur else it }
            return Result.success(Unit)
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

        override suspend fun updateSetoran(setoran: SetoranEntity): Result<Unit> {
            items.value = items.value.map { if (it.id == setoran.id) setoran else it }
            return Result.success(Unit)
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

        override suspend fun updatePemasukanLain(item: PemasukanLainEntity): Result<Unit> {
            items.value = items.value.map { if (it.id == item.id) item else it }
            return Result.success(Unit)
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

        override suspend fun updatePengeluaran(item: PengeluaranEntity): Result<Unit> {
            items.value = items.value.map { if (it.id == item.id) item else it }
            return Result.success(Unit)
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

        override suspend fun updateAnggaranPos(item: AnggaranPosEntity): Result<Unit> {
            items.value = items.value.map { if (it.id == item.id) item else it }
            return Result.success(Unit)
        }

        override suspend fun deleteAnggaranPosById(id: String): Result<Unit> {
            items.value = items.value.filterNot { it.id == id }
            return Result.success(Unit)
        }
    }
}
