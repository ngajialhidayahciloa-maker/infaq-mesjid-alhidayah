package com.example.ui

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.BendaharaRepository
import com.example.data.local.AnggaranPosEntity
import com.example.data.local.DonaturEntity
import com.example.data.local.InfaqEntryEntity
import com.example.data.local.PemasukanLainEntity
import com.example.data.local.PengeluaranEntity
import com.example.data.local.STATUS_PENGELUARAN_DISETUJUI
import com.example.data.local.STATUS_PENGELUARAN_MENUNGGU
import com.example.data.local.SetoranEntity
import com.example.data.remote.COLLECTOR_BENDAHARA_ID
import com.example.data.remote.COLLECTOR_PENGURUS_ID
import com.example.data.remote.COLLECTOR_PENGURUS_NAME
import com.example.data.remote.COLLECTOR_SEKRETARIS_ID
import com.example.data.remote.COLLECTOR_SEKRETARIS_NAME
import com.example.data.remote.DonaturDepositStatus
import com.example.data.remote.MasjidWorkspace
import com.example.data.remote.OfficerCustodySummary
import com.example.data.remote.RoleCustodySummary
import com.example.data.remote.computeOfficerCustodySummaries
import com.example.data.remote.computeRoleDepositSummary
import com.example.data.remote.extractFirestoreException
import com.example.data.remote.friendlyFirestoreMessage
import com.example.data.remote.isOfficerCollectorId
import com.example.data.remote.normalizeDonaturCollectorId
import com.example.data.remote.resolveDonaturDepositStatusMap
import com.example.util.formatRupiah
import com.example.util.monthName
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.Calendar

enum class BendaharaMenuTab(@StringRes val labelRes: Int) {
    KAS_SETORAN(R.string.menu_ben_kas),
    ANGGARAN(R.string.menu_ben_anggaran),
    LAPORAN(R.string.menu_ben_laporan)
}

enum class SetoranVerifyFilter(@StringRes val labelRes: Int) {
    SEMUA(R.string.ben_kas_filter_all),
    MENUNGGU(R.string.ben_kas_filter_pending),
    TERVERIFIKASI(R.string.ben_kas_filter_verified)
}

enum class LaporanPeriodFilter(@StringRes val labelRes: Int) {
    SEMUA(R.string.ben_laporan_period_all),
    BULAN_INI(R.string.ben_laporan_period_this_month),
    PILIH_BULAN(R.string.ben_laporan_period_custom)
}

data class AnggaranProgressItem(
    val entity: AnggaranPosEntity,
    val realisasiKeluar: Long
) {
    val progressFraction: Float
        get() = if (entity.targetDana <= 0L) {
            0f
        } else {
            (realisasiKeluar.toFloat() / entity.targetDana.toFloat()).coerceIn(0f, 1f)
        }

    val progressPercent: Int
        get() = if (entity.targetDana <= 0L) {
            0
        } else {
            ((realisasiKeluar * 100L) / entity.targetDana).toInt().coerceAtLeast(0)
        }
}

data class BendaharaUiState(
    val infaqEntries: List<InfaqEntryEntity> = emptyList(),
    val donaturEntries: List<DonaturEntity> = emptyList(),
    val setoranHistory: List<SetoranEntity> = emptyList(),
    val pemasukanLainEntries: List<PemasukanLainEntity> = emptyList(),
    val pengeluaranEntries: List<PengeluaranEntity> = emptyList(),
    val anggaranList: List<AnggaranProgressItem> = emptyList(),
    val totalInfaqKk: Long = 0L,
    val totalDonatur: Long = 0L,
    val totalPemasukanLain: Long = 0L,
    val totalDanaTerkumpul: Long = 0L,
    val totalPengeluaran: Long = 0L,
    val pendingPengeluaranTotal: Long = 0L,
    val pendingPengeluaranCount: Int = 0,
    val sisaSaldo: Long = 0L,
    val sudahDisetorPetugas: Long = 0L,
    val menungguVerifikasi: Long = 0L,
    val sudahTerverifikasi: Long = 0L,
    val diTanganPetugas: Long = 0L,
    val diTanganSekretaris: Long = 0L,
    val diTanganPengurus: Long = 0L,
    val kasTerverifikasiDiBendahara: Long = 0L,
    val totalTargetAnggaran: Long = 0L,
    val officerCustodySummaries: List<OfficerCustodySummary> = emptyList(),
    val roleCustodySummaries: List<RoleCustodySummary> = emptyList(),
    val donaturDepositStatuses: Map<String, DonaturDepositStatus> = emptyMap()
) {
    val persenDanaTerhadapTarget: Int
        get() = if (totalTargetAnggaran <= 0L) {
            0
        } else {
            ((totalDanaTerkumpul * 100L) / totalTargetAnggaran).toInt().coerceAtLeast(0)
        }

    val progressFractionTerhadapTarget: Float
        get() = if (totalTargetAnggaran <= 0L) {
            0f
        } else {
            (totalDanaTerkumpul.toFloat() / totalTargetAnggaran.toFloat()).coerceIn(0f, 1f)
        }

    val sisaKebutuhanDana: Long
        get() = (totalTargetAnggaran - totalDanaTerkumpul).coerceAtLeast(0L)
}

data class LaporanPeriodSummary(
    val periodLabel: String,
    val totalInfaqKk: Long,
    val countInfaqKk: Int,
    val totalDonatur: Long,
    val countDonatur: Int,
    val totalPemasukanLain: Long,
    val countPemasukanLain: Int,
    val totalPemasukan: Long,
    val pengeluaranPerKategori: List<Pair<String, Long>>,
    val totalPengeluaran: Long,
    val saldoBersihPeriode: Long,
    val totalSetoranTerverifikasi: Long
)

class BendaharaViewModel(
    private val repository: BendaharaRepository,
    workspaceFlow: Flow<MasjidWorkspace?> = flowOf(null)
) : ViewModel() {

    private val _snackbarMessageRes = MutableStateFlow<Int?>(null)
    val snackbarMessageRes: StateFlow<Int?> = _snackbarMessageRes

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage

    private val inFlightDeleteIds = mutableSetOf<String>()

    private val rawSources = combine(
        repository.infaqEntries,
        repository.donaturEntries,
        repository.setoranHistory,
        repository.pemasukanLainEntries,
        repository.pengeluaranEntries
    ) { infaqEntries, donaturEntries, setoranHistory, pemasukanLainEntries, pengeluaranEntries ->
        RawFinancialBundle(
            infaqEntries = infaqEntries,
            donaturEntries = donaturEntries,
            setoranHistory = setoranHistory,
            pemasukanLainEntries = pemasukanLainEntries,
            pengeluaranEntries = pengeluaranEntries
        )
    }

    val uiState: StateFlow<BendaharaUiState> = combine(
        rawSources,
        repository.anggaranPosList,
        workspaceFlow
    ) { bundle, anggaranEntities, workspace ->
        val approvedPengeluaran = bundle.pengeluaranEntries.filter {
            it.statusPersetujuan == STATUS_PENGELUARAN_DISETUJUI
        }
        val pendingPengeluaran = bundle.pengeluaranEntries.filter {
            it.statusPersetujuan == STATUS_PENGELUARAN_MENUNGGU
        }

        val totalInfaqKk = bundle.infaqEntries.sumOf { it.jumlahSetor }
        val totalDonatur = bundle.donaturEntries.sumOf { it.jumlahDonasi }
        val totalPemasukanLain = bundle.pemasukanLainEntries.sumOf { it.jumlah }
        val totalDanaTerkumpul = totalInfaqKk + totalDonatur + totalPemasukanLain
        val totalPengeluaran = approvedPengeluaran.sumOf { it.jumlah }
        val pendingPengeluaranTotal = pendingPengeluaran.sumOf { it.jumlah }
        val sisaSaldo = totalDanaTerkumpul - totalPengeluaran

        val officerDonaturTotal = bundle.donaturEntries
            .filter { isOfficerCollectorId(it.petugasId) }
            .sumOf { it.jumlahDonasi }
        val bendaharaDirectDonaturTotal = bundle.donaturEntries
            .filter { normalizeDonaturCollectorId(it.petugasId) == COLLECTOR_BENDAHARA_ID }
            .sumOf { it.jumlahDonasi }
        val officerSetoranTotal = bundle.setoranHistory
            .filter { isOfficerCollectorId(it.petugasId) }
            .sumOf { it.jumlahSetor }
        val sudahDisetorPetugas = bundle.setoranHistory.sumOf { it.jumlahSetor }
        val sudahTerverifikasi = bundle.setoranHistory
            .filter { it.verifiedByBendahara }
            .sumOf { it.jumlahSetor }
        val menungguVerifikasi = (sudahDisetorPetugas - sudahTerverifikasi).coerceAtLeast(0L)
        val diTanganPetugas = ((totalInfaqKk + officerDonaturTotal) - officerSetoranTotal).coerceAtLeast(0L)

        val sekretarisCustody = computeRoleDepositSummary(
            collectorId = COLLECTOR_SEKRETARIS_ID,
            collectorName = COLLECTOR_SEKRETARIS_NAME,
            donaturEntries = bundle.donaturEntries,
            setoranHistory = bundle.setoranHistory
        )
        val pengurusCustody = computeRoleDepositSummary(
            collectorId = COLLECTOR_PENGURUS_ID,
            collectorName = COLLECTOR_PENGURUS_NAME,
            donaturEntries = bundle.donaturEntries,
            setoranHistory = bundle.setoranHistory
        )
        val diTanganSekretaris = sekretarisCustody.kasDiTangan
        val diTanganPengurus = pengurusCustody.kasDiTangan
        val kasTerverifikasiDiBendahara = sudahTerverifikasi + totalPemasukanLain + bendaharaDirectDonaturTotal

        val pengeluaranByKategori = approvedPengeluaran
            .groupBy { it.kategori }
            .mapValues { (_, list) -> list.sumOf { it.jumlah } }

        val anggaranProgress = anggaranEntities.map { pos ->
            val realisasi = if (pos.kategoriTerkait.equals("Semua", ignoreCase = true)) {
                totalPengeluaran
            } else {
                pengeluaranByKategori[pos.kategoriTerkait] ?: 0L
            }
            AnggaranProgressItem(entity = pos, realisasiKeluar = realisasi)
        }

        val officerSummaries = computeOfficerCustodySummaries(
            workspace = workspace,
            infaqEntries = bundle.infaqEntries,
            donaturEntries = bundle.donaturEntries,
            setoranHistory = bundle.setoranHistory
        )
        val donaturStatuses = resolveDonaturDepositStatusMap(
            infaqEntries = bundle.infaqEntries,
            donaturEntries = bundle.donaturEntries,
            setoranHistory = bundle.setoranHistory
        )

        BendaharaUiState(
            infaqEntries = bundle.infaqEntries,
            donaturEntries = bundle.donaturEntries,
            setoranHistory = bundle.setoranHistory,
            pemasukanLainEntries = bundle.pemasukanLainEntries,
            pengeluaranEntries = bundle.pengeluaranEntries,
            anggaranList = anggaranProgress,
            totalInfaqKk = totalInfaqKk,
            totalDonatur = totalDonatur,
            totalPemasukanLain = totalPemasukanLain,
            totalDanaTerkumpul = totalDanaTerkumpul,
            totalPengeluaran = totalPengeluaran,
            pendingPengeluaranTotal = pendingPengeluaranTotal,
            pendingPengeluaranCount = pendingPengeluaran.size,
            sisaSaldo = sisaSaldo,
            sudahDisetorPetugas = sudahDisetorPetugas,
            menungguVerifikasi = menungguVerifikasi,
            sudahTerverifikasi = sudahTerverifikasi,
            diTanganPetugas = diTanganPetugas,
            diTanganSekretaris = diTanganSekretaris,
            diTanganPengurus = diTanganPengurus,
            kasTerverifikasiDiBendahara = kasTerverifikasiDiBendahara,
            totalTargetAnggaran = anggaranEntities.sumOf { it.targetDana },
            officerCustodySummaries = officerSummaries,
            roleCustodySummaries = listOf(sekretarisCustody, pengurusCustody),
            donaturDepositStatuses = donaturStatuses
        )
    }.catch { error ->
        val firestoreError = extractFirestoreException(error)
        if (firestoreError == null && error is CancellationException) throw error
        _errorMessage.value = friendlyFirestoreMessage(error, "Gagal menyinkronkan data bendahara.")
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = BendaharaUiState()
    )

    fun addDonatur(
        tanggalMillis: Long,
        namaDonatur: String,
        asalAlamat: String,
        jumlahDonasi: Long,
        keterangan: String,
        onError: (String) -> Unit = {},
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.addDonatur(
                tanggalMillis = tanggalMillis,
                namaDonatur = namaDonatur,
                asalAlamat = asalAlamat,
                jumlahDonasi = jumlahDonasi,
                keterangan = keterangan
            ).onSuccess {
                _snackbarMessageRes.value = R.string.donatur_saved_message
                onComplete()
            }.onFailure { error ->
                val friendly = friendlyFirestoreMessage(error, "Gagal menyimpan data donatur.")
                _errorMessage.value = friendly
                onError(friendly)
            }
        }
    }

    fun deleteDonatur(id: String) {
        if (id.isBlank() || !inFlightDeleteIds.add("donatur_$id")) return
        viewModelScope.launch {
            try {
                repository.deleteDonatur(id)
                    .onSuccess { _snackbarMessageRes.value = R.string.delete_success_synced }
                    .onFailure { error ->
                        _errorMessage.value = friendlyFirestoreMessage(error, "Gagal menghapus data donatur.")
                    }
            } finally {
                inFlightDeleteIds.remove("donatur_$id")
            }
        }
    }

    fun updateDonatur(
        existing: DonaturEntity,
        tanggalMillis: Long,
        namaDonatur: String,
        asalAlamat: String,
        jumlahDonasi: Long,
        keterangan: String,
        onError: (String) -> Unit = {},
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.updateDonatur(
                existing = existing,
                tanggalMillis = tanggalMillis,
                namaDonatur = namaDonatur,
                asalAlamat = asalAlamat,
                jumlahDonasi = jumlahDonasi,
                keterangan = keterangan
            ).onSuccess {
                _snackbarMessageRes.value = R.string.edit_success_synced
                onComplete()
            }.onFailure { error ->
                val friendly = friendlyFirestoreMessage(error, "Gagal memperbarui data donatur.")
                _errorMessage.value = friendly
                onError(friendly)
            }
        }
    }

    fun verifySetoran(setoranId: String, verified: Boolean, catatan: String) {
        viewModelScope.launch {
            repository.verifySetoran(setoranId = setoranId, verified = verified, catatan = catatan)
                .onSuccess {
                    _snackbarMessageRes.value = if (verified) {
                        R.string.ben_kas_verified_snackbar
                    } else {
                        R.string.ben_kas_unverified_snackbar
                    }
                }
                .onFailure { error ->
                    _errorMessage.value = friendlyFirestoreMessage(error, "Gagal memperbarui verifikasi setoran.")
                }
        }
    }

    fun addAnggaranPos(
        namaPos: String,
        kategoriTerkait: String,
        targetDana: Long,
        catatan: String,
        onError: (String) -> Unit = {},
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.addAnggaranPos(
                namaPos = namaPos,
                kategoriTerkait = kategoriTerkait,
                targetDana = targetDana,
                catatan = catatan
            ).onSuccess {
                _snackbarMessageRes.value = R.string.ben_anggaran_saved_message
                onComplete()
            }.onFailure { error ->
                val friendly = friendlyFirestoreMessage(error, "Gagal menyimpan pos anggaran.")
                _errorMessage.value = friendly
                onError(friendly)
            }
        }
    }

    fun updateAnggaranPos(
        existing: AnggaranPosEntity,
        namaPos: String,
        kategoriTerkait: String,
        targetDana: Long,
        catatan: String,
        onError: (String) -> Unit = {},
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.updateAnggaranPos(
                existing = existing,
                namaPos = namaPos,
                kategoriTerkait = kategoriTerkait,
                targetDana = targetDana,
                catatan = catatan
            ).onSuccess {
                _snackbarMessageRes.value = R.string.edit_success_synced
                onComplete()
            }.onFailure { error ->
                val friendly = friendlyFirestoreMessage(error, "Gagal memperbarui pos anggaran.")
                _errorMessage.value = friendly
                onError(friendly)
            }
        }
    }

    fun deleteAnggaranPos(id: String) {
        if (id.isBlank() || !inFlightDeleteIds.add("anggaran_$id")) return
        viewModelScope.launch {
            try {
                repository.deleteAnggaranPos(id)
                    .onSuccess { _snackbarMessageRes.value = R.string.delete_success_synced }
                    .onFailure { error ->
                        _errorMessage.value = friendlyFirestoreMessage(error, "Gagal menghapus pos anggaran.")
                    }
            } finally {
                inFlightDeleteIds.remove("anggaran_$id")
            }
        }
    }

    fun showCopiedSnackbar() {
        _snackbarMessageRes.value = R.string.ben_laporan_copied_snackbar
    }

    fun clearSnackbar() {
        _snackbarMessageRes.value = null
    }

    fun clearErrorMessage() {
        _errorMessage.value = null
    }

    private data class RawFinancialBundle(
        val infaqEntries: List<InfaqEntryEntity>,
        val donaturEntries: List<DonaturEntity>,
        val setoranHistory: List<SetoranEntity>,
        val pemasukanLainEntries: List<PemasukanLainEntity>,
        val pengeluaranEntries: List<PengeluaranEntity>
    )

    companion object {
        fun provideFactory(
            repository: BendaharaRepository,
            workspaceFlow: Flow<MasjidWorkspace?> = flowOf(null)
        ): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return BendaharaViewModel(repository, workspaceFlow) as T
                }
            }
    }
}

fun buildLaporanPeriodSummary(
    state: BendaharaUiState,
    filter: LaporanPeriodFilter,
    selectedMonth: Int,
    selectedYear: Int
): LaporanPeriodSummary {
    val now = Calendar.getInstance()
    val targetMonth: Int?
    val targetYear: Int?
    val periodLabel: String

    when (filter) {
        LaporanPeriodFilter.SEMUA -> {
            targetMonth = null
            targetYear = null
            periodLabel = "Semua Periode"
        }
        LaporanPeriodFilter.BULAN_INI -> {
            targetMonth = now.get(Calendar.MONTH) + 1
            targetYear = now.get(Calendar.YEAR)
            periodLabel = "${monthName(targetMonth)} $targetYear"
        }
        LaporanPeriodFilter.PILIH_BULAN -> {
            targetMonth = selectedMonth
            targetYear = selectedYear
            periodLabel = "${monthName(selectedMonth)} $selectedYear"
        }
    }

    fun matchesTimestamp(millis: Long): Boolean {
        if (targetMonth == null || targetYear == null) return true
        val cal = Calendar.getInstance().apply { timeInMillis = millis }
        return (cal.get(Calendar.MONTH) + 1) == targetMonth && cal.get(Calendar.YEAR) == targetYear
    }

    val filteredInfaq = state.infaqEntries.filter { matchesTimestamp(it.createdAtMillis) }
    val filteredDonatur = state.donaturEntries.filter { matchesTimestamp(it.tanggalMillis) }
    val filteredLain = state.pemasukanLainEntries.filter { matchesTimestamp(it.tanggalMillis) }
    val filteredPengeluaran = state.pengeluaranEntries.filter {
        it.statusPersetujuan == STATUS_PENGELUARAN_DISETUJUI && matchesTimestamp(it.tanggalMillis)
    }
    val filteredSetoranVerified = state.setoranHistory.filter {
        it.verifiedByBendahara && matchesTimestamp(it.tanggalMillis)
    }

    val totalInfaq = filteredInfaq.sumOf { it.jumlahSetor }
    val totalDonatur = filteredDonatur.sumOf { it.jumlahDonasi }
    val totalLain = filteredLain.sumOf { it.jumlah }
    val totalMasuk = totalInfaq + totalDonatur + totalLain

    val perKategori = filteredPengeluaran
        .groupBy { it.kategori }
        .map { (kat, list) -> kat to list.sumOf { it.jumlah } }
        .sortedByDescending { it.second }
    val totalKeluar = filteredPengeluaran.sumOf { it.jumlah }

    return LaporanPeriodSummary(
        periodLabel = periodLabel,
        totalInfaqKk = totalInfaq,
        countInfaqKk = filteredInfaq.size,
        totalDonatur = totalDonatur,
        countDonatur = filteredDonatur.size,
        totalPemasukanLain = totalLain,
        countPemasukanLain = filteredLain.size,
        totalPemasukan = totalMasuk,
        pengeluaranPerKategori = perKategori,
        totalPengeluaran = totalKeluar,
        saldoBersihPeriode = totalMasuk - totalKeluar,
        totalSetoranTerverifikasi = filteredSetoranVerified.sumOf { it.jumlahSetor }
    )
}

fun formatLaporanWhatsAppText(
    summary: LaporanPeriodSummary,
    state: BendaharaUiState
): String {
    return buildString {
        appendLine("*LAPORAN KAS PEMBANGUNAN*")
        appendLine("*Masjid Al-Hidayah Ciloa*")
        appendLine("Periode: ${summary.periodLabel}")
        appendLine("--------------------------------")
        appendLine("*PEMASUKAN:*")
        appendLine("• Infaq KK (${summary.countInfaqKk}x): ${formatRupiah(summary.totalInfaqKk)}")
        appendLine("• Donatur (${summary.countDonatur}x): ${formatRupiah(summary.totalDonatur)}")
        appendLine("• Pemasukan Lain (${summary.countPemasukanLain}x): ${formatRupiah(summary.totalPemasukanLain)}")
        appendLine("*Total Pemasukan: ${formatRupiah(summary.totalPemasukan)}*")
        appendLine()
        appendLine("*PENGELUARAN:*")
        if (summary.pengeluaranPerKategori.isEmpty()) {
            appendLine("• Belum ada pengeluaran")
        } else {
            summary.pengeluaranPerKategori.forEach { (kategori, nominal) ->
                appendLine("• $kategori: ${formatRupiah(nominal)}")
            }
        }
        appendLine("*Total Pengeluaran: ${formatRupiah(summary.totalPengeluaran)}*")
        appendLine("--------------------------------")
        appendLine("*Saldo Bersih Periode: ${formatRupiah(summary.saldoBersihPeriode)}*")
        appendLine("Total Saldo Terkumpul (Keseluruhan): ${formatRupiah(state.totalDanaTerkumpul)}")
        appendLine("Sisa Saldo Pembangunan Saat Ini: ${formatRupiah(state.sisaSaldo)}")
        if (state.diTanganPetugas > 0L) {
            appendLine("Catatan: Dana di tangan petugas ${formatRupiah(state.diTanganPetugas)}")
        }
        if (state.diTanganSekretaris > 0L) {
            appendLine("Catatan: Titipan donatur di Sekretaris ${formatRupiah(state.diTanganSekretaris)}")
        }
        if (state.diTanganPengurus > 0L) {
            appendLine("Catatan: Titipan donatur di Pengurus ${formatRupiah(state.diTanganPengurus)}")
        }
    }.trim()
}
