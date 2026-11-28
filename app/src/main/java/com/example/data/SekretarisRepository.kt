package com.example.data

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
import kotlinx.coroutines.flow.Flow

class SekretarisRepository(
    infaqEntryDao: InfaqEntryDao,
    donaturDao: DonaturDao,
    setoranDao: SetoranDao,
    private val pemasukanLainDao: PemasukanLainDao,
    private val pengeluaranDao: PengeluaranDao
) {
    val infaqEntries: Flow<List<InfaqEntryEntity>> = infaqEntryDao.observeAllEntries()
    val donaturEntries: Flow<List<DonaturEntity>> = donaturDao.observeAllDonatur()
    val setoranHistory: Flow<List<SetoranEntity>> = setoranDao.observeAllSetoran()
    val pemasukanLainEntries: Flow<List<PemasukanLainEntity>> = pemasukanLainDao.observeAllPemasukanLain()
    val pengeluaranEntries: Flow<List<PengeluaranEntity>> = pengeluaranDao.observeAllPengeluaran()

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

    suspend fun deletePengeluaran(id: String): Result<Unit> {
        return pengeluaranDao.deletePengeluaranById(id)
    }
}
