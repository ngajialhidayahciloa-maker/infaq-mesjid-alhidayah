package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.HomeWork
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.HomeWork
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.InfaqSaveResult
import com.example.data.local.DonaturEntity
import com.example.data.local.InfaqEntryEntity
import com.example.data.local.KkEntity
import com.example.data.local.SetoranEntity
import com.example.data.remote.OFFICER_1_ID
import com.example.data.remote.OFFICER_2_ID
import com.example.ui.InputDataSubTab
import com.example.ui.PetugasMenuTab
import com.example.ui.PetugasViewModel
import com.example.ui.components.SetorBendaharaDialog
import com.example.ui.screens.petugas.AddKkDialog
import com.example.ui.screens.petugas.DonaturFormDialog
import com.example.ui.screens.petugas.InputDataFormDialog
import com.example.ui.screens.petugas.InputDataTab
import com.example.ui.screens.petugas.InputKkTab
import com.example.ui.screens.petugas.SetorTab

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PetugasWorkspaceScreen(
    petugasViewModel: PetugasViewModel,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onLogout)

    val uiState by petugasViewModel.uiState.collectAsStateWithLifecycle()
    val petugasSnackbarRes by petugasViewModel.snackbarMessageRes.collectAsStateWithLifecycle()
    val petugasError by petugasViewModel.errorMessage.collectAsStateWithLifecycle()

    var selectedTab by rememberSaveable { mutableStateOf(PetugasMenuTab.INPUT_DATA) }
    var selectedInputSubTab by rememberSaveable { mutableStateOf(InputDataSubTab.INFAQ_KK) }
    var showAddInfaqDialog by rememberSaveable { mutableStateOf(false) }
    var preselectedInfaqKkId by rememberSaveable { mutableStateOf<String?>(null) }
    var isSavingInfaq by rememberSaveable { mutableStateOf(false) }
    var showAddDonaturDialog by rememberSaveable { mutableStateOf(false) }
    var isSavingDonatur by rememberSaveable { mutableStateOf(false) }
    var donaturErrorMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var infaqConflictMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var showAddKkDialog by rememberSaveable { mutableStateOf(false) }
    var showEditOfficerNamesDialog by rememberSaveable { mutableStateOf(false) }
    var isSavingOfficerNames by rememberSaveable { mutableStateOf(false) }
    var officerNamesError by rememberSaveable { mutableStateOf<String?>(null) }
    var isSavingKk by rememberSaveable { mutableStateOf(false) }
    var kkErrorMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var isSavingSetoran by rememberSaveable { mutableStateOf(false) }
    var setoranErrorMessage by rememberSaveable { mutableStateOf<String?>(null) }

    var editingKk by remember { mutableStateOf<KkEntity?>(null) }
    var editingInfaqEntry by remember { mutableStateOf<InfaqEntryEntity?>(null) }
    var editingDonatur by remember { mutableStateOf<DonaturEntity?>(null) }
    var editingSetoran by remember { mutableStateOf<SetoranEntity?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    LaunchedEffect(petugasSnackbarRes) {
        if (petugasSnackbarRes != null) {
            snackbarHostState.showSnackbar(context.getString(petugasSnackbarRes!!))
            petugasViewModel.clearSnackbar()
        }
    }

    LaunchedEffect(petugasError) {
        val message = petugasError
        if (!message.isNullOrBlank()) {
            snackbarHostState.showSnackbar(message)
            petugasViewModel.clearErrorMessage()
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = stringResource(R.string.mosque_title),
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${stringResource(R.string.petugas_header_subtitle)} • ${uiState.activeOfficerName}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    },
                    actions = {
                        TextButton(
                            onClick = onLogout,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("petugas_logout_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Logout,
                                contentDescription = stringResource(R.string.action_logout),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(stringResource(R.string.action_logout))
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface
                    )
                )
            },
            bottomBar = {
                if (!useNavigationRail) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        PetugasMenuTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { selectedTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = tabIcon(tab, selected),
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(tab.labelRes),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier.testTag("petugas_nav_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            },
            floatingActionButton = {
                when (selectedTab) {
                    PetugasMenuTab.INPUT_DATA -> {
                        if (selectedInputSubTab == InputDataSubTab.INFAQ_KK) {
                            FloatingActionButton(
                                onClick = {
                                    infaqConflictMessage = null
                                    preselectedInfaqKkId = null
                                    showAddInfaqDialog = true
                                },
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.testTag("fab_add_infaq")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = stringResource(R.string.infaq_add_fab_desc)
                                )
                            }
                        }
                    }
                    PetugasMenuTab.INPUT_KK -> {
                        FloatingActionButton(
                            onClick = {
                                kkErrorMessage = null
                                showAddKkDialog = true
                            },
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.testTag("fab_add_kk")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = stringResource(R.string.kk_add_fab_desc)
                            )
                        }
                    }
                    PetugasMenuTab.SETOR -> Unit
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavigationRail) {
                    NavigationRail(
                        modifier = Modifier.fillMaxHeight(),
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        Spacer(modifier = Modifier.weight(0.15f))
                        PetugasMenuTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { selectedTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = tabIcon(tab, selected),
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag("petugas_rail_${tab.name.lowercase()}")
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                ) {
                    ActiveOfficerSwitcherBar(
                        activeOfficerId = uiState.activeOfficerId,
                        officer1Name = uiState.officer1Name,
                        officer2Name = uiState.officer2Name,
                        onSelectOfficer = petugasViewModel::selectOfficer,
                        onEditOfficerNames = {
                            officerNamesError = null
                            showEditOfficerNamesDialog = true
                        }
                    )

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        when (selectedTab) {
                            PetugasMenuTab.INPUT_DATA -> {
                                InputDataTab(
                                    selectedSubTab = selectedInputSubTab,
                                    onSelectSubTab = { selectedInputSubTab = it },
                                    entries = uiState.infaqEntries,
                                    donaturEntries = uiState.donaturEntries,
                                    totalInfaqKk = uiState.totalInfaqKk,
                                    totalDonatur = uiState.totalDonatur,
                                    totalCollected = uiState.totalInfaqTerkumpul,
                                    activeOfficerId = uiState.activeOfficerId,
                                    officer1Name = uiState.officer1Name,
                                    officer2Name = uiState.officer2Name,
                                    onEditEntry = { entry ->
                                        infaqConflictMessage = null
                                        editingInfaqEntry = entry
                                    },
                                    onDeleteEntry = petugasViewModel::deleteInfaqEntry,
                                    onAddDonatur = {
                                        donaturErrorMessage = null
                                        showAddDonaturDialog = true
                                    },
                                    onEditDonatur = { donatur ->
                                        donaturErrorMessage = null
                                        editingDonatur = donatur
                                    },
                                    onDeleteDonatur = petugasViewModel::deleteDonatur
                                )
                            }
                            PetugasMenuTab.SETOR -> {
                                SetorTab(
                                    activeOfficerName = uiState.activeOfficerName,
                                    officerCustodySummaries = uiState.officerCustodySummaries,
                                    history = uiState.setoranHistory,
                                    totalDeposited = uiState.totalSudahDisetor,
                                    remainingToDeposit = uiState.sisaBelumDisetor,
                                    onSaveSetoran = { tanggal, penerima, jumlah, ttdPenyetor, ttdPenerima, onSuccess, onError ->
                                        petugasViewModel.addSetoran(
                                            tanggalMillis = tanggal,
                                            penerimaSetor = penerima,
                                            jumlahSetor = jumlah,
                                            tandaTanganPenyetor = ttdPenyetor,
                                            tandaTanganPenerima = ttdPenerima,
                                            onError = onError,
                                            onComplete = onSuccess
                                        )
                                    },
                                    onEditSetoran = { setoran ->
                                        setoranErrorMessage = null
                                        editingSetoran = setoran
                                    },
                                    onDeleteSetoran = petugasViewModel::deleteSetoran
                                )
                            }
                            PetugasMenuTab.INPUT_KK -> {
                                InputKkTab(
                                    kkList = uiState.kkList,
                                    paidPeriodsByKkId = uiState.paidPeriodsByKkId,
                                    currentWeekPeriod = uiState.currentWeekPeriod,
                                    activeOfficerId = uiState.activeOfficerId,
                                    officer1Name = uiState.officer1Name,
                                    officer2Name = uiState.officer2Name,
                                    onReassignKkOfficer = petugasViewModel::reassignKkOfficer,
                                    onQuickPayKk = { kk ->
                                        infaqConflictMessage = null
                                        preselectedInfaqKkId = kk.id
                                        showAddInfaqDialog = true
                                    },
                                    onEditKk = { kk ->
                                        kkErrorMessage = null
                                        editingKk = kk
                                    },
                                    onDeleteKk = petugasViewModel::deleteKk
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditOfficerNamesDialog) {
        EditOfficerNamesDialog(
            initialOfficer1Name = uiState.officer1Name,
            initialOfficer2Name = uiState.officer2Name,
            isSaving = isSavingOfficerNames,
            errorMessage = officerNamesError,
            onDismiss = {
                if (!isSavingOfficerNames) {
                    showEditOfficerNamesDialog = false
                    officerNamesError = null
                }
            },
            onSave = { o1, o2 ->
                if (isSavingOfficerNames) return@EditOfficerNamesDialog
                isSavingOfficerNames = true
                officerNamesError = null
                petugasViewModel.updateOfficerNames(
                    officer1Name = o1,
                    officer2Name = o2,
                    onError = { err ->
                        isSavingOfficerNames = false
                        officerNamesError = err
                    },
                    onComplete = {
                        isSavingOfficerNames = false
                        officerNamesError = null
                        showEditOfficerNamesDialog = false
                    }
                )
            }
        )
    }

    if (showAddInfaqDialog || editingInfaqEntry != null) {
        val targetEntry = editingInfaqEntry
        InputDataFormDialog(
            kkList = uiState.kkList,
            paidWeekSlots = uiState.paidWeekSlots,
            externalConflictMessage = infaqConflictMessage,
            isSaving = isSavingInfaq,
            activeOfficerId = uiState.activeOfficerId,
            officer1Name = uiState.officer1Name,
            officer2Name = uiState.officer2Name,
            currentWeekPeriod = uiState.currentWeekPeriod,
            paidPeriodsByKkId = uiState.paidPeriodsByKkId,
            preselectedKkId = preselectedInfaqKkId,
            initialEntry = targetEntry,
            onClearExternalConflict = { infaqConflictMessage = null },
            onDismiss = {
                if (!isSavingInfaq) {
                    infaqConflictMessage = null
                    preselectedInfaqKkId = null
                    showAddInfaqDialog = false
                    editingInfaqEntry = null
                }
            },
            onNavigateToInputKk = {
                infaqConflictMessage = null
                preselectedInfaqKkId = null
                showAddInfaqDialog = false
                editingInfaqEntry = null
                selectedTab = PetugasMenuTab.INPUT_KK
                showAddKkDialog = true
            },
            onSave = { kk, mingguKe, bulan, tahun, jumlahSetor ->
                if (isSavingInfaq) return@InputDataFormDialog
                isSavingInfaq = true
                val handleResult: (InfaqSaveResult) -> Unit = { result ->
                    isSavingInfaq = false
                    when (result) {
                        is InfaqSaveResult.Success -> {
                            infaqConflictMessage = null
                            preselectedInfaqKkId = null
                            showAddInfaqDialog = false
                            editingInfaqEntry = null
                        }
                        is InfaqSaveResult.AlreadyPaidConflict -> {
                            val firstConflict = result.conflictingWeeks.firstOrNull()
                            infaqConflictMessage = if (firstConflict != null) {
                                context.getString(R.string.infaq_error_conflict, firstConflict.fullLabel())
                            } else {
                                context.getString(R.string.infaq_error_week_locked)
                            }
                        }
                        InfaqSaveResult.InvalidAmount -> {
                            infaqConflictMessage = context.getString(R.string.infaq_error_amount_required)
                        }
                        is InfaqSaveResult.Error -> {
                            infaqConflictMessage = result.message
                        }
                    }
                }
                if (targetEntry != null) {
                    petugasViewModel.updateInfaqEntry(
                        existingEntry = targetEntry,
                        kk = kk,
                        mingguKe = mingguKe,
                        bulan = bulan,
                        tahun = tahun,
                        jumlahSetor = jumlahSetor,
                        onResult = handleResult
                    )
                } else {
                    petugasViewModel.addInfaqEntry(
                        kk = kk,
                        mingguKe = mingguKe,
                        bulan = bulan,
                        tahun = tahun,
                        jumlahSetor = jumlahSetor,
                        onResult = handleResult
                    )
                }
            }
        )
    }

    if (showAddDonaturDialog || editingDonatur != null) {
        val targetDonatur = editingDonatur
        DonaturFormDialog(
            initialDonatur = targetDonatur,
            isSaving = isSavingDonatur,
            errorMessage = donaturErrorMessage,
            onDismiss = {
                if (!isSavingDonatur) {
                    showAddDonaturDialog = false
                    editingDonatur = null
                    donaturErrorMessage = null
                }
            },
            onSave = { tanggalMillis, namaDonatur, asalAlamat, jumlahDonasi, keterangan ->
                if (isSavingDonatur) return@DonaturFormDialog
                isSavingDonatur = true
                donaturErrorMessage = null
                if (targetDonatur != null) {
                    petugasViewModel.updateDonatur(
                        existing = targetDonatur,
                        tanggalMillis = tanggalMillis,
                        namaDonatur = namaDonatur,
                        asalAlamat = asalAlamat,
                        jumlahDonasi = jumlahDonasi,
                        keterangan = keterangan,
                        onError = { err ->
                            isSavingDonatur = false
                            donaturErrorMessage = err
                        },
                        onComplete = {
                            isSavingDonatur = false
                            donaturErrorMessage = null
                            editingDonatur = null
                        }
                    )
                } else {
                    petugasViewModel.addDonatur(
                        tanggalMillis = tanggalMillis,
                        namaDonatur = namaDonatur,
                        asalAlamat = asalAlamat,
                        jumlahDonasi = jumlahDonasi,
                        keterangan = keterangan,
                        onError = { err ->
                            isSavingDonatur = false
                            donaturErrorMessage = err
                        },
                        onComplete = {
                            isSavingDonatur = false
                            donaturErrorMessage = null
                            showAddDonaturDialog = false
                        }
                    )
                }
            }
        )
    }

    if (showAddKkDialog || editingKk != null) {
        val targetKk = editingKk
        AddKkDialog(
            defaultOfficerId = uiState.activeOfficerId,
            officer1Name = uiState.officer1Name,
            officer2Name = uiState.officer2Name,
            initialKk = targetKk,
            isSaving = isSavingKk,
            errorMessage = kkErrorMessage,
            onDismiss = {
                if (!isSavingKk) {
                    showAddKkDialog = false
                    editingKk = null
                    kkErrorMessage = null
                }
            },
            onSave = { namaKk, rt, petugasId ->
                if (isSavingKk) return@AddKkDialog
                isSavingKk = true
                kkErrorMessage = null
                if (targetKk != null) {
                    petugasViewModel.updateKk(
                        existing = targetKk,
                        namaKk = namaKk,
                        rt = rt,
                        petugasId = petugasId,
                        onSuccess = {
                            isSavingKk = false
                            editingKk = null
                            kkErrorMessage = null
                        },
                        onError = { err ->
                            isSavingKk = false
                            kkErrorMessage = err
                        }
                    )
                } else {
                    petugasViewModel.addKk(
                        namaKk = namaKk,
                        rt = rt,
                        petugasId = petugasId,
                        onSuccess = {
                            isSavingKk = false
                            showAddKkDialog = false
                            kkErrorMessage = null
                        },
                        onError = { err ->
                            isSavingKk = false
                            kkErrorMessage = err
                        }
                    )
                }
            }
        )
    }

    editingSetoran?.let { targetSetoran ->
        SetorBendaharaDialog(
            depositorRoleName = targetSetoran.petugasNama,
            remainingToDeposit = uiState.sisaBelumDisetor + targetSetoran.jumlahSetor,
            initialSetoran = targetSetoran,
            isSaving = isSavingSetoran,
            errorMessage = setoranErrorMessage,
            onDismiss = {
                if (!isSavingSetoran) {
                    editingSetoran = null
                    setoranErrorMessage = null
                }
            },
            onSave = { tanggalMillis, penerimaSetor, jumlahSetor, ttdPenyetor, ttdPenerima ->
                if (isSavingSetoran) return@SetorBendaharaDialog
                isSavingSetoran = true
                setoranErrorMessage = null
                petugasViewModel.updateSetoran(
                    existing = targetSetoran,
                    tanggalMillis = tanggalMillis,
                    penerimaSetor = penerimaSetor,
                    jumlahSetor = jumlahSetor,
                    tandaTanganPenyetor = ttdPenyetor,
                    tandaTanganPenerima = ttdPenerima,
                    onError = { err ->
                        isSavingSetoran = false
                        setoranErrorMessage = err
                    },
                    onComplete = {
                        isSavingSetoran = false
                        setoranErrorMessage = null
                        editingSetoran = null
                    }
                )
            }
        )
    }
}

@Composable
private fun ActiveOfficerSwitcherBar(
    activeOfficerId: String,
    officer1Name: String,
    officer2Name: String,
    onSelectOfficer: (String) -> Unit,
    onEditOfficerNames: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .testTag("petugas_officer_switcher_bar"),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Badge,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.petugas_officer_active_label),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                TextButton(
                    onClick = onEditOfficerNames,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("petugas_edit_officers_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.petugas_officer_edit_button),
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = activeOfficerId != OFFICER_2_ID,
                    onClick = { onSelectOfficer(OFFICER_1_ID) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Person,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = {
                        Text(
                            text = officer1Name,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("petugas_officer1_chip")
                )
                FilterChip(
                    selected = activeOfficerId == OFFICER_2_ID,
                    onClick = { onSelectOfficer(OFFICER_2_ID) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Person,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = {
                        Text(
                            text = officer2Name,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("petugas_officer2_chip")
                )
            }
        }
    }
}

@Composable
private fun EditOfficerNamesDialog(
    initialOfficer1Name: String,
    initialOfficer2Name: String,
    isSaving: Boolean = false,
    errorMessage: String? = null,
    onDismiss: () -> Unit,
    onSave: (officer1Name: String, officer2Name: String) -> Unit
) {
    var officer1 by rememberSaveable(initialOfficer1Name) { mutableStateOf(initialOfficer1Name) }
    var officer2 by rememberSaveable(initialOfficer2Name) { mutableStateOf(initialOfficer2Name) }

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        title = {
            Text(
                text = stringResource(R.string.petugas_officer_dialog_title),
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (!errorMessage.isNullOrBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Warning,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = errorMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = officer1,
                    onValueChange = { officer1 = it },
                    label = { Text(stringResource(R.string.petugas_officer1_field_label)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_officer1_input")
                )
                OutlinedTextField(
                    value = officer2,
                    onValueChange = { officer2 = it },
                    label = { Text(stringResource(R.string.petugas_officer2_field_label)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_officer2_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (!isSaving) onSave(officer1, officer2)
                },
                enabled = !isSaving,
                modifier = Modifier.testTag("edit_officers_save_button")
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.state_saving_infaq))
                } else {
                    Text(stringResource(R.string.petugas_officer_save_button))
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isSaving,
                modifier = Modifier.testTag("edit_officers_cancel_button")
            ) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

private fun tabIcon(tab: PetugasMenuTab, selected: Boolean) = when (tab) {
    PetugasMenuTab.INPUT_DATA ->
        if (selected) Icons.Rounded.ReceiptLong else Icons.Outlined.ReceiptLong
    PetugasMenuTab.SETOR ->
        if (selected) Icons.Rounded.AccountBalanceWallet else Icons.Outlined.AccountBalanceWallet
    PetugasMenuTab.INPUT_KK ->
        if (selected) Icons.Rounded.HomeWork else Icons.Outlined.HomeWork
}
