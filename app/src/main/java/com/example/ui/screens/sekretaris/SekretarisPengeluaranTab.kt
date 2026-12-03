package com.example.ui.screens.sekretaris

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
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Store
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import com.example.data.local.PengeluaranEntity
import com.example.data.local.STATUS_PENGELUARAN_DISETUJUI
import com.example.data.local.STATUS_PENGELUARAN_DITOLAK
import com.example.data.local.STATUS_PENGELUARAN_MENUNGGU
import com.example.ui.components.DeleteConfirmationDialog
import com.example.util.formatRupiah
import com.example.util.formatTanggalOtomatis
import com.example.util.formatTanggalSingkat

private val PENGELUARAN_CATEGORIES = listOf(
    "Material Bangunan",
    "Upah Tukang",
    "Konsumsi",
    "Perlengkapan",
    "Lainnya"
)

private enum class SekretarisExpenseFilter {
    SEMUA,
    MENUNGGU,
    DISETUJUI,
    DITOLAK
}

@Composable
fun SekretarisPengeluaranTab(
    entries: List<PengeluaranEntity>,
    totalPengeluaran: Long,
    pendingPengeluaranTotal: Long,
    pendingPengeluaranCount: Int,
    sisaSaldo: Long,
    onEditPengeluaran: (PengeluaranEntity) -> Unit = {},
    onDeletePengeluaran: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedFilter by rememberSaveable { mutableStateOf(SekretarisExpenseFilter.SEMUA) }
    var pendingDeletePengeluaran by remember { mutableStateOf<PengeluaranEntity?>(null) }
    val filteredEntries = remember(entries, selectedFilter) {
        when (selectedFilter) {
            SekretarisExpenseFilter.SEMUA -> entries
            SekretarisExpenseFilter.MENUNGGU -> entries.filter { it.statusPersetujuan == STATUS_PENGELUARAN_MENUNGGU }
            SekretarisExpenseFilter.DISETUJUI -> entries.filter { it.statusPersetujuan == STATUS_PENGELUARAN_DISETUJUI }
            SekretarisExpenseFilter.DITOLAK -> entries.filter { it.statusPersetujuan == STATUS_PENGELUARAN_DITOLAK }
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
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.72f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.25f))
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
                                text = stringResource(R.string.sek_pengeluaran_total),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.85f)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = formatRupiah(totalPengeluaran),
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.testTag("sek_pengeluaran_total_text")
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(50.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.error),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.TrendingDown,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onError,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = stringResource(R.string.sek_pengeluaran_count, entries.size),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = "Sisa: ${formatRupiah(sisaSaldo)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }

                    if (pendingPengeluaranCount > 0) {
                        Surface(
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = stringResource(
                                    R.string.sek_pengeluaran_pending_info,
                                    formatRupiah(pendingPengeluaranTotal),
                                    pendingPengeluaranCount
                                ),
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }
        }

        // Filter Status Persetujuan
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedFilter == SekretarisExpenseFilter.SEMUA,
                    onClick = { selectedFilter = SekretarisExpenseFilter.SEMUA },
                    label = { Text("${stringResource(R.string.sek_pengeluaran_filter_all)} (${entries.size})") }
                )
                FilterChip(
                    selected = selectedFilter == SekretarisExpenseFilter.MENUNGGU,
                    onClick = { selectedFilter = SekretarisExpenseFilter.MENUNGGU },
                    label = {
                        Text(
                            "${stringResource(R.string.sek_pengeluaran_filter_pending)} (${entries.count { it.statusPersetujuan == STATUS_PENGELUARAN_MENUNGGU }})"
                        )
                    }
                )
                FilterChip(
                    selected = selectedFilter == SekretarisExpenseFilter.DISETUJUI,
                    onClick = { selectedFilter = SekretarisExpenseFilter.DISETUJUI },
                    label = {
                        Text(
                            "${stringResource(R.string.sek_pengeluaran_filter_approved)} (${entries.count { it.statusPersetujuan == STATUS_PENGELUARAN_DISETUJUI }})"
                        )
                    }
                )
                FilterChip(
                    selected = selectedFilter == SekretarisExpenseFilter.DITOLAK,
                    onClick = { selectedFilter = SekretarisExpenseFilter.DITOLAK },
                    label = {
                        Text(
                            "${stringResource(R.string.sek_pengeluaran_filter_rejected)} (${entries.count { it.statusPersetujuan == STATUS_PENGELUARAN_DITOLAK }})"
                        )
                    }
                )
            }
        }

        if (filteredEntries.isEmpty()) {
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
                            imageVector = Icons.Rounded.Payments,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(44.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = stringResource(R.string.sek_pengeluaran_empty_title),
                            style = MaterialTheme.typography.titleMedium,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.sek_pengeluaran_empty_body),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            items(filteredEntries, key = { it.id }) { item ->
                PengeluaranEntryCard(
                    item = item,
                    onEdit = { onEditPengeluaran(item) },
                    onDelete = { pendingDeletePengeluaran = item },
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 720.dp)
                )
            }
        }
    }

    pendingDeletePengeluaran?.let { target ->
        DeleteConfirmationDialog(
            message = stringResource(
                R.string.delete_confirm_body,
                "${target.uraian} (${formatRupiah(target.jumlah)})"
            ),
            onDismiss = { pendingDeletePengeluaran = null },
            onConfirm = {
                onDeletePengeluaran(target.id)
                pendingDeletePengeluaran = null
            }
        )
    }
}

@Composable
private fun PengeluaranEntryCard(
    item: PengeluaranEntity,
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
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Catatan Ketua: ${item.catatanKetua}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                        color = if (item.statusPersetujuan == STATUS_PENGELUARAN_DITOLAK) {
                            MaterialTheme.colorScheme.error
                        } else {
                            MaterialTheme.colorScheme.primary
                        }
                    )
                }

                Spacer(modifier = Modifier.height(5.dp))

                Text(
                    text = formatTanggalSingkat(item.tanggalMillis),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "-${formatRupiah(item.jumlah)}",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.error
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("edit_sek_pengeluaran_${item.id}")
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
                            contentDescription = stringResource(R.string.sek_pengeluaran_delete_desc),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PengeluaranStatusBadge(status: String) {
    val (bg, fg, icon, textRes) = when (status) {
        STATUS_PENGELUARAN_DISETUJUI -> Quad(
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer,
            Icons.Rounded.CheckCircle,
            R.string.status_pengeluaran_disetujui
        )
        STATUS_PENGELUARAN_DITOLAK -> Quad(
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer,
            Icons.Rounded.Cancel,
            R.string.status_pengeluaran_ditolak
        )
        else -> Quad(
            MaterialTheme.colorScheme.tertiaryContainer,
            MaterialTheme.colorScheme.onTertiaryContainer,
            Icons.Rounded.HourglassTop,
            R.string.status_pengeluaran_menunggu
        )
    }
    Surface(
        color = bg,
        shape = RoundedCornerShape(8.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(12.dp)
            )
            Text(
                text = stringResource(textRes),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = fg
            )
        }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InputPengeluaranDialog(
    currentSisaSaldo: Long,
    initialItem: PengeluaranEntity? = null,
    isSaving: Boolean = false,
    errorMessage: String? = null,
    onDismiss: () -> Unit,
    onSave: (
        tanggalMillis: Long,
        kategori: String,
        uraian: String,
        penerima: String,
        jumlah: Long,
        keterangan: String
    ) -> Unit
) {
    val formKey = initialItem?.id ?: "new"
    val isEditMode = initialItem != null
    val autoDateMillis by rememberSaveable(formKey) {
        mutableLongStateOf(initialItem?.tanggalMillis ?: System.currentTimeMillis())
    }
    var selectedCategory by rememberSaveable(formKey) {
        mutableStateOf(
            initialItem?.kategori?.takeIf { it.isNotBlank() } ?: PENGELUARAN_CATEGORIES.first()
        )
    }
    var uraian by rememberSaveable(formKey) { mutableStateOf(initialItem?.uraian.orEmpty()) }
    var penerima by rememberSaveable(formKey) { mutableStateOf(initialItem?.penerima.orEmpty()) }
    var amountInput by rememberSaveable(formKey) {
        mutableStateOf(initialItem?.jumlah?.takeIf { it > 0L }?.toString().orEmpty())
    }
    var keterangan by rememberSaveable(formKey) { mutableStateOf(initialItem?.keterangan.orEmpty()) }
    var errorResId by rememberSaveable(formKey) { mutableStateOf<Int?>(null) }

    val effectiveSisaSaldo = if (
        initialItem != null && initialItem.statusPersetujuan == STATUS_PENGELUARAN_DISETUJUI
    ) {
        currentSisaSaldo + initialItem.jumlah
    } else {
        currentSisaSaldo
    }
    val parsedAmount = amountInput.toLongOrNull() ?: 0L
    val exceedsBalance = parsedAmount > 0L && parsedAmount > effectiveSisaSaldo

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
                                R.string.sek_pengeluaran_edit_form_title
                            } else {
                                R.string.sek_pengeluaran_form_title
                            }
                        ),
                        style = MaterialTheme.typography.titleLarge
                    )
                    TextButton(
                        onClick = onDismiss,
                        enabled = !isSaving,
                        modifier = Modifier.testTag("sek_pengeluaran_cancel_button")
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

                if (initialItem != null && initialItem.statusPersetujuan != STATUS_PENGELUARAN_MENUNGGU) {
                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer,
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
                                text = stringResource(R.string.sek_pengeluaran_edit_reset_notice),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                    }
                }

                // Kategori Pengeluaran
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = stringResource(R.string.sek_pengeluaran_kategori_label),
                        style = MaterialTheme.typography.labelLarge
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PENGELUARAN_CATEGORIES.forEach { category ->
                            FilterChip(
                                selected = selectedCategory == category,
                                onClick = { selectedCategory = category },
                                label = { Text(category) },
                                modifier = Modifier.testTag("sek_pengeluaran_kat_${category.lowercase().replace(' ', '_')}")
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = uraian,
                    onValueChange = {
                        uraian = it
                        errorResId = null
                    },
                    label = { Text(stringResource(R.string.sek_pengeluaran_uraian_label)) },
                    placeholder = { Text(stringResource(R.string.sek_pengeluaran_uraian_placeholder)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sek_pengeluaran_uraian_input")
                )

                OutlinedTextField(
                    value = penerima,
                    onValueChange = { penerima = it },
                    label = { Text(stringResource(R.string.sek_pengeluaran_penerima_label)) },
                    placeholder = { Text(stringResource(R.string.sek_pengeluaran_penerima_placeholder)) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sek_pengeluaran_penerima_input")
                )

                OutlinedTextField(
                    value = amountInput,
                    onValueChange = { raw ->
                        val digits = raw.filter(Char::isDigit)
                        if (digits.length <= 12) {
                            amountInput = digits
                            errorResId = null
                        }
                    },
                    label = { Text(stringResource(R.string.sek_pengeluaran_jumlah_label)) },
                    prefix = { Text("Rp ") },
                    supportingText = {
                        if (parsedAmount > 0L) {
                            Text(formatRupiah(parsedAmount))
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sek_pengeluaran_jumlah_input")
                )

                if (exceedsBalance) {
                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(
                                    R.string.sek_pengeluaran_over_balance_warn,
                                    formatRupiah(effectiveSisaSaldo)
                                ),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = keterangan,
                    onValueChange = { keterangan = it },
                    label = { Text(stringResource(R.string.sek_pengeluaran_ket_label)) },
                    placeholder = { Text(stringResource(R.string.sek_pengeluaran_ket_placeholder)) },
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sek_pengeluaran_ket_input")
                )

                if (errorResId != null) {
                    Text(
                        text = stringResource(errorResId!!),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.testTag("sek_pengeluaran_form_error")
                    )
                }

                Button(
                    onClick = {
                        if (isSaving) return@Button
                        when {
                            uraian.isBlank() -> errorResId = R.string.sek_pengeluaran_error_uraian
                            parsedAmount <= 0L -> errorResId = R.string.sek_pengeluaran_error_jumlah
                            else -> onSave(
                                if (isEditMode) autoDateMillis else System.currentTimeMillis(),
                                selectedCategory,
                                uraian.trim(),
                                penerima.trim(),
                                parsedAmount,
                                keterangan.trim()
                            )
                        }
                    },
                    enabled = !isSaving,
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("sek_pengeluaran_save_button")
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
                                    R.string.sek_pengeluaran_save_submit
                                }
                            )
                        )
                    }
                }
            }
        }
    }
}
