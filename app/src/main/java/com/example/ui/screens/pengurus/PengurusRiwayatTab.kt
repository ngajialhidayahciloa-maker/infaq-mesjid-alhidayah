package com.example.ui.screens.pengurus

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
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.DonaturEntity
import com.example.data.local.SetoranEntity
import com.example.ui.PengurusHistoryFilter
import com.example.ui.PengurusTimelineItem
import com.example.ui.PengurusUiState
import com.example.ui.components.DeleteConfirmationDialog
import com.example.ui.components.DonaturDepositStatusBadge
import com.example.ui.components.RoleCustodyActionCard
import com.example.ui.components.SetoranProofDetailsBlock
import com.example.util.formatRupiah
import com.example.util.formatTanggalSingkat

@Composable
fun PengurusRiwayatTab(
    uiState: PengurusUiState,
    selectedFilter: PengurusHistoryFilter,
    onSelectFilter: (PengurusHistoryFilter) -> Unit,
    onSetorKeBendahara: () -> Unit = {},
    onEditDonatur: (DonaturEntity) -> Unit = {},
    onEditSetoran: (SetoranEntity) -> Unit = {},
    onDeleteDonatur: (String) -> Unit = {},
    onDeleteSetoran: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var pendingDeleteItem by remember { mutableStateOf<PengurusTimelineItem?>(null) }
    val filteredItems = remember(uiState.timelineItems, selectedFilter) {
        if (selectedFilter == PengurusHistoryFilter.SEMUA) {
            uiState.timelineItems
        } else {
            uiState.timelineItems.filter { it.filterCategory == selectedFilter }
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PengurusHistoryFilter.entries.forEach { filter ->
                    FilterChip(
                        selected = selectedFilter == filter,
                        onClick = { onSelectFilter(filter) },
                        label = { Text(stringResource(filter.labelRes)) },
                        modifier = Modifier.testTag("peng_riwayat_filter_${filter.name.lowercase()}")
                    )
                }
            }
        }

        if (selectedFilter == PengurusHistoryFilter.SETORAN_PETUGAS ||
            uiState.pengurusCustody.totalTerkumpul > 0L ||
            uiState.pengurusCustody.totalDisetor > 0L
        ) {
            item {
                RoleCustodyActionCard(
                    title = stringResource(R.string.role_custody_pengurus_title),
                    summary = uiState.pengurusCustody,
                    onSetorClick = onSetorKeBendahara,
                    buttonTestTag = "peng_riwayat_setor_button",
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 720.dp)
                )
            }
        }

        if (filteredItems.isEmpty()) {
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
                            imageVector = Icons.Rounded.History,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(44.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = stringResource(R.string.peng_riwayat_empty_title),
                            style = MaterialTheme.typography.titleMedium,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.peng_riwayat_empty_body),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            items(filteredItems, key = { it.uniqueKey }) { item ->
                val editDonatur = item.editDonaturEntity
                val editSetoran = item.editSetoranEntity
                PengurusTimelineCard(
                    item = item,
                    onEditClick = when {
                        editDonatur != null -> ({ onEditDonatur(editDonatur) })
                        editSetoran != null -> ({ onEditSetoran(editSetoran) })
                        else -> null
                    },
                    onDeleteClick = if (item.deleteDonaturId != null || item.deleteSetoranId != null) {
                        { pendingDeleteItem = item }
                    } else {
                        null
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 720.dp)
                )
            }
        }
    }

    pendingDeleteItem?.let { target ->
        val donaturId = target.deleteDonaturId
        val setoranId = target.deleteSetoranId
        if (donaturId != null || setoranId != null) {
            DeleteConfirmationDialog(
                message = stringResource(
                    R.string.delete_confirm_body,
                    "${target.title} (${formatRupiah(target.amount)})"
                ),
                onDismiss = { pendingDeleteItem = null },
                onConfirm = {
                    if (donaturId != null) {
                        onDeleteDonatur(donaturId)
                    } else if (setoranId != null) {
                        onDeleteSetoran(setoranId)
                    }
                    pendingDeleteItem = null
                }
            )
        }
    }
}

@Composable
private fun PengurusTimelineCard(
    item: PengurusTimelineItem,
    onEditClick: (() -> Unit)? = null,
    onDeleteClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val icon = when {
        item.isNeutralSetoran -> Icons.Rounded.SwapHoriz
        item.isIncome -> Icons.AutoMirrored.Rounded.TrendingUp
        else -> Icons.AutoMirrored.Rounded.TrendingDown
    }
    val badgeBg = when {
        item.isNeutralSetoran -> MaterialTheme.colorScheme.secondaryContainer
        item.isIncome -> MaterialTheme.colorScheme.primaryContainer
        else -> MaterialTheme.colorScheme.errorContainer
    }
    val accentColor = when {
        item.isNeutralSetoran -> MaterialTheme.colorScheme.secondary
        item.isIncome -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.error
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(badgeBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (item.donaturDepositStatus != null) {
                        Spacer(modifier = Modifier.height(4.dp))
                        DonaturDepositStatusBadge(status = item.donaturDepositStatus)
                        Spacer(modifier = Modifier.height(2.dp))
                    }
                    if (item.subtitle.isNotBlank()) {
                        Text(
                            text = item.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "${item.badgeLabel} • ${formatTanggalSingkat(item.timestampMillis)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                val prefix = when {
                    item.isNeutralSetoran -> ""
                    item.isIncome -> "+"
                    else -> "-"
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "$prefix${formatRupiah(item.amount)}",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = accentColor
                    )
                    if (onEditClick != null || (onDeleteClick != null && (item.deleteDonaturId != null || item.deleteSetoranId != null))) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (onEditClick != null) {
                                IconButton(
                                    onClick = onEditClick,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag(
                                            if (item.editDonaturEntity != null) {
                                                "edit_peng_donatur_${item.editDonaturEntity.id}"
                                            } else {
                                                "edit_peng_setoran_${item.editSetoranEntity?.id.orEmpty()}"
                                            }
                                        )
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = stringResource(R.string.action_edit),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            if (onDeleteClick != null && (item.deleteDonaturId != null || item.deleteSetoranId != null)) {
                                IconButton(
                                    onClick = onDeleteClick,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag(
                                            if (item.deleteDonaturId != null) {
                                                "delete_peng_donatur_${item.deleteDonaturId}"
                                            } else {
                                                "delete_peng_setoran_${item.deleteSetoranId}"
                                            }
                                        )
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = stringResource(
                                            if (item.deleteDonaturId != null) {
                                                R.string.donatur_delete_desc
                                            } else {
                                                R.string.setor_delete_desc
                                            }
                                        ),
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (item.setoranEntity != null) {
                SetoranProofDetailsBlock(item = item.setoranEntity)
            }
        }
    }
}
