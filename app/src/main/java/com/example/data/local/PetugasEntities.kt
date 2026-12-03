package com.example.data.local

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class KkEntity(
    @DocumentId val id: String = "",
    val namaKk: String = "",
    val rt: String = "",
    val petugasId: String = "petugas_1",
    val petugasNama: String = "Petugas 1",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @get:Exclude
    val createdAtMillis: Long
        get() = createdAt?.toDate()?.time ?: 0L
}

@Keep
@IgnoreExtraProperties
data class InfaqEntryEntity(
    @DocumentId val id: String = "",
    val kkId: String = "",
    val namaKk: String = "",
    val rt: String = "",
    val mingguKe: Int = 1,
    val bulan: Int = 1,
    val tahun: Int = 2025,
    val jumlahMinggu: Int = 1,
    val keteranganPeriode: String = "",
    val jumlahSetor: Long = 0L,
    val petugasId: String = "petugas_1",
    val petugasNama: String = "Petugas 1",
    val recordedAtMillis: Long = System.currentTimeMillis(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @get:Exclude
    val createdAtMillis: Long
        get() = if (recordedAtMillis > 0L) recordedAtMillis else (createdAt?.toDate()?.time ?: 0L)
}

@Keep
@IgnoreExtraProperties
data class InfaqWeekSlotEntity(
    @DocumentId val id: String = "",
    val entryId: String = "",
    val kkId: String = "",
    val tahun: Int = 2025,
    val bulan: Int = 1,
    val mingguKe: Int = 1,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DonaturEntity(
    @DocumentId val id: String = "",
    val tanggalMillis: Long = 0L,
    val namaDonatur: String = "",
    val asalAlamat: String = "",
    val jumlahDonasi: Long = 0L,
    val keterangan: String = "",
    val petugasId: String = "petugas_1",
    val petugasNama: String = "Petugas 1",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @get:Exclude
    val createdAtMillis: Long
        get() = createdAt?.toDate()?.time ?: tanggalMillis
}

@Keep
@IgnoreExtraProperties
data class SetoranEntity(
    @DocumentId val id: String = "",
    val tanggalMillis: Long = 0L,
    val penerimaSetor: String = "",
    val jumlahSetor: Long = 0L,
    val petugasId: String = "petugas_1",
    val petugasNama: String = "Petugas 1",
    val tandaTanganPenyetor: String = "",
    val tandaTanganPenerima: String = "",
    val verifiedByBendahara: Boolean = false,
    val verifiedAtMillis: Long? = null,
    val catatanBendahara: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @get:Exclude
    val createdAtMillis: Long
        get() = createdAt?.toDate()?.time ?: tanggalMillis
}

@Keep
@IgnoreExtraProperties
data class PemasukanLainEntity(
    @DocumentId val id: String = "",
    val tanggalMillis: Long = 0L,
    val sumber: String = "",
    val jumlah: Long = 0L,
    val keterangan: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @get:Exclude
    val createdAtMillis: Long
        get() = createdAt?.toDate()?.time ?: tanggalMillis
}

const val STATUS_PENGELUARAN_MENUNGGU = "MENUNGGU"
const val STATUS_PENGELUARAN_DISETUJUI = "DISETUJUI"
const val STATUS_PENGELUARAN_DITOLAK = "DITOLAK"

@Keep
@IgnoreExtraProperties
data class PengeluaranEntity(
    @DocumentId val id: String = "",
    val tanggalMillis: Long = 0L,
    val kategori: String = "",
    val uraian: String = "",
    val penerima: String = "",
    val jumlah: Long = 0L,
    val keterangan: String = "",
    val statusPersetujuan: String = STATUS_PENGELUARAN_MENUNGGU,
    val disetujuiAtMillis: Long? = null,
    val catatanKetua: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @get:Exclude
    val createdAtMillis: Long
        get() = createdAt?.toDate()?.time ?: tanggalMillis
}

@Keep
@IgnoreExtraProperties
data class AnggaranPosEntity(
    @DocumentId val id: String = "",
    val namaPos: String = "",
    val kategoriTerkait: String = "",
    val targetDana: Long = 0L,
    val catatan: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @get:Exclude
    val createdAtMillis: Long
        get() = createdAt?.toDate()?.time ?: 0L
}
