package com.example.ui

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.SekretarisRepository
import com.example.data.local.DonaturEntity
import com.example.data.local.InfaqEntryEntity
import com.example.data.local.PemasukanLainEntity
import com.example.data.local.PengeluaranEntity
import com.example.data.local.STATUS_PENGELUARAN_DISETUJUI
import com.example.data.local.STATUS_PENGELUARAN_DITOLAK
import com.example.data.local.STATUS_PENGELUARAN_MENUNGGU
import com.example.data.local.SetoranEntity
import com.example.data.remote.ManagedPinTarget
import com.example.data.remote.MasjidWorkspace
import com.example.data.remote.MasjidWorkspaceRepository
import com.example.data.remote.extractFirestoreException
import com.example.data.remote.friendlyFirestoreMessage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class SekretarisMenuTab(@StringRes val labelRes: Int) {
    DASBOR(R.string.menu_sek_dasbor),
    PEMASUKAN(R.string.menu_sek_pemasukan),
    PENGELUARAN(R.string.menu_sek_pengeluaran),
    LPJ(R.string.menu_sek_lpj)
}

enum class PemasukanFilter(@StringRes val labelRes: Int) {
    SEMUA(R.string.sek_pemasukan_filter_all),
    INFAQ_KK(R.string.sek_pemasukan_filter_kk),
    DONATUR(R.string.sek_pemasukan_filter_donatur),
    PEMASUKAN_LAIN(R.string.sek_pemasukan_filter_lain),
    SETORAN_PETUGAS(R.string.sek_pemasukan_filter_setoran)
}

sealed interface PemasukanLedgerItem {
    val sortTimestamp: Long
    val uniqueKey: String

    data class InfaqKk(val entry: InfaqEntryEntity) : PemasukanLedgerItem {
        override val sortTimestamp: Long get() = entry.createdAtMillis
        override val uniqueKey: String get() = "kk_${entry.id}"
    }

    data class Donatur(val entry: DonaturEntity) : PemasukanLedgerItem {
        override val sortTimestamp: Long get() = entry.tanggalMillis
        override val uniqueKey: String get() = "donatur_${entry.id}"
    }

    data class PemasukanLain(val entry: PemasukanLainEntity) : PemasukanLedgerItem {
        override val sortTimestamp: Long get() = entry.tanggalMillis
        override val uniqueKey: String get() = "lain_${entry.id}"
    }

    data class SetoranPetugas(val entry: SetoranEntity) : PemasukanLedgerItem {
        override val sortTimestamp: Long get() = entry.tanggalMillis
        override val uniqueKey: String get() = "setoran_${entry.id}"
    }
}

data class KasActivityItem(
    val uniqueKey: String,
    val title: String,
    val subtitle: String,
    val categoryLabel: String,
    val amount: Long,
    val isIncome: Boolean,
    val timestampMillis: Long
)

data class SekretarisUiState(
    val infaqEntries: List<InfaqEntryEntity> = emptyList(),
    val donaturEntries: List<DonaturEntity> = emptyList(),
    val setoranHistory: List<SetoranEntity> = emptyList(),
    val pemasukanLainEntries: List<PemasukanLainEntity> = emptyList(),
    val pengeluaranEntries: List<PengeluaranEntity> = emptyList(),
    val jumlahInfaqKk: Long = 0L,
    val jumlahDonatur: Long = 0L,
    val jumlahPemasukanLain: Long = 0L,
    val totalSaldoMasuk: Long = 0L,
    val jumlahPengeluaran: Long = 0L,
    val pendingPengeluaranTotal: Long = 0L,
    val pendingPengeluaranCount: Int = 0,
    val rejectedPengeluaranCount: Int = 0,
    val sisaSaldo: Long = 0L,
    val sudahDisetorPetugas: Long = 0L,
    val belumDisetorPetugas: Long = 0L,
    val recentActivities: List<KasActivityItem> = emptyList()
)

data class SekretarisPinManagerUiState(
    val isOpen: Boolean = false,
    val selectedTarget: ManagedPinTarget = ManagedPinTarget.PETUGAS,
    val isSaving: Boolean = false,
    @StringRes val errorResId: Int? = null,
    val errorMessage: String? = null
)

class SekretarisViewModel(
    private val repository: SekretarisRepository,
    private val workspaceRepository: MasjidWorkspaceRepository? = null,
    private val masjidId: String = "",
    private val workspaceFlow: Flow<MasjidWorkspace?> = flowOf(null)
) : ViewModel() {

    private val _snackbarMessageRes = MutableStateFlow<Int?>(null)
    val snackbarMessageRes: StateFlow<Int?> = _snackbarMessageRes

    private val _pinSuccessMessage = MutableStateFlow<String?>(null)
    val pinSuccessMessage: StateFlow<String?> = _pinSuccessMessage.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage

    private val inFlightDeleteIds = mutableSetOf<String>()

    private val _pinManagerState = MutableStateFlow(SekretarisPinManagerUiState())
    val pinManagerState: StateFlow<SekretarisPinManagerUiState> = _pinManagerState.asStateFlow()

    val activeWorkspace: StateFlow<MasjidWorkspace?> = workspaceFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = null
    )

    val uiState: StateFlow<SekretarisUiState> = combine(
        repository.infaqEntries,
        repository.donaturEntries,
        repository.setoranHistory,
        repository.pemasukanLainEntries,
        repository.pengeluaranEntries
    ) { infaqEntries, donaturEntries, setoranHistory, pemasukanLainEntries, pengeluaranEntries ->
        val approvedPengeluaran = pengeluaranEntries.filter {
            it.statusPersetujuan == STATUS_PENGELUARAN_DISETUJUI
        }
        val pendingPengeluaran = pengeluaranEntries.filter {
            it.statusPersetujuan == STATUS_PENGELUARAN_MENUNGGU
        }
        val rejectedPengeluaranCount = pengeluaranEntries.count {
            it.statusPersetujuan == STATUS_PENGELUARAN_DITOLAK
        }

        val jumlahInfaqKk = infaqEntries.sumOf { it.jumlahSetor }
        val jumlahDonatur = donaturEntries.sumOf { it.jumlahDonasi }
        val jumlahPemasukanLain = pemasukanLainEntries.sumOf { it.jumlah }
        val totalSaldoMasuk = jumlahInfaqKk + jumlahDonatur + jumlahPemasukanLain
        val jumlahPengeluaran = approvedPengeluaran.sumOf { it.jumlah }
        val pendingPengeluaranTotal = pendingPengeluaran.sumOf { it.jumlah }
        val sisaSaldo = totalSaldoMasuk - jumlahPengeluaran
        val sudahDisetorPetugas = setoranHistory.sumOf { it.jumlahSetor }
        val belumDisetorPetugas = ((jumlahInfaqKk + jumlahDonatur) - sudahDisetorPetugas)
            .coerceAtLeast(0L)

        val recent = buildList {
            infaqEntries.forEach { entry ->
                add(
                    KasActivityItem(
                        uniqueKey = "in_kk_${entry.id}",
                        title = "${entry.namaKk} (RT ${entry.rt})",
                        subtitle = "${entry.keteranganPeriode} • Oleh ${entry.petugasNama}",
                        categoryLabel = "Infaq KK",
                        amount = entry.jumlahSetor,
                        isIncome = true,
                        timestampMillis = entry.createdAtMillis
                    )
                )
            }
            donaturEntries.forEach { entry ->
                add(
                    KasActivityItem(
                        uniqueKey = "in_don_${entry.id}",
                        title = entry.namaDonatur,
                        subtitle = listOf(
                            entry.keterangan.ifBlank { entry.asalAlamat },
                            "Oleh ${entry.petugasNama}"
                        ).filter { it.isNotBlank() }.joinToString(" • "),
                        categoryLabel = "Donatur",
                        amount = entry.jumlahDonasi,
                        isIncome = true,
                        timestampMillis = entry.tanggalMillis
                    )
                )
            }
            pemasukanLainEntries.forEach { entry ->
                add(
                    KasActivityItem(
                        uniqueKey = "in_lain_${entry.id}",
                        title = entry.sumber,
                        subtitle = entry.keterangan,
                        categoryLabel = "Pemasukan Lain",
                        amount = entry.jumlah,
                        isIncome = true,
                        timestampMillis = entry.tanggalMillis
                    )
                )
            }
            approvedPengeluaran.forEach { entry ->
                add(
                    KasActivityItem(
                        uniqueKey = "out_${entry.id}",
                        title = entry.uraian,
                        subtitle = entry.penerima.ifBlank { entry.keterangan },
                        categoryLabel = entry.kategori,
                        amount = entry.jumlah,
                        isIncome = false,
                        timestampMillis = entry.tanggalMillis
                    )
                )
            }
        }
            .sortedByDescending { it.timestampMillis }
            .take(5)

        SekretarisUiState(
            infaqEntries = infaqEntries,
            donaturEntries = donaturEntries,
            setoranHistory = setoranHistory,
            pemasukanLainEntries = pemasukanLainEntries,
            pengeluaranEntries = pengeluaranEntries,
            jumlahInfaqKk = jumlahInfaqKk,
            jumlahDonatur = jumlahDonatur,
            jumlahPemasukanLain = jumlahPemasukanLain,
            totalSaldoMasuk = totalSaldoMasuk,
            jumlahPengeluaran = jumlahPengeluaran,
            pendingPengeluaranTotal = pendingPengeluaranTotal,
            pendingPengeluaranCount = pendingPengeluaran.size,
            rejectedPengeluaranCount = rejectedPengeluaranCount,
            sisaSaldo = sisaSaldo,
            sudahDisetorPetugas = sudahDisetorPetugas,
            belumDisetorPetugas = belumDisetorPetugas,
            recentActivities = recent
        )
    }.catch { error ->
        val firestoreError = extractFirestoreException(error)
        if (firestoreError == null && error is CancellationException) throw error
        _errorMessage.value = friendlyFirestoreMessage(error, "Gagal menyinkronkan buku kas.")
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = SekretarisUiState()
    )

    fun addPemasukanLain(
        tanggalMillis: Long,
        sumber: String,
        jumlah: Long,
        keterangan: String,
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.addPemasukanLain(
                tanggalMillis = tanggalMillis,
                sumber = sumber,
                jumlah = jumlah,
                keterangan = keterangan
            ).onSuccess {
                _snackbarMessageRes.value = R.string.sek_pemasukan_saved_message
                onComplete()
            }.onFailure { error ->
                _errorMessage.value = friendlyFirestoreMessage(error, "Gagal menyimpan pemasukan lain.")
            }
        }
    }

    fun deletePemasukanLain(id: String) {
        if (id.isBlank() || !inFlightDeleteIds.add("lain_$id")) return
        viewModelScope.launch {
            try {
                repository.deletePemasukanLain(id)
                    .onSuccess { _snackbarMessageRes.value = R.string.delete_success_synced }
                    .onFailure { error ->
                        _errorMessage.value = friendlyFirestoreMessage(error, "Gagal menghapus pemasukan.")
                    }
            } finally {
                inFlightDeleteIds.remove("lain_$id")
            }
        }
    }

    fun addPengeluaran(
        tanggalMillis: Long,
        kategori: String,
        uraian: String,
        penerima: String,
        jumlah: Long,
        keterangan: String,
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.addPengeluaran(
                tanggalMillis = tanggalMillis,
                kategori = kategori,
                uraian = uraian,
                penerima = penerima,
                jumlah = jumlah,
                keterangan = keterangan
            ).onSuccess {
                _snackbarMessageRes.value = R.string.sek_pengeluaran_pending_saved_message
                onComplete()
            }.onFailure { error ->
                _errorMessage.value = friendlyFirestoreMessage(error, "Gagal mengajukan pengeluaran.")
            }
        }
    }

    fun deletePengeluaran(id: String) {
        if (id.isBlank() || !inFlightDeleteIds.add("out_$id")) return
        viewModelScope.launch {
            try {
                repository.deletePengeluaran(id)
                    .onSuccess { _snackbarMessageRes.value = R.string.delete_success_synced }
                    .onFailure { error ->
                        _errorMessage.value = friendlyFirestoreMessage(error, "Gagal menghapus pengeluaran.")
                    }
            } finally {
                inFlightDeleteIds.remove("out_$id")
            }
        }
    }

    fun showLpjSavedMessage() {
        _snackbarMessageRes.value = R.string.sek_lpj_saved_pdf_success
    }

    fun showKwitansiSavedMessage() {
        _snackbarMessageRes.value = R.string.sek_lpj_saved_kwitansi_success
    }

    fun showProfileSavedMessage() {
        _snackbarMessageRes.value = R.string.sek_profile_saved_msg
    }

    fun showLpjErrorMessage() {
        _snackbarMessageRes.value = R.string.sek_lpj_export_error
    }

    fun openPinManager(initialTarget: ManagedPinTarget = ManagedPinTarget.PETUGAS) {
        _pinManagerState.value = SekretarisPinManagerUiState(
            isOpen = true,
            selectedTarget = initialTarget
        )
    }

    fun selectPinTarget(target: ManagedPinTarget) {
        _pinManagerState.update {
            it.copy(selectedTarget = target, errorResId = null, errorMessage = null)
        }
    }

    fun dismissPinManager() {
        _pinManagerState.value = SekretarisPinManagerUiState(isOpen = false)
    }

    fun submitSyncedPinChange(
        target: ManagedPinTarget,
        currentSekretarisPin: String,
        newPin: String,
        confirmPin: String
    ) {
        if (newPin.length != 4 || !newPin.all(Char::isDigit)) {
            _pinManagerState.update {
                it.copy(errorResId = R.string.change_pin_error_length, errorMessage = null)
            }
            return
        }
        if (newPin != confirmPin) {
            _pinManagerState.update {
                it.copy(errorResId = R.string.change_pin_error_mismatch, errorMessage = null)
            }
            return
        }
        val repo = workspaceRepository
        if (repo == null || masjidId.isBlank()) {
            _pinManagerState.update {
                it.copy(errorMessage = "Ruang kerja masjid belum siap.")
            }
            return
        }

        viewModelScope.launch {
            _pinManagerState.update {
                it.copy(isSaving = true, errorResId = null, errorMessage = null)
            }
            val workspace = activeWorkspace.value ?: workspaceFlow.first()
            val expectedSekretarisPin = workspace?.resolvePin(ManagedPinTarget.SEKRETARIS)
                ?: ManagedPinTarget.SEKRETARIS.defaultPin
            if (currentSekretarisPin != expectedSekretarisPin) {
                _pinManagerState.update {
                    it.copy(
                        isSaving = false,
                        errorResId = R.string.sek_pin_auth_error
                    )
                }
                return@launch
            }

            repo.updateSyncedPin(masjidId = masjidId, target = target, newPin = newPin)
                .onSuccess {
                    _pinManagerState.value = SekretarisPinManagerUiState(isOpen = false)
                    _pinSuccessMessage.value =
                        "PIN ${target.label} diperbarui & tersinkron ke semua perangkat."
                }
                .onFailure { error ->
                    _pinManagerState.update {
                        it.copy(
                            isSaving = false,
                            errorMessage = friendlyFirestoreMessage(
                                error,
                                "Gagal menyinkronkan PIN baru."
                            )
                        )
                    }
                }
        }
    }

    fun clearSnackbar() {
        _snackbarMessageRes.value = null
    }

    fun clearPinSuccessMessage() {
        _pinSuccessMessage.value = null
    }

    fun clearErrorMessage() {
        _errorMessage.value = null
    }

    companion object {
        fun provideFactory(
            repository: SekretarisRepository,
            workspaceRepository: MasjidWorkspaceRepository? = null,
            masjidId: String = "",
            workspaceFlow: Flow<MasjidWorkspace?> = flowOf(null)
        ): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return SekretarisViewModel(
                        repository = repository,
                        workspaceRepository = workspaceRepository,
                        masjidId = masjidId,
                        workspaceFlow = workspaceFlow
                    ) as T
                }
            }
    }
}
