package com.example.data.local

import com.example.util.WeekPeriod
import kotlinx.coroutines.flow.Flow

sealed interface InfaqInsertOutcome {
    data class Inserted(val entryId: String) : InfaqInsertOutcome
    data class SlotConflict(val conflictingWeeks: List<WeekPeriod>) : InfaqInsertOutcome
}

interface KkDao {
    fun observeAllKk(): Flow<List<KkEntity>>
    suspend fun insertKk(kk: KkEntity): Result<String>
    suspend fun updateKk(
        id: String,
        namaKk: String,
        rt: String,
        petugasId: String,
        petugasNama: String
    ): Result<Unit>
    suspend fun updateKkOfficer(id: String, petugasId: String, petugasNama: String): Result<Unit>
    suspend fun deleteKkById(id: String): Result<Unit>
}

interface InfaqEntryDao {
    fun observeAllEntries(): Flow<List<InfaqEntryEntity>>
    fun observeAllPaidWeekSlots(): Flow<List<InfaqWeekSlotEntity>>
    suspend fun getSlotsForKk(kkId: String): List<InfaqWeekSlotEntity>
    suspend fun insertEntryWithSlots(
        entry: InfaqEntryEntity,
        slots: List<InfaqWeekSlotEntity>
    ): Result<InfaqInsertOutcome>
    suspend fun updateEntryWithSlots(
        entry: InfaqEntryEntity,
        slots: List<InfaqWeekSlotEntity>
    ): Result<InfaqInsertOutcome>
    suspend fun deleteEntryById(id: String): Result<Unit>
}

interface DonaturDao {
    fun observeAllDonatur(): Flow<List<DonaturEntity>>
    suspend fun insertDonatur(donatur: DonaturEntity): Result<String>
    suspend fun updateDonatur(donatur: DonaturEntity): Result<Unit>
    suspend fun deleteDonaturById(id: String): Result<Unit>
}

interface SetoranDao {
    fun observeAllSetoran(): Flow<List<SetoranEntity>>
    suspend fun insertSetoran(setoran: SetoranEntity): Result<String>
    suspend fun updateSetoran(setoran: SetoranEntity): Result<Unit>
    suspend fun updateSetoranVerification(
        id: String,
        verified: Boolean,
        verifiedAtMillis: Long?,
        catatan: String
    ): Result<Unit>
    suspend fun deleteSetoranById(id: String): Result<Unit>
}

interface PemasukanLainDao {
    fun observeAllPemasukanLain(): Flow<List<PemasukanLainEntity>>
    suspend fun insertPemasukanLain(item: PemasukanLainEntity): Result<String>
    suspend fun updatePemasukanLain(item: PemasukanLainEntity): Result<Unit>
    suspend fun deletePemasukanLainById(id: String): Result<Unit>
}

interface PengeluaranDao {
    fun observeAllPengeluaran(): Flow<List<PengeluaranEntity>>
    suspend fun insertPengeluaran(item: PengeluaranEntity): Result<String>
    suspend fun updatePengeluaran(item: PengeluaranEntity): Result<Unit>
    suspend fun updateApprovalStatus(
        id: String,
        status: String,
        disetujuiAtMillis: Long?,
        catatan: String
    ): Result<Unit>
    suspend fun deletePengeluaranById(id: String): Result<Unit>
}

interface AnggaranPosDao {
    fun observeAllAnggaranPos(): Flow<List<AnggaranPosEntity>>
    suspend fun insertAnggaranPos(item: AnggaranPosEntity): Result<String>
    suspend fun updateAnggaranPos(item: AnggaranPosEntity): Result<Unit>
    suspend fun deleteAnggaranPosById(id: String): Result<Unit>
}
