package com.example.ui.screens.petugas

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PersonSearch
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.VolunteerActivism
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.local.DonaturEntity
import com.example.data.local.InfaqEntryEntity
import com.example.data.local.InfaqWeekSlotEntity
import com.example.data.local.KkEntity
import com.example.data.remote.DEFAULT_OFFICER_1_NAME
import com.example.data.remote.DEFAULT_OFFICER_2_NAME
import com.example.data.remote.OFFICER_1_ID
import com.example.data.remote.OFFICER_2_ID
import com.example.data.remote.isOfficerCollectorId
import com.example.data.remote.normalizeOfficerId
import com.example.ui.InputDataSubTab
import com.example.ui.components.DeleteConfirmationDialog
import com.example.util.INDONESIAN_MONTHS
import com.example.util.KkBillingFilter
import com.example.util.KkOfficerFilter
import com.example.util.WEEKLY_INFAQ_RATE
import com.example.util.WeekPeriod
import com.example.util.buildPaidPeriodsByKkId
import com.example.util.calculateInfaqCoveragePlan
import com.example.util.computeCoveredWeeks
import com.example.util.currentWeekPeriod
import com.example.util.filterKkList
import com.example.util.formatInfaqPeriodSummary
import com.example.util.formatRupiah
import com.example.util.formatTanggalSingkat
import com.example.util.isKkPaidForWeek
import com.example.util.monthName
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun InputDataTab(
    selectedSubTab: InputDataSubTab,
    onSelectSubTab: (InputDataSubTab) -> Unit,
    entries: List<InfaqEntryEntity>,
    donaturEntries: List<DonaturEntity>,
    totalInfaqKk: Long,
    totalDonatur: Long,
    totalCollected: Long,
    activeOfficerId: String = OFFICER_1_ID,
    officer1Name: String = DEFAULT_OFFICER_1_NAME,
    officer2Name: String = DEFAULT_OFFICER_2_NAME,
    onEditEntry: (InfaqEntryEntity) -> Unit,
    onDeleteEntry: (String) -> Unit,
    onAddDonatur: () -> Unit = {},
    onEditDonatur: (DonaturEntity) -> Unit,
    onDeleteDonatur: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var officerFilter by rememberSaveable(activeOfficerId) {
        mutableStateOf(
            if (normalizeOfficerId(activeOfficerId) == OFFICER_2_ID) {
                KkOfficerFilter.OFFICER_2
            } else {
                KkOfficerFilter.OFFICER_1
            }
        )
    }
    var pendingDeleteInfaq by remember { mutableStateOf<InfaqEntryEntity?>(null) }
    var pendingDeleteDonatur by remember { mutableStateOf<DonaturEntity?>(null) }

    val filteredEntries = remember(entries, officerFilter) {
        when (officerFilter) {
            KkOfficerFilter.ALL -> entries
            KkOfficerFilter.OFFICER_1 -> entries.filter { normalizeOfficerId(it.petugasId) == OFFICER_1_ID }
            KkOfficerFilter.OFFICER_2 -> entries.filter { normalizeOfficerId(it.petugasId) == OFFICER_2_ID }
        }
    }

    val filteredDonaturEntries = remember(donaturEntries, officerFilter) {
        val officerOnly = donaturEntries.filter { isOfficerCollectorId(it.petugasId) }
        when (officerFilter) {
            KkOfficerFilter.ALL -> officerOnly
            KkOfficerFilter.OFFICER_1 -> officerOnly.filter { normalizeOfficerId(it.petugasId) == OFFICER_1_ID }
            KkOfficerFilter.OFFICER_2 -> officerOnly.filter { normalizeOfficerId(it.petugasId) == OFFICER_2_ID }
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.infaq_total_collected_label),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = formatRupiah(totalCollected),
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (selectedSubTab == InputDataSubTab.INFAQ_KK) {
                                    Icons.Rounded.ReceiptLong
                                } else {
                                    Icons.Rounded.VolunteerActivism
                                },
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = stringResource(R.string.donatur_summary_kk, formatRupiah(totalInfaqKk)),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = stringResource(R.string.donatur_summary_donatur, formatRupiah(totalDonatur)),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }

        // Opsi A: Segmented switch Infaq KK | Donatur
        item {
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp)
            ) {
                SegmentedButton(
                    selected = selectedSubTab == InputDataSubTab.INFAQ_KK,
                    onClick = { onSelectSubTab(InputDataSubTab.INFAQ_KK) },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    modifier = Modifier.testTag("subtab_infaq_kk")
                ) {
                    Text("${stringResource(R.string.subtab_infaq_kk)} (${filteredEntries.size})")
                }
                SegmentedButton(
                    selected = selectedSubTab == InputDataSubTab.DONATUR,
                    onClick = { onSelectSubTab(InputDataSubTab.DONATUR) },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    modifier = Modifier.testTag("subtab_donatur")
                ) {
                    Text("${stringResource(R.string.subtab_donatur)} (${filteredDonaturEntries.size})")
                }
            }
        }

        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = stringResource(R.string.kk_filter_officer_title),
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        FilterChip(
                            selected = officerFilter == KkOfficerFilter.ALL,
                            onClick = { officerFilter = KkOfficerFilter.ALL },
                            label = { Text(stringResource(R.string.sek_pemasukan_filter_all)) },
                            modifier = Modifier.testTag("input_data_filter_all")
                        )
                        FilterChip(
                            selected = officerFilter == KkOfficerFilter.OFFICER_1,
                            onClick = { officerFilter = KkOfficerFilter.OFFICER_1 },
                            label = {
                                Text(
                                    text = officer1Name,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            modifier = Modifier.testTag("input_data_filter_1")
                        )
                        FilterChip(
                            selected = officerFilter == KkOfficerFilter.OFFICER_2,
                            onClick = { officerFilter = KkOfficerFilter.OFFICER_2 },
                            label = {
                                Text(
                                    text = officer2Name,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            modifier = Modifier.testTag("input_data_filter_2")
                        )
                    }
                }
            }
        }

        if (selectedSubTab == InputDataSubTab.INFAQ_KK) {
            if (filteredEntries.isEmpty()) {
                item {
                    EmptyInputSubtabCard(
                        icon = Icons.Rounded.ReceiptLong,
                        title = stringResource(R.string.infaq_empty_title),
                        body = stringResource(R.string.infaq_empty_body)
                    )
                }
            } else {
                items(filteredEntries, key = { "kk_${it.id}" }) { entry ->
                    InfaqEntryCard(
                        entry = entry,
                        onEdit = { onEditEntry(entry) },
                        onDelete = { pendingDeleteInfaq = entry },
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 720.dp)
                    )
                }
            }
        } else {
            item {
                FilledTonalButton(
                    onClick = onAddDonatur,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 720.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("petugas_add_donatur_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VolunteerActivism,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.action_add_donatur))
                }
            }
            if (filteredDonaturEntries.isEmpty()) {
                item {
                    EmptyInputSubtabCard(
                        icon = Icons.Rounded.VolunteerActivism,
                        title = stringResource(R.string.donatur_empty_title),
                        body = stringResource(R.string.donatur_empty_body)
                    )
                }
            } else {
                items(filteredDonaturEntries, key = { "don_${it.id}" }) { donatur ->
                    DonaturEntryCard(
                        donatur = donatur,
                        onEdit = { onEditDonatur(donatur) },
                        onDelete = { pendingDeleteDonatur = donatur },
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 720.dp)
                    )
                }
            }
        }
    }

    pendingDeleteInfaq?.let { target ->
        DeleteConfirmationDialog(
            message = stringResource(
                R.string.delete_confirm_body,
                "Infaq ${target.namaKk} (${formatRupiah(target.jumlahSetor)})"
            ),
            onDismiss = { pendingDeleteInfaq = null },
            onConfirm = {
                onDeleteEntry(target.id)
                pendingDeleteInfaq = null
            }
        )
    }

    pendingDeleteDonatur?.let { target ->
        DeleteConfirmationDialog(
            message = stringResource(
                R.string.delete_confirm_body,
                "Donatur ${target.namaDonatur} (${formatRupiah(target.jumlahDonasi)})"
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
private fun EmptyInputSubtabCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    body: String
) {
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
private fun DonaturEntryCard(
    donatur: DonaturEntity,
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

                if (donatur.asalAlamat.isNotBlank()) {
                    Spacer(modifier = Modifier.height(5.dp))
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
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = donatur.keterangan,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Spacer(modifier = Modifier.height(5.dp))

                Text(
                    text = "${formatTanggalSingkat(donatur.tanggalMillis)} • Oleh ${donatur.petugasNama}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = formatRupiah(donatur.jumlahDonasi),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("edit_donatur_${donatur.id}")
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
                            .testTag("delete_donatur_${donatur.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.donatur_delete_desc),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun InfaqEntryCard(
    entry: InfaqEntryEntity,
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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = entry.namaKk,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.width(8.dp))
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

                Spacer(modifier = Modifier.height(6.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val isPartialEntry = entry.jumlahSetor < WEEKLY_INFAQ_RATE
                    Surface(
                        color = if (isPartialEntry) {
                            MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.8f)
                        } else {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                        },
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = if (isPartialEntry) {
                                    MaterialTheme.colorScheme.onTertiaryContainer
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                                modifier = Modifier.size(11.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (isPartialEntry) {
                                    "Setor ${entry.jumlahMinggu} mgg"
                                } else {
                                    "Lunas ${entry.jumlahMinggu} mgg"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isPartialEntry) {
                                    MaterialTheme.colorScheme.onTertiaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                }
                            )
                        }
                    }

                    Text(
                        text = "${formatTanggalSingkat(entry.createdAtMillis)} • Oleh ${entry.petugasNama}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
                    )
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = formatRupiah(entry.jumlahSetor),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("edit_infaq_${entry.id}")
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
                            .testTag("delete_infaq_${entry.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.infaq_delete_desc),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun InputDataFormDialog(
    kkList: List<KkEntity>,
    paidWeekSlots: List<InfaqWeekSlotEntity>,
    externalConflictMessage: String?,
    isSaving: Boolean = false,
    activeOfficerId: String = OFFICER_1_ID,
    officer1Name: String = DEFAULT_OFFICER_1_NAME,
    officer2Name: String = DEFAULT_OFFICER_2_NAME,
    currentWeekPeriod: WeekPeriod = currentWeekPeriod(),
    paidPeriodsByKkId: Map<String, Set<WeekPeriod>> = buildPaidPeriodsByKkId(paidWeekSlots),
    preselectedKkId: String? = null,
    initialEntry: InfaqEntryEntity? = null,
    onClearExternalConflict: () -> Unit,
    onDismiss: () -> Unit,
    onNavigateToInputKk: () -> Unit,
    onSave: (kk: KkEntity, mingguKe: Int, bulan: Int, tahun: Int, jumlahSetor: Long) -> Unit
) {
    val calendar = remember { Calendar.getInstance() }
    val currentMonth = remember { calendar.get(Calendar.MONTH) + 1 }
    val currentYear = remember { calendar.get(Calendar.YEAR) }
    val years = remember(currentYear) { ((currentYear - 1)..(currentYear + 4)).toList() }

    val formKey = initialEntry?.id ?: preselectedKkId ?: "new_infaq"
    val initialSelectedKk = remember(initialEntry, preselectedKkId, kkList) {
        val targetKkId = initialEntry?.kkId ?: preselectedKkId
        targetKkId?.let { id -> kkList.firstOrNull { it.id == id } }
    }

    var kkQuery by rememberSaveable(formKey) {
        mutableStateOf(initialEntry?.namaKk ?: initialSelectedKk?.namaKk.orEmpty())
    }
    var selectedKkId by rememberSaveable(formKey) {
        mutableStateOf(initialEntry?.kkId ?: initialSelectedKk?.id)
    }
    var filterMyOfficerOnly by rememberSaveable(formKey) { mutableStateOf(initialEntry == null) }
    var filterDueCurrentWeekOnly by rememberSaveable(formKey) { mutableStateOf(false) }
    var selectedWeek by rememberSaveable(formKey) {
        mutableStateOf<Int?>(initialEntry?.mingguKe ?: currentWeekPeriod.mingguKe)
    }
    var selectedMonth by rememberSaveable(formKey) {
        mutableIntStateOf(initialEntry?.bulan ?: currentMonth)
    }
    var selectedYear by rememberSaveable(formKey) {
        mutableIntStateOf(initialEntry?.tahun ?: currentYear)
    }
    var amountInput by rememberSaveable(formKey) {
        mutableStateOf(initialEntry?.jumlahSetor?.toString() ?: WEEKLY_INFAQ_RATE.toString())
    }
    var errorMessage by rememberSaveable(formKey) { mutableStateOf<String?>(null) }

    var monthMenuExpanded by remember { mutableStateOf(false) }
    var yearMenuExpanded by remember { mutableStateOf(false) }

    val selectedKk = remember(kkList, selectedKkId) {
        kkList.firstOrNull { it.id == selectedKkId }
    }

    val activeOfficerName = remember(activeOfficerId, officer1Name, officer2Name) {
        if (normalizeOfficerId(activeOfficerId) == OFFICER_2_ID) officer2Name else officer1Name
    }

    val paidPeriodsForSelectedKk = remember(paidWeekSlots, selectedKkId, initialEntry?.id) {
        if (selectedKkId == null) {
            emptySet()
        } else {
            paidWeekSlots
                .filter { it.kkId == selectedKkId && (initialEntry == null || it.entryId != initialEntry.id) }
                .map { WeekPeriod(tahun = it.tahun, bulan = it.bulan, mingguKe = it.mingguKe) }
                .toSet()
        }
    }

    LaunchedEffect(selectedKkId, selectedMonth, selectedYear, paidPeriodsForSelectedKk) {
        if (selectedKkId != null) {
            val currentSelectionLocked = selectedWeek == null ||
                WeekPeriod(selectedYear, selectedMonth, selectedWeek!!) in paidPeriodsForSelectedKk
            if (currentSelectionLocked) {
                selectedWeek = (1..5).firstOrNull { week ->
                    WeekPeriod(selectedYear, selectedMonth, week) !in paidPeriodsForSelectedKk
                }
            }
        } else if (selectedWeek == null) {
            selectedWeek = currentWeekPeriod.mingguKe
        }
    }

    val filteredKk = remember(
        kkList,
        kkQuery,
        paidPeriodsByKkId,
        currentWeekPeriod,
        filterMyOfficerOnly,
        filterDueCurrentWeekOnly,
        activeOfficerId
    ) {
        val officerFilter = if (filterMyOfficerOnly) {
            if (normalizeOfficerId(activeOfficerId) == OFFICER_2_ID) {
                KkOfficerFilter.OFFICER_2
            } else {
                KkOfficerFilter.OFFICER_1
            }
        } else {
            KkOfficerFilter.ALL
        }
        val billingFilter = if (filterDueCurrentWeekOnly) {
            KkBillingFilter.DUE_CURRENT_WEEK
        } else {
            KkBillingFilter.ALL
        }
        filterKkList(
            kkList = kkList,
            paidPeriodsByKkId = paidPeriodsByKkId,
            currentWeek = currentWeekPeriod,
            officerFilter = officerFilter,
            billingFilter = billingFilter,
            searchQuery = kkQuery
        )
    }

    val parsedAmount = amountInput.toLongOrNull() ?: 0L
    val isValidAmount = parsedAmount in 1L..1_000_000_000L
    val coveragePlan = remember(parsedAmount) { calculateInfaqCoveragePlan(parsedAmount) }
    val weekCount = if (isValidAmount) coveragePlan.weekCount else 0

    val coveredWeeks = remember(selectedYear, selectedMonth, selectedWeek, weekCount) {
        val startWeek = selectedWeek
        if (startWeek != null && weekCount > 0) {
            computeCoveredWeeks(
                startYear = selectedYear,
                startMonth = selectedMonth,
                startWeek = startWeek,
                weekCount = weekCount
            )
        } else {
            emptyList()
        }
    }

    val conflictingWeeks = remember(coveredWeeks, paidPeriodsForSelectedKk) {
        coveredWeeks.filter { it in paidPeriodsForSelectedKk }
    }

    val displayedError = externalConflictMessage ?: errorMessage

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
                            if (initialEntry != null) R.string.infaq_edit_form_title else R.string.infaq_form_title
                        ),
                        style = MaterialTheme.typography.titleLarge
                    )
                    TextButton(
                        onClick = onDismiss,
                        enabled = !isSaving,
                        modifier = Modifier.testTag("infaq_form_cancel_button")
                    ) {
                        Text(stringResource(R.string.action_cancel))
                    }
                }

                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.7f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.infaq_rate_banner),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = kkQuery,
                        onValueChange = { text ->
                            kkQuery = text
                            if (selectedKk != null && !selectedKk.namaKk.equals(text, ignoreCase = true)) {
                                selectedKkId = null
                            }
                            errorMessage = null
                            onClearExternalConflict()
                        },
                        label = { Text(stringResource(R.string.infaq_kk_search_label)) },
                        placeholder = { Text(stringResource(R.string.infaq_kk_search_placeholder)) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.PersonSearch,
                                contentDescription = null
                            )
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("infaq_kk_search_input")
                    )

                    if (selectedKk != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(
                                        R.string.infaq_kk_selected_badge,
                                        selectedKk.namaKk,
                                        selectedKk.rt
                                    ),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    } else if (kkList.isEmpty()) {
                        Surface(
                            color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.6f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.infaq_kk_not_found),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                                OutlinedButton(
                                    onClick = onNavigateToInputKk,
                                    modifier = Modifier.testTag("infaq_goto_kk_button")
                                ) {
                                    Text(stringResource(R.string.menu_input_kk))
                                }
                            }
                        }
                    } else {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            FilterChip(
                                selected = filterMyOfficerOnly,
                                onClick = { filterMyOfficerOnly = !filterMyOfficerOnly },
                                label = {
                                    Text(
                                        stringResource(
                                            R.string.infaq_picker_filter_officer,
                                            activeOfficerName
                                        )
                                    )
                                },
                                modifier = Modifier.testTag("infaq_picker_filter_officer")
                            )
                            FilterChip(
                                selected = filterDueCurrentWeekOnly,
                                onClick = { filterDueCurrentWeekOnly = !filterDueCurrentWeekOnly },
                                label = {
                                    Text(
                                        stringResource(
                                            R.string.infaq_picker_filter_due,
                                            currentWeekPeriod.shortLabel()
                                        )
                                    )
                                },
                                modifier = Modifier.testTag("infaq_picker_filter_due")
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.background,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 180.dp)
                        ) {
                            if (filteredKk.isEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = stringResource(R.string.kk_filtered_empty_title),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            } else {
                                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                                    filteredKk.forEachIndexed { index, kk ->
                                        val handlerLabel = if (normalizeOfficerId(kk.petugasId) == OFFICER_2_ID) {
                                            officer2Name
                                        } else {
                                            officer1Name
                                        }
                                        val isPaidCurrentWeek = isKkPaidForWeek(
                                            kkId = kk.id,
                                            paidPeriodsByKkId = paidPeriodsByKkId,
                                            targetWeek = currentWeekPeriod
                                        )
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    selectedKkId = kk.id
                                                    kkQuery = kk.namaKk
                                                    errorMessage = null
                                                    onClearExternalConflict()
                                                }
                                                .padding(horizontal = 14.dp, vertical = 10.dp)
                                                .testTag("infaq_kk_suggestion_${kk.id}"),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = kk.namaKk,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Spacer(modifier = Modifier.height(2.dp))
                                                Text(
                                                    text = "RT ${kk.rt} • $handlerLabel",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Surface(
                                                color = if (isPaidCurrentWeek) {
                                                    MaterialTheme.colorScheme.primaryContainer
                                                } else {
                                                    MaterialTheme.colorScheme.errorContainer
                                                },
                                                shape = RoundedCornerShape(6.dp)
                                            ) {
                                                Text(
                                                    text = if (isPaidCurrentWeek) "Lunas" else "Tagihan",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = if (isPaidCurrentWeek) {
                                                        MaterialTheme.colorScheme.onPrimaryContainer
                                                    } else {
                                                        MaterialTheme.colorScheme.onErrorContainer
                                                    },
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        if (index < filteredKk.lastIndex) {
                                            HorizontalDivider(
                                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ExposedDropdownMenuBox(
                        expanded = monthMenuExpanded,
                        onExpandedChange = { monthMenuExpanded = !monthMenuExpanded },
                        modifier = Modifier.weight(1.3f)
                    ) {
                        OutlinedTextField(
                            value = monthName(selectedMonth),
                            onValueChange = {},
                            readOnly = true,
                            label = { Text(stringResource(R.string.infaq_month_label)) },
                            trailingIcon = {
                                ExposedDropdownMenuDefaults.TrailingIcon(expanded = monthMenuExpanded)
                            },
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                                .testTag("infaq_month_dropdown")
                        )
                        ExposedDropdownMenu(
                            expanded = monthMenuExpanded,
                            onDismissRequest = { monthMenuExpanded = false }
                        ) {
                            INDONESIAN_MONTHS.forEachIndexed { idx, name ->
                                DropdownMenuItem(
                                    text = { Text(name) },
                                    onClick = {
                                        selectedMonth = idx + 1
                                        monthMenuExpanded = false
                                        errorMessage = null
                                        onClearExternalConflict()
                                    }
                                )
                            }
                        }
                    }

                    ExposedDropdownMenuBox(
                        expanded = yearMenuExpanded,
                        onExpandedChange = { yearMenuExpanded = !yearMenuExpanded },
                        modifier = Modifier.weight(1f)
                    ) {
                        OutlinedTextField(
                            value = selectedYear.toString(),
                            onValueChange = {},
                            readOnly = true,
                            label = { Text(stringResource(R.string.infaq_year_label)) },
                            trailingIcon = {
                                ExposedDropdownMenuDefaults.TrailingIcon(expanded = yearMenuExpanded)
                            },
                            modifier = Modifier
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                .fillMaxWidth()
                                .testTag("infaq_year_dropdown")
                        )
                        ExposedDropdownMenu(
                            expanded = yearMenuExpanded,
                            onDismissRequest = { yearMenuExpanded = false }
                        ) {
                            years.forEach { yr ->
                                DropdownMenuItem(
                                    text = { Text(yr.toString()) },
                                    onClick = {
                                        selectedYear = yr
                                        yearMenuExpanded = false
                                        errorMessage = null
                                        onClearExternalConflict()
                                    }
                                )
                            }
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.infaq_week_label),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        (1..5).forEach { week ->
                            val isLocked = WeekPeriod(selectedYear, selectedMonth, week) in paidPeriodsForSelectedKk
                            val isSelected = selectedWeek == week && !isLocked
                            FilterChip(
                                selected = isSelected,
                                enabled = !isLocked,
                                onClick = {
                                    selectedWeek = week
                                    errorMessage = null
                                    onClearExternalConflict()
                                },
                                leadingIcon = if (isLocked) {
                                    {
                                        Icon(
                                            imageVector = Icons.Rounded.Lock,
                                            contentDescription = "Minggu $week terkunci",
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                } else {
                                    null
                                },
                                label = {
                                    Text(if (isLocked) "Minggu $week (Lunas)" else "Minggu $week")
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                                    disabledLabelColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag("infaq_week_chip_$week")
                            )
                        }
                    }

                    if (selectedKk != null && selectedWeek == null) {
                        Text(
                            text = stringResource(R.string.infaq_month_all_locked),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.testTag("infaq_all_locked_notice")
                        )
                    }
                }

                OutlinedTextField(
                    value = amountInput,
                    onValueChange = { raw ->
                        val digits = raw.filter(Char::isDigit)
                        if (digits.length <= 10) {
                            amountInput = digits
                            errorMessage = null
                            onClearExternalConflict()
                        }
                    },
                    label = { Text(stringResource(R.string.infaq_amount_label)) },
                    prefix = { Text("Rp ") },
                    supportingText = {
                        val text = when {
                            parsedAmount == 0L -> stringResource(R.string.infaq_amount_auto_hint)
                            !isValidAmount -> stringResource(R.string.infaq_error_amount_required)
                            coveragePlan.isPartialBelowWeeklyRate && coveredWeeks.isNotEmpty() ->
                                "${formatRupiah(parsedAmount)} (dicatat di 1 minggu • ${coveredWeeks.first().fullLabel()})"
                            coveragePlan.surplusAmount > 0L && coveredWeeks.size == 1 ->
                                "${formatRupiah(parsedAmount)} (1 minggu ${coveredWeeks.first().fullLabel()} + lebihan ${formatRupiah(coveragePlan.surplusAmount)})"
                            coveragePlan.surplusAmount > 0L && coveredWeeks.size > 1 ->
                                "${formatRupiah(parsedAmount)} ($weekCount minggu s/d ${coveredWeeks.last().fullLabel()} + lebihan ${formatRupiah(coveragePlan.surplusAmount)})"
                            coveredWeeks.size == 1 -> "${formatRupiah(parsedAmount)} (1 minggu • ${coveredWeeks.first().fullLabel()})"
                            coveredWeeks.size > 1 -> "${formatRupiah(parsedAmount)} ($weekCount minggu • otomatis s/d ${coveredWeeks.last().fullLabel()})"
                            else -> "${formatRupiah(parsedAmount)} ($weekCount minggu)"
                        }
                        Text(text)
                    },
                    isError = parsedAmount > 1_000_000_000L,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("infaq_amount_input")
                )

                if (selectedWeek != null && coveredWeeks.isNotEmpty()) {
                    if (selectedKk != null && conflictingWeeks.isNotEmpty()) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = stringResource(
                                        R.string.infaq_error_conflict,
                                        conflictingWeeks.first().fullLabel()
                                    ),
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.testTag("infaq_conflict_banner")
                                )
                            }
                        }
                    } else {
                        val periodSummary = formatInfaqPeriodSummary(coveredWeeks, parsedAmount)
                        val previewText = if (selectedKk != null) {
                            stringResource(
                                R.string.infaq_preview_locked,
                                periodSummary
                            )
                        } else {
                            stringResource(
                                R.string.infaq_preview_auto,
                                periodSummary
                            )
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = previewText,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                }

                if (displayedError != null) {
                    Text(
                        text = displayedError,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.testTag("infaq_form_error")
                    )
                }

                val errKkRequired = stringResource(R.string.infaq_error_kk_required)
                val errWeekLocked = stringResource(R.string.infaq_error_week_locked)
                val errAmountRequired = stringResource(R.string.infaq_error_amount_required)
                val errConflictPrefix = conflictingWeeks.firstOrNull()?.let {
                    stringResource(R.string.infaq_error_conflict, it.fullLabel())
                }

                Button(
                    onClick = {
                        if (isSaving) return@Button
                        val kk = selectedKk
                        val startWeek = selectedWeek
                        when {
                            kk == null -> errorMessage = errKkRequired
                            startWeek == null -> errorMessage = errWeekLocked
                            !isValidAmount -> errorMessage = errAmountRequired
                            conflictingWeeks.isNotEmpty() -> errorMessage = errConflictPrefix
                            else -> onSave(kk, startWeek, selectedMonth, selectedYear, parsedAmount)
                        }
                    },
                    enabled = !isSaving && (selectedKk == null || (selectedWeek != null && conflictingWeeks.isEmpty())),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("infaq_form_save_button")
                ) {
                    if (isSaving) {
                        androidx.compose.material3.CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(
                        stringResource(
                            if (initialEntry != null) R.string.action_save_changes else R.string.infaq_save_button
                        )
                    )
                }
            }
        }
    }
}
