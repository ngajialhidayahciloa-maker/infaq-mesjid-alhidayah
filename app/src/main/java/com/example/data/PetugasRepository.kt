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
import com.example.util.WEEKLY_INFAQ_RATE
import com.example.util.WeekPeriod
import com.example.util.computeCoveredWeeks
import com.example.util.formatCoveredPeriodSummary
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

    suspend fun addKk(namaKk: String, rt: String): Result<String> {
        val normalizedRt = rt.trim().let { raw ->
            val digits = raw.filter { it.isDigit() }
            if (digits.isNotEmpty() && digits.length == 1) "0$digits" else raw.trim()
        }
        return kkDao.insertKk(
            KkEntity(
                namaKk = namaKk.trim(),
                rt = normalizedRt
            )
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
        if (jumlahSetor <= 0L || jumlahSetor % WEEKLY_INFAQ_RATE != 0L) {
            return InfaqSaveResult.InvalidAmount
        }

        val weekCountLong = jumlahSetor / WEEKLY_INFAQ_RATE
        if (weekCountLong !in 1L..260L) {
            return InfaqSaveResult.Error("Jumlah setoran maksimal untuk 260 minggu (Rp 5.200.000) per transaksi.")
        }
        val weekCount = weekCountLong.toInt()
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
            keteranganPeriode = formatCoveredPeriodSummary(coveredWeeks),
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

    suspend fun deleteSetoran(id: String): Result<Unit> {
        return setoranDao.deleteSetoranById(id)
    }
}
