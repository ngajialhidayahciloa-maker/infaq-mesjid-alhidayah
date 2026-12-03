package com.example.data

import com.example.data.local.DonaturDao
import com.example.data.local.DonaturEntity
import com.example.data.local.InfaqEntryDao
import com.example.data.local.InfaqEntryEntity
import com.example.data.local.InfaqInsertOutcome
import com.example.data.local.InfaqWeekSlotEntity
import com.example.data.local.KkDao
import com.example.data.local.KkEntity
import com.example.data.local.SetoranDao
import com.example.data.local.SetoranEntity
import com.example.data.remote.DEFAULT_OFFICER_1_NAME
import com.example.data.remote.OFFICER_1_ID
import com.example.data.remote.friendlyFirestoreMessage
import com.example.data.remote.normalizeOfficerId
import com.example.util.WeekPeriod
import com.example.util.calculateInfaqCoveragePlan
import com.example.util.computeCoveredWeeks
import com.example.util.formatInfaqPeriodSummary
import kotlinx.coroutines.flow.Flow

sealed interface InfaqSaveResult {
    data class Success(val entryId: String, val coveredWeeks: List<WeekPeriod>) : InfaqSaveResult
    data class AlreadyPaidConflict(val conflictingWeeks: List<WeekPeriod>) : InfaqSaveResult
    data object InvalidAmount : InfaqSaveResult
    data class Error(val message: String) : InfaqSaveResult
}

class PetugasRepository(
    private val kkDao: KkDao,
    private val infaqEntryDao: InfaqEntryDao,
    private val donaturDao: DonaturDao,
    private val setoranDao: SetoranDao
) {
    val kkList: Flow<List<KkEntity>> = kkDao.observeAllKk()
    val infaqEntries: Flow<List<InfaqEntryEntity>> = infaqEntryDao.observeAllEntries()
    val paidWeekSlots: Flow<List<InfaqWeekSlotEntity>> = infaqEntryDao.observeAllPaidWeekSlots()
    val donaturEntries: Flow<List<DonaturEntity>> = donaturDao.observeAllDonatur()
    val setoranHistory: Flow<List<SetoranEntity>> = setoranDao.observeAllSetoran()

    suspend fun addKk(
        namaKk: String,
        rt: String,
        petugasId: String = OFFICER_1_ID,
        petugasNama: String = DEFAULT_OFFICER_1_NAME
    ): Result<String> {
        val normalizedRt = rt.trim().let { raw ->
            val digits = raw.filter { it.isDigit() }
            if (digits.isNotEmpty() && digits.length == 1) "0$digits" else raw.trim()
        }
        return kkDao.insertKk(
            KkEntity(
                namaKk = namaKk.trim(),
                rt = normalizedRt,
                petugasId = normalizeOfficerId(petugasId),
                petugasNama = petugasNama.trim().ifBlank { DEFAULT_OFFICER_1_NAME }
            )
        )
    }

    suspend fun updateKk(
        id: String,
        namaKk: String,
        rt: String,
        petugasId: String,
        petugasNama: String
    ): Result<Unit> {
        val normalizedRt = rt.trim().let { raw ->
            val digits = raw.filter { it.isDigit() }
            if (digits.isNotEmpty() && digits.length == 1) "0$digits" else raw.trim()
        }
        return kkDao.updateKk(
            id = id,
            namaKk = namaKk.trim(),
            rt = normalizedRt,
            petugasId = normalizeOfficerId(petugasId),
            petugasNama = petugasNama.trim().ifBlank { DEFAULT_OFFICER_1_NAME }
        )
    }

    suspend fun updateKkOfficer(
        id: String,
        petugasId: String,
        petugasNama: String
    ): Result<Unit> {
        return kkDao.updateKkOfficer(
            id = id,
            petugasId = normalizeOfficerId(petugasId),
            petugasNama = petugasNama.trim().ifBlank { DEFAULT_OFFICER_1_NAME }
        )
    }

    suspend fun deleteKk(id: String): Result<Unit> {
        return kkDao.deleteKkById(id)
    }

    suspend fun addInfaqEntry(
        kk: KkEntity,
        mingguKe: Int,
        bulan: Int,
        tahun: Int,
        jumlahSetor: Long,
        petugasId: String = OFFICER_1_ID,
        petugasNama: String = DEFAULT_OFFICER_1_NAME
    ): InfaqSaveResult {
        if (jumlahSetor <= 0L || jumlahSetor > 1_000_000_000L) {
            return InfaqSaveResult.InvalidAmount
        }

        val coveragePlan = calculateInfaqCoveragePlan(jumlahSetor)
        val weekCount = coveragePlan.weekCount
        val coveredWeeks = computeCoveredWeeks(
            startYear = tahun,
            startMonth = bulan,
            startWeek = mingguKe,
            weekCount = weekCount
        )

        val existingKeys = infaqEntryDao.getSlotsForKk(kk.id)
            .map { WeekPeriod(tahun = it.tahun, bulan = it.bulan, mingguKe = it.mingguKe) }
            .toSet()

        val conflicts = coveredWeeks.filter { it in existingKeys }
        if (conflicts.isNotEmpty()) {
            return InfaqSaveResult.AlreadyPaidConflict(conflicts)
        }

        val cleanPetugasId = normalizeOfficerId(petugasId)
        val cleanPetugasNama = petugasNama.trim().ifBlank { DEFAULT_OFFICER_1_NAME }

        val entry = InfaqEntryEntity(
            kkId = kk.id,
            namaKk = kk.namaKk,
            rt = kk.rt,
            mingguKe = mingguKe,
            bulan = bulan,
            tahun = tahun,
            jumlahMinggu = weekCount,
            keteranganPeriode = formatInfaqPeriodSummary(coveredWeeks, jumlahSetor),
            jumlahSetor = jumlahSetor,
            petugasId = cleanPetugasId,
            petugasNama = cleanPetugasNama,
            recordedAtMillis = System.currentTimeMillis()
        )

        val slots = coveredWeeks.map { period ->
            InfaqWeekSlotEntity(
                entryId = "",
                kkId = kk.id,
                tahun = period.tahun,
                bulan = period.bulan,
                mingguKe = period.mingguKe
            )
        }

        val insertResult = infaqEntryDao.insertEntryWithSlots(entry, slots)
        return insertResult.fold(
            onSuccess = { outcome ->
                when (outcome) {
                    is InfaqInsertOutcome.Inserted ->
                        InfaqSaveResult.Success(entryId = outcome.entryId, coveredWeeks = coveredWeeks)
                    is InfaqInsertOutcome.SlotConflict ->
                        InfaqSaveResult.AlreadyPaidConflict(outcome.conflictingWeeks)
                }
            },
            onFailure = { error ->
                InfaqSaveResult.Error(
                    friendlyFirestoreMessage(error, "Gagal menyimpan infaq ke server.")
                )
            }
        )
    }

    suspend fun updateInfaqEntry(
        existingEntry: InfaqEntryEntity,
        kk: KkEntity,
        mingguKe: Int,
        bulan: Int,
        tahun: Int,
        jumlahSetor: Long,
        petugasId: String = existingEntry.petugasId,
        petugasNama: String = existingEntry.petugasNama
    ): InfaqSaveResult {
        if (jumlahSetor <= 0L || jumlahSetor > 1_000_000_000L) {
            return InfaqSaveResult.InvalidAmount
        }

        val coveragePlan = calculateInfaqCoveragePlan(jumlahSetor)
        val weekCount = coveragePlan.weekCount
        val coveredWeeks = computeCoveredWeeks(
            startYear = tahun,
            startMonth = bulan,
            startWeek = mingguKe,
            weekCount = weekCount
        )

        val existingKeys = infaqEntryDao.getSlotsForKk(kk.id)
            .filter { it.entryId != existingEntry.id }
            .map { WeekPeriod(tahun = it.tahun, bulan = it.bulan, mingguKe = it.mingguKe) }
            .toSet()

        val conflicts = coveredWeeks.filter { it in existingKeys }
        if (conflicts.isNotEmpty()) {
            return InfaqSaveResult.AlreadyPaidConflict(conflicts)
        }

        val cleanPetugasId = normalizeOfficerId(petugasId)
        val cleanPetugasNama = petugasNama.trim().ifBlank { DEFAULT_OFFICER_1_NAME }

        val updatedEntry = existingEntry.copy(
            kkId = kk.id,
            namaKk = kk.namaKk,
            rt = kk.rt,
            mingguKe = mingguKe,
            bulan = bulan,
            tahun = tahun,
            jumlahMinggu = weekCount,
            keteranganPeriode = formatInfaqPeriodSummary(coveredWeeks, jumlahSetor),
            jumlahSetor = jumlahSetor,
            petugasId = cleanPetugasId,
            petugasNama = cleanPetugasNama
        )

        val slots = coveredWeeks.map { period ->
            InfaqWeekSlotEntity(
                entryId = existingEntry.id,
                kkId = kk.id,
                tahun = period.tahun,
                bulan = period.bulan,
                mingguKe = period.mingguKe
            )
        }

        val updateResult = infaqEntryDao.updateEntryWithSlots(updatedEntry, slots)
        return updateResult.fold(
            onSuccess = { outcome ->
                when (outcome) {
                    is InfaqInsertOutcome.Inserted ->
                        InfaqSaveResult.Success(entryId = outcome.entryId, coveredWeeks = coveredWeeks)
                    is InfaqInsertOutcome.SlotConflict ->
                        InfaqSaveResult.AlreadyPaidConflict(outcome.conflictingWeeks)
                }
            },
            onFailure = { error ->
                InfaqSaveResult.Error(
                    friendlyFirestoreMessage(error, "Gagal memperbarui infaq ke server.")
                )
            }
        )
    }

    suspend fun deleteInfaqEntry(id: String): Result<Unit> {
        return infaqEntryDao.deleteEntryById(id)
    }

    suspend fun addDonatur(
        tanggalMillis: Long,
        namaDonatur: String,
        asalAlamat: String,
        jumlahDonasi: Long,
        keterangan: String,
        petugasId: String = OFFICER_1_ID,
        petugasNama: String = DEFAULT_OFFICER_1_NAME
    ): Result<String> {
        return donaturDao.insertDonatur(
            DonaturEntity(
                tanggalMillis = tanggalMillis,
                namaDonatur = namaDonatur.trim(),
                asalAlamat = asalAlamat.trim(),
                jumlahDonasi = jumlahDonasi,
                keterangan = keterangan.trim(),
                petugasId = normalizeOfficerId(petugasId),
                petugasNama = petugasNama.trim().ifBlank { DEFAULT_OFFICER_1_NAME }
            )
        )
    }

    suspend fun updateDonatur(
        existing: DonaturEntity,
        tanggalMillis: Long,
        namaDonatur: String,
        asalAlamat: String,
        jumlahDonasi: Long,
        keterangan: String
    ): Result<Unit> {
        return donaturDao.updateDonatur(
            existing.copy(
                tanggalMillis = tanggalMillis,
                namaDonatur = namaDonatur.trim(),
                asalAlamat = asalAlamat.trim(),
                jumlahDonasi = jumlahDonasi,
                keterangan = keterangan.trim()
            )
        )
    }

    suspend fun deleteDonatur(id: String): Result<Unit> {
        return donaturDao.deleteDonaturById(id)
    }

    suspend fun addSetoran(
        tanggalMillis: Long,
        penerimaSetor: String,
        jumlahSetor: Long,
        tandaTanganPenyetor: String,
        tandaTanganPenerima: String,
        petugasId: String = OFFICER_1_ID,
        petugasNama: String = DEFAULT_OFFICER_1_NAME
    ): Result<String> {
        return setoranDao.insertSetoran(
            SetoranEntity(
                tanggalMillis = tanggalMillis,
                penerimaSetor = penerimaSetor.trim(),
                jumlahSetor = jumlahSetor,
                petugasId = normalizeOfficerId(petugasId),
                petugasNama = petugasNama.trim().ifBlank { DEFAULT_OFFICER_1_NAME },
                tandaTanganPenyetor = tandaTanganPenyetor,
                tandaTanganPenerima = tandaTanganPenerima
            )
        )
    }

    suspend fun updateSetoran(
        existing: SetoranEntity,
        tanggalMillis: Long,
        penerimaSetor: String,
        jumlahSetor: Long,
        tandaTanganPenyetor: String,
        tandaTanganPenerima: String
    ): Result<Unit> {
        if (existing.verifiedByBendahara) {
            return Result.failure(IllegalStateException("Setoran yang sudah diverifikasi Bendahara tidak dapat diedit."))
        }
        return setoranDao.updateSetoran(
            existing.copy(
                tanggalMillis = tanggalMillis,
                penerimaSetor = penerimaSetor.trim(),
                jumlahSetor = jumlahSetor,
                tandaTanganPenyetor = tandaTanganPenyetor,
                tandaTanganPenerima = tandaTanganPenerima
            )
        )
    }

    suspend fun deleteSetoran(id: String): Result<Unit> {
        return setoranDao.deleteSetoranById(id)
    }
}
