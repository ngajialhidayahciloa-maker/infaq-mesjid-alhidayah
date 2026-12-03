package com.example.ui.screens.sekretaris

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AddCard
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.VolunteerActivism
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.local.DonaturEntity
import com.example.data.local.InfaqEntryEntity
import com.example.data.local.PemasukanLainEntity
import com.example.data.local.SetoranEntity
import com.example.data.remote.COLLECTOR_SEKRETARIS_ID
import com.example.data.remote.DonaturDepositStatus
import com.example.ui.PemasukanFilter
import com.example.ui.PemasukanLedgerItem
import com.example.ui.SekretarisUiState
import com.example.ui.components.DeleteConfirmationDialog
import com.example.ui.components.DonaturDepositStatusBadge
import com.example.ui.components.RoleCustodyActionCard
import com.example.ui.components.SetoranProofDetailsBlock
import com.example.util.formatRupiah
import com.example.util.formatTanggalOtomatis
import com.example.util.formatTanggalSingkat
import com.example.util.monthName

@Composable
fun SekretarisPemasukanTab(
    uiState: SekretarisUiState,
    selectedFilter: PemasukanFilter,
    onSelectFilter: (PemasukanFilter) -> Unit,
    onAddDonatur: () -> Unit = {},
    onAddPemasukanLain: () -> Unit = {},
    onSetorKeBendahara: () -> Unit = {},
    onEditPemasukanLain: (PemasukanLainEntity) -> Unit = {},
    onEditDonatur: (DonaturEntity) -> Unit = {},
    onEditSetoran: (SetoranEntity) -> Unit = {},
    onDeletePemasukanLain: (String) -> Unit,
    onDeleteDonatur: (String) -> Unit = {},
    onDeleteSetoran: (String) -> Unit = {},
    onOpenIuranKkPrint: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var pendingDeletePemasukan by remember { mutableStateOf<PemasukanLainEntity?>(null) }
    var pendingDeleteDonatur by remember { mutableStateOf<DonaturEntity?>(null) }
    var pendingDeleteSetoran by remember { mutableStateOf<SetoranEntity?>(null) }

    val displayedItems = remember(uiState, selectedFilter) {
        when (selectedFilter) {
            PemasukanFilter.SEMUA -> buildList {
                uiState.infaqEntries.forEach { add(PemasukanLedgerItem.InfaqKk(it)) }
                uiState.donaturEntries.forEach { add(PemasukanLedgerItem.Donatur(it)) }
                uiState.pemasukanLainEntries.forEach { add(PemasukanLedgerItem.PemasukanLain(it)) }
            }.sortedByDescending { it.sortTimestamp }

            PemasukanFilter.INFAQ_KK ->
                uiState.infaqEntries.map { PemasukanLedgerItem.InfaqKk(it) }
                    .sortedByDescending { it.sortTimestamp }

            PemasukanFilter.DONATUR ->
                uiState.donaturEntries.map { PemasukanLedgerItem.Donatur(it) }
                    .sortedByDescending { it.sortTimestamp }

            PemasukanFilter.PEMASUKAN_LAIN ->
                uiState.pemasukanLainEntries.map { PemasukanLedgerItem.PemasukanLain(it) }
                    .sortedByDescending { it.sortTimestamp }

            PemasukanFilter.SETORAN_PETUGAS ->
                uiState.setoranHistory.map { PemasukanLedgerItem.SetoranPetugas(it) }
                    .sortedByDescending { it.sortTimestamp }
        }
    }

    val displayedTotal = when (selectedFilter) {
        PemasukanFilter.SEMUA -> uiState.totalSaldoMasuk
        PemasukanFilter.INFAQ_KK -> uiState.jumlahInfaqKk
        PemasukanFilter.DONATUR -> uiState.jumlahDonatur
        PemasukanFilter.PEMASUKAN_LAIN -> uiState.jumlahPemasukanLain
        PemasukanFilter.SETORAN_PETUGAS -> uiState.sudahDisetorSemua
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Summary Card
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (selectedFilter == PemasukanFilter.SEMUA) {
                                stringResource(R.string.sek_pemasukan_total)
                            } else {
                                stringResource(selectedFilter.labelRes)
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = formatRupiah(displayedTotal),
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.testTag("sek_pemasukan_total_text")
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${displayedItems.size} catatan",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(50.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.TrendingUp,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
            }
        }

        // Quick Action Row (Catat Donatur | Pemasukan Lain)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FilledTonalButton(
                    onClick = onAddDonatur,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("sek_add_donatur_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VolunteerActivism,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.action_add_donatur))
                }
                OutlinedButton(
                    onClick = onAddPemasukanLain,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("sek_add_pemasukan_lain_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AddCard,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.action_add_pemasukan_lain))
                }
            }
        }

        if (uiState.sekretarisCustody.totalTerkumpul > 0L ||
            uiState.sekretarisCustody.totalDisetor > 0L ||
            selectedFilter == PemasukanFilter.DONATUR ||
            selectedFilter == PemasukanFilter.SETORAN_PETUGAS
        ) {
            item {
                RoleCustodyActionCard(
                    title = stringResource(R.string.role_custody_sekretaris_title),
                    summary = uiState.sekretarisCustody,
                    onSetorClick = onSetorKeBendahara,
                    buttonTestTag = "sek_pemasukan_setor_bendahara_button",
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 720.dp)
                )
            }
        }

        // Filter Chips
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PemasukanFilter.entries.forEach { filter ->
                    FilterChip(
                        selected = selectedFilter == filter,
                        onClick = { onSelectFilter(filter) },
                        label = { Text(stringResource(filter.labelRes)) },
                        modifier = Modifier.testTag("sek_pemasukan_filter_${filter.name.lowercase()}")
                    )
                }
            }
        }

        if (selectedFilter == PemasukanFilter.INFAQ_KK) {
            item {
                OutlinedButton(
                    onClick = onOpenIuranKkPrint,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 720.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("sek_pemasukan_cetak_iuran_kk_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Print,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.sek_iuran_kk_shortcut_btn))
                }
            }
        }

        if (displayedItems.isEmpty()) {
            item {
                Spacer(modifier = Modifier.height(16.dp))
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
                            imageVector = Icons.Rounded.AddCard,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(44.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = stringResource(R.string.sek_pemasukan_empty_title),
                            style = MaterialTheme.typography.titleMedium,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.sek_pemasukan_empty_body),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            items(displayedItems, key = { it.uniqueKey }) { item ->
                val itemModifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp)
                when (item) {
                    is PemasukanLedgerItem.InfaqKk -> LedgerInfaqKkCard(item.entry, itemModifier)
                    is PemasukanLedgerItem.Donatur -> LedgerDonaturCard(
                        donatur = item.entry,
                        depositStatus = uiState.donaturDepositStatuses[item.entry.id],
                        canManage = item.entry.petugasId == COLLECTOR_SEKRETARIS_ID,
                        onEdit = { onEditDonatur(item.entry) },
                        onDelete = { pendingDeleteDonatur = item.entry },
                        modifier = itemModifier
                    )
                    is PemasukanLedgerItem.PemasukanLain -> LedgerPemasukanLainCard(
                        entry = item.entry,
                        onEdit = { onEditPemasukanLain(item.entry) },
                        onDelete = { pendingDeletePemasukan = item.entry },
                        modifier = itemModifier
                    )
                    is PemasukanLedgerItem.SetoranPetugas -> LedgerSetoranPetugasCard(
                        item = item.entry,
                        canManage = item.entry.petugasId == COLLECTOR_SEKRETARIS_ID && !item.entry.verifiedByBendahara,
                        onEdit = { onEditSetoran(item.entry) },
                        onDelete = { pendingDeleteSetoran = item.entry },
                        modifier = itemModifier
                    )
                }
            }
        }
    }

    pendingDeletePemasukan?.let { target ->
        DeleteConfirmationDialog(
            message = stringResource(
                R.string.delete_confirm_body,
                "${target.sumber} (${formatRupiah(target.jumlah)})"
            ),
            onDismiss = { pendingDeletePemasukan = null },
            onConfirm = {
                onDeletePemasukanLain(target.id)
                pendingDeletePemasukan = null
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

    pendingDeleteSetoran?.let { target ->
        DeleteConfirmationDialog(
            message = stringResource(
                R.string.delete_confirm_body,
                "Setoran ke ${target.penerimaSetor} (${formatRupiah(target.jumlahSetor)})"
            ),
            onDismiss = { pendingDeleteSetoran = null },
            onConfirm = {
                onDeleteSetoran(target.id)
                pendingDeleteSetoran = null
            }
        )
    }
}

@Composable
private fun LedgerInfaqKkCard(
    entry: InfaqEntryEntity,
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
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = entry.namaKk,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "RT ${entry.rt}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.CalendarMonth,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = entry.keteranganPeriode.ifBlank {
                            "Minggu ke-${entry.mingguKe} • ${monthName(entry.bulan)} ${entry.tahun}"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "Infaq KK • ${formatTanggalSingkat(entry.createdAtMillis)} • Oleh ${entry.petugasNama}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            Text(
                text = "+${formatRupiah(entry.jumlahSetor)}",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun LedgerDonaturCard(
    donatur: DonaturEntity,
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = donatur.namaDonatur,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.subtab_donatur),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                if (depositStatus != null) {
                    Spacer(modifier = Modifier.height(6.dp))
                    DonaturDepositStatusBadge(status = depositStatus)
                }

                if (donatur.asalAlamat.isNotBlank()) {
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
                            text = donatur.asalAlamat,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (donatur.keterangan.isNotBlank()) {
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = donatur.keterangan,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "${formatTanggalSingkat(donatur.tanggalMillis)} • Oleh ${donatur.petugasNama}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "+${formatRupiah(donatur.jumlahDonasi)}",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
                )
                if (canManage) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onEdit,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("edit_sek_donatur_${donatur.id}")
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
                                .testTag("delete_sek_donatur_${donatur.id}")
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
private fun LedgerPemasukanLainCard(
    entry: PemasukanLainEntity,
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = entry.sumber,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.sek_pemasukan_filter_lain),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                if (entry.keterangan.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = entry.keterangan,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = formatTanggalSingkat(entry.tanggalMillis),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "+${formatRupiah(entry.jumlah)}",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("edit_sek_lain_${entry.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = stringResource(R.string.action_edit),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.sek_pemasukan_delete_desc),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LedgerSetoranPetugasCard(
    item: SetoranEntity,
    canManage: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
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
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = formatTanggalOtomatis(item.tanggalMillis),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "${item.petugasNama} → ${item.penerimaSetor}",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = formatRupiah(item.jumlahSetor),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (canManage) {
                        IconButton(
                            onClick = onEdit,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("edit_sek_setoran_${item.id}")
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
                                .testTag("delete_sek_setoran_${item.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = stringResource(R.string.setor_delete_desc),
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }

            SetoranProofDetailsBlock(item = item)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InputPemasukanLainDialog(
    initialItem: PemasukanLainEntity? = null,
    isSaving: Boolean = false,
    errorMessage: String? = null,
    onDismiss: () -> Unit,
    onSave: (tanggalMillis: Long, sumber: String, jumlah: Long, keterangan: String) -> Unit
) {
    val formKey = initialItem?.id ?: "new"
    val isEditMode = initialItem != null
    val autoDateMillis by rememberSaveable(formKey) {
        mutableLongStateOf(initialItem?.tanggalMillis ?: System.currentTimeMillis())
    }
    var sumber by rememberSaveable(formKey) { mutableStateOf(initialItem?.sumber.orEmpty()) }
    var amountInput by rememberSaveable(formKey) {
        mutableStateOf(initialItem?.jumlah?.takeIf { it > 0L }?.toString().orEmpty())
    }
    var keterangan by rememberSaveable(formKey) { mutableStateOf(initialItem?.keterangan.orEmpty()) }
    var errorResId by rememberSaveable(formKey) { mutableStateOf<Int?>(null) }

    Dialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
                .widthIn(max = 560.dp),
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 4.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(
                            if (isEditMode) {
                                R.string.sek_pemasukan_edit_form_title
                            } else {
                                R.string.sek_pemasukan_form_title
                            }
                        ),
                        style = MaterialTheme.typography.titleLarge
                    )
                    TextButton(
                        onClick = onDismiss,
                        enabled = !isSaving,
                        modifier = Modifier.testTag("sek_pemasukan_cancel_button")
                    ) {
                        Text(stringResource(R.string.action_cancel))
                    }
                }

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

                // Tanggal otomatis
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EventAvailable,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = stringResource(R.string.setor_auto_date_label),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                            )
                            Text(
                                text = formatTanggalOtomatis(autoDateMillis),
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }

                // Quick suggestions for Sumber Pemasukan
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = sumber,
                        onValueChange = {
                            sumber = it
                            errorResId = null
                        },
                        label = { Text(stringResource(R.string.sek_pemasukan_sumber_label)) },
                        placeholder = { Text(stringResource(R.string.sek_pemasukan_sumber_placeholder)) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sek_pemasukan_sumber_input")
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(
                            "Kotak Amal Jum'at",
                            "Transfer Rekening DKM",
                            "Sumbangan Lain"
                        ).forEach { preset ->
                            SuggestionChip(
                                onClick = {
                                    sumber = preset
                                    errorResId = null
                                },
                                label = { Text(preset) }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = amountInput,
                    onValueChange = { raw ->
                        val digits = raw.filter(Char::isDigit)
                        if (digits.length <= 12) {
                            amountInput = digits
                            errorResId = null
                        }
                    },
                    label = { Text(stringResource(R.string.sek_pemasukan_jumlah_label)) },
                    prefix = { Text("Rp ") },
                    supportingText = {
                        val parsed = amountInput.toLongOrNull() ?: 0L
                        if (parsed > 0L) {
                            Text(formatRupiah(parsed))
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sek_pemasukan_jumlah_input")
                )

                OutlinedTextField(
                    value = keterangan,
                    onValueChange = { keterangan = it },
                    label = { Text(stringResource(R.string.sek_pemasukan_ket_label)) },
                    placeholder = { Text(stringResource(R.string.sek_pemasukan_ket_placeholder)) },
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sek_pemasukan_ket_input")
                )

                if (errorResId != null) {
                    Text(
                        text = stringResource(errorResId!!),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.testTag("sek_pemasukan_form_error")
                    )
                }

                Button(
                    onClick = {
                        if (isSaving) return@Button
                        val parsedAmount = amountInput.toLongOrNull() ?: 0L
                        when {
                            sumber.isBlank() -> errorResId = R.string.sek_pemasukan_error_sumber
                            parsedAmount <= 0L -> errorResId = R.string.sek_pemasukan_error_jumlah
                            else -> onSave(
                                if (isEditMode) autoDateMillis else System.currentTimeMillis(),
                                sumber.trim(),
                                parsedAmount,
                                keterangan.trim()
                            )
                        }
                    },
                    enabled = !isSaving,
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("sek_pemasukan_save_button")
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
                        Text(
                            stringResource(
                                if (isEditMode) {
                                    R.string.action_save_changes
                                } else {
                                    R.string.sek_pemasukan_save_button
                                }
                            )
                        )
                    }
                }
            }
        }
    }
}
