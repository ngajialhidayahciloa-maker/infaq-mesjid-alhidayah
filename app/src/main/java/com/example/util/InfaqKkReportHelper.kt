package com.example.util

import com.example.data.local.InfaqEntryEntity
import com.example.data.local.KkEntity
import com.example.data.remote.MasjidWorkspace
import java.util.Calendar

enum class KkIuranStatusFilter {
    SEMUA,
    SUDAH_SETOR,
    BELUM_SETOR
}

data class KkIuranTransactionRow(
    val entryId: String,
    val tanggalMillis: Long,
    val tanggalText: String,
    val keteranganPeriode: String,
    val jumlahMinggu: Int,
    val jumlahSetor: Long,
    val petugasNama: String
)

data class KkIuranSummaryRow(
    val nomorUrut: Int,
    val kkKey: String,
    val namaKk: String,
    val rt: String,
    val petugasNama: String,
    val jumlahTransaksi: Int,
    val totalMinggu: Int,
    val totalIuran: Long,
    val terakhirSetorMillis: Long?,
    val ringkasanPeriode: String,
    val transaksiList: List<KkIuranTransactionRow>,
    val suggestedFileName: String
)

data class SekretarisIuranKkReport(
    val profile: BkuReportProfile,
    val periodLabel: String,
    val filterDescription: String,
    val generatedAtMillis: Long,
    val totalKkDalamLaporan: Int,
    val totalKkSudahBayar: Int,
    val totalKkBelumBayar: Int,
    val totalTransaksi: Int,
    val totalMingguTercatat: Int,
    val totalIuranMasuk: Long,
    val availableRtList: List<String>,
    val rows: List<KkIuranSummaryRow>,
    val suggestedFileName: String
)

private fun sanitizeFileToken(raw: String): String {
    val cleaned = raw.trim().replace(Regex("[^A-Za-z0-9]+"), "_").trim('_')
    return cleaned.ifBlank { "Warga" }.take(32)
}

private fun sortRtComparator(): Comparator<String> = compareBy(
    { it.trim().toIntOrNull() ?: Int.MAX_VALUE },
    { it.trim().lowercase() }
)

fun buildSekretarisIuranKkReport(
    filter: LpjPeriodFilter,
    selectedMonth: Int,
    selectedYear: Int,
    kkList: List<KkEntity>,
    infaqEntries: List<InfaqEntryEntity>,
    profile: BkuReportProfile = BkuReportProfile(),
    selectedRt: String? = null,
    statusFilter: KkIuranStatusFilter = KkIuranStatusFilter.SEMUA,
    searchQuery: String = "",
    nowMillis: Long = System.currentTimeMillis(),
    workspace: MasjidWorkspace? = null
): SekretarisIuranKkReport {
    val nowCal = Calendar.getInstance().apply { timeInMillis = nowMillis }
    val targetMonth: Int?
    val targetYear: Int?
    val periodLabel: String
    val fileSuffix: String

    when (filter) {
        LpjPeriodFilter.SEMUA -> {
            targetMonth = null
            targetYear = null
            periodLabel = "Semua Periode (Kumulatif)"
            fileSuffix = "Semua_Periode"
        }
        LpjPeriodFilter.BULAN_INI -> {
            targetMonth = nowCal.get(Calendar.MONTH) + 1
            targetYear = nowCal.get(Calendar.YEAR)
            val mName = monthName(targetMonth)
            periodLabel = "$mName $targetYear"
            fileSuffix = "${mName}_$targetYear"
        }
        LpjPeriodFilter.PILIH_BULAN -> {
            targetMonth = selectedMonth
            targetYear = selectedYear
            val mName = monthName(selectedMonth)
            periodLabel = "$mName $selectedYear"
            fileSuffix = "${mName}_$selectedYear"
        }
    }

    val startOfPeriodMillis: Long?
    val endOfPeriodMillis: Long?
    if (targetMonth != null && targetYear != null) {
        val startCal = Calendar.getInstance().apply {
            set(Calendar.YEAR, targetYear)
            set(Calendar.MONTH, targetMonth - 1)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        startOfPeriodMillis = startCal.timeInMillis
        val endCal = (startCal.clone() as Calendar).apply {
            add(Calendar.MONTH, 1)
        }
        endOfPeriodMillis = endCal.timeInMillis
    } else {
        startOfPeriodMillis = null
        endOfPeriodMillis = null
    }

    fun isInPeriod(millis: Long): Boolean {
        if (startOfPeriodMillis == null || endOfPeriodMillis == null) return true
        return millis >= startOfPeriodMillis && millis < endOfPeriodMillis
    }

    data class MutableKkBucket(
        val key: String,
        var namaKk: String,
        var rt: String,
        var petugasNama: String,
        val entries: MutableList<InfaqEntryEntity> = mutableListOf()
    )

    val buckets = LinkedHashMap<String, MutableKkBucket>()
    val kkById = HashMap<String, KkEntity>()

    kkList.forEach { kk ->
        val resolvedOfficer = workspace?.resolveOfficerName(kk.petugasId)
            ?: kk.petugasNama.ifBlank { "-" }
        val key = kk.id.ifBlank {
            "name:${kk.namaKk.trim().lowercase()}|rt:${kk.rt.trim().lowercase()}"
        }
        if (kk.id.isNotBlank()) {
            kkById[kk.id] = kk
        }
        buckets[key] = MutableKkBucket(
            key = key,
            namaKk = kk.namaKk.trim().ifBlank { "Tanpa Nama" },
            rt = kk.rt.trim().ifBlank { "-" },
            petugasNama = resolvedOfficer
        )
    }

    infaqEntries.filter { isInPeriod(it.createdAtMillis) }.forEach { entry ->
        val matchedKk = entry.kkId.takeIf { it.isNotBlank() }?.let { kkById[it] }
        val key = when {
            matchedKk != null && matchedKk.id.isNotBlank() -> matchedKk.id
            entry.kkId.isNotBlank() -> entry.kkId
            else -> "name:${entry.namaKk.trim().lowercase()}|rt:${entry.rt.trim().lowercase()}"
        }
        val bucket = buckets.getOrPut(key) {
            val resolvedOfficer = workspace?.resolveOfficerName(entry.petugasId)
                ?: entry.petugasNama.ifBlank { "-" }
            MutableKkBucket(
                key = key,
                namaKk = entry.namaKk.trim().ifBlank { "Tanpa Nama" },
                rt = entry.rt.trim().ifBlank { "-" },
                petugasNama = resolvedOfficer
            )
        }
        bucket.entries.add(entry)
    }

    val availableRtList = buckets.values
        .map { it.rt.trim() }
        .filter { it.isNotBlank() && it != "-" }
        .distinctBy { it.lowercase() }
        .sortedWith(sortRtComparator())

    val cleanSearch = searchQuery.trim()
    val cleanRtFilter = selectedRt?.trim()?.takeIf { it.isNotBlank() }

    val sortedBuckets = buckets.values
        .filter { bucket ->
            val matchesRt = cleanRtFilter == null || bucket.rt.equals(cleanRtFilter, ignoreCase = true)
            val matchesSearch = cleanSearch.isEmpty() ||
                bucket.namaKk.contains(cleanSearch, ignoreCase = true) ||
                bucket.rt.contains(cleanSearch, ignoreCase = true) ||
                bucket.petugasNama.contains(cleanSearch, ignoreCase = true)
            val hasPayment = bucket.entries.isNotEmpty()
            val matchesStatus = when (statusFilter) {
                KkIuranStatusFilter.SEMUA -> true
                KkIuranStatusFilter.SUDAH_SETOR -> hasPayment
                KkIuranStatusFilter.BELUM_SETOR -> !hasPayment
            }
            matchesRt && matchesSearch && matchesStatus
        }
        .sortedWith(
            compareBy<MutableKkBucket, String>(sortRtComparator()) { it.rt }
                .thenBy { it.namaKk.lowercase() }
        )

    val rows = sortedBuckets.mapIndexed { idx, bucket ->
        val sortedTx = bucket.entries
            .sortedWith(compareBy<InfaqEntryEntity> { it.createdAtMillis }.thenBy { it.id })
            .map { tx ->
                val officer = workspace?.resolveOfficerName(tx.petugasId)
                    ?: tx.petugasNama.ifBlank { bucket.petugasNama }
                val periodText = tx.keteranganPeriode.ifBlank {
                    "Minggu ke-${tx.mingguKe} ${monthName(tx.bulan)} ${tx.tahun}"
                }
                KkIuranTransactionRow(
                    entryId = tx.id,
                    tanggalMillis = tx.createdAtMillis,
                    tanggalText = formatTanggalPendek(tx.createdAtMillis),
                    keteranganPeriode = periodText,
                    jumlahMinggu = tx.jumlahMinggu,
                    jumlahSetor = tx.jumlahSetor,
                    petugasNama = officer
                )
            }

        val totalIuran = sortedTx.sumOf { it.jumlahSetor }
        val totalMinggu = sortedTx.sumOf { it.jumlahMinggu }
        val terakhirSetor = sortedTx.maxOfOrNull { it.tanggalMillis }
        val ringkasanPeriode = if (sortedTx.isEmpty()) {
            "Belum ada setoran"
        } else {
            sortedTx.joinToString("; ") { "${it.tanggalText}: ${it.keteranganPeriode} (${formatRupiah(it.jumlahSetor)})" }
        }

        val kkFileName = "Rincian_Iuran_${sanitizeFileToken(bucket.namaKk)}_RT_${sanitizeFileToken(bucket.rt)}_$fileSuffix.pdf"
        KkIuranSummaryRow(
            nomorUrut = idx + 1,
            kkKey = bucket.key,
            namaKk = bucket.namaKk,
            rt = bucket.rt,
            petugasNama = bucket.petugasNama,
            jumlahTransaksi = sortedTx.size,
            totalMinggu = totalMinggu,
            totalIuran = totalIuran,
            terakhirSetorMillis = terakhirSetor,
            ringkasanPeriode = ringkasanPeriode,
            transaksiList = sortedTx,
            suggestedFileName = kkFileName
        )
    }

    val statusDesc = when (statusFilter) {
        KkIuranStatusFilter.SEMUA -> "Semua Status"
        KkIuranStatusFilter.SUDAH_SETOR -> "Sudah Setor"
        KkIuranStatusFilter.BELUM_SETOR -> "Belum Setor"
    }
    val rtDesc = cleanRtFilter?.let { "RT $it" } ?: "Semua RT"
    val filterDesc = buildString {
        append("$rtDesc • $statusDesc")
        if (cleanSearch.isNotEmpty()) append(" • Cari: \"$cleanSearch\"")
    }

    val rtSuffix = cleanRtFilter?.let { "_RT_${sanitizeFileToken(it)}" }.orEmpty()

    return SekretarisIuranKkReport(
        profile = profile,
        periodLabel = periodLabel,
        filterDescription = filterDesc,
        generatedAtMillis = nowMillis,
        totalKkDalamLaporan = rows.size,
        totalKkSudahBayar = rows.count { it.jumlahTransaksi > 0 },
        totalKkBelumBayar = rows.count { it.jumlahTransaksi == 0 },
        totalTransaksi = rows.sumOf { it.jumlahTransaksi },
        totalMingguTercatat = rows.sumOf { it.totalMinggu },
        totalIuranMasuk = rows.sumOf { it.totalIuran },
        availableRtList = availableRtList,
        rows = rows,
        suggestedFileName = "Rincian_Iuran_KK_$fileSuffix$rtSuffix.pdf"
    )
}
