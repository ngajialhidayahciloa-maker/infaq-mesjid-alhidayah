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
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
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
import com.example.data.local.SetoranEntity
import com.example.data.remote.COLLECTOR_PENGURUS_NAME
import com.example.ui.PengurusHistoryFilter
import com.example.ui.PengurusMenuTab
import com.example.ui.PengurusViewModel
import com.example.ui.components.SetorBendaharaDialog
import com.example.ui.screens.pengurus.PengurusPersetujuanTab
import com.example.ui.screens.pengurus.PengurusRingkasanTab
import com.example.ui.screens.pengurus.PengurusRiwayatTab
import com.example.ui.screens.petugas.DonaturFormDialog

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PengurusWorkspaceScreen(
    pengurusViewModel: PengurusViewModel,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler {
        pengurusViewModel.lockKetuaApproval()
        onLogout()
    }

    val uiState by pengurusViewModel.uiState.collectAsStateWithLifecycle()
    val ketuaPinState by pengurusViewModel.ketuaPinState.collectAsStateWithLifecycle()
    val pengurusSnackbarRes by pengurusViewModel.snackbarMessageRes.collectAsStateWithLifecycle()
    val pengurusErrorMessage by pengurusViewModel.errorMessage.collectAsStateWithLifecycle()

    var selectedTab by rememberSaveable { mutableStateOf(PengurusMenuTab.RINGKASAN) }
    var selectedHistoryFilter by rememberSaveable { mutableStateOf(PengurusHistoryFilter.SEMUA) }
    var showAddDonaturDialog by rememberSaveable { mutableStateOf(false) }
    var editingDonatur by remember { mutableStateOf<DonaturEntity?>(null) }
    var isSavingDonatur by rememberSaveable { mutableStateOf(false) }
    var donaturErrorMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var showSetorBendaharaDialog by rememberSaveable { mutableStateOf(false) }
    var editingSetoran by remember { mutableStateOf<SetoranEntity?>(null) }
    var isSavingSetoran by rememberSaveable { mutableStateOf(false) }
    var setoranErrorMessage by rememberSaveable { mutableStateOf<String?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    LaunchedEffect(selectedTab) {
        if (selectedTab != PengurusMenuTab.PERSETUJUAN) {
            pengurusViewModel.lockKetuaApproval()
        }
    }

    LaunchedEffect(pengurusSnackbarRes) {
        val messageRes = pengurusSnackbarRes
        if (messageRes != null) {
            snackbarHostState.showSnackbar(context.getString(messageRes))
            pengurusViewModel.clearSnackbar()
        }
    }

    LaunchedEffect(pengurusErrorMessage) {
        val message = pengurusErrorMessage
        if (message != null) {
            snackbarHostState.showSnackbar(message)
            pengurusViewModel.clearErrorMessage()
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
                                text = stringResource(R.string.pengurus_header_subtitle),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    },
                    actions = {
                        TextButton(
                            onClick = {
                                pengurusViewModel.lockKetuaApproval()
                                onLogout()
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("pengurus_logout_button")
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
                        PengurusMenuTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { selectedTab = tab },
                                icon = {
                                    PengurusTabIcon(
                                        tab = tab,
                                        selected = selected,
                                        isKetuaUnlocked = ketuaPinState.isUnlocked,
                                        pendingCount = uiState.pendingPengeluaranCount
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(tab.labelRes),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier.testTag("pengurus_nav_${tab.name.lowercase()}")
                            )
                        }
                    }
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
                        PengurusMenuTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { selectedTab = tab },
                                icon = {
                                    PengurusTabIcon(
                                        tab = tab,
                                        selected = selected,
                                        isKetuaUnlocked = ketuaPinState.isUnlocked,
                                        pendingCount = uiState.pendingPengeluaranCount
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag("pengurus_rail_${tab.name.lowercase()}")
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
                        PengurusMenuTab.RINGKASAN -> {
                            PengurusRingkasanTab(
                                uiState = uiState,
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
                        PengurusMenuTab.RIWAYAT -> {
                            PengurusRiwayatTab(
                                uiState = uiState,
                                selectedFilter = selectedHistoryFilter,
                                onSelectFilter = { selectedHistoryFilter = it },
                                onSetorKeBendahara = {
                                    setoranErrorMessage = null
                                    showSetorBendaharaDialog = true
                                },
                                onEditDonatur = {
                                    donaturErrorMessage = null
                                    editingDonatur = it
                                },
                                onEditSetoran = {
                                    setoranErrorMessage = null
                                    editingSetoran = it
                                },
                                onDeleteDonatur = pengurusViewModel::deleteDonatur,
                                onDeleteSetoran = pengurusViewModel::deleteSetoran
                            )
                        }
                        PengurusMenuTab.PERSETUJUAN -> {
                            PengurusPersetujuanTab(
                                uiState = uiState,
                                pinState = ketuaPinState,
                                onDigitPressed = pengurusViewModel::onKetuaPinDigit,
                                onBackspacePressed = pengurusViewModel::onKetuaPinBackspace,
                                onClearPressed = pengurusViewModel::onKetuaPinClear,
                                onLockApproval = pengurusViewModel::lockKetuaApproval,
                                onApprovePengeluaran = pengurusViewModel::approvePengeluaran,
                                onRejectPengeluaran = pengurusViewModel::rejectPengeluaran,
                                onResetToPending = pengurusViewModel::resetPengeluaranToPending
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
                    pengurusViewModel.updateDonatur(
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
                    pengurusViewModel.addDonatur(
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
            depositorRoleName = COLLECTOR_PENGURUS_NAME,
            remainingToDeposit = uiState.pengurusCustody.kasDiTangan + (targetSetoran?.jumlahSetor ?: 0L),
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
                    pengurusViewModel.updateSetoran(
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
                    pengurusViewModel.addSetoran(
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
}

@Composable
private fun PengurusTabIcon(
    tab: PengurusMenuTab,
    selected: Boolean,
    isKetuaUnlocked: Boolean,
    pendingCount: Int
) {
    val iconVector = when (tab) {
        PengurusMenuTab.RINGKASAN ->
            if (selected) Icons.Rounded.Dashboard else Icons.Outlined.Dashboard
        PengurusMenuTab.RIWAYAT ->
            if (selected) Icons.Rounded.History else Icons.Outlined.History
        PengurusMenuTab.PERSETUJUAN ->
            if (isKetuaUnlocked) Icons.Rounded.VerifiedUser else Icons.Outlined.Lock
    }

    if (tab == PengurusMenuTab.PERSETUJUAN && pendingCount > 0) {
        BadgedBox(
            badge = {
                Badge {
                    Text(text = pendingCount.toString())
                }
            }
        ) {
            Icon(
                imageVector = iconVector,
                contentDescription = stringResource(tab.labelRes)
            )
        }
    } else {
        Icon(
            imageVector = iconVector,
            contentDescription = stringResource(tab.labelRes)
        )
    }
}
