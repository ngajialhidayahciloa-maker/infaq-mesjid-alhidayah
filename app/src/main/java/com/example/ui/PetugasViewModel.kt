package com.example.ui

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.InfaqSaveResult
import com.example.data.PetugasRepository
import com.example.data.PinPreferencesRepository
import com.example.data.local.DonaturEntity
import com.example.data.local.InfaqEntryEntity
import com.example.data.local.InfaqWeekSlotEntity
import com.example.data.local.KkEntity
import com.example.data.local.SetoranEntity
import com.example.data.remote.DEFAULT_OFFICER_1_NAME
import com.example.data.remote.DEFAULT_OFFICER_2_NAME
import com.example.data.remote.MasjidWorkspace
import com.example.data.remote.MasjidWorkspaceRepository
import com.example.data.remote.OFFICER_1_ID
import com.example.data.remote.OFFICER_2_ID
import com.example.data.remote.OfficerCustodySummary
import com.example.data.remote.computeOfficerCustodySummaries
import com.example.data.remote.extractFirestoreException
import com.example.data.remote.friendlyFirestoreMessage
import com.example.data.remote.isOfficerCollectorId
import com.example.data.remote.normalizeOfficerId
import com.example.util.WeekPeriod
import com.example.util.buildPaidPeriodsByKkId
import com.example.util.currentWeekPeriod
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

enum class PetugasMenuTab(@StringRes val labelRes: Int) {
    INPUT_DATA(R.string.menu_input_data),
    SETOR(R.string.menu_setor),
    INPUT_KK(R.string.menu_input_kk)
}

enum class InputDataSubTab {
    INFAQ_KK,
    DONATUR
}

data class PetugasUiState(
    val kkList: List<KkEntity> = emptyList(),
    val infaqEntries: List<InfaqEntryEntity> = emptyList(),
    val paidWeekSlots: List<InfaqWeekSlotEntity> = emptyList(),
    val donaturEntries: List<DonaturEntity> = emptyList(),
    val setoranHistory: List<SetoranEntity> = emptyList(),
    val totalInfaqKk: Long = 0L,
    val totalDonatur: Long = 0L,
    val totalSudahDisetor: Long = 0L,
    val activeOfficerId: String = OFFICER_1_ID,
    val officer1Name: String = DEFAULT_OFFICER_1_NAME,
    val officer2Name: String = DEFAULT_OFFICER_2_NAME,
    val officerCustodySummaries: List<OfficerCustodySummary> = emptyList(),
    val currentWeekPeriod: WeekPeriod = currentWeekPeriod(),
    val paidPeriodsByKkId: Map<String, Set<WeekPeriod>> = emptyMap()
) {
    val activeOfficerName: String
        get() = resolveOfficerName(activeOfficerId)

    fun resolveOfficerName(officerId: String): String {
        return when (normalizeOfficerId(officerId)) {
            OFFICER_2_ID -> officer2Name.ifBlank { DEFAULT_OFFICER_2_NAME }
            else -> officer1Name.ifBlank { DEFAULT_OFFICER_1_NAME }
        }
    }

    val activeOfficerCustody: OfficerCustodySummary?
        get() = officerCustodySummaries.firstOrNull { it.officerId == activeOfficerId }

    val totalInfaqTerkumpul: Long
        get() = totalInfaqKk + totalDonatur

    val sisaBelumDisetor: Long
        get() = (totalInfaqTerkumpul - totalSudahDisetor).coerceAtLeast(0L)
}

class PetugasViewModel(
    private val repository: PetugasRepository,
    private val pinPreferencesRepository: PinPreferencesRepository? = null,
    private val workspaceRepository: MasjidWorkspaceRepository? = null,
    private val masjidId: String = "",
    workspaceFlow: Flow<MasjidWorkspace?> = flowOf(null)
) : ViewModel() {

    private val _snackbarMessageRes = MutableStateFlow<Int?>(null)
    val snackbarMessageRes: StateFlow<Int?> = _snackbarMessageRes

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage

    private val inFlightDeleteIds = mutableSetOf<String>()

    private val selectedOfficerFlow: Flow<String> =
        pinPreferencesRepository?.observeSelectedPetugasOfficerId() ?: flowOf(OFFICER_1_ID)

    private val coreDataFlow = combine(
        repository.kkList,
        repository.infaqEntries,
        repository.paidWeekSlots,
        repository.donaturEntries,
        repository.setoranHistory
    ) { kkList, infaqEntries, paidSlots, donaturEntries, setoranHistory ->
        CorePetugasBundle(
            kkList = kkList,
            infaqEntries = infaqEntries,
            paidWeekSlots = paidSlots,
            donaturEntries = donaturEntries,
            setoranHistory = setoranHistory
        )
    }

    val uiState: StateFlow<PetugasUiState> = combine(
        coreDataFlow,
        selectedOfficerFlow,
        workspaceFlow
    ) { bundle, officerId, workspace ->
        val officer1Name = workspace?.officer1Name?.ifBlank { DEFAULT_OFFICER_1_NAME } ?: DEFAULT_OFFICER_1_NAME
        val officer2Name = workspace?.officer2Name?.ifBlank { DEFAULT_OFFICER_2_NAME } ?: DEFAULT_OFFICER_2_NAME
        val summaries = computeOfficerCustodySummaries(
            workspace = workspace,
            infaqEntries = bundle.infaqEntries,
            donaturEntries = bundle.donaturEntries,
            setoranHistory = bundle.setoranHistory
        )
        val activeCurrentWeek = currentWeekPeriod()
        val paidMap = buildPaidPeriodsByKkId(bundle.paidWeekSlots)
        val officerDonaturEntries = bundle.donaturEntries.filter { isOfficerCollectorId(it.petugasId) }
        val officerSetoranHistory = bundle.setoranHistory.filter { isOfficerCollectorId(it.petugasId) }
        PetugasUiState(
            kkList = bundle.kkList,
            infaqEntries = bundle.infaqEntries,
            paidWeekSlots = bundle.paidWeekSlots,
            donaturEntries = officerDonaturEntries,
            setoranHistory = officerSetoranHistory,
            totalInfaqKk = bundle.infaqEntries.sumOf { it.jumlahSetor },
            totalDonatur = officerDonaturEntries.sumOf { it.jumlahDonasi },
            totalSudahDisetor = officerSetoranHistory.sumOf { it.jumlahSetor },
            activeOfficerId = officerId,
            officer1Name = officer1Name,
            officer2Name = officer2Name,
            officerCustodySummaries = summaries,
            currentWeekPeriod = activeCurrentWeek,
            paidPeriodsByKkId = paidMap
        )
    }.catch { error ->
        val firestoreError = extractFirestoreException(error)
        if (firestoreError == null && error is CancellationException) throw error
        _errorMessage.value = friendlyFirestoreMessage(error, "Gagal memuat data petugas.")
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = PetugasUiState()
    )

    fun selectOfficer(officerId: String) {
        viewModelScope.launch {
            pinPreferencesRepository?.updateSelectedPetugasOfficerId(officerId)
        }
    }

    fun updateOfficerNames(
        officer1Name: String,
        officer2Name: String,
        onError: (String) -> Unit = {},
        onComplete: () -> Unit = {}
    ) {
        val repo = workspaceRepository
        if (repo == null || masjidId.isBlank()) {
            val msg = "Ruang kerja masjid belum siap."
            _errorMessage.value = msg
            onError(msg)
            return
        }
        viewModelScope.launch {
            repo.updateOfficerNames(
                masjidId = masjidId,
                officer1Name = officer1Name,
                officer2Name = officer2Name
            ).onSuccess {
                _snackbarMessageRes.value = R.string.petugas_officer_names_saved
                onComplete()
            }.onFailure { error ->
                val friendly = friendlyFirestoreMessage(error, "Gagal memperbarui nama petugas.")
                _errorMessage.value = friendly
                onError(friendly)
            }
        }
    }

    fun addKk(
        namaKk: String,
        rt: String,
        petugasId: String = uiState.value.activeOfficerId,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        val currentState = uiState.value
        val cleanOfficerId = normalizeOfficerId(petugasId)
        val officerName = currentState.resolveOfficerName(cleanOfficerId)
        viewModelScope.launch {
            repository.addKk(
                namaKk = namaKk,
                rt = rt,
                petugasId = cleanOfficerId,
                petugasNama = officerName
            ).onSuccess {
                _snackbarMessageRes.value = R.string.kk_saved_message
                onSuccess()
            }.onFailure { error ->
                val friendly = friendlyFirestoreMessage(error, "Gagal menyimpan data KK.")
                _errorMessage.value = friendly
                onError(friendly)
            }
        }
    }

    fun addKk(
        namaKk: String,
        rt: String,
        petugasId: String,
        onComplete: () -> Unit
    ) {
        addKk(
            namaKk = namaKk,
            rt = rt,
            petugasId = petugasId,
            onSuccess = onComplete,
            onError = {}
        )
    }

    fun updateKk(
        existing: KkEntity,
        namaKk: String,
        rt: String,
        petugasId: String,
        onSuccess: () -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        if (existing.id.isBlank()) {
            val msg = "ID data KK tidak valid."
            _errorMessage.value = msg
            onError(msg)
            return
        }
        val currentState = uiState.value
        val cleanOfficerId = normalizeOfficerId(petugasId)
        val officerName = currentState.resolveOfficerName(cleanOfficerId)
        viewModelScope.launch {
            repository.updateKk(
                id = existing.id,
                namaKk = namaKk,
                rt = rt,
                petugasId = cleanOfficerId,
                petugasNama = officerName
            ).onSuccess {
                _snackbarMessageRes.value = R.string.edit_success_synced
                onSuccess()
            }.onFailure { error ->
                val friendly = friendlyFirestoreMessage(error, "Gagal memperbarui data KK.")
                _errorMessage.value = friendly
                onError(friendly)
            }
        }
    }

    fun updateKk(
        existing: KkEntity,
        namaKk: String,
        rt: String,
        petugasId: String,
        onComplete: () -> Unit
    ) {
        updateKk(
            existing = existing,
            namaKk = namaKk,
            rt = rt,
            petugasId = petugasId,
            onSuccess = onComplete,
            onError = {}
        )
    }

    fun reassignKkOfficer(kk: KkEntity, targetOfficerId: String) {
        if (kk.id.isBlank()) return
        val currentState = uiState.value
        val cleanTargetId = normalizeOfficerId(targetOfficerId)
        val targetName = currentState.resolveOfficerName(cleanTargetId)
        viewModelScope.launch {
            repository.updateKkOfficer(
                id = kk.id,
                petugasId = cleanTargetId,
                petugasNama = targetName
            ).onSuccess {
                _snackbarMessageRes.value = R.string.kk_officer_updated_message
            }.onFailure { error ->
                _errorMessage.value = friendlyFirestoreMessage(error, "Gagal memindahkan pegangan KK.")
            }
        }
    }

    fun deleteKk(id: String) {
        if (id.isBlank() || !inFlightDeleteIds.add("kk_$id")) return
        viewModelScope.launch {
            try {
                repository.deleteKk(id)
                    .onSuccess { _snackbarMessageRes.value = R.string.delete_success_synced }
                    .onFailure { error ->
                        _errorMessage.value = friendlyFirestoreMessage(error, "Gagal menghapus data KK.")
                    }
            } finally {
                inFlightDeleteIds.remove("kk_$id")
            }
        }
    }

    fun addInfaqEntry(
        kk: KkEntity,
        mingguKe: Int,
        bulan: Int,
        tahun: Int,
        jumlahSetor: Long,
        onResult: (InfaqSaveResult) -> Unit
    ) {
        val currentState = uiState.value
        viewModelScope.launch {
            val result = repository.addInfaqEntry(
                kk = kk,
                mingguKe = mingguKe,
                bulan = bulan,
                tahun = tahun,
                jumlahSetor = jumlahSetor,
                petugasId = currentState.activeOfficerId,
                petugasNama = currentState.activeOfficerName
            )
            when (result) {
                is InfaqSaveResult.Success -> _snackbarMessageRes.value = R.string.infaq_saved_message
                is InfaqSaveResult.Error -> _errorMessage.value = result.message
                else -> Unit
            }
            onResult(result)
        }
    }

    fun updateInfaqEntry(
        existingEntry: InfaqEntryEntity,
        kk: KkEntity,
        mingguKe: Int,
        bulan: Int,
        tahun: Int,
        jumlahSetor: Long,
        onResult: (InfaqSaveResult) -> Unit
    ) {
        viewModelScope.launch {
            val result = repository.updateInfaqEntry(
                existingEntry = existingEntry,
                kk = kk,
                mingguKe = mingguKe,
                bulan = bulan,
                tahun = tahun,
                jumlahSetor = jumlahSetor
            )
            when (result) {
                is InfaqSaveResult.Success -> _snackbarMessageRes.value = R.string.edit_success_synced
                is InfaqSaveResult.Error -> _errorMessage.value = result.message
                else -> Unit
            }
            onResult(result)
        }
    }

    fun deleteInfaqEntry(id: String) {
        if (id.isBlank() || !inFlightDeleteIds.add("infaq_$id")) return
        viewModelScope.launch {
            try {
                repository.deleteInfaqEntry(id)
                    .onSuccess { _snackbarMessageRes.value = R.string.delete_success_synced }
                    .onFailure { error ->
                        _errorMessage.value = friendlyFirestoreMessage(error, "Gagal menghapus data infaq.")
                    }
            } finally {
                inFlightDeleteIds.remove("infaq_$id")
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
        val currentState = uiState.value
        viewModelScope.launch {
            repository.addDonatur(
                tanggalMillis = tanggalMillis,
                namaDonatur = namaDonatur,
                asalAlamat = asalAlamat,
                jumlahDonasi = jumlahDonasi,
                keterangan = keterangan,
                petugasId = currentState.activeOfficerId,
                petugasNama = currentState.activeOfficerName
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
        val currentState = uiState.value
        viewModelScope.launch {
            repository.addSetoran(
                tanggalMillis = tanggalMillis,
                penerimaSetor = penerimaSetor,
                jumlahSetor = jumlahSetor,
                tandaTanganPenyetor = tandaTanganPenyetor,
                tandaTanganPenerima = tandaTanganPenerima,
                petugasId = currentState.activeOfficerId,
                petugasNama = currentState.activeOfficerName
            ).onSuccess {
                _snackbarMessageRes.value = R.string.setoran_saved_message
                onComplete()
            }.onFailure { error ->
                val friendly = friendlyFirestoreMessage(error, "Gagal menyimpan setoran.")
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
                val friendly = friendlyFirestoreMessage(error, "Gagal memperbarui data setoran.")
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

    fun clearSnackbar() {
        _snackbarMessageRes.value = null
    }

    fun clearErrorMessage() {
        _errorMessage.value = null
    }

    private data class CorePetugasBundle(
        val kkList: List<KkEntity>,
        val infaqEntries: List<InfaqEntryEntity>,
        val paidWeekSlots: List<InfaqWeekSlotEntity>,
        val donaturEntries: List<DonaturEntity>,
        val setoranHistory: List<SetoranEntity>
    )

    companion object {
        fun provideFactory(
            repository: PetugasRepository,
            pinPreferencesRepository: PinPreferencesRepository? = null,
            workspaceRepository: MasjidWorkspaceRepository? = null,
            masjidId: String = "",
            workspaceFlow: Flow<MasjidWorkspace?> = flowOf(null)
        ): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return PetugasViewModel(
                        repository = repository,
                        pinPreferencesRepository = pinPreferencesRepository,
                        workspaceRepository = workspaceRepository,
                        masjidId = masjidId,
                        workspaceFlow = workspaceFlow
                    ) as T
                }
            }
    }
}
