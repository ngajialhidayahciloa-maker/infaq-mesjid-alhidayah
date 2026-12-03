package com.example

import android.content.Context
import androidx.compose.ui.geometry.Offset
import androidx.test.core.app.ApplicationProvider
import com.example.data.PengurusRepository
import com.example.data.InfaqSaveResult
import com.example.data.PetugasRepository
import com.example.data.PinPreferencesRepository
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
import com.example.data.local.SetoranDao
import com.example.data.local.SetoranEntity
import com.example.data.remote.MasjidWorkspace
import com.example.data.remote.OFFICER_1_ID
import com.example.data.remote.OFFICER_2_ID
import com.example.model.MosqueRole
import com.example.ui.AuthNavigationEvent
import com.example.ui.InfaqAuthViewModel
import com.example.ui.PengurusViewModel
import com.example.ui.PetugasViewModel
import com.example.util.WeekPeriod
import com.example.util.computeCoveredWeeks
import com.example.util.decodeSignatureStrokes
import com.example.util.encodeSignatureStrokes
import com.example.util.formatRupiah
import com.example.util.monthName
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import android.os.Looper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read app name from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("Infaq Al-Hidayah", appName)
    }

    @Test
    fun `all four mosque roles have valid 4-digit default pins`() {
        assertEquals(4, MosqueRole.entries.size)
        MosqueRole.entries.forEach { role ->
            assertEquals(4, role.defaultPin.length)
            assertTrue(role.defaultPin.all { it.isDigit() })
        }
    }

    @Test
    fun `pin preferences repository persists active officer selection`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefsRepo = PinPreferencesRepository(context)
        assertEquals(OFFICER_1_ID, prefsRepo.observeSelectedPetugasOfficerId().first())
        prefsRepo.updateSelectedPetugasOfficerId(OFFICER_2_ID)
        assertEquals(OFFICER_2_ID, prefsRepo.observeSelectedPetugasOfficerId().first())
        prefsRepo.updateSelectedPetugasOfficerId(OFFICER_1_ID)
    }

    @Test
    fun `auth viewModel verifies custom synced petugas pin from workspaceFlow and rejects default`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefsRepo = PinPreferencesRepository(context)
        val workspaceFlow = MutableStateFlow(
            MasjidWorkspace(
                id = "masjid_sync",
                name = "Masjid Al-Hidayah",
                pinPetugas = "7890"
            )
        )
        val vm = InfaqAuthViewModel(prefsRepo, workspaceFlow)
        vm.preparePinEntry(MosqueRole.PETUGAS)
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        assertFalse(vm.pinEntryState.value.isUsingDefaultPin)

        // Default PIN 3333 must fail once Sekretaris synced custom PIN 7890
        "3333".forEach { vm.onDigitPressed(it) }
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        assertTrue(vm.pinEntryState.value.isError)

        vm.onClearPinPressed()
        val collectedEvents = mutableListOf<AuthNavigationEvent>()
        val collectJob = launch(start = CoroutineStart.UNDISPATCHED) {
            vm.navigationEvents.collect { collectedEvents.add(it) }
        }
        "7890".forEach { vm.onDigitPressed(it) }
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        testScheduler.advanceUntilIdle()
        assertEquals(
            listOf(AuthNavigationEvent.NavigateToWorkspace(MosqueRole.PETUGAS)),
            collectedEvents
        )
        collectJob.cancel()
    }

    @Test
    fun `pengurus viewModel verifies synced ketua approval pin from workspaceFlow`() = runTest {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefsRepo = PinPreferencesRepository(context)
        val pengurusRepo = PengurusRepository(
            kkDao = InMemoryKkDao(),
            infaqEntryDao = InMemoryInfaqEntryDao(),
            donaturDao = InMemoryDonaturDao(),
            setoranDao = InMemorySetoranDao(),
            pemasukanLainDao = InMemoryPemasukanLainDao(),
            pengeluaranDao = InMemoryPengeluaranDao(),
            anggaranPosDao = InMemoryAnggaranPosDao()
        )
        val workspaceFlow = MutableStateFlow(
            MasjidWorkspace(
                id = "masjid_sync",
                name = "Masjid Al-Hidayah",
                pinKetuaApproval = "9123"
            )
        )
        val vm = PengurusViewModel(pengurusRepo, prefsRepo, workspaceFlow)
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        assertFalse(vm.ketuaPinState.value.isUsingDefaultPin)

        // Default 5555 fails when overridden
        "5555".forEach { vm.onKetuaPinDigit(it.toString()) }
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        assertFalse(vm.ketuaPinState.value.isUnlocked)
        assertTrue(vm.ketuaPinState.value.errorResId != null)

        // Synced 9123 unlocks
        "9123".forEach { vm.onKetuaPinDigit(it.toString()) }
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        assertTrue(vm.ketuaPinState.value.isUnlocked)
    }

    @Test
    fun `signature strokes round trip accurately`() {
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
    fun `formatters output indonesian rupiah and month names`() {
        assertEquals("Rp 50.000", formatRupiah(50_000L))
        assertEquals("Januari", monthName(1))
        assertEquals("November", monthName(11))
    }

    @Test
    fun `computeCoveredWeeks rolls across months and years correctly`() {
        val fourWeeksNov = computeCoveredWeeks(2026, 11, 1, 4)
        assertEquals(
            listOf(
                WeekPeriod(2026, 11, 1),
                WeekPeriod(2026, 11, 2),
                WeekPeriod(2026, 11, 3),
                WeekPeriod(2026, 11, 4)
            ),
            fourWeeksNov
        )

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
    fun `paying 80000 locks 4 weeks and rejects duplicate payment on paid week`() = runTest {
        val repo = PetugasRepository(
            kkDao = InMemoryKkDao(),
            infaqEntryDao = InMemoryInfaqEntryDao(),
            donaturDao = InMemoryDonaturDao(),
            setoranDao = InMemorySetoranDao()
        )
        repo.addKk(namaKk = "Bpk. Ahmad", rt = "1").getOrThrow()
        val kk = repo.kkList.first().first()

        // Bayar Rp 80.000 di Minggu 1 -> mengunci Minggu 1, 2, 3, 4
        val firstResult = repo.addInfaqEntry(
            kk = kk,
            mingguKe = 1,
            bulan = 11,
            tahun = 2026,
            jumlahSetor = 80_000L
        )
        assertTrue(firstResult is InfaqSaveResult.Success)
        val paidSlots = repo.paidWeekSlots.first()
        assertEquals(4, paidSlots.size)

        // Coba bayar lagi di Minggu 3 November 2026 -> harus ditolak karena terkunci
        val conflictResult = repo.addInfaqEntry(
            kk = kk,
            mingguKe = 3,
            bulan = 11,
            tahun = 2026,
            jumlahSetor = 20_000L
        )
        assertTrue(conflictResult is InfaqSaveResult.AlreadyPaidConflict)
        assertEquals(
            listOf(WeekPeriod(2026, 11, 3)),
            (conflictResult as InfaqSaveResult.AlreadyPaidConflict).conflictingWeeks
        )

        // Bayar jumlah bukan kelipatan Rp 20.000 (misal Rp 25.000) -> tetap diterima & mengunci 1 minggu
        val flexibleResult = repo.addInfaqEntry(
            kk = kk,
            mingguKe = 1,
            bulan = 12,
            tahun = 2026,
            jumlahSetor = 25_000L
        )
        assertTrue(flexibleResult is InfaqSaveResult.Success)
        assertEquals(5, repo.paidWeekSlots.first().size)
        assertEquals(25_000L, repo.infaqEntries.first().first { it.id == (flexibleResult as InfaqSaveResult.Success).entryId }.jumlahSetor)

        // Nominal 0 atau negatif -> tetap ditolak
        val zeroResult = repo.addInfaqEntry(
            kk = kk,
            mingguKe = 2,
            bulan = 12,
            tahun = 2026,
            jumlahSetor = 0L
        )
        assertTrue(zeroResult is InfaqSaveResult.InvalidAmount)

        // Hapus kedua transaksi -> seluruh slot otomatis terbuka kembali
        val entryId = (firstResult as InfaqSaveResult.Success).entryId
        val flexibleEntryId = (flexibleResult as InfaqSaveResult.Success).entryId
        repo.deleteInfaqEntry(entryId).getOrThrow()
        repo.deleteInfaqEntry(flexibleEntryId).getOrThrow()
        assertEquals(0, repo.paidWeekSlots.first().size)
    }

    @Test
    fun `petugas viewModel emits server sync confirmation on delete and surfaces error on failure`() = runTest {
        val failingKkDao = object : KkDao {
            private val items = MutableStateFlow(listOf(KkEntity(id = "kk1", namaKk = "Bpk. Tes", rt = "01")))
            override fun observeAllKk(): Flow<List<KkEntity>> = items
            override suspend fun insertKk(kk: KkEntity): Result<String> = Result.success("kk1")
            override suspend fun updateKk(
                id: String,
                namaKk: String,
                rt: String,
                petugasId: String,
                petugasNama: String
            ): Result<Unit> = Result.success(Unit)
            override suspend fun updateKkOfficer(id: String, petugasId: String, petugasNama: String): Result<Unit> =
                Result.success(Unit)
            override suspend fun deleteKkById(id: String): Result<Unit> =
                Result.failure(IllegalStateException("Server menolak penghapusan"))
        }
        val donaturDao = InMemoryDonaturDao()
        val donId = donaturDao.insertDonatur(
            DonaturEntity(
                tanggalMillis = 1700000000000L,
                namaDonatur = "Hamba Allah",
                jumlahDonasi = 100_000L
            )
        ).getOrThrow()
        val repo = PetugasRepository(
            kkDao = failingKkDao,
            infaqEntryDao = InMemoryInfaqEntryDao(),
            donaturDao = donaturDao,
            setoranDao = InMemorySetoranDao()
        )
        val vm = PetugasViewModel(repository = repo)

        vm.deleteDonatur(donId)
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        testScheduler.advanceUntilIdle()
        assertEquals(R.string.delete_success_synced, vm.snackbarMessageRes.value)
        assertEquals(0, repo.donaturEntries.first().size)

        vm.clearSnackbar()
        vm.deleteKk("kk1")
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        testScheduler.advanceUntilIdle()
        assertEquals(null, vm.snackbarMessageRes.value)
        assertEquals("Server menolak penghapusan", vm.errorMessage.value)
        assertEquals(1, repo.kkList.first().size)
    }

    @Test
    fun `petugas viewModel assigns and reassigns kk handler with workspace names`() = runTest {
        val repo = PetugasRepository(
            kkDao = InMemoryKkDao(),
            infaqEntryDao = InMemoryInfaqEntryDao(),
            donaturDao = InMemoryDonaturDao(),
            setoranDao = InMemorySetoranDao()
        )
        val workspaceFlow = MutableStateFlow(
            MasjidWorkspace(
                id = "m_kk",
                name = "Masjid Al-Hidayah",
                officer1Name = "Ust. Ahmad",
                officer2Name = "Pak Budi"
            )
        )
        val vm = PetugasViewModel(
            repository = repo,
            workspaceFlow = workspaceFlow
        )
        val collectJob = launch(start = CoroutineStart.UNDISPATCHED) {
            vm.uiState.collect { }
        }
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        testScheduler.advanceUntilIdle()

        vm.addKk(namaKk = "Bpk. Ridwan", rt = "04", petugasId = OFFICER_2_ID)
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        testScheduler.advanceUntilIdle()

        val savedKk = repo.kkList.first().first()
        assertEquals(OFFICER_2_ID, savedKk.petugasId)
        assertEquals("Pak Budi", savedKk.petugasNama)

        vm.reassignKkOfficer(savedKk, OFFICER_1_ID)
        Shadows.shadowOf(Looper.getMainLooper()).idle()
        testScheduler.advanceUntilIdle()

        val updatedKk = repo.kkList.first().first()
        assertEquals(OFFICER_1_ID, updatedKk.petugasId)
        assertEquals("Ust. Ahmad", updatedKk.petugasNama)
        assertEquals(R.string.kk_officer_updated_message, vm.snackbarMessageRes.value)
        collectJob.cancel()
    }

    private class InMemoryKkDao : KkDao {
        private val items = MutableStateFlow<List<KkEntity>>(emptyList())
        private var nextId = 1

        override fun observeAllKk(): Flow<List<KkEntity>> = items

        override suspend fun insertKk(kk: KkEntity): Result<String> {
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

    private class InMemoryInfaqEntryDao : InfaqEntryDao {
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

    private class InMemoryDonaturDao : DonaturDao {
        private val items = MutableStateFlow<List<DonaturEntity>>(emptyList())
        private var nextId = 1

        override fun observeAllDonatur(): Flow<List<DonaturEntity>> = items

        override suspend fun insertDonatur(donatur: DonaturEntity): Result<String> {
            val id = "don_${nextId++}"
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

    private class InMemorySetoranDao : SetoranDao {
        private val items = MutableStateFlow<List<SetoranEntity>>(emptyList())
        private var nextId = 1

        override fun observeAllSetoran(): Flow<List<SetoranEntity>> = items

        override suspend fun insertSetoran(setoran: SetoranEntity): Result<String> {
            val id = "set_${nextId++}"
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
        ): Result<Unit> = Result.success(Unit)

        override suspend fun deleteSetoranById(id: String): Result<Unit> {
            items.value = items.value.filterNot { it.id == id }
            return Result.success(Unit)
        }
    }

    private class InMemoryPemasukanLainDao : PemasukanLainDao {
        private val items = MutableStateFlow<List<PemasukanLainEntity>>(emptyList())
        override fun observeAllPemasukanLain(): Flow<List<PemasukanLainEntity>> = items
        override suspend fun insertPemasukanLain(item: PemasukanLainEntity): Result<String> = Result.success("lain_1")
        override suspend fun updatePemasukanLain(item: PemasukanLainEntity): Result<Unit> = Result.success(Unit)
        override suspend fun deletePemasukanLainById(id: String): Result<Unit> = Result.success(Unit)
    }

    private class InMemoryPengeluaranDao : PengeluaranDao {
        private val items = MutableStateFlow<List<PengeluaranEntity>>(emptyList())
        override fun observeAllPengeluaran(): Flow<List<PengeluaranEntity>> = items
        override suspend fun insertPengeluaran(item: PengeluaranEntity): Result<String> = Result.success("out_1")
        override suspend fun updatePengeluaran(item: PengeluaranEntity): Result<Unit> = Result.success(Unit)
        override suspend fun updateApprovalStatus(
            id: String,
            status: String,
            disetujuiAtMillis: Long?,
            catatan: String
        ): Result<Unit> = Result.success(Unit)
        override suspend fun deletePengeluaranById(id: String): Result<Unit> = Result.success(Unit)
    }

    private class InMemoryAnggaranPosDao : AnggaranPosDao {
        private val items = MutableStateFlow<List<AnggaranPosEntity>>(emptyList())
        override fun observeAllAnggaranPos(): Flow<List<AnggaranPosEntity>> = items
        override suspend fun insertAnggaranPos(item: AnggaranPosEntity): Result<String> = Result.success("ang_1")
        override suspend fun updateAnggaranPos(item: AnggaranPosEntity): Result<Unit> = Result.success(Unit)
        override suspend fun deleteAnggaranPosById(id: String): Result<Unit> = Result.success(Unit)
    }
}
