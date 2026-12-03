package com.example.ui.screens.bendahara

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AddCard
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Store
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.VolunteerActivism
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.local.DonaturEntity
import com.example.data.local.PemasukanLainEntity
import com.example.data.local.PengeluaranEntity
import com.example.data.local.STATUS_PENGELUARAN_DITOLAK
import com.example.data.local.SetoranEntity
import com.example.data.remote.COLLECTOR_BENDAHARA_ID
import com.example.data.remote.DonaturDepositStatus
import com.example.data.remote.OfficerCustodySummary
import com.example.data.remote.RoleCustodySummary
import com.example.ui.BendaharaUiState
import com.example.ui.SetoranVerifyFilter
import com.example.ui.components.AutoFitCurrencyText
import com.example.ui.components.DeleteConfirmationDialog
import com.example.ui.components.DonaturDepositStatusBadge
import com.example.ui.components.SignaturePreviewCanvas
import com.example.ui.screens.sekretaris.PengeluaranStatusBadge
import com.example.util.formatRupiah
import com.example.util.formatTanggalOtomatis
import com.example.util.formatTanggalSingkat

private enum class BendaharaAuditSubTab {
    SETORAN,
    DONATUR,
    PENGELUARAN,
    MASUK_LAIN
}

@Composable
fun BendaharaKasTab(
    uiState: BendaharaUiState,
    selectedFilter: SetoranVerifyFilter,
    onSelectFilter: (SetoranVerifyFilter) -> Unit,
    onVerifySetoran: (setoranId: String, verified: Boolean, catatan: String) -> Unit,
    onAddDonatur: () -> Unit = {},
    onEditDonatur: (DonaturEntity) -> Unit = {},
    onDeleteDonatur: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var setoranToVerify by remember { mutableStateOf<SetoranEntity?>(null) }
    var pendingDeleteDonatur by remember { mutableStateOf<DonaturEntity?>(null) }
    var activeSubTab by rememberSaveable { mutableStateOf(BendaharaAuditSubTab.SETORAN) }

    val filteredSetoran = remember(uiState.setoranHistory, selectedFilter) {
        when (selectedFilter) {
            SetoranVerifyFilter.SEMUA -> uiState.setoranHistory
            SetoranVerifyFilter.MENUNGGU -> uiState.setoranHistory.filter { !it.verifiedByBendahara }
            SetoranVerifyFilter.TERVERIFIKASI -> uiState.setoranHistory.filter { it.verifiedByBendahara }
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Hero Card 1: Sisa Saldo Pembangunan (Saldo Murni Terkumpul - Semua Pengeluaran)
        item {
            val isNegativeBalance = uiState.sisaSaldo < 0L
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp)
                    .testTag("ben_kas_sisa_saldo_card"),
                shape = RoundedCornerShape(22.dp),
                color = if (isNegativeBalance) {
                    MaterialTheme.colorScheme.errorContainer
                } else {
                    MaterialTheme.colorScheme.primaryContainer
                },
                border = BorderStroke(
                    width = 1.dp,
                    color = if (isNegativeBalance) {
                        MaterialTheme.colorScheme.error.copy(alpha = 0.35f)
                    } else {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                    }
                )
            ) {
                val contentColor = if (isNegativeBalance) {
                    MaterialTheme.colorScheme.onErrorContainer
                } else {
                    MaterialTheme.colorScheme.onPrimaryContainer
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.ben_kas_sisa_saldo_label),
                                style = MaterialTheme.typography.labelLarge,
                                color = contentColor.copy(alpha = 0.85f)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = formatRupiah(uiState.sisaSaldo),
                                style = MaterialTheme.typography.headlineLarge.copy(
                                    fontWeight = FontWeight.Bold
                                ),
                                color = contentColor,
                                modifier = Modifier.testTag("ben_kas_sisa_saldo_text")
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = stringResource(R.string.ben_kas_sisa_saldo_desc),
                                style = MaterialTheme.typography.labelSmall,
                                color = contentColor.copy(alpha = 0.78f)
                            )
                        }

                        Spacer(modifier = Modifier.width(12.dp))

                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    if (isNegativeBalance) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    }
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AccountBalance,
                                contentDescription = null,
                                tint = if (isNegativeBalance) {
                                    MaterialTheme.colorScheme.onError
                                } else {
                                    MaterialTheme.colorScheme.onPrimary
                                },
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        BalanceSubPill(
                            label = stringResource(R.string.ben_kas_total_terkumpul_label),
                            value = formatRupiah(uiState.totalDanaTerkumpul),
                            contentColor = contentColor,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("ben_kas_total_terkumpul_pill")
                        )
                        BalanceSubPill(
                            label = stringResource(R.string.ben_kas_total_pengeluaran_label),
                            value = formatRupiah(uiState.totalPengeluaran),
                            contentColor = if (uiState.totalPengeluaran > 0L) {
                                MaterialTheme.colorScheme.error
                            } else {
                                contentColor
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("ben_kas_total_pengeluaran_pill")
                        )
                    }
                }
            }
        }

        // Hero Card 2: Kas Terverifikasi di Bendahara + Custody Strip
        item {
            val isVerifiedNegative = uiState.kasTerverifikasiDiBendahara < 0L
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp)
                    .testTag("ben_kas_hero_card"),
                shape = RoundedCornerShape(18.dp),
                color = if (isVerifiedNegative) {
                    MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.8f)
                } else {
                    MaterialTheme.colorScheme.secondaryContainer
                },
                border = BorderStroke(
                    width = 1.dp,
                    color = if (isVerifiedNegative) {
                        MaterialTheme.colorScheme.error.copy(alpha = 0.35f)
                    } else {
                        MaterialTheme.colorScheme.secondary.copy(alpha = 0.25f)
                    }
                )
            ) {
                val contentColor = if (isVerifiedNegative) {
                    MaterialTheme.colorScheme.onErrorContainer
                } else {
                    MaterialTheme.colorScheme.onSecondaryContainer
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.ben_kas_verified_cash_label),
                            style = MaterialTheme.typography.labelLarge,
                            color = contentColor.copy(alpha = 0.85f)
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = formatRupiah(uiState.kasTerverifikasiDiBendahara),
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Bold
                            ),
                            color = contentColor,
                            modifier = Modifier.testTag("ben_kas_verified_total_text")
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = stringResource(R.string.ben_kas_verified_cash_desc),
                            style = MaterialTheme.typography.labelSmall,
                            color = contentColor.copy(alpha = 0.78f)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Icon(
                        imageVector = Icons.Rounded.VerifiedUser,
                        contentDescription = null,
                        tint = if (isVerifiedNegative) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.secondary
                        },
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        }

        // Custody Status Strip: Menunggu Verifikasi & Di Tangan Petugas
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CustodySummaryCard(
                    label = stringResource(R.string.ben_kas_pending_label),
                    amount = formatRupiah(uiState.menungguVerifikasi),
                    highlighted = uiState.menungguVerifikasi > 0L,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ben_kas_pending_card")
                )
                CustodySummaryCard(
                    label = stringResource(R.string.ben_kas_petugas_held_label),
                    amount = formatRupiah(uiState.diTanganPetugas),
                    highlighted = uiState.diTanganPetugas > 0L,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ben_kas_petugas_held_card")
                )
            }
        }

        if (uiState.officerCustodySummaries.isNotEmpty()) {
            item {
                BendaharaOfficerCustodyCard(
                    summaries = uiState.officerCustodySummaries,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 720.dp)
                )
            }
        }

        if (uiState.roleCustodySummaries.any { it.totalTerkumpul > 0L || it.totalDisetor > 0L }) {
            item {
                BendaharaRoleCustodyCard(
                    summaries = uiState.roleCustodySummaries,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 720.dp)
                )
            }
        }

        // Section Header & Audit Switcher (Setoran | Donatur | Pengeluaran | Masuk Lain)
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp)
                    .padding(top = 6.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AccountBalanceWallet,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.ben_kas_list_title),
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    FilledTonalButton(
                        onClick = onAddDonatur,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("ben_add_donatur_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VolunteerActivism,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.action_add_donatur))
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = activeSubTab == BendaharaAuditSubTab.SETORAN,
                        onClick = { activeSubTab = BendaharaAuditSubTab.SETORAN },
                        label = { Text("${stringResource(R.string.ben_kas_tab_setoran)} (${uiState.setoranHistory.size})") },
                        modifier = Modifier.testTag("ben_audit_tab_setoran")
                    )
                    FilterChip(
                        selected = activeSubTab == BendaharaAuditSubTab.DONATUR,
                        onClick = { activeSubTab = BendaharaAuditSubTab.DONATUR },
                        label = { Text("${stringResource(R.string.ben_kas_tab_donatur)} (${uiState.donaturEntries.size})") },
                        modifier = Modifier.testTag("ben_audit_tab_donatur")
                    )
                    FilterChip(
                        selected = activeSubTab == BendaharaAuditSubTab.PENGELUARAN,
                        onClick = { activeSubTab = BendaharaAuditSubTab.PENGELUARAN },
                        label = { Text("${stringResource(R.string.ben_kas_tab_pengeluaran)} (${uiState.pengeluaranEntries.size})") },
                        modifier = Modifier.testTag("ben_audit_tab_pengeluaran")
                    )
                    FilterChip(
                        selected = activeSubTab == BendaharaAuditSubTab.MASUK_LAIN,
                        onClick = { activeSubTab = BendaharaAuditSubTab.MASUK_LAIN },
                        label = { Text("${stringResource(R.string.ben_kas_tab_masuk_lain)} (${uiState.pemasukanLainEntries.size})") },
                        modifier = Modifier.testTag("ben_audit_tab_masuk_lain")
                    )
                }

                if (activeSubTab == BendaharaAuditSubTab.SETORAN) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SetoranVerifyFilter.entries.forEach { filter ->
                            FilterChip(
                                selected = selectedFilter == filter,
                                onClick = { onSelectFilter(filter) },
                                label = { Text(stringResource(filter.labelRes)) },
                                modifier = Modifier.testTag("ben_kas_filter_${filter.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        }

        when (activeSubTab) {
            BendaharaAuditSubTab.SETORAN -> {
                if (filteredSetoran.isEmpty()) {
                    item {
                        AuditEmptyCard(
                            icon = Icons.Rounded.VerifiedUser,
                            title = stringResource(R.string.ben_kas_empty_title),
                            body = stringResource(R.string.ben_kas_empty_body)
                        )
                    }
                } else {
                    items(filteredSetoran, key = { "setor_${it.id}" }) { item ->
                        SetoranVerificationCard(
                            item = item,
                            onVerifyClick = { setoranToVerify = item },
                            onUnverifyClick = {
                                onVerifySetoran(item.id, false, "")
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 720.dp)
                        )
                    }
                }
            }

            BendaharaAuditSubTab.DONATUR -> {
                if (uiState.donaturEntries.isEmpty()) {
                    item {
                        AuditEmptyCard(
                            icon = Icons.Rounded.VolunteerActivism,
                            title = stringResource(R.string.ben_kas_donatur_empty_title),
                            body = stringResource(R.string.ben_kas_donatur_empty_body)
                        )
                    }
                } else {
                    items(uiState.donaturEntries, key = { "don_${it.id}" }) { donatur ->
                        BendaharaDonaturAuditCard(
                            item = donatur,
                            depositStatus = uiState.donaturDepositStatuses[donatur.id],
                            canManage = donatur.petugasId == COLLECTOR_BENDAHARA_ID,
                            onEdit = { onEditDonatur(donatur) },
                            onDelete = { pendingDeleteDonatur = donatur },
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 720.dp)
                        )
                    }
                }
            }

            BendaharaAuditSubTab.PENGELUARAN -> {
                if (uiState.pendingPengeluaranCount > 0) {
                    item {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 720.dp),
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.sek_pengeluaran_pending_info,
                                    formatRupiah(uiState.pendingPengeluaranTotal),
                                    uiState.pendingPengeluaranCount
                                ),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                            )
                        }
                    }
                }
                if (uiState.pengeluaranEntries.isEmpty()) {
                    item {
                        AuditEmptyCard(
                            icon = Icons.Rounded.Payments,
                            title = stringResource(R.string.ben_kas_pengeluaran_empty_title),
                            body = stringResource(R.string.ben_kas_pengeluaran_empty_body)
                        )
                    }
                } else {
                    items(uiState.pengeluaranEntries, key = { "out_${it.id}" }) { item ->
                        BendaharaPengeluaranAuditCard(
                            item = item,
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 720.dp)
                        )
                    }
                }
            }

            BendaharaAuditSubTab.MASUK_LAIN -> {
                if (uiState.pemasukanLainEntries.isEmpty()) {
                    item {
                        AuditEmptyCard(
                            icon = Icons.Rounded.AddCard,
                            title = stringResource(R.string.ben_kas_masuk_lain_empty_title),
                            body = stringResource(R.string.ben_kas_masuk_lain_empty_body)
                        )
                    }
                } else {
                    items(uiState.pemasukanLainEntries, key = { "in_lain_${it.id}" }) { item ->
                        BendaharaPemasukanLainAuditCard(
                            item = item,
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 720.dp)
                        )
                    }
                }
            }
        }
    }

    val targetSetoran = setoranToVerify
    if (targetSetoran != null) {
        VerifySetoranDialog(
            setoran = targetSetoran,
            onDismiss = { setoranToVerify = null },
            onConfirm = { note ->
                onVerifySetoran(targetSetoran.id, true, note)
                setoranToVerify = null
            }
        )
    }

    pendingDeleteDonatur?.let { target ->
        DeleteConfirmationDialog(
            message = stringResource(
                R.string.delete_confirm_body,
                "${target.namaDonatur} (${formatRupiah(target.jumlahDonasi)})"
            ),
            onDismiss = { pendingDeleteDonatur = null },
            onConfirm = {
                onDeleteDonatur(target.id)
                pendingDeleteDonatur = null
            }
        )
    }
}

@Composable
private fun BendaharaDonaturAuditCard(
    item: DonaturEntity,
    depositStatus: DonaturDepositStatus?,
    canManage: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.namaDonatur,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (depositStatus != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    DonaturDepositStatusBadge(status = depositStatus)
                }
                if (item.asalAlamat.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.LocationOn,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = item.asalAlamat,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (item.keterangan.isNotBlank()) {
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = item.keterangan,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${formatTanggalSingkat(item.tanggalMillis)} • Oleh ${item.petugasNama}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "+${formatRupiah(item.jumlahDonasi)}",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
                )
                if (canManage) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onEdit,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("edit_ben_donatur_${item.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = stringResource(R.string.action_edit),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("delete_ben_donatur_${item.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = stringResource(R.string.donatur_delete_desc),
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BalanceSubPill(
    label: String,
    value: String,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            AutoFitCurrencyText(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = contentColor,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun AuditEmptyCard(
    icon: ImageVector,
    title: String,
    body: String
) {
    Spacer(modifier = Modifier.height(10.dp))
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 520.dp),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier.padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(44.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun BendaharaPengeluaranAuditCard(
    item: PengeluaranEntity,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = item.kategori,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    PengeluaranStatusBadge(status = item.statusPersetujuan)
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = item.uraian,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (item.penerima.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Store,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = item.penerima,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (item.keterangan.isNotBlank()) {
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = item.keterangan,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (item.catatanKetua.isNotBlank()) {
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = "Catatan Ketua: ${item.catatanKetua}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (item.statusPersetujuan == STATUS_PENGELUARAN_DITOLAK) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.primary
                        }
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = formatTanggalSingkat(item.tanggalMillis),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            Text(
                text = "-${formatRupiah(item.jumlah)}",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.error
            )
        }
    }
}

@Composable
private fun BendaharaPemasukanLainAuditCard(
    item: PemasukanLainEntity,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.sumber,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (item.keterangan.isNotBlank()) {
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = item.keterangan,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = formatTanggalSingkat(item.tanggalMillis),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            Text(
                text = "+${formatRupiah(item.jumlah)}",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun CustodySummaryCard(
    label: String,
    amount: String,
    highlighted: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = if (highlighted) {
            MaterialTheme.colorScheme.tertiaryContainer
        } else {
            MaterialTheme.colorScheme.surface
        },
        border = if (highlighted) {
            null
        } else {
            BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
        }
    ) {
        val textColor = if (highlighted) {
            MaterialTheme.colorScheme.onTertiaryContainer
        } else {
            MaterialTheme.colorScheme.onSurface
        }
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = textColor.copy(alpha = 0.8f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            AutoFitCurrencyText(
                text = amount,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = textColor,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun SetoranVerificationCard(
    item: SetoranEntity,
    onVerifyClick: () -> Unit,
    onUnverifyClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        border = BorderStroke(
            width = 1.dp,
            color = if (item.verifiedByBendahara) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
            } else {
                MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
            }
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Surface(
                        color = if (item.verifiedByBendahara) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.tertiaryContainer
                        },
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (item.verifiedByBendahara) {
                                    Icons.Rounded.CheckCircle
                                } else {
                                    Icons.Rounded.HourglassTop
                                },
                                contentDescription = null,
                                tint = if (item.verifiedByBendahara) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onTertiaryContainer
                                },
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = stringResource(
                                    if (item.verifiedByBendahara) {
                                        R.string.ben_kas_badge_verified
                                    } else {
                                        R.string.ben_kas_badge_pending
                                    }
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (item.verifiedByBendahara) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onTertiaryContainer
                                }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "${item.petugasNama} → ${item.penerimaSetor}",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = formatTanggalOtomatis(item.tanggalMillis),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Text(
                    text = formatRupiah(item.jumlahSetor),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
                )
            }

            if (item.verifiedByBendahara && item.verifiedAtMillis != null) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Disahkan: ${formatTanggalSingkat(item.verifiedAtMillis)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        if (item.catatanBendahara.isNotBlank()) {
                            Text(
                                text = "Catatan: ${item.catatanBendahara}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SignatureBoxPreview(
                    caption = "TTD Penyetor",
                    encodedSignature = item.tandaTanganPenyetor,
                    modifier = Modifier.weight(1f)
                )
                SignatureBoxPreview(
                    caption = "TTD Penerima",
                    encodedSignature = item.tandaTanganPenerima,
                    modifier = Modifier.weight(1f)
                )
            }

            if (item.verifiedByBendahara) {
                OutlinedButton(
                    onClick = onUnverifyClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("ben_unverify_button_${item.id}")
                ) {
                    Text(stringResource(R.string.ben_kas_unverify_button))
                }
            } else {
                Button(
                    onClick = onVerifyClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("ben_verify_button_${item.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VerifiedUser,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.ben_kas_verify_button))
                }
            }
        }
    }
}

@Composable
private fun SignatureBoxPreview(
    caption: String,
    encodedSignature: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = caption,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp)
                .background(
                    color = MaterialTheme.colorScheme.background,
                    shape = RoundedCornerShape(10.dp)
                )
                .padding(6.dp)
        ) {
            SignaturePreviewCanvas(
                encodedSignature = encodedSignature,
                strokeColor = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun VerifySetoranDialog(
    setoran: SetoranEntity,
    onDismiss: () -> Unit,
    onConfirm: (note: String) -> Unit
) {
    var note by rememberSaveable { mutableStateOf("") }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .widthIn(max = 480.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.ben_kas_verify_dialog_title),
                        style = MaterialTheme.typography.titleLarge
                    )
                    TextButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("ben_verify_cancel_button")
                    ) {
                        Text(stringResource(R.string.action_cancel))
                    }
                }

                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = formatRupiah(setoran.jumlahSetor),
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "${setoran.petugasNama} → ${setoran.penerimaSetor} • ${formatTanggalSingkat(setoran.tanggalMillis)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                        )
                    }
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text(stringResource(R.string.ben_kas_verify_note_label)) },
                    placeholder = { Text(stringResource(R.string.ben_kas_verify_note_placeholder)) },
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("ben_verify_note_input")
                )

                Button(
                    onClick = { onConfirm(note.trim()) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("ben_verify_confirm_button")
                ) {
                    Text(stringResource(R.string.ben_kas_verify_confirm))
                }
            }
        }
    }
}

@Composable
private fun BendaharaOfficerCustodyCard(
    summaries: List<OfficerCustodySummary>,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.testTag("ben_officer_custody_card"),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = stringResource(R.string.petugas_custody_breakdown_title),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                summaries.forEach { summary ->
                    val hasCashInHand = summary.kasDiTangan > 0L
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ben_custody_${summary.officerId}"),
                        shape = RoundedCornerShape(12.dp),
                        color = if (hasCashInHand) {
                            MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        }
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = summary.officerName,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            BendaharaCustodyLine(
                                label = stringResource(R.string.petugas_custody_held),
                                value = formatRupiah(summary.kasDiTangan),
                                valueColor = if (hasCashInHand) {
                                    MaterialTheme.colorScheme.onTertiaryContainer
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                                emphasized = true
                            )
                            BendaharaCustodyLine(
                                label = stringResource(R.string.petugas_custody_deposited),
                                value = formatRupiah(summary.totalDisetor),
                                valueColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                emphasized = false
                            )
                            BendaharaCustodyLine(
                                label = stringResource(R.string.petugas_custody_verified),
                                value = formatRupiah(summary.totalTerverifikasi),
                                valueColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                emphasized = false
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BendaharaRoleCustodyCard(
    summaries: List<RoleCustodySummary>,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.testTag("ben_role_custody_card"),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = stringResource(R.string.role_custody_breakdown_title),
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                summaries.forEach { summary ->
                    val hasCashInHand = summary.kasDiTangan > 0L
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ben_role_custody_${summary.collectorId}"),
                        shape = RoundedCornerShape(12.dp),
                        color = if (hasCashInHand) {
                            MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        }
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = summary.collectorName,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            BendaharaCustodyLine(
                                label = stringResource(R.string.petugas_custody_held),
                                value = formatRupiah(summary.kasDiTangan),
                                valueColor = if (hasCashInHand) {
                                    MaterialTheme.colorScheme.onTertiaryContainer
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                                emphasized = true
                            )
                            BendaharaCustodyLine(
                                label = stringResource(R.string.petugas_custody_deposited),
                                value = formatRupiah(summary.totalDisetor),
                                valueColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                emphasized = false
                            )
                            BendaharaCustodyLine(
                                label = stringResource(R.string.petugas_custody_verified),
                                value = formatRupiah(summary.totalTerverifikasi),
                                valueColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                emphasized = false
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BendaharaCustodyLine(
    label: String,
    value: String,
    valueColor: Color,
    emphasized: Boolean
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = if (emphasized) {
                MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
            } else {
                MaterialTheme.typography.labelSmall
            },
            color = if (emphasized) valueColor else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(8.dp))
        AutoFitCurrencyText(
            text = value,
            style = if (emphasized) {
                MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
            } else {
                MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
            },
            color = valueColor,
            textAlign = TextAlign.End,
            contentAlignment = Alignment.CenterEnd
        )
    }
}
