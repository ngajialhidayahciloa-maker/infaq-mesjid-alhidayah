package com.example.data

import com.example.data.local.AnggaranPosDao
import com.example.data.local.AnggaranPosEntity
import com.example.data.local.DonaturDao
import com.example.data.local.DonaturEntity
import com.example.data.local.InfaqEntryDao
import com.example.data.local.InfaqEntryEntity
import com.example.data.local.PemasukanLainDao
import com.example.data.local.PemasukanLainEntity
import com.example.data.local.PengeluaranDao
import com.example.data.local.PengeluaranEntity
import com.example.data.local.SetoranDao
import com.example.data.local.SetoranEntity
import com.example.data.remote.COLLECTOR_BENDAHARA_ID
import com.example.data.remote.COLLECTOR_BENDAHARA_NAME
import kotlinx.coroutines.flow.Flow

class BendaharaRepository(
    infaqEntryDao: InfaqEntryDao,
    private val donaturDao: DonaturDao,
    private val setoranDao: SetoranDao,
    pemasukanLainDao: PemasukanLainDao,
    pengeluaranDao: PengeluaranDao,
    private val anggaranPosDao: AnggaranPosDao
) {
    val infaqEntries: Flow<List<InfaqEntryEntity>> = infaqEntryDao.observeAllEntries()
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
                petugasId = COLLECTOR_BENDAHARA_ID,
                petugasNama = COLLECTOR_BENDAHARA_NAME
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

    suspend fun verifySetoran(
        setoranId: String,
        verified: Boolean,
        catatan: String
    ): Result<Unit> {
        return setoranDao.updateSetoranVerification(
            id = setoranId,
            verified = verified,
            verifiedAtMillis = if (verified) System.currentTimeMillis() else null,
            catatan = catatan.trim()
        )
    }

    suspend fun addAnggaranPos(
        namaPos: String,
        kategoriTerkait: String,
        targetDana: Long,
        catatan: String
    ): Result<String> {
        return anggaranPosDao.insertAnggaranPos(
            AnggaranPosEntity(
                namaPos = namaPos.trim(),
                kategoriTerkait = kategoriTerkait.trim(),
                targetDana = targetDana,
                catatan = catatan.trim()
            )
        )
    }

    suspend fun updateAnggaranPos(
        existing: AnggaranPosEntity,
        namaPos: String,
        kategoriTerkait: String,
        targetDana: Long,
        catatan: String
    ): Result<Unit> {
        return anggaranPosDao.updateAnggaranPos(
            existing.copy(
                namaPos = namaPos.trim(),
                kategoriTerkait = kategoriTerkait.trim(),
                targetDana = targetDana,
                catatan = catatan.trim()
            )
        )
    }

    suspend fun deleteAnggaranPos(id: String): Result<Unit> {
        return anggaranPosDao.deleteAnggaranPosById(id)
    }
}
