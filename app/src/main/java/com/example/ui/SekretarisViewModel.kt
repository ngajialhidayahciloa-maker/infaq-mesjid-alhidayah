package com.example.ui

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.SekretarisRepository
import com.example.data.local.DonaturEntity
import com.example.data.local.InfaqEntryEntity
import com.example.data.local.KkEntity
import com.example.data.local.PemasukanLainEntity
import com.example.data.local.PengeluaranEntity
import com.example.data.local.STATUS_PENGELUARAN_DISETUJUI
import com.example.data.local.STATUS_PENGELUARAN_DITOLAK
import com.example.data.local.STATUS_PENGELUARAN_MENUNGGU
import com.example.data.local.SetoranEntity
import com.example.data.remote.COLLECTOR_PENGURUS_ID
import com.example.data.remote.COLLECTOR_PENGURUS_NAME
import com.example.data.remote.COLLECTOR_SEKRETARIS_ID
import com.example.data.remote.COLLECTOR_SEKRETARIS_NAME
import com.example.data.remote.DonaturDepositStatus
import com.example.data.remote.ManagedPinTarget
import com.example.data.remote.MasjidWorkspace
import com.example.data.remote.MasjidWorkspaceRepository
import com.example.data.remote.RoleCustodySummary
import com.example.data.remote.computeRoleDepositSummary
import com.example.data.remote.extractFirestoreException
import com.example.data.remote.friendlyFirestoreMessage
import com.example.data.remote.isOfficerCollectorId
import com.example.data.remote.resolveDonaturDepositStatusMap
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

enum class SekLpjSubView {
    BKU,
    LPJ,
    IURAN_KK,
    KWITANSI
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
    val kkList: List<KkEntity> = emptyList(),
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
    val sudahDisetorSemua: Long = 0L,
    val menungguVerifikasiSetoran: Long = 0L,
    val sudahTerverifikasiSetoran: Long = 0L,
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
    val donaturDepositStatuses: Map<String, DonaturDepositStatus> = emptyMap(),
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
        combine(
            repository.kkList,
            repository.infaqEntries,
            repository.donaturEntries
        ) { kkList, infaqEntries, donaturEntries ->
            Triple(kkList, infaqEntries, donaturEntries)
        },
        combine(
            repository.setoranHistory,
            repository.pemasukanLainEntries,
            repository.pengeluaranEntries
        ) { setoranHistory, pemasukanLainEntries, pengeluaranEntries ->
            Triple(setoranHistory, pemasukanLainEntries, pengeluaranEntries)
        }
    ) { left, right ->
        val (kkList, infaqEntries, donaturEntries) = left
        val (setoranHistory, pemasukanLainEntries, pengeluaranEntries) = right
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
        val officerDonaturTotal = donaturEntries
            .filter { isOfficerCollectorId(it.petugasId) }
            .sumOf { it.jumlahDonasi }
        val sudahDisetorPetugas = setoranHistory
            .filter { isOfficerCollectorId(it.petugasId) }
            .sumOf { it.jumlahSetor }
        val belumDisetorPetugas = ((jumlahInfaqKk + officerDonaturTotal) - sudahDisetorPetugas)
            .coerceAtLeast(0L)
        val sudahDisetorSemua = setoranHistory.sumOf { it.jumlahSetor }
        val sudahTerverifikasiSetoran = setoranHistory
            .filter { it.verifiedByBendahara }
            .sumOf { it.jumlahSetor }
        val menungguVerifikasiSetoran = (sudahDisetorSemua - sudahTerverifikasiSetoran)
            .coerceAtLeast(0L)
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
        val donaturStatuses = resolveDonaturDepositStatusMap(
            infaqEntries = infaqEntries,
            donaturEntries = donaturEntries,
            setoranHistory = setoranHistory
        )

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
            kkList = kkList,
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
            sudahDisetorSemua = sudahDisetorSemua,
            menungguVerifikasiSetoran = menungguVerifikasiSetoran,
            sudahTerverifikasiSetoran = sudahTerverifikasiSetoran,
            sekretarisCustody = sekretarisCustody,
            pengurusCustody = pengurusCustody,
            donaturDepositStatuses = donaturStatuses,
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

    fun addPemasukanLain(
        tanggalMillis: Long,
        sumber: String,
        jumlah: Long,
        keterangan: String,
        onError: (String) -> Unit = {},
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
                val friendly = friendlyFirestoreMessage(error, "Gagal menyimpan pemasukan lain.")
                _errorMessage.value = friendly
                onError(friendly)
            }
        }
    }

    fun updatePemasukanLain(
        existing: PemasukanLainEntity,
        tanggalMillis: Long,
        sumber: String,
        jumlah: Long,
        keterangan: String,
        onError: (String) -> Unit = {},
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.updatePemasukanLain(
                existing = existing,
                tanggalMillis = tanggalMillis,
                sumber = sumber,
                jumlah = jumlah,
                keterangan = keterangan
            ).onSuccess {
                _snackbarMessageRes.value = R.string.edit_success_synced
                onComplete()
            }.onFailure { error ->
                val friendly = friendlyFirestoreMessage(error, "Gagal memperbarui pemasukan lain.")
                _errorMessage.value = friendly
                onError(friendly)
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
        onError: (String) -> Unit = {},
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
                val friendly = friendlyFirestoreMessage(error, "Gagal mengajukan pengeluaran.")
                _errorMessage.value = friendly
                onError(friendly)
            }
        }
    }

    fun updatePengeluaran(
        existing: PengeluaranEntity,
        tanggalMillis: Long,
        kategori: String,
        uraian: String,
        penerima: String,
        jumlah: Long,
        keterangan: String,
        onError: (String) -> Unit = {},
        onComplete: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.updatePengeluaran(
                existing = existing,
                tanggalMillis = tanggalMillis,
                kategori = kategori,
                uraian = uraian,
                penerima = penerima,
                jumlah = jumlah,
                keterangan = keterangan
            ).onSuccess {
                _snackbarMessageRes.value = R.string.edit_success_synced
                onComplete()
            }.onFailure { error ->
                val friendly = friendlyFirestoreMessage(error, "Gagal memperbarui data pengeluaran.")
                _errorMessage.value = friendly
                onError(friendly)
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

    fun showIuranKkSavedMessage() {
        _snackbarMessageRes.value = R.string.sek_iuran_kk_saved_pdf_success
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
