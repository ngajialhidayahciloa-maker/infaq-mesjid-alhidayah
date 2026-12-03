package com.example.util

import com.example.data.local.DonaturEntity
import com.example.data.local.InfaqEntryEntity
import com.example.data.local.PemasukanLainEntity
import com.example.data.local.PengeluaranEntity
import com.example.data.local.STATUS_PENGELUARAN_DISETUJUI
import com.example.data.remote.DEFAULT_OFFICER_1_NAME
import com.example.data.remote.DEFAULT_OFFICER_2_NAME
import com.example.data.remote.MasjidWorkspace
import com.example.data.remote.OFFICER_2_ID
import com.example.data.remote.normalizeOfficerId
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class LpjPeriodFilter {
    SEMUA,
    BULAN_INI,
    PILIH_BULAN
}

data class BkuReportProfile(
    val namaMasjid: String = "Masjid Al-Hidayah Ciloa",
    val namaKegiatan: String = "Pembangunan Masjid",
    val kecamatan: String = "-",
    val kabupatenKota: String = "Bandung Barat",
    val provinsi: String = "Jawa Barat",
    val namaKetuaDkm: String = "",
    val namaBendahara: String = "",
    val namaSekretaris: String = ""
)

data class LpjCategoryBreakdown(
    val kategori: String,
    val noKode: String,
    val jumlahTransaksi: Int,
    val totalNominal: Long,
    val persen: Int
)

data class LpjExpenseRow(
    val nomorUrut: Int,
    val noKode: String,
    val noBukti: String,
    val tanggalMillis: Long,
    val kategori: String,
    val uraian: String,
    val penerima: String,
    val keterangan: String,
    val jumlah: Long,
    val kumulatifKeluar: Long
)

data class LpjCashMutationRow(
    val nomorUrut: Int,
    val noKode: String,
    val noBukti: String,
    val tanggalMillis: Long,
    val sumberAtauKategori: String,
    val uraian: String,
    val masuk: Long,
    val keluar: Long,
    val saldoBerjalan: Long
)

data class BkuLedgerRow(
    val nomorUrut: Int,
    val tanggalMillis: Long,
    val tanggalText: String,
    val noKode: String,
    val noBukti: String,
    val uraian: String,
    val penerimaanDebit: Long,
    val pengeluaranKredit: Long,
    val saldo: Long,
    val isSaldoAwal: Boolean = false
)

data class LpjKwitansiItem(
    val nomorBukti: String,
    val noKode: String,
    val isPemasukan: Boolean,
    val judulKwitansi: String,
    val tanggalMillis: Long,
    val pihakLabel: String,
    val pihakNama: String,
    val terbilang: String,
    val untukKeperluan: String,
    val jumlah: Long,
    val catatan: String,
    val suggestedFileName: String
)

data class SekretarisLpjReport(
    val profile: BkuReportProfile,
    val periodLabel: String,
    val suggestedFileName: String,
    val generatedAtMillis: Long,
    val saldoAwal: Long,
    val infaqKkCount: Int,
    val infaqKkTotal: Long,
    val donaturCount: Int,
    val donaturTotal: Long,
    val pemasukanLainCount: Int,
    val pemasukanLainTotal: Long,
    val totalPemasukanPeriode: Long,
    val totalDanaTersedia: Long,
    val totalPengeluaranPeriode: Long,
    val saldoAkhir: Long,
    val pengeluaranPerKategori: List<LpjCategoryBreakdown>,
    val pengeluaranRuntut: List<LpjExpenseRow>,
    val mutasiKasRuntut: List<LpjCashMutationRow>,
    val bkuRows: List<BkuLedgerRow>,
    val kwitansiList: List<LpjKwitansiItem>
)

private val idLocale: Locale = Locale.Builder()
    .setLanguage("id")
    .setRegion("ID")
    .build()

fun formatTanggalPendek(millis: Long): String {
    val sdf = SimpleDateFormat("dd/MM/yyyy", idLocale)
    return sdf.format(Date(millis))
}

fun formatTanggalCetakLpj(millis: Long): String {
    val sdf = SimpleDateFormat("dd MMMM yyyy", idLocale)
    return sdf.format(Date(millis))
}

fun formatTanggalHariBku(millis: Long): String {
    val sdf = SimpleDateFormat("EEEE, dd MMM yyyy", idLocale)
    return sdf.format(Date(millis))
}

fun formatTanggalTtdBku(millis: Long): String {
    val sdf = SimpleDateFormat("EEEE, dd MMMM yyyy", idLocale)
    return sdf.format(Date(millis))
}

fun kodeAkunPemasukan(sourceType: String): String = when (sourceType) {
    "Infaq KK" -> "1.1"
    "Donatur" -> "1.2"
    else -> "1.3"
}

fun kodeAkunPengeluaran(kategori: String): String = when (kategori) {
    "Material Bangunan" -> "2.1"
    "Upah Tukang" -> "2.2"
    "Konsumsi" -> "2.3"
    "Perlengkapan" -> "2.4"
    else -> "2.5"
}

fun terbilangRupiah(amount: Long): String {
    if (amount == 0L) return "Nol Rupiah"
    val absAmount = kotlin.math.abs(amount)
    val words = terbilangAngka(absAmount).trim().replace(Regex("\\s+"), " ")
    val prefix = if (amount < 0L) "Minus " else ""
    return "$prefix$words Rupiah"
}

private fun terbilangAngka(n: Long): String {
    val satuan = arrayOf(
        "",
        "Satu",
        "Dua",
        "Tiga",
        "Empat",
        "Lima",
        "Enam",
        "Tujuh",
        "Delapan",
        "Sembilan",
        "Sepuluh",
        "Sebelas"
    )
    return when {
        n < 12L -> satuan[n.toInt()]
        n < 20L -> "${terbilangAngka(n - 10L)} Belas"
        n < 100L -> "${terbilangAngka(n / 10L)} Puluh ${terbilangAngka(n % 10L)}".trim()
        n < 200L -> "Seratus ${terbilangAngka(n - 100L)}".trim()
        n < 1_000L -> "${terbilangAngka(n / 100L)} Ratus ${terbilangAngka(n % 100L)}".trim()
        n < 2_000L -> "Seribu ${terbilangAngka(n - 1_000L)}".trim()
        n < 1_000_000L -> "${terbilangAngka(n / 1_000L)} Ribu ${terbilangAngka(n % 1_000L)}".trim()
        n < 1_000_000_000L -> "${terbilangAngka(n / 1_000_000L)} Juta ${terbilangAngka(n % 1_000_000L)}".trim()
        n < 1_000_000_000_000L -> "${terbilangAngka(n / 1_000_000_000L)} Miliar ${terbilangAngka(n % 1_000_000_000L)}".trim()
        else -> "${terbilangAngka(n / 1_000_000_000_000L)} Triliun ${terbilangAngka(n % 1_000_000_000_000L)}".trim()
    }
}

fun buildSekretarisLpjReport(
    filter: LpjPeriodFilter,
    selectedMonth: Int,
    selectedYear: Int,
    infaqEntries: List<InfaqEntryEntity>,
    donaturEntries: List<DonaturEntity>,
    pemasukanLainEntries: List<PemasukanLainEntity>,
    pengeluaranEntries: List<PengeluaranEntity>,
    profile: BkuReportProfile = BkuReportProfile(),
    nowMillis: Long = System.currentTimeMillis(),
    workspace: MasjidWorkspace? = null
): SekretarisLpjReport {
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

    fun isBeforePeriod(millis: Long): Boolean {
        return startOfPeriodMillis != null && millis < startOfPeriodMillis
    }

    fun isInPeriod(millis: Long): Boolean {
        if (startOfPeriodMillis == null || endOfPeriodMillis == null) return true
        return millis >= startOfPeriodMillis && millis < endOfPeriodMillis
    }

    val approvedPengeluaranEntries = pengeluaranEntries.filter {
        it.statusPersetujuan == STATUS_PENGELUARAN_DISETUJUI
    }

    val incomeBefore = infaqEntries.filter { isBeforePeriod(it.createdAtMillis) }.sumOf { it.jumlahSetor } +
        donaturEntries.filter { isBeforePeriod(it.tanggalMillis) }.sumOf { it.jumlahDonasi } +
        pemasukanLainEntries.filter { isBeforePeriod(it.tanggalMillis) }.sumOf { it.jumlah }

    val expenseBefore = approvedPengeluaranEntries.filter { isBeforePeriod(it.tanggalMillis) }.sumOf { it.jumlah }
    val saldoAwal = incomeBefore - expenseBefore

    val infaqInPeriod = infaqEntries.filter { isInPeriod(it.createdAtMillis) }
    val donaturInPeriod = donaturEntries.filter { isInPeriod(it.tanggalMillis) }
    val lainInPeriod = pemasukanLainEntries.filter { isInPeriod(it.tanggalMillis) }
    val pengeluaranInPeriod = approvedPengeluaranEntries
        .filter { isInPeriod(it.tanggalMillis) }
        .sortedWith(compareBy<PengeluaranEntity> { it.tanggalMillis }.thenBy { it.createdAtMillis }.thenBy { it.id })

    val infaqTotal = infaqInPeriod.sumOf { it.jumlahSetor }
    val donaturTotal = donaturInPeriod.sumOf { it.jumlahDonasi }
    val lainTotal = lainInPeriod.sumOf { it.jumlah }
    val totalPemasukanPeriode = infaqTotal + donaturTotal + lainTotal
    val totalDanaTersedia = saldoAwal + totalPemasukanPeriode
    val totalPengeluaranPeriode = pengeluaranInPeriod.sumOf { it.jumlah }
    val saldoAkhir = totalDanaTersedia - totalPengeluaranPeriode

    val kategoriBreakdown = pengeluaranInPeriod
        .groupBy { it.kategori }
        .map { (kategori, items) ->
            val sum = items.sumOf { it.jumlah }
            val pct = if (totalPengeluaranPeriode <= 0L) {
                0
            } else {
                ((sum * 100L) / totalPengeluaranPeriode).toInt().coerceIn(0, 100)
            }
            LpjCategoryBreakdown(
                kategori = kategori,
                noKode = kodeAkunPengeluaran(kategori),
                jumlahTransaksi = items.size,
                totalNominal = sum,
                persen = pct
            )
        }
        .sortedByDescending { it.totalNominal }

    data class RawMutation(
        val timestamp: Long,
        val orderTieBreaker: Long,
        val orderTieBreakerId: String,
        val source: String,
        val noKode: String,
        val desc: String,
        val pihakNama: String,
        val untukKeperluan: String,
        val catatan: String,
        val masuk: Long,
        val keluar: Long,
        val expenseEntityId: String? = null
    )

    data class OfficerDayKey(
        val year: Int,
        val month: Int,
        val dayOfMonth: Int,
        val officerId: String
    )

    val rawMutations = buildList {
        infaqInPeriod
            .groupBy { entry ->
                val cal = Calendar.getInstance().apply { timeInMillis = entry.createdAtMillis }
                OfficerDayKey(
                    year = cal.get(Calendar.YEAR),
                    month = cal.get(Calendar.MONTH),
                    dayOfMonth = cal.get(Calendar.DAY_OF_MONTH),
                    officerId = normalizeOfficerId(entry.petugasId)
                )
            }
            .forEach { (key, dayEntries) ->
                val batchTimestamp = dayEntries.maxOf { it.createdAtMillis }
                val batchTotal = dayEntries.sumOf { it.jumlahSetor }
                val kkCount = dayEntries.size
                val officerName = workspace?.resolveOfficerName(key.officerId)
                    ?: dayEntries
                        .maxByOrNull { it.createdAtMillis }
                        ?.petugasNama
                        ?.takeIf { it.isNotBlank() }
                    ?: if (key.officerId == OFFICER_2_ID) {
                        DEFAULT_OFFICER_2_NAME
                    } else {
                        DEFAULT_OFFICER_1_NAME
                    }
                val tanggalPendek = formatTanggalPendek(batchTimestamp)
                add(
                    RawMutation(
                        timestamp = batchTimestamp,
                        orderTieBreaker = batchTimestamp,
                        orderTieBreakerId = "${key.year}_${key.month}_${key.dayOfMonth}_${key.officerId}",
                        source = "Infaq KK",
                        noKode = kodeAkunPemasukan("Infaq KK"),
                        desc = "Masuk Uang Infaq KK dari Petugas a.n. $officerName ($kkCount KK)",
                        pihakNama = "Petugas a.n. $officerName",
                        untukKeperluan = "Setoran Infaq Mingguan dari Petugas a.n. $officerName ($kkCount KK)",
                        catatan = "Rekap input $kkCount KK • $tanggalPendek",
                        masuk = batchTotal,
                        keluar = 0L
                    )
                )
            }
        donaturInPeriod.forEach { entry ->
            val detail = listOf(entry.namaDonatur, entry.asalAlamat, entry.keterangan)
                .filter { it.isNotBlank() }
                .joinToString(" • ")
            add(
                RawMutation(
                    timestamp = entry.tanggalMillis,
                    orderTieBreaker = entry.createdAtMillis,
                    orderTieBreakerId = entry.id,
                    source = "Donatur",
                    noKode = kodeAkunPemasukan("Donatur"),
                    desc = "Donatur: $detail",
                    pihakNama = if (entry.asalAlamat.isNotBlank()) {
                        "${entry.namaDonatur} (${entry.asalAlamat})"
                    } else {
                        entry.namaDonatur
                    },
                    untukKeperluan = entry.keterangan.ifBlank { "Sumbangan Donatur Pembangunan Masjid" },
                    catatan = entry.asalAlamat,
                    masuk = entry.jumlahDonasi,
                    keluar = 0L
                )
            )
        }
        lainInPeriod.forEach { entry ->
            val detail = listOf(entry.sumber, entry.keterangan)
                .filter { it.isNotBlank() }
                .joinToString(" • ")
            add(
                RawMutation(
                    timestamp = entry.tanggalMillis,
                    orderTieBreaker = entry.createdAtMillis,
                    orderTieBreakerId = entry.id,
                    source = "Masuk Lain",
                    noKode = kodeAkunPemasukan("Masuk Lain"),
                    desc = detail,
                    pihakNama = entry.sumber,
                    untukKeperluan = entry.keterangan.ifBlank { "Pemasukan Kas Pembangunan (${entry.sumber})" },
                    catatan = "",
                    masuk = entry.jumlah,
                    keluar = 0L
                )
            )
        }
        pengeluaranInPeriod.forEach { entry ->
            val detail = listOf(entry.uraian, entry.penerima, entry.keterangan)
                .filter { it.isNotBlank() }
                .joinToString(" • ")
            add(
                RawMutation(
                    timestamp = entry.tanggalMillis,
                    orderTieBreaker = entry.createdAtMillis,
                    orderTieBreakerId = entry.id,
                    source = entry.kategori,
                    noKode = kodeAkunPengeluaran(entry.kategori),
                    desc = detail,
                    pihakNama = entry.penerima.ifBlank { "Penerima / Toko Terkait" },
                    untukKeperluan = "[${entry.kategori}] ${entry.uraian}",
                    catatan = entry.keterangan,
                    masuk = 0L,
                    keluar = entry.jumlah,
                    expenseEntityId = entry.id
                )
            )
        }
    }.sortedWith(compareBy<RawMutation> { it.timestamp }.thenBy { it.orderTieBreaker }.thenBy { it.orderTieBreakerId })

    var bkmSeq = 0
    var bkkSeq = 0
    val assignedProofMap = HashMap<Int, String>(rawMutations.size)
    val expenseProofById = HashMap<String, String>()

    rawMutations.forEachIndexed { idx, mut ->
        val noBukti = if (mut.masuk > 0L) {
            bkmSeq += 1
            "BKM-${bkmSeq.toString().padStart(3, '0')}"
        } else {
            bkkSeq += 1
            "BKK-${bkkSeq.toString().padStart(3, '0')}"
        }
        assignedProofMap[idx] = noBukti
        mut.expenseEntityId?.let { id -> expenseProofById[id] = noBukti }
    }

    var runningExpense = 0L
    val pengeluaranRuntut = pengeluaranInPeriod.mapIndexed { idx, item ->
        runningExpense += item.jumlah
        LpjExpenseRow(
            nomorUrut = idx + 1,
            noKode = kodeAkunPengeluaran(item.kategori),
            noBukti = expenseProofById[item.id] ?: "BKK-${(idx + 1).toString().padStart(3, '0')}",
            tanggalMillis = item.tanggalMillis,
            kategori = item.kategori,
            uraian = item.uraian,
            penerima = item.penerima,
            keterangan = item.keterangan,
            jumlah = item.jumlah,
            kumulatifKeluar = runningExpense
        )
    }

    var runningBalance = saldoAwal
    val mutasiKasRuntut = rawMutations.mapIndexed { idx, mut ->
        runningBalance = runningBalance + mut.masuk - mut.keluar
        val noBukti = assignedProofMap[idx] ?: "-"
        LpjCashMutationRow(
            nomorUrut = idx + 1,
            noKode = mut.noKode,
            noBukti = noBukti,
            tanggalMillis = mut.timestamp,
            sumberAtauKategori = mut.source,
            uraian = mut.desc,
            masuk = mut.masuk,
            keluar = mut.keluar,
            saldoBerjalan = runningBalance
        )
    }

    // Saldo Awal timestamp: 1 hari sebelum periode dimulai (e.g. 31 Mar 2026 untuk April 2026)
    val saldoAwalTanggalMillis = if (startOfPeriodMillis != null) {
        startOfPeriodMillis - 1000L
    } else {
        rawMutations.firstOrNull()?.timestamp ?: nowMillis
    }

    val bkuRows = buildList {
        add(
            BkuLedgerRow(
                nomorUrut = 1,
                tanggalMillis = saldoAwalTanggalMillis,
                tanggalText = formatTanggalHariBku(saldoAwalTanggalMillis),
                noKode = "-",
                noBukti = "-",
                uraian = "Saldo Awal",
                penerimaanDebit = 0L,
                pengeluaranKredit = 0L,
                saldo = saldoAwal,
                isSaldoAwal = true
            )
        )
        mutasiKasRuntut.forEachIndexed { idx, mut ->
            add(
                BkuLedgerRow(
                    nomorUrut = idx + 2,
                    tanggalMillis = mut.tanggalMillis,
                    tanggalText = formatTanggalHariBku(mut.tanggalMillis),
                    noKode = mut.noKode,
                    noBukti = mut.noBukti,
                    uraian = mut.uraian,
                    penerimaanDebit = mut.masuk,
                    pengeluaranKredit = mut.keluar,
                    saldo = mut.saldoBerjalan,
                    isSaldoAwal = false
                )
            )
        }
    }

    val kwitansiList = rawMutations.mapIndexedNotNull { idx, mut ->
        if (mut.keluar <= 0L) return@mapIndexedNotNull null
        val noBukti = assignedProofMap[idx] ?: "BKK-${idx + 1}"
        val nominal = mut.keluar
        val fullPurpose = if (mut.catatan.isNotBlank()) {
            "${mut.untukKeperluan} (${mut.catatan}) • Disetujui Ketua Panitia"
        } else {
            "${mut.untukKeperluan} • Disetujui Ketua Panitia"
        }
        LpjKwitansiItem(
            nomorBukti = noBukti,
            noKode = mut.noKode,
            isPemasukan = false,
            judulKwitansi = "KWITANSI PENGELUARAN KAS (BKK)",
            tanggalMillis = mut.timestamp,
            pihakLabel = "Dibayarkan Kepada",
            pihakNama = mut.pihakNama,
            terbilang = terbilangRupiah(nominal),
            untukKeperluan = fullPurpose,
            jumlah = nominal,
            catatan = mut.catatan,
            suggestedFileName = "Kwitansi_${noBukti}_$fileSuffix.pdf"
        )
    }

    return SekretarisLpjReport(
        profile = profile,
        periodLabel = periodLabel,
        suggestedFileName = "BKU_LPJ_Al_Hidayah_$fileSuffix.pdf",
        generatedAtMillis = nowMillis,
        saldoAwal = saldoAwal,
        infaqKkCount = infaqInPeriod.size,
        infaqKkTotal = infaqTotal,
        donaturCount = donaturInPeriod.size,
        donaturTotal = donaturTotal,
        pemasukanLainCount = lainInPeriod.size,
        pemasukanLainTotal = lainTotal,
        totalPemasukanPeriode = totalPemasukanPeriode,
        totalDanaTersedia = totalDanaTersedia,
        totalPengeluaranPeriode = totalPengeluaranPeriode,
        saldoAkhir = saldoAkhir,
        pengeluaranPerKategori = kategoriBreakdown,
        pengeluaranRuntut = pengeluaranRuntut,
        mutasiKasRuntut = mutasiKasRuntut,
        bkuRows = bkuRows,
        kwitansiList = kwitansiList
    )
}
