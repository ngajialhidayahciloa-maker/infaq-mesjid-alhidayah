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
import androidx.compose.material.icons.outlined.Architecture
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Architecture
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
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
import com.example.data.local.AnggaranPosEntity
import com.example.data.local.DonaturEntity
import com.example.ui.BendaharaMenuTab
import com.example.ui.BendaharaViewModel
import com.example.ui.SetoranVerifyFilter
import com.example.ui.screens.bendahara.BendaharaAnggaranTab
import com.example.ui.screens.bendahara.BendaharaKasTab
import com.example.ui.screens.bendahara.BendaharaLaporanTab
import com.example.ui.screens.bendahara.InputAnggaranPosDialog
import com.example.ui.screens.petugas.DonaturFormDialog

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BendaharaWorkspaceScreen(
    bendaharaViewModel: BendaharaViewModel,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onLogout)

    val uiState by bendaharaViewModel.uiState.collectAsStateWithLifecycle()
    val bendaharaSnackbarRes by bendaharaViewModel.snackbarMessageRes.collectAsStateWithLifecycle()
    val bendaharaErrorMessage by bendaharaViewModel.errorMessage.collectAsStateWithLifecycle()

    var selectedTab by rememberSaveable { mutableStateOf(BendaharaMenuTab.KAS_SETORAN) }
    var selectedVerifyFilter by rememberSaveable { mutableStateOf(SetoranVerifyFilter.SEMUA) }
    var showAddDonaturDialog by rememberSaveable { mutableStateOf(false) }
    var editingDonatur by remember { mutableStateOf<DonaturEntity?>(null) }
    var isSavingDonatur by rememberSaveable { mutableStateOf(false) }
    var donaturErrorMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var showAddAnggaranDialog by rememberSaveable { mutableStateOf(false) }
    var editingAnggaranPos by remember { mutableStateOf<AnggaranPosEntity?>(null) }
    var isSavingAnggaran by rememberSaveable { mutableStateOf(false) }
    var anggaranErrorMessage by rememberSaveable { mutableStateOf<String?>(null) }

    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    LaunchedEffect(bendaharaSnackbarRes) {
        if (bendaharaSnackbarRes != null) {
            snackbarHostState.showSnackbar(context.getString(bendaharaSnackbarRes!!))
            bendaharaViewModel.clearSnackbar()
        }
    }

    LaunchedEffect(bendaharaErrorMessage) {
        val message = bendaharaErrorMessage
        if (message != null) {
            snackbarHostState.showSnackbar(message)
            bendaharaViewModel.clearErrorMessage()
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
                                text = stringResource(R.string.bendahara_header_subtitle),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    },
                    actions = {
                        TextButton(
                            onClick = onLogout,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("bendahara_logout_button")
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
                        BendaharaMenuTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { selectedTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = bendaharaTabIcon(tab, selected),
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
                                modifier = Modifier.testTag("bendahara_nav_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            },
            floatingActionButton = {
                when (selectedTab) {
                    BendaharaMenuTab.KAS_SETORAN -> Unit
                    BendaharaMenuTab.ANGGARAN -> {
                        FloatingActionButton(
                            onClick = {
                                anggaranErrorMessage = null
                                showAddAnggaranDialog = true
                            },
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.testTag("fab_add_anggaran")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = stringResource(R.string.ben_anggaran_add_fab_desc)
                            )
                        }
                    }
                    BendaharaMenuTab.LAPORAN -> Unit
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
                        BendaharaMenuTab.entries.forEach { tab ->
                            val selected = selectedTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { selectedTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = bendaharaTabIcon(tab, selected),
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                modifier = Modifier.testTag("bendahara_rail_${tab.name.lowercase()}")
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
                        BendaharaMenuTab.KAS_SETORAN -> {
                            BendaharaKasTab(
                                uiState = uiState,
                                selectedFilter = selectedVerifyFilter,
                                onSelectFilter = { selectedVerifyFilter = it },
                                onVerifySetoran = bendaharaViewModel::verifySetoran,
                                onAddDonatur = {
                                    donaturErrorMessage = null
                                    showAddDonaturDialog = true
                                },
                                onEditDonatur = {
                                    donaturErrorMessage = null
                                    editingDonatur = it
                                },
                                onDeleteDonatur = bendaharaViewModel::deleteDonatur
                            )
                        }
                        BendaharaMenuTab.ANGGARAN -> {
                            BendaharaAnggaranTab(
                                uiState = uiState,
                                onEditAnggaranPos = {
                                    anggaranErrorMessage = null
                                    editingAnggaranPos = it
                                },
                                onDeleteAnggaranPos = bendaharaViewModel::deleteAnggaranPos
                            )
                        }
                        BendaharaMenuTab.LAPORAN -> {
                            BendaharaLaporanTab(
                                uiState = uiState,
                                onReportCopied = bendaharaViewModel::showCopiedSnackbar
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
                    bendaharaViewModel.updateDonatur(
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
                    bendaharaViewModel.addDonatur(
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

    if (showAddAnggaranDialog || editingAnggaranPos != null) {
        val targetAnggaran = editingAnggaranPos
        InputAnggaranPosDialog(
            initialItem = targetAnggaran,
            isSaving = isSavingAnggaran,
            errorMessage = anggaranErrorMessage,
            onDismiss = {
                if (!isSavingAnggaran) {
                    showAddAnggaranDialog = false
                    editingAnggaranPos = null
                    anggaranErrorMessage = null
                }
            },
            onSave = { namaPos, kategoriTerkait, targetDana, catatan ->
                if (isSavingAnggaran) return@InputAnggaranPosDialog
                isSavingAnggaran = true
                anggaranErrorMessage = null
                if (targetAnggaran != null) {
                    bendaharaViewModel.updateAnggaranPos(
                        existing = targetAnggaran,
                        namaPos = namaPos,
                        kategoriTerkait = kategoriTerkait,
                        targetDana = targetDana,
                        catatan = catatan,
                        onError = { err ->
                            isSavingAnggaran = false
                            anggaranErrorMessage = err
                        },
                        onComplete = {
                            isSavingAnggaran = false
                            anggaranErrorMessage = null
                            editingAnggaranPos = null
                        }
                    )
                } else {
                    bendaharaViewModel.addAnggaranPos(
                        namaPos = namaPos,
                        kategoriTerkait = kategoriTerkait,
                        targetDana = targetDana,
                        catatan = catatan,
                        onError = { err ->
                            isSavingAnggaran = false
                            anggaranErrorMessage = err
                        },
                        onComplete = {
                            isSavingAnggaran = false
                            anggaranErrorMessage = null
                            showAddAnggaranDialog = false
                        }
                    )
                }
            }
        )
    }
}

private fun bendaharaTabIcon(tab: BendaharaMenuTab, selected: Boolean) = when (tab) {
    BendaharaMenuTab.KAS_SETORAN ->
        if (selected) Icons.Rounded.VerifiedUser else Icons.Outlined.VerifiedUser
    BendaharaMenuTab.ANGGARAN ->
        if (selected) Icons.Rounded.Architecture else Icons.Outlined.Architecture
    BendaharaMenuTab.LAPORAN ->
        if (selected) Icons.Rounded.Assessment else Icons.Outlined.Assessment
}
