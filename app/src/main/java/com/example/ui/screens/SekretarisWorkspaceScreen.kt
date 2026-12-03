package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.local.DonaturEntity
import com.example.data.local.PemasukanLainEntity
import com.example.data.local.PengeluaranEntity
import com.example.data.local.SetoranEntity
import com.example.data.remote.COLLECTOR_SEKRETARIS_NAME
import com.example.ui.PemasukanFilter
import com.example.ui.SekLpjSubView
import com.example.ui.SekretarisMenuTab
import com.example.ui.SekretarisViewModel
import com.example.ui.components.SekretarisPinManagerDialog
import com.example.ui.components.SetorBendaharaDialog
import com.example.ui.screens.petugas.DonaturFormDialog
import com.example.ui.screens.sekretaris.InputPemasukanLainDialog
import com.example.ui.screens.sekretaris.InputPengeluaranDialog
import com.example.ui.screens.sekretaris.SekretarisDasborTab
import com.example.ui.screens.sekretaris.SekretarisLpjTab
import com.example.ui.screens.sekretaris.SekretarisPemasukanTab
import com.example.ui.screens.sekretaris.SekretarisPengeluaranTab
import com.example.util.BkuReportProfile

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SekretarisWorkspaceScreen(
    sekretarisViewModel: SekretarisViewModel,
    reportProfile: BkuReportProfile,
    onSaveReportProfile: (BkuReportProfile) -> Unit,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onLogout)

    val uiState by sekretarisViewModel.uiState.collectAsStateWithLifecycle()
    val activeWorkspace by sekretarisViewModel.activeWorkspace.collectAsStateWithLifecycle()
    val pinManagerState by sekretarisViewModel.pinManagerState.collectAsStateWithLifecycle()
    val sekretarisSnackbarRes by sekretarisViewModel.snackbarMessageRes.collectAsStateWithLifecycle()
    val pinSuccessMessage by sekretarisViewModel.pinSuccessMessage.collectAsStateWithLifecycle()
    val sekretarisErrorMessage by sekretarisViewModel.errorMessage.collectAsStateWithLifecycle()

    var selectedTab by rememberSaveable { mutableStateOf(SekretarisMenuTab.DASBOR) }
    var selectedLpjSubView by rememberSaveable { mutableStateOf(SekLpjSubView.BKU) }
    var selectedPemasukanFilter by rememberSaveable { mutableStateOf(PemasukanFilter.SEMUA) }
    var showAddDonaturDialog by rememberSaveable { mutableStateOf(false) }
    var editingDonatur by remember { mutableStateOf<DonaturEntity?>(null) }
    var isSavingDonatur by rememberSaveable { mutableStateOf(false) }
    var donaturErrorMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var showSetorBendaharaDialog by rememberSaveable { mutableStateOf(false) }
    var editingSetoran by remember { mutableStateOf<SetoranEntity?>(null) }
    var isSavingSetoran by rememberSaveable { mutableStateOf(false) }
    var setoranErrorMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var showAddPemasukanDialog by rememberSaveable { mutableStateOf(false) }
    var editingPemasukanLain by remember { mutableStateOf<PemasukanLainEntity?>(null) }
    var isSavingPemasukan by rememberSaveable { mutableStateOf(false) }
    var pemasukanErrorMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var showAddPengeluaranDialog by rememberSaveable { mutableStateOf(false) }
    var editingPengeluaran by remember { mutableStateOf<PengeluaranEntity?>(null) }
    var isSavingPengeluaran by rememberSaveable { mutableStateOf(false) }
    var pengeluaranErrorMessage by rememberSaveable { mutableStateOf<String?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    LaunchedEffect(sekretarisSnackbarRes) {
        if (sekretarisSnackbarRes != null) {
            snackbarHostState.showSnackbar(context.getString(sekretarisSnackbarRes!!))
            sekretarisViewModel.clearSnackbar()
        }
    }

    LaunchedEffect(pinSuccessMessage) {
        val message = pinSuccessMessage
        if (message != null) {
            snackbarHostState.showSnackbar(message)
            sekretarisViewModel.clearPinSuccessMessage()
        }
    }

    LaunchedEffect(sekretarisErrorMessage) {
        val message = sekretarisErrorMessage
        if (message != null) {
            snackbarHostState.showSnackbar(message)
            sekretarisViewModel.clearErrorMessage()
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
                                text = stringResource(R.string.sekretaris_header_subtitle),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    },
                    actions = {
                        IconButton(
                            onClick = { sekretarisViewModel.openPinManager() },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("sekretaris_change_pin_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Key,
                                contentDescription = stringResource(R.string.sek_pin_manager_button)
                            )
                        }
                        TextButton(
                            onClick = onLogout,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("sekretaris_logout_button")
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
                        SekretarisMenuTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { selectedTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = sekretarisTabIcon(tab, selected),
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
                                modifier = Modifier.testTag("sekretaris_nav_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            },
            floatingActionButton = {
                when (selectedTab) {
                    SekretarisMenuTab.DASBOR -> Unit
                    SekretarisMenuTab.PEMASUKAN -> {
                        if (selectedPemasukanFilter != PemasukanFilter.DONATUR) {
                            FloatingActionButton(
                                onClick = {
                                    pemasukanErrorMessage = null
                                    showAddPemasukanDialog = true
                                },
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.testTag("fab_add_pemasukan")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = stringResource(R.string.sek_pemasukan_add_fab_desc)
                                )
                            }
                        }
                    }
                    SekretarisMenuTab.PENGELUARAN -> {
                        FloatingActionButton(
                            onClick = {
                                pengeluaranErrorMessage = null
                                showAddPengeluaranDialog = true
                            },
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.testTag("fab_add_pengeluaran")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = stringResource(R.string.sek_pengeluaran_add_fab_desc)
                            )
                        }
                    }
                    SekretarisMenuTab.LPJ -> Unit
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
                        SekretarisMenuTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { selectedTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = sekretarisTabIcon(tab, selected),
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag("sekretaris_rail_${tab.name.lowercase()}")
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                ) {
                    when (selectedTab) {
                        SekretarisMenuTab.DASBOR -> {
                            SekretarisDasborTab(
                                uiState = uiState,
                                onOpenPinManager = { sekretarisViewModel.openPinManager() },
                                onAddDonatur = {
                                    donaturErrorMessage = null
                                    showAddDonaturDialog = true
                                },
                                onSetorKeBendahara = {
                                    setoranErrorMessage = null
                                    showSetorBendaharaDialog = true
                                }
                            )
                        }
                        SekretarisMenuTab.PEMASUKAN -> {
                            SekretarisPemasukanTab(
                                uiState = uiState,
                                selectedFilter = selectedPemasukanFilter,
                                onSelectFilter = { selectedPemasukanFilter = it },
                                onAddDonatur = {
                                    donaturErrorMessage = null
                                    showAddDonaturDialog = true
                                },
                                onAddPemasukanLain = {
                                    pemasukanErrorMessage = null
                                    showAddPemasukanDialog = true
                                },
                                onSetorKeBendahara = {
                                    setoranErrorMessage = null
                                    showSetorBendaharaDialog = true
                                },
                                onEditPemasukanLain = {
                                    pemasukanErrorMessage = null
                                    editingPemasukanLain = it
                                },
                                onEditDonatur = {
                                    donaturErrorMessage = null
                                    editingDonatur = it
                                },
                                onEditSetoran = {
                                    setoranErrorMessage = null
                                    editingSetoran = it
                                },
                                onDeletePemasukanLain = sekretarisViewModel::deletePemasukanLain,
                                onDeleteDonatur = sekretarisViewModel::deleteDonatur,
                                onDeleteSetoran = sekretarisViewModel::deleteSetoran,
                                onOpenIuranKkPrint = {
                                    selectedLpjSubView = SekLpjSubView.IURAN_KK
                                    selectedTab = SekretarisMenuTab.LPJ
                                }
                            )
                        }
                        SekretarisMenuTab.PENGELUARAN -> {
                            SekretarisPengeluaranTab(
                                entries = uiState.pengeluaranEntries,
                                totalPengeluaran = uiState.jumlahPengeluaran,
                                pendingPengeluaranTotal = uiState.pendingPengeluaranTotal,
                                pendingPengeluaranCount = uiState.pendingPengeluaranCount,
                                sisaSaldo = uiState.sisaSaldo,
                                onEditPengeluaran = {
                                    pengeluaranErrorMessage = null
                                    editingPengeluaran = it
                                },
                                onDeletePengeluaran = sekretarisViewModel::deletePengeluaran
                            )
                        }
                        SekretarisMenuTab.LPJ -> {
                            SekretarisLpjTab(
                                uiState = uiState,
                                reportProfile = reportProfile,
                                onSaveReportProfile = onSaveReportProfile,
                                onSavedPdf = sekretarisViewModel::showLpjSavedMessage,
                                onSavedKwitansiPdf = sekretarisViewModel::showKwitansiSavedMessage,
                                onExportError = sekretarisViewModel::showLpjErrorMessage,
                                workspace = activeWorkspace,
                                selectedSubView = selectedLpjSubView,
                                onSelectSubView = { selectedLpjSubView = it },
                                onSavedIuranKkPdf = sekretarisViewModel::showIuranKkSavedMessage
                            )
                        }
                    }
                }
            }
        }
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
                    sekretarisViewModel.updateDonatur(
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
                    sekretarisViewModel.addDonatur(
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

    if (showSetorBendaharaDialog || editingSetoran != null) {
        val targetSetoran = editingSetoran
        SetorBendaharaDialog(
            depositorRoleName = COLLECTOR_SEKRETARIS_NAME,
            remainingToDeposit = uiState.sekretarisCustody.kasDiTangan + (targetSetoran?.jumlahSetor ?: 0L),
            initialSetoran = targetSetoran,
            isSaving = isSavingSetoran,
            errorMessage = setoranErrorMessage,
            onDismiss = {
                if (!isSavingSetoran) {
                    showSetorBendaharaDialog = false
                    editingSetoran = null
                    setoranErrorMessage = null
                }
            },
            onSave = { tanggalMillis, penerimaSetor, jumlahSetor, ttdPenyetor, ttdPenerima ->
                if (isSavingSetoran) return@SetorBendaharaDialog
                isSavingSetoran = true
                setoranErrorMessage = null
                if (targetSetoran != null) {
                    sekretarisViewModel.updateSetoran(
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
                } else {
                    sekretarisViewModel.addSetoran(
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
                            showSetorBendaharaDialog = false
                        }
                    )
                }
            }
        )
    }

    if (showAddPemasukanDialog || editingPemasukanLain != null) {
        val targetPemasukan = editingPemasukanLain
        InputPemasukanLainDialog(
            initialItem = targetPemasukan,
            isSaving = isSavingPemasukan,
            errorMessage = pemasukanErrorMessage,
            onDismiss = {
                if (!isSavingPemasukan) {
                    showAddPemasukanDialog = false
                    editingPemasukanLain = null
                    pemasukanErrorMessage = null
                }
            },
            onSave = { tanggalMillis, sumber, jumlah, keterangan ->
                if (isSavingPemasukan) return@InputPemasukanLainDialog
                isSavingPemasukan = true
                pemasukanErrorMessage = null
                if (targetPemasukan != null) {
                    sekretarisViewModel.updatePemasukanLain(
                        existing = targetPemasukan,
                        tanggalMillis = tanggalMillis,
                        sumber = sumber,
                        jumlah = jumlah,
                        keterangan = keterangan,
                        onError = { err ->
                            isSavingPemasukan = false
                            pemasukanErrorMessage = err
                        },
                        onComplete = {
                            isSavingPemasukan = false
                            pemasukanErrorMessage = null
                            editingPemasukanLain = null
                        }
                    )
                } else {
                    sekretarisViewModel.addPemasukanLain(
                        tanggalMillis = tanggalMillis,
                        sumber = sumber,
                        jumlah = jumlah,
                        keterangan = keterangan,
                        onError = { err ->
                            isSavingPemasukan = false
                            pemasukanErrorMessage = err
                        },
                        onComplete = {
                            isSavingPemasukan = false
                            pemasukanErrorMessage = null
                            showAddPemasukanDialog = false
                        }
                    )
                }
            }
        )
    }

    if (showAddPengeluaranDialog || editingPengeluaran != null) {
        val targetPengeluaran = editingPengeluaran
        InputPengeluaranDialog(
            currentSisaSaldo = uiState.sisaSaldo,
            initialItem = targetPengeluaran,
            isSaving = isSavingPengeluaran,
            errorMessage = pengeluaranErrorMessage,
            onDismiss = {
                if (!isSavingPengeluaran) {
                    showAddPengeluaranDialog = false
                    editingPengeluaran = null
                    pengeluaranErrorMessage = null
                }
            },
            onSave = { tanggalMillis, kategori, uraian, penerima, jumlah, keterangan ->
                if (isSavingPengeluaran) return@InputPengeluaranDialog
                isSavingPengeluaran = true
                pengeluaranErrorMessage = null
                if (targetPengeluaran != null) {
                    sekretarisViewModel.updatePengeluaran(
                        existing = targetPengeluaran,
                        tanggalMillis = tanggalMillis,
                        kategori = kategori,
                        uraian = uraian,
                        penerima = penerima,
                        jumlah = jumlah,
                        keterangan = keterangan,
                        onError = { err ->
                            isSavingPengeluaran = false
                            pengeluaranErrorMessage = err
                        },
                        onComplete = {
                            isSavingPengeluaran = false
                            pengeluaranErrorMessage = null
                            editingPengeluaran = null
                        }
                    )
                } else {
                    sekretarisViewModel.addPengeluaran(
                        tanggalMillis = tanggalMillis,
                        kategori = kategori,
                        uraian = uraian,
                        penerima = penerima,
                        jumlah = jumlah,
                        keterangan = keterangan,
                        onError = { err ->
                            isSavingPengeluaran = false
                            pengeluaranErrorMessage = err
                        },
                        onComplete = {
                            isSavingPengeluaran = false
                            pengeluaranErrorMessage = null
                            showAddPengeluaranDialog = false
                        }
                    )
                }
            }
        )
    }

    if (pinManagerState.isOpen) {
        SekretarisPinManagerDialog(
            state = pinManagerState,
            workspace = activeWorkspace,
            onSelectTarget = sekretarisViewModel::selectPinTarget,
            onDismiss = sekretarisViewModel::dismissPinManager,
            onSave = sekretarisViewModel::submitSyncedPinChange
        )
    }
}

private fun sekretarisTabIcon(tab: SekretarisMenuTab, selected: Boolean) = when (tab) {
    SekretarisMenuTab.DASBOR ->
        if (selected) Icons.Rounded.Dashboard else Icons.Outlined.Dashboard
    SekretarisMenuTab.PEMASUKAN ->
        Icons.AutoMirrored.Rounded.TrendingUp
    SekretarisMenuTab.PENGELUARAN ->
        Icons.AutoMirrored.Rounded.TrendingDown
    SekretarisMenuTab.LPJ ->
        if (selected) Icons.Rounded.Description else Icons.Outlined.Description
}
