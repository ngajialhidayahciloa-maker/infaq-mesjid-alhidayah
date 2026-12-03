package com.example.ui

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.PengurusRepository
import com.example.data.PinPreferencesRepository
import com.example.data.local.AnggaranPosEntity
import com.example.data.local.DonaturEntity
import com.example.data.local.InfaqEntryEntity
import com.example.data.local.InfaqWeekSlotEntity
import com.example.data.local.KkEntity
import com.example.data.local.PemasukanLainEntity
import com.example.data.local.PengeluaranEntity
import com.example.data.local.STATUS_PENGELUARAN_DISETUJUI
import com.example.data.local.STATUS_PENGELUARAN_DITOLAK
import com.example.data.local.STATUS_PENGELUARAN_MENUNGGU
import com.example.data.local.SetoranEntity
import com.example.data.remote.COLLECTOR_BENDAHARA_ID
import com.example.data.remote.COLLECTOR_PENGURUS_ID
import com.example.data.remote.COLLECTOR_PENGURUS_NAME
import com.example.data.remote.COLLECTOR_SEKRETARIS_ID
import com.example.data.remote.COLLECTOR_SEKRETARIS_NAME
import com.example.data.remote.DEFAULT_SYNCED_KETUA_PIN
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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Calendar

enum class PengurusMenuTab(@StringRes val labelRes: Int) {
    RINGKASAN(R.string.menu_peng_ringkasan),
    RIWAYAT(R.string.menu_peng_riwayat),
    PERSETUJUAN(R.string.menu_peng_persetujuan)
}

enum class PengurusHistoryFilter(@StringRes val labelRes: Int) {
    SEMUA(R.string.peng_riwayat_filter_all),
    INFAQ_KK(R.string.peng_riwayat_filter_kk),
    DONATUR(R.string.peng_riwayat_filter_donatur),
    PEMASUKAN_LAIN(R.string.peng_riwayat_filter_lain),
    PENGELUARAN(R.string.peng_riwayat_filter_pengeluaran),
    SETORAN_PETUGAS(R.string.peng_riwayat_filter_setoran)
}

enum class KetuaApprovalFilter(@StringRes val labelRes: Int) {
    MENUNGGU(R.string.sek_pengeluaran_filter_pending),
    DISETUJUI(R.string.sek_pengeluaran_filter_approved),
    DITOLAK(R.string.sek_pengeluaran_filter_rejected),
    SEMUA(R.string.sek_pengeluaran_filter_all)
}

data class KetuaApprovalPinState(
    val isUnlocked: Boolean = false,
    val enteredPin: String = "",
    @StringRes val errorResId: Int? = null,
    val isVerifying: Boolean = false,
    val isUsingDefaultPin: Boolean = true
)

data class PengurusTimelineItem(
    val uniqueKey: String,
    val filterCategory: PengurusHistoryFilter,
    val title: String,
    val subtitle: String,
    val badgeLabel: String,
    val amount: Long,
    val isIncome: Boolean,
    val isNeutralSetoran: Boolean = false,
    val timestampMillis: Long,
    val editDonaturEntity: DonaturEntity? = null,
    val deleteDonaturId: String? = null,
    val donaturDepositStatus: DonaturDepositStatus? = null,
    val setoranEntity: SetoranEntity? = null,
    val editSetoranEntity: SetoranEntity? = null,
    val deleteSetoranId: String? = null
)

data class PengurusUiState(
    val currentMonth: Int = 1,
    val currentYear: Int = 2026,
    val totalKkTerdaftar: Int = 0,
    val kkSudahBayarBulanIni: Int = 0,
    val totalInfaqKk: Long = 0L,
    val countInfaqKk: Int = 0,
    val totalDonatur: Long = 0L,
    val countDonatur: Int = 0,
    val totalPemasukanLain: Long = 0L,
    val countPemasukanLain: Int = 0,
    val totalDanaTerkumpul: Long = 0L,
    val totalPengeluaran: Long = 0L,
    val countPengeluaran: Int = 0,
    val pendingPengeluaranTotal: Long = 0L,
    val pendingPengeluaranCount: Int = 0,
    val approvedPengeluaranCount: Int = 0,
    val rejectedPengeluaranCount: Int = 0,
    val pengeluaranEntries: List<PengeluaranEntity> = emptyList(),
    val sisaSaldo: Long = 0L,
    val diTanganPetugas: Long = 0L,
    val diTanganSekretaris: Long = 0L,
    val diTanganPengurus: Long = 0L,
    val menungguVerifikasiBendahara: Long = 0L,
    val sudahSahDiBendahara: Long = 0L,
    val kasTerverifikasiDiBendahara: Long = 0L,
    val totalTargetAnggaran: Long = 0L,
    val jumlahPosAnggaran: Int = 0,
    val officerCustodySummaries: List<OfficerCustodySummary> = emptyList(),
    val sekretarisCustody: RoleCustodySummary = RoleCustodySummary(
        collectorId = COLLECTOR_SEKRETARIS_ID,
        collectorName = COLLECTOR_SEKRETARIS_NAME,
        totalTerkumpul = 0L,
        totalDisetor = 0L,
        totalTerverifikasi = 0L,
        menungguVerifikasi = 0L,
        kasDiTangan = 0L
    ),
    val pengurusCustody: RoleCustodySummary = RoleCustodySummary(
        collectorId = COLLECTOR_PENGURUS_ID,
        collectorName = COLLECTOR_PENGURUS_NAME,
        totalTerkumpul = 0L,
        totalDisetor = 0L,
        totalTerverifikasi = 0L,
        menungguVerifikasi = 0L,
        kasDiTangan = 0L
    ),
    val timelineItems: List<PengurusTimelineItem> = emptyList()
) {
    val partisipasiBulanIniFraction: Float
        get() = if (totalKkTerdaftar <= 0) 0f
        else (kkSudahBayarBulanIni.toFloat() / totalKkTerdaftar.toFloat()).coerceIn(0f, 1f)

    val partisipasiBulanIniPersen: Int
        get() = if (totalKkTerdaftar <= 0) 0
        else ((kkSudahBayarBulanIni * 100) / totalKkTerdaftar).coerceIn(0, 100)

    val progresAnggaranFraction: Float
        get() = if (totalTargetAnggaran <= 0L) 0f
        else (totalDanaTerkumpul.toFloat() / totalTargetAnggaran.toFloat()).coerceIn(0f, 1f)

    val progresAnggaranPersen: Int
        get() = if (totalTargetAnggaran <= 0L) 0
        else ((totalDanaTerkumpul * 100L) / totalTargetAnggaran).toInt().coerceAtLeast(0)
}

class PengurusViewModel(
    private val repository: PengurusRepository,
    private val pinRepository: PinPreferencesRepository,
    private val workspaceFlow: Flow<MasjidWorkspace?> = flowOf(null)
) : ViewModel() {

    private val _ketuaPinState = MutableStateFlow(KetuaApprovalPinState())
    val ketuaPinState: StateFlow<KetuaApprovalPinState> = _ketuaPinState

    private val _snackbarMessageRes = MutableStateFlow<Int?>(null)
    val snackbarMessageRes: StateFlow<Int?> = _snackbarMessageRes

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage

    private val inFlightDeleteIds = mutableSetOf<String>()

    init {
        viewModelScope.launch {
            workspaceFlow.collect { workspace ->
                val isDefault = workspace?.let {
                    it.resolveKetuaApprovalPin() == DEFAULT_SYNCED_KETUA_PIN
                } ?: true
                _ketuaPinState.update { it.copy(isUsingDefaultPin = isDefault) }
            }
        }
    }

    private val primaryBundle = combine(
        repository.kkList,
        repository.infaqEntries,
        repository.paidWeekSlots,
        repository.donaturEntries
    ) { kkList, infaqEntries, paidWeekSlots, donaturEntries ->
        PrimaryBundle(kkList, infaqEntries, paidWeekSlots, donaturEntries)
    }

    private val secondaryBundle = combine(
        repository.setoranHistory,
        repository.pemasukanLainEntries,
        repository.pengeluaranEntries,
        repository.anggaranPosList
    ) { setoranHistory, pemasukanLainEntries, pengeluaranEntries, anggaranPosList ->
        SecondaryBundle(setoranHistory, pemasukanLainEntries, pengeluaranEntries, anggaranPosList)
    }

    val uiState: StateFlow<PengurusUiState> = combine(
        primaryBundle,
        secondaryBundle,
        workspaceFlow
    ) { primary, secondary, workspace ->
        val cal = Calendar.getInstance()
        val currentMonth = cal.get(Calendar.MONTH) + 1
        val currentYear = cal.get(Calendar.YEAR)

        buildPengurusUiState(
            currentMonth = currentMonth,
            currentYear = currentYear,
            kkList = primary.kkList,
            infaqEntries = primary.infaqEntries,
            paidWeekSlots = primary.paidWeekSlots,
            donaturEntries = primary.donaturEntries,
            setoranHistory = secondary.setoranHistory,
            pemasukanLainEntries = secondary.pemasukanLainEntries,
            pengeluaranEntries = secondary.pengeluaranEntries,
            anggaranPosList = secondary.anggaranPosList,
            workspace = workspace
        )
    }.catch { error ->
        val firestoreError = extractFirestoreException(error)
        if (firestoreError == null && error is CancellationException) throw error
        _errorMessage.value = friendlyFirestoreMessage(error, "Gagal menyinkronkan data pengurus.")
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = PengurusUiState()
    )

    fun onKetuaPinDigit(digit: String) {
        val current = _ketuaPinState.value
        if (current.isVerifying || current.enteredPin.length >= 4) return
        val updatedPin = current.enteredPin + digit
        _ketuaPinState.value = current.copy(enteredPin = updatedPin, errorResId = null)

        if (updatedPin.length == 4) {
            verifyKetuaPin(updatedPin)
        }
    }

    fun onKetuaPinBackspace() {
        val current = _ketuaPinState.value
        if (current.isVerifying || current.enteredPin.isEmpty()) return
        _ketuaPinState.value = current.copy(
            enteredPin = current.enteredPin.dropLast(1),
            errorResId = null
        )
    }

    fun onKetuaPinClear() {
        val current = _ketuaPinState.value
        if (current.isVerifying) return
        _ketuaPinState.value = current.copy(enteredPin = "", errorResId = null)
    }

    fun lockKetuaApproval() {
        _ketuaPinState.update {
            KetuaApprovalPinState(
                isUnlocked = false,
                isUsingDefaultPin = it.isUsingDefaultPin
            )
        }
    }

    private fun verifyKetuaPin(pin: String) {
        viewModelScope.launch {
            _ketuaPinState.update { it.copy(isVerifying = true) }
            val workspace = workspaceFlow.first()
            val isValid = if (workspace != null) {
                workspace.resolveKetuaApprovalPin() == pin
            } else {
                pinRepository.verifyKetuaApprovalPin(pin)
            }
            if (isValid) {
                _ketuaPinState.update {
                    KetuaApprovalPinState(
                        isUnlocked = true,
                        isUsingDefaultPin = it.isUsingDefaultPin
                    )
                }
            } else {
                _ketuaPinState.update {
                    KetuaApprovalPinState(
                        isUnlocked = false,
                        enteredPin = "",
                        errorResId = R.string.peng_ketua_pin_error,
                        isVerifying = false,
                        isUsingDefaultPin = it.isUsingDefaultPin
                    )
                }
            }
        }
    }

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

    fun addSetoran(
        tanggalMillis: Long,
        penerimaSetor: String,
        jumlahSetor: Long,
        tandaTanganPenyetor: String,
        tandaTanganPenerima: String,
        onError: (String) -> Unit = {},
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.addSetoran(
                tanggalMillis = tanggalMillis,
                penerimaSetor = penerimaSetor,
                jumlahSetor = jumlahSetor,
                tandaTanganPenyetor = tandaTanganPenyetor,
                tandaTanganPenerima = tandaTanganPenerima
            ).onSuccess {
                _snackbarMessageRes.value = R.string.setoran_saved_message
                onComplete()
            }.onFailure { error ->
                val friendly = friendlyFirestoreMessage(error, "Gagal menyimpan bukti setoran.")
                _errorMessage.value = friendly
                onError(friendly)
            }
        }
    }

    fun updateSetoran(
        existing: SetoranEntity,
        tanggalMillis: Long,
        penerimaSetor: String,
        jumlahSetor: Long,
        tandaTanganPenyetor: String,
        tandaTanganPenerima: String,
        onError: (String) -> Unit = {},
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.updateSetoran(
                existing = existing,
                tanggalMillis = tanggalMillis,
                penerimaSetor = penerimaSetor,
                jumlahSetor = jumlahSetor,
                tandaTanganPenyetor = tandaTanganPenyetor,
                tandaTanganPenerima = tandaTanganPenerima
            ).onSuccess {
                _snackbarMessageRes.value = R.string.edit_success_synced
                onComplete()
            }.onFailure { error ->
                val friendly = friendlyFirestoreMessage(error, "Gagal memperbarui bukti setoran.")
                _errorMessage.value = friendly
                onError(friendly)
            }
        }
    }

    fun deleteSetoran(id: String) {
        if (id.isBlank() || !inFlightDeleteIds.add("setoran_$id")) return
        viewModelScope.launch {
            try {
                repository.deleteSetoran(id)
                    .onSuccess { _snackbarMessageRes.value = R.string.delete_success_synced }
                    .onFailure { error ->
                        _errorMessage.value = friendlyFirestoreMessage(error, "Gagal menghapus data setoran.")
                    }
            } finally {
                inFlightDeleteIds.remove("setoran_$id")
            }
        }
    }

    fun approvePengeluaran(id: String, catatan: String) {
        viewModelScope.launch {
            repository.approvePengeluaran(id = id, catatan = catatan)
                .onSuccess { _snackbarMessageRes.value = R.string.peng_ketua_approved_msg }
                .onFailure { error ->
                    _errorMessage.value = friendlyFirestoreMessage(error, "Gagal menyetujui pengeluaran.")
                }
        }
    }

    fun rejectPengeluaran(id: String, catatan: String) {
        viewModelScope.launch {
            repository.rejectPengeluaran(id = id, catatan = catatan)
                .onSuccess { _snackbarMessageRes.value = R.string.peng_ketua_rejected_msg }
                .onFailure { error ->
                    _errorMessage.value = friendlyFirestoreMessage(error, "Gagal menolak pengeluaran.")
                }
        }
    }

    fun resetPengeluaranToPending(id: String) {
        viewModelScope.launch {
            repository.resetPengeluaranToPending(id = id)
                .onSuccess { _snackbarMessageRes.value = R.string.peng_ketua_reset_msg }
                .onFailure { error ->
                    _errorMessage.value = friendlyFirestoreMessage(error, "Gagal mereset status persetujuan.")
                }
        }
    }

    fun clearSnackbar() {
        _snackbarMessageRes.value = null
    }

    fun clearErrorMessage() {
        _errorMessage.value = null
    }

    private data class PrimaryBundle(
        val kkList: List<KkEntity>,
        val infaqEntries: List<InfaqEntryEntity>,
        val paidWeekSlots: List<InfaqWeekSlotEntity>,
        val donaturEntries: List<DonaturEntity>
    )

    private data class SecondaryBundle(
        val setoranHistory: List<SetoranEntity>,
        val pemasukanLainEntries: List<PemasukanLainEntity>,
        val pengeluaranEntries: List<PengeluaranEntity>,
        val anggaranPosList: List<AnggaranPosEntity>
    )

    companion object {
        fun provideFactory(
            repository: PengurusRepository,
            pinRepository: PinPreferencesRepository,
            workspaceFlow: Flow<MasjidWorkspace?> = flowOf(null)
        ): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return PengurusViewModel(repository, pinRepository, workspaceFlow) as T
                }
            }
    }
}

fun buildPengurusUiState(
    currentMonth: Int,
    currentYear: Int,
    kkList: List<KkEntity>,
    infaqEntries: List<InfaqEntryEntity>,
    paidWeekSlots: List<InfaqWeekSlotEntity>,
    donaturEntries: List<DonaturEntity>,
    setoranHistory: List<SetoranEntity>,
    pemasukanLainEntries: List<PemasukanLainEntity>,
    pengeluaranEntries: List<PengeluaranEntity>,
    anggaranPosList: List<AnggaranPosEntity>,
    workspace: MasjidWorkspace? = null
): PengurusUiState {
    val approvedPengeluaran = pengeluaranEntries.filter {
        it.statusPersetujuan == STATUS_PENGELUARAN_DISETUJUI
    }
    val pendingPengeluaran = pengeluaranEntries.filter {
        it.statusPersetujuan == STATUS_PENGELUARAN_MENUNGGU
    }
    val rejectedPengeluaranCount = pengeluaranEntries.count {
        it.statusPersetujuan == STATUS_PENGELUARAN_DITOLAK
    }

    val totalInfaqKk = infaqEntries.sumOf { it.jumlahSetor }
    val totalDonatur = donaturEntries.sumOf { it.jumlahDonasi }
    val totalPemasukanLain = pemasukanLainEntries.sumOf { it.jumlah }
    val totalDanaTerkumpul = totalInfaqKk + totalDonatur + totalPemasukanLain
    val totalPengeluaran = approvedPengeluaran.sumOf { it.jumlah }
    val pendingPengeluaranTotal = pendingPengeluaran.sumOf { it.jumlah }
    val sisaSaldo = totalDanaTerkumpul - totalPengeluaran

    val officerDonaturTotal = donaturEntries
        .filter { isOfficerCollectorId(it.petugasId) }
        .sumOf { it.jumlahDonasi }
    val bendaharaDirectDonaturTotal = donaturEntries
        .filter { normalizeDonaturCollectorId(it.petugasId) == COLLECTOR_BENDAHARA_ID }
        .sumOf { it.jumlahDonasi }
    val officerSetoranTotal = setoranHistory
        .filter { isOfficerCollectorId(it.petugasId) }
        .sumOf { it.jumlahSetor }
    val semuaSetoranTotal = setoranHistory.sumOf { it.jumlahSetor }
    val sudahSahDiBendahara = setoranHistory.filter { it.verifiedByBendahara }.sumOf { it.jumlahSetor }
    val menungguVerifikasi = (semuaSetoranTotal - sudahSahDiBendahara).coerceAtLeast(0L)
    val diTanganPetugas = ((totalInfaqKk + officerDonaturTotal) - officerSetoranTotal).coerceAtLeast(0L)

    val sekretarisCustody = computeRoleDepositSummary(
        collectorId = COLLECTOR_SEKRETARIS_ID,
        collectorName = COLLECTOR_SEKRETARIS_NAME,
        donaturEntries = donaturEntries,
        setoranHistory = setoranHistory
    )
    val pengurusCustody = computeRoleDepositSummary(
        collectorId = COLLECTOR_PENGURUS_ID,
        collectorName = COLLECTOR_PENGURUS_NAME,
        donaturEntries = donaturEntries,
        setoranHistory = setoranHistory
    )
    val diTanganSekretaris = sekretarisCustody.kasDiTangan
    val diTanganPengurus = pengurusCustody.kasDiTangan
    val kasTerverifikasi = sudahSahDiBendahara + totalPemasukanLain + bendaharaDirectDonaturTotal
    val donaturStatuses = resolveDonaturDepositStatusMap(
        infaqEntries = infaqEntries,
        donaturEntries = donaturEntries,
        setoranHistory = setoranHistory
    )

    val currentMonthSlotsByKk = paidWeekSlots
        .filter { it.tahun == currentYear && it.bulan == currentMonth }
        .groupBy { it.kkId }
        .mapValues { (_, slots) -> slots.map { it.mingguKe }.toSet() }

    val kkSudahBayarBulanIni = kkList.count { kk ->
        !currentMonthSlotsByKk[kk.id].isNullOrEmpty()
    }

    val timeline = buildList {
        infaqEntries.forEach { entry ->
            add(
                PengurusTimelineItem(
                    uniqueKey = "kk_${entry.id}",
                    filterCategory = PengurusHistoryFilter.INFAQ_KK,
                    title = "${entry.namaKk} (RT ${entry.rt})",
                    subtitle = "${entry.keteranganPeriode} • Oleh ${entry.petugasNama}",
                    badgeLabel = "Infaq KK",
                    amount = entry.jumlahSetor,
                    isIncome = true,
                    timestampMillis = entry.createdAtMillis
                )
            )
        }
        donaturEntries.forEach { entry ->
            add(
                PengurusTimelineItem(
                    uniqueKey = "don_${entry.id}",
                    filterCategory = PengurusHistoryFilter.DONATUR,
                    title = entry.namaDonatur,
                    subtitle = listOf(entry.asalAlamat, entry.keterangan, "Oleh ${entry.petugasNama}")
                        .filter { it.isNotBlank() }
                        .joinToString(" • "),
                    badgeLabel = "Donatur",
                    amount = entry.jumlahDonasi,
                    isIncome = true,
                    timestampMillis = entry.tanggalMillis,
                    editDonaturEntity = if (entry.petugasId == COLLECTOR_PENGURUS_ID) entry else null,
                    deleteDonaturId = if (entry.petugasId == COLLECTOR_PENGURUS_ID) entry.id else null,
                    donaturDepositStatus = donaturStatuses[entry.id]
                )
            )
        }
        pemasukanLainEntries.forEach { entry ->
            add(
                PengurusTimelineItem(
                    uniqueKey = "lain_${entry.id}",
                    filterCategory = PengurusHistoryFilter.PEMASUKAN_LAIN,
                    title = entry.sumber,
                    subtitle = entry.keterangan,
                    badgeLabel = "Pemasukan Lain",
                    amount = entry.jumlah,
                    isIncome = true,
                    timestampMillis = entry.tanggalMillis
                )
            )
        }
        pengeluaranEntries.forEach { entry ->
            val statusLabel = when (entry.statusPersetujuan) {
                STATUS_PENGELUARAN_DISETUJUI -> "Disetujui Ketua"
                STATUS_PENGELUARAN_DITOLAK -> "Ditolak Ketua"
                else -> "Menunggu ACC Ketua"
            }
            add(
                PengurusTimelineItem(
                    uniqueKey = "out_${entry.id}",
                    filterCategory = PengurusHistoryFilter.PENGELUARAN,
                    title = entry.uraian,
                    subtitle = listOf(statusLabel, entry.penerima, entry.keterangan)
                        .filter { it.isNotBlank() }
                        .joinToString(" • "),
                    badgeLabel = entry.kategori,
                    amount = entry.jumlah,
                    isIncome = false,
                    isNeutralSetoran = entry.statusPersetujuan != STATUS_PENGELUARAN_DISETUJUI,
                    timestampMillis = entry.tanggalMillis
                )
            )
        }
        setoranHistory.forEach { entry ->
            val verifText = if (entry.verifiedByBendahara) {
                "Sudah diverifikasi Bendahara"
            } else {
                "Menunggu verifikasi Bendahara"
            }
            val canMutatePengurusSetoran = entry.petugasId == COLLECTOR_PENGURUS_ID && !entry.verifiedByBendahara
            add(
                PengurusTimelineItem(
                    uniqueKey = "setor_${entry.id}",
                    filterCategory = PengurusHistoryFilter.SETORAN_PETUGAS,
                    title = "${entry.petugasNama} → ${entry.penerimaSetor}",
                    subtitle = verifText,
                    badgeLabel = "Setoran Kas",
                    amount = entry.jumlahSetor,
                    isIncome = false,
                    isNeutralSetoran = true,
                    timestampMillis = entry.tanggalMillis,
                    setoranEntity = entry,
                    editSetoranEntity = if (canMutatePengurusSetoran) entry else null,
                    deleteSetoranId = if (canMutatePengurusSetoran) entry.id else null
                )
            )
        }
    }.sortedByDescending { it.timestampMillis }

    val officerSummaries = computeOfficerCustodySummaries(
        workspace = workspace,
        infaqEntries = infaqEntries,
        donaturEntries = donaturEntries,
        setoranHistory = setoranHistory
    )

    return PengurusUiState(
        currentMonth = currentMonth,
        currentYear = currentYear,
        totalKkTerdaftar = kkList.size,
        kkSudahBayarBulanIni = kkSudahBayarBulanIni,
        totalInfaqKk = totalInfaqKk,
        countInfaqKk = infaqEntries.size,
        totalDonatur = totalDonatur,
        countDonatur = donaturEntries.size,
        totalPemasukanLain = totalPemasukanLain,
        countPemasukanLain = pemasukanLainEntries.size,
        totalDanaTerkumpul = totalDanaTerkumpul,
        totalPengeluaran = totalPengeluaran,
        countPengeluaran = approvedPengeluaran.size,
        pendingPengeluaranTotal = pendingPengeluaranTotal,
        pendingPengeluaranCount = pendingPengeluaran.size,
        approvedPengeluaranCount = approvedPengeluaran.size,
        rejectedPengeluaranCount = rejectedPengeluaranCount,
        pengeluaranEntries = pengeluaranEntries,
        sisaSaldo = sisaSaldo,
        diTanganPetugas = diTanganPetugas,
        diTanganSekretaris = diTanganSekretaris,
        diTanganPengurus = diTanganPengurus,
        menungguVerifikasiBendahara = menungguVerifikasi,
        sudahSahDiBendahara = sudahSahDiBendahara,
        kasTerverifikasiDiBendahara = kasTerverifikasi,
        totalTargetAnggaran = anggaranPosList.sumOf { it.targetDana },
        jumlahPosAnggaran = anggaranPosList.size,
        officerCustodySummaries = officerSummaries,
        sekretarisCustody = sekretarisCustody,
        pengurusCustody = pengurusCustody,
        timelineItems = timeline
    )
}
