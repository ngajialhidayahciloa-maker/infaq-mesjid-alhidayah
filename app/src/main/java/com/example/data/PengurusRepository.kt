package com.example.data

import com.example.data.local.AnggaranPosDao
import com.example.data.local.AnggaranPosEntity
import com.example.data.local.DonaturDao
import com.example.data.local.DonaturEntity
import com.example.data.local.InfaqEntryDao
import com.example.data.local.InfaqEntryEntity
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
import com.example.data.remote.COLLECTOR_PENGURUS_ID
import com.example.data.remote.COLLECTOR_PENGURUS_NAME
import kotlinx.coroutines.flow.Flow

/**
 * Oversight repository for Pengurus and Ketua Panitia expense approval and Donatur entry actions.
 */
class PengurusRepository(
    kkDao: KkDao,
    infaqEntryDao: InfaqEntryDao,
    private val donaturDao: DonaturDao,
    private val setoranDao: SetoranDao,
    pemasukanLainDao: PemasukanLainDao,
    private val pengeluaranDao: PengeluaranDao,
    anggaranPosDao: AnggaranPosDao
) {
    val kkList: Flow<List<KkEntity>> = kkDao.observeAllKk()
    val infaqEntries: Flow<List<InfaqEntryEntity>> = infaqEntryDao.observeAllEntries()
    val paidWeekSlots: Flow<List<InfaqWeekSlotEntity>> = infaqEntryDao.observeAllPaidWeekSlots()
    val donaturEntries: Flow<List<DonaturEntity>> = donaturDao.observeAllDonatur()
    val setoranHistory: Flow<List<SetoranEntity>> = setoranDao.observeAllSetoran()
    val pemasukanLainEntries: Flow<List<PemasukanLainEntity>> = pemasukanLainDao.observeAllPemasukanLain()
    val pengeluaranEntries: Flow<List<PengeluaranEntity>> = pengeluaranDao.observeAllPengeluaran()
    val anggaranPosList: Flow<List<AnggaranPosEntity>> = anggaranPosDao.observeAllAnggaranPos()

    suspend fun addDonatur(
        tanggalMillis: Long,
        namaDonatur: String,
        asalAlamat: String,
        jumlahDonasi: Long,
        keterangan: String
    ): Result<String> {
        return donaturDao.insertDonatur(
            DonaturEntity(
                tanggalMillis = tanggalMillis,
                namaDonatur = namaDonatur.trim(),
                asalAlamat = asalAlamat.trim(),
                jumlahDonasi = jumlahDonasi,
                keterangan = keterangan.trim(),
                petugasId = COLLECTOR_PENGURUS_ID,
                petugasNama = COLLECTOR_PENGURUS_NAME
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
        tandaTanganPenerima: String
    ): Result<String> {
        return setoranDao.insertSetoran(
            SetoranEntity(
                tanggalMillis = tanggalMillis,
                penerimaSetor = penerimaSetor.trim(),
                jumlahSetor = jumlahSetor,
                petugasId = COLLECTOR_PENGURUS_ID,
                petugasNama = COLLECTOR_PENGURUS_NAME,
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

    suspend fun setPengeluaranApproval(
        id: String,
        status: String,
        catatan: String
    ): Result<Unit> {
        val timestamp = when (status) {
            STATUS_PENGELUARAN_DISETUJUI, STATUS_PENGELUARAN_DITOLAK -> System.currentTimeMillis()
            else -> null
        }
        return pengeluaranDao.updateApprovalStatus(
            id = id,
            status = status,
            disetujuiAtMillis = timestamp,
            catatan = catatan.trim()
        )
    }

    suspend fun approvePengeluaran(id: String, catatan: String = ""): Result<Unit> {
        return setPengeluaranApproval(id = id, status = STATUS_PENGELUARAN_DISETUJUI, catatan = catatan)
    }

    suspend fun rejectPengeluaran(id: String, catatan: String): Result<Unit> {
        return setPengeluaranApproval(id = id, status = STATUS_PENGELUARAN_DITOLAK, catatan = catatan)
    }

    suspend fun resetPengeluaranToPending(id: String): Result<Unit> {
        return setPengeluaranApproval(id = id, status = STATUS_PENGELUARAN_MENUNGGU, catatan = "")
    }
}
