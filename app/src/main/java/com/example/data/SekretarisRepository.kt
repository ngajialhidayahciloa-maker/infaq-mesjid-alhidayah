package com.example.data

import com.example.data.local.DonaturDao
import com.example.data.local.DonaturEntity
import com.example.data.local.InfaqEntryDao
import com.example.data.local.InfaqEntryEntity
import com.example.data.local.KkDao
import com.example.data.local.KkEntity
import com.example.data.local.PemasukanLainDao
import com.example.data.local.PemasukanLainEntity
import com.example.data.local.PengeluaranDao
import com.example.data.local.PengeluaranEntity
import com.example.data.local.STATUS_PENGELUARAN_MENUNGGU
import com.example.data.local.SetoranDao
import com.example.data.local.SetoranEntity
import com.example.data.remote.COLLECTOR_SEKRETARIS_ID
import com.example.data.remote.COLLECTOR_SEKRETARIS_NAME
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf

class SekretarisRepository(
    infaqEntryDao: InfaqEntryDao,
    private val donaturDao: DonaturDao,
    private val setoranDao: SetoranDao,
    private val pemasukanLainDao: PemasukanLainDao,
    private val pengeluaranDao: PengeluaranDao,
    kkDao: KkDao? = null
) {
    val kkList: Flow<List<KkEntity>> = kkDao?.observeAllKk() ?: flowOf(emptyList())
    val infaqEntries: Flow<List<InfaqEntryEntity>> = infaqEntryDao.observeAllEntries()
    val donaturEntries: Flow<List<DonaturEntity>> = donaturDao.observeAllDonatur()
    val setoranHistory: Flow<List<SetoranEntity>> = setoranDao.observeAllSetoran()
    val pemasukanLainEntries: Flow<List<PemasukanLainEntity>> = pemasukanLainDao.observeAllPemasukanLain()
    val pengeluaranEntries: Flow<List<PengeluaranEntity>> = pengeluaranDao.observeAllPengeluaran()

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
                petugasId = COLLECTOR_SEKRETARIS_ID,
                petugasNama = COLLECTOR_SEKRETARIS_NAME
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
                petugasId = COLLECTOR_SEKRETARIS_ID,
                petugasNama = COLLECTOR_SEKRETARIS_NAME,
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

    suspend fun addPemasukanLain(
        tanggalMillis: Long,
        sumber: String,
        jumlah: Long,
        keterangan: String
    ): Result<String> {
        return pemasukanLainDao.insertPemasukanLain(
            PemasukanLainEntity(
                tanggalMillis = tanggalMillis,
                sumber = sumber.trim(),
                jumlah = jumlah,
                keterangan = keterangan.trim()
            )
        )
    }

    suspend fun updatePemasukanLain(
        existing: PemasukanLainEntity,
        tanggalMillis: Long,
        sumber: String,
        jumlah: Long,
        keterangan: String
    ): Result<Unit> {
        return pemasukanLainDao.updatePemasukanLain(
            existing.copy(
                tanggalMillis = tanggalMillis,
                sumber = sumber.trim(),
                jumlah = jumlah,
                keterangan = keterangan.trim()
            )
        )
    }

    suspend fun deletePemasukanLain(id: String): Result<Unit> {
        return pemasukanLainDao.deletePemasukanLainById(id)
    }

    suspend fun addPengeluaran(
        tanggalMillis: Long,
        kategori: String,
        uraian: String,
        penerima: String,
        jumlah: Long,
        keterangan: String
    ): Result<String> {
        return pengeluaranDao.insertPengeluaran(
            PengeluaranEntity(
                tanggalMillis = tanggalMillis,
                kategori = kategori.trim(),
                uraian = uraian.trim(),
                penerima = penerima.trim(),
                jumlah = jumlah,
                keterangan = keterangan.trim()
            )
        )
    }

    suspend fun updatePengeluaran(
        existing: PengeluaranEntity,
        tanggalMillis: Long,
        kategori: String,
        uraian: String,
        penerima: String,
        jumlah: Long,
        keterangan: String
    ): Result<Unit> {
        return pengeluaranDao.updatePengeluaran(
            existing.copy(
                tanggalMillis = tanggalMillis,
                kategori = kategori.trim(),
                uraian = uraian.trim(),
                penerima = penerima.trim(),
                jumlah = jumlah,
                keterangan = keterangan.trim(),
                statusPersetujuan = STATUS_PENGELUARAN_MENUNGGU,
                disetujuiAtMillis = null,
                catatanKetua = ""
            )
        )
    }

    suspend fun deletePengeluaran(id: String): Result<Unit> {
        return pengeluaranDao.deletePengeluaranById(id)
    }
}
