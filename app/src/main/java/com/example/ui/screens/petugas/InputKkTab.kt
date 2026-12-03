package com.example.ui.screens.petugas

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.HomeWork
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.KkEntity
import com.example.data.remote.OFFICER_1_ID
import com.example.data.remote.OFFICER_2_ID
import com.example.data.remote.normalizeOfficerId
import com.example.ui.components.DeleteConfirmationDialog
import com.example.util.KkBillingFilter
import com.example.util.KkOfficerFilter
import com.example.util.WeekPeriod
import com.example.util.filterKkList
import com.example.util.isKkPaidForWeek

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InputKkTab(
    kkList: List<KkEntity>,
    paidPeriodsByKkId: Map<String, Set<WeekPeriod>>,
    currentWeekPeriod: WeekPeriod,
    activeOfficerId: String = OFFICER_1_ID,
    officer1Name: String,
    officer2Name: String,
    onReassignKkOfficer: (KkEntity, String) -> Unit,
    onQuickPayKk: (KkEntity) -> Unit,
    onEditKk: (KkEntity) -> Unit,
    onDeleteKk: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var officerFilter by rememberSaveable(activeOfficerId) {
        mutableStateOf(
            if (normalizeOfficerId(activeOfficerId) == OFFICER_2_ID) {
                KkOfficerFilter.OFFICER_2
            } else {
                KkOfficerFilter.OFFICER_1
            }
        )
    }
    var billingFilter by rememberSaveable { mutableStateOf(KkBillingFilter.ALL) }
    var pendingDeleteKk by remember { mutableStateOf<KkEntity?>(null) }

    val officer1Count = remember(kkList) {
        kkList.count { normalizeOfficerId(it.petugasId) == OFFICER_1_ID }
    }
    val officer2Count = remember(kkList) {
        kkList.count { normalizeOfficerId(it.petugasId) == OFFICER_2_ID }
    }
    val totalDueCount = remember(kkList, paidPeriodsByKkId, currentWeekPeriod) {
        kkList.count { !isKkPaidForWeek(it.id, paidPeriodsByKkId, currentWeekPeriod) }
    }

    val officerScopedList = remember(kkList, paidPeriodsByKkId, currentWeekPeriod, officerFilter, searchQuery) {
        filterKkList(
            kkList = kkList,
            paidPeriodsByKkId = paidPeriodsByKkId,
            currentWeek = currentWeekPeriod,
            officerFilter = officerFilter,
            billingFilter = KkBillingFilter.ALL,
            searchQuery = searchQuery
        )
    }

    val scopedDueCount = remember(officerScopedList, paidPeriodsByKkId, currentWeekPeriod) {
        officerScopedList.count { !isKkPaidForWeek(it.id, paidPeriodsByKkId, currentWeekPeriod) }
    }
    val scopedPaidCount = remember(officerScopedList, scopedDueCount) {
        officerScopedList.size - scopedDueCount
    }

    val filteredList = remember(kkList, paidPeriodsByKkId, currentWeekPeriod, officerFilter, billingFilter, searchQuery) {
        filterKkList(
            kkList = kkList,
            paidPeriodsByKkId = paidPeriodsByKkId,
            currentWeek = currentWeekPeriod,
            officerFilter = officerFilter,
            billingFilter = billingFilter,
            searchQuery = searchQuery
        )
    }

    val officer1Items = remember(filteredList) {
        filteredList.filter { normalizeOfficerId(it.petugasId) == OFFICER_1_ID }
    }
    val officer2Items = remember(filteredList) {
        filteredList.filter { normalizeOfficerId(it.petugasId) == OFFICER_2_ID }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.kk_total_label),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "${kkList.size} Kepala Keluarga",
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.HomeWork,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SummaryStatPill(text = "$officer1Name: $officer1Count KK")
                        SummaryStatPill(text = "$officer2Name: $officer2Count KK")
                        SummaryStatPill(
                            text = "Tagihan ${currentWeekPeriod.shortLabel()}: $totalDueCount KK",
                            highlight = totalDueCount > 0
                        )
                    }
                }
            }
        }

        if (kkList.isNotEmpty()) {
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text(stringResource(R.string.kk_search_placeholder)) },
                    leadingIcon = {
                        Icon(imageVector = Icons.Rounded.Search, contentDescription = null)
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 720.dp)
                        .testTag("kk_search_input")
                )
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
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
                                    label = {
                                        Text(stringResource(R.string.kk_filter_all, kkList.size))
                                    },
                                    modifier = Modifier.testTag("kk_filter_officer_all")
                                )
                                FilterChip(
                                    selected = officerFilter == KkOfficerFilter.OFFICER_1,
                                    onClick = { officerFilter = KkOfficerFilter.OFFICER_1 },
                                    label = {
                                        Text(
                                            text = stringResource(
                                                R.string.kk_filter_officer_item,
                                                officer1Name,
                                                officer1Count
                                            ),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    modifier = Modifier.testTag("kk_filter_officer_1")
                                )
                                FilterChip(
                                    selected = officerFilter == KkOfficerFilter.OFFICER_2,
                                    onClick = { officerFilter = KkOfficerFilter.OFFICER_2 },
                                    label = {
                                        Text(
                                            text = stringResource(
                                                R.string.kk_filter_officer_item,
                                                officer2Name,
                                                officer2Count
                                            ),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    modifier = Modifier.testTag("kk_filter_officer_2")
                                )
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = stringResource(
                                    R.string.kk_filter_billing_title,
                                    currentWeekPeriod.fullLabel()
                                ),
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                FilterChip(
                                    selected = billingFilter == KkBillingFilter.ALL,
                                    onClick = { billingFilter = KkBillingFilter.ALL },
                                    label = { Text(stringResource(R.string.kk_filter_billing_all)) },
                                    modifier = Modifier.testTag("kk_filter_billing_all")
                                )
                                FilterChip(
                                    selected = billingFilter == KkBillingFilter.DUE_CURRENT_WEEK,
                                    onClick = { billingFilter = KkBillingFilter.DUE_CURRENT_WEEK },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.Schedule,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    label = {
                                        Text(
                                            stringResource(
                                                R.string.kk_filter_billing_due,
                                                scopedDueCount
                                            )
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.errorContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onErrorContainer,
                                        selectedLeadingIconColor = MaterialTheme.colorScheme.onErrorContainer
                                    ),
                                    modifier = Modifier.testTag("kk_filter_billing_due")
                                )
                                FilterChip(
                                    selected = billingFilter == KkBillingFilter.PAID_CURRENT_WEEK,
                                    onClick = { billingFilter = KkBillingFilter.PAID_CURRENT_WEEK },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    label = {
                                        Text(
                                            stringResource(
                                                R.string.kk_filter_billing_paid,
                                                scopedPaidCount
                                            )
                                        )
                                    },
                                    modifier = Modifier.testTag("kk_filter_billing_paid")
                                )
                            }
                        }
                    }
                }
            }
        }

        if (filteredList.isEmpty()) {
            item {
                val hasAnyKk = kkList.isNotEmpty()
                Spacer(modifier = Modifier.height(12.dp))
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
                            imageVector = Icons.Rounded.Groups,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(44.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = stringResource(
                                if (hasAnyKk) R.string.kk_filtered_empty_title else R.string.kk_empty_title
                            ),
                            style = MaterialTheme.typography.titleMedium,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(
                                if (hasAnyKk) R.string.kk_filtered_empty_body else R.string.kk_empty_body
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            if (officer1Items.isNotEmpty()) {
                item(key = "section_header_officer_1") {
                    OfficerSectionHeader(
                        officerName = officer1Name,
                        count = officer1Items.size,
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 720.dp)
                    )
                }
                items(officer1Items, key = { "kk_${it.id}" }) { kk ->
                    val isPaid = isKkPaidForWeek(kk.id, paidPeriodsByKkId, currentWeekPeriod)
                    KkItemCard(
                        kk = kk,
                        handlerName = officer1Name,
                        otherOfficerId = OFFICER_2_ID,
                        otherOfficerName = officer2Name,
                        currentWeekPeriod = currentWeekPeriod,
                        isPaidCurrentWeek = isPaid,
                        onReassignOfficer = { onReassignKkOfficer(kk, OFFICER_2_ID) },
                        onQuickPay = { onQuickPayKk(kk) },
                        onEdit = { onEditKk(kk) },
                        onDelete = { pendingDeleteKk = kk },
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 720.dp)
                    )
                }
            }

            if (officer2Items.isNotEmpty()) {
                item(key = "section_header_officer_2") {
                    OfficerSectionHeader(
                        officerName = officer2Name,
                        count = officer2Items.size,
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 720.dp)
                    )
                }
                items(officer2Items, key = { "kk_${it.id}" }) { kk ->
                    val isPaid = isKkPaidForWeek(kk.id, paidPeriodsByKkId, currentWeekPeriod)
                    KkItemCard(
                        kk = kk,
                        handlerName = officer2Name,
                        otherOfficerId = OFFICER_1_ID,
                        otherOfficerName = officer1Name,
                        currentWeekPeriod = currentWeekPeriod,
                        isPaidCurrentWeek = isPaid,
                        onReassignOfficer = { onReassignKkOfficer(kk, OFFICER_1_ID) },
                        onQuickPay = { onQuickPayKk(kk) },
                        onEdit = { onEditKk(kk) },
                        onDelete = { pendingDeleteKk = kk },
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 720.dp)
                    )
                }
            }
        }
    }

    pendingDeleteKk?.let { target ->
        DeleteConfirmationDialog(
            message = stringResource(
                R.string.delete_confirm_kk_body,
                "${target.namaKk} (RT ${target.rt})"
            ),
            onDismiss = { pendingDeleteKk = null },
            onConfirm = {
                onDeleteKk(target.id)
                pendingDeleteKk = null
            }
        )
    }
}

@Composable
private fun SummaryStatPill(
    text: String,
    highlight: Boolean = false
) {
    Surface(
        color = if (highlight) {
            MaterialTheme.colorScheme.errorContainer
        } else {
            MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)
        },
        shape = RoundedCornerShape(10.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = if (highlight) {
                MaterialTheme.colorScheme.onErrorContainer
            } else {
                MaterialTheme.colorScheme.onPrimaryContainer
            },
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun OfficerSectionHeader(
    officerName: String,
    count: Int,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.padding(top = 4.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.Person,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = stringResource(R.string.kk_section_officer_header, officerName, count),
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.primary
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun KkItemCard(
    kk: KkEntity,
    handlerName: String,
    otherOfficerId: String,
    otherOfficerName: String,
    currentWeekPeriod: WeekPeriod,
    isPaidCurrentWeek: Boolean,
    onReassignOfficer: () -> Unit,
    onQuickPay: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.testTag("kk_item_card_${kk.id}"),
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
                        .size(44.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (isPaidCurrentWeek) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.secondaryContainer
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Person,
                        contentDescription = null,
                        tint = if (isPaidCurrentWeek) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        }
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = kk.namaKk,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "RT ${kk.rt}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = handlerName,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        Surface(
                            color = if (isPaidCurrentWeek) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.errorContainer
                            },
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = if (isPaidCurrentWeek) {
                                        Icons.Rounded.CheckCircle
                                    } else {
                                        Icons.Rounded.Schedule
                                    },
                                    contentDescription = null,
                                    tint = if (isPaidCurrentWeek) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onErrorContainer
                                    },
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = stringResource(
                                        if (isPaidCurrentWeek) {
                                            R.string.kk_badge_paid_current_week
                                        } else {
                                            R.string.kk_badge_due_current_week
                                        },
                                        currentWeekPeriod.shortLabel()
                                    ),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (isPaidCurrentWeek) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onErrorContainer
                                    }
                                )
                            }
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("edit_kk_${kk.id}")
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
                            .testTag("delete_kk_${kk.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.kk_delete_desc),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onReassignOfficer,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("kk_reassign_button_${kk.id}_$otherOfficerId")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SwapHoriz,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.kk_action_reassign, otherOfficerName),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (!isPaidCurrentWeek) {
                    FilledTonalButton(
                        onClick = onQuickPay,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("kk_quick_pay_button_${kk.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ReceiptLong,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.kk_action_quick_pay),
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddKkDialog(
    defaultOfficerId: String = OFFICER_1_ID,
    officer1Name: String = "Petugas 1",
    officer2Name: String = "Petugas 2",
    initialKk: KkEntity? = null,
    isSaving: Boolean = false,
    errorMessage: String? = null,
    onDismiss: () -> Unit,
    onSave: (namaKk: String, rt: String, petugasId: String) -> Unit
) {
    var namaKk by remember(initialKk) { mutableStateOf(initialKk?.namaKk.orEmpty()) }
    var rt by remember(initialKk) { mutableStateOf(initialKk?.rt.orEmpty()) }
    var selectedOfficerId by remember(initialKk, defaultOfficerId) {
        mutableStateOf(normalizeOfficerId(initialKk?.petugasId ?: defaultOfficerId))
    }
    var errorResId by remember(initialKk) { mutableStateOf<Int?>(null) }

    val isNameError = errorResId == R.string.kk_error_name
    val isRtError = errorResId == R.string.kk_error_rt

    AlertDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        title = {
            Text(
                text = stringResource(
                    if (initialKk != null) R.string.kk_edit_form_title else R.string.kk_form_title
                ),
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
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
                    value = namaKk,
                    onValueChange = {
                        namaKk = it
                        if (isNameError) errorResId = null
                    },
                    label = { Text(stringResource(R.string.kk_name_label)) },
                    placeholder = { Text(stringResource(R.string.kk_name_placeholder)) },
                    singleLine = true,
                    isError = isNameError,
                    supportingText = {
                        if (isNameError) {
                            Text(
                                text = stringResource(R.string.kk_error_name),
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("kk_name_input")
                )

                OutlinedTextField(
                    value = rt,
                    onValueChange = { raw ->
                        if (raw.length <= 10) {
                            rt = raw
                            if (isRtError) errorResId = null
                        }
                    },
                    label = { Text(stringResource(R.string.kk_rt_label)) },
                    placeholder = { Text(stringResource(R.string.kk_rt_placeholder)) },
                    singleLine = true,
                    isError = isRtError,
                    supportingText = {
                        if (isRtError) {
                            Text(
                                text = stringResource(R.string.kk_error_rt),
                                color = MaterialTheme.colorScheme.error
                            )
                        } else {
                            Text(
                                text = stringResource(R.string.kk_rt_placeholder),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("kk_rt_input")
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf("01", "02", "03", "04", "05", "06").forEach { presetRt ->
                        val isSelected = rt.trim() == presetRt || rt.filter(Char::isDigit) == presetRt
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                rt = presetRt
                                if (isRtError) errorResId = null
                            },
                            label = { Text("RT $presetRt") }
                        )
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.kk_officer_label),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = selectedOfficerId == OFFICER_1_ID,
                            onClick = { selectedOfficerId = OFFICER_1_ID },
                            label = {
                                Text(
                                    text = officer1Name,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("kk_dialog_officer1_chip")
                        )
                        FilterChip(
                            selected = selectedOfficerId == OFFICER_2_ID,
                            onClick = { selectedOfficerId = OFFICER_2_ID },
                            label = {
                                Text(
                                    text = officer2Name,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("kk_dialog_officer2_chip")
                        )
                    }
                }

                if (errorResId != null && !isNameError && !isRtError) {
                    Text(
                        text = stringResource(errorResId!!),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.testTag("kk_form_error")
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (isSaving) return@Button
                    when {
                        namaKk.isBlank() -> errorResId = R.string.kk_error_name
                        rt.isBlank() -> errorResId = R.string.kk_error_rt
                        else -> onSave(namaKk.trim(), rt.trim(), selectedOfficerId)
                    }
                },
                enabled = !isSaving,
                modifier = Modifier.testTag("kk_save_button")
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
                            if (initialKk != null) R.string.action_save_changes else R.string.kk_save_button
                        )
                    )
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !isSaving,
                modifier = Modifier.testTag("kk_cancel_button")
            ) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}

