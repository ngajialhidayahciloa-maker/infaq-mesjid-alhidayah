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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.SetoranEntity
import com.example.data.remote.OfficerCustodySummary
import com.example.ui.components.AutoFitCurrencyText
import com.example.ui.components.DeleteConfirmationDialog
import com.example.ui.components.SignatureBoxButton
import com.example.ui.components.SignatureCaptureDialog
import com.example.ui.components.SignaturePreviewCanvas
import com.example.util.formatRupiah
import com.example.util.formatTanggalOtomatis
import kotlinx.coroutines.delay

private enum class SignatureTarget {
    DEPOSITOR,
    RECEIVER
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SetorTab(
    activeOfficerName: String,
    officerCustodySummaries: List<OfficerCustodySummary>,
    history: List<SetoranEntity>,
    totalDeposited: Long,
    remainingToDeposit: Long,
    onSaveSetoran: (
        tanggalMillis: Long,
        penerimaSetor: String,
        jumlahSetor: Long,
        tandaTanganPenyetor: String,
        tandaTanganPenerima: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) -> Unit,
    onEditSetoran: (SetoranEntity) -> Unit,
    onDeleteSetoran: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var autoDateMillis by rememberSaveable { mutableLongStateOf(System.currentTimeMillis()) }
    var receiverName by rememberSaveable { mutableStateOf("") }
    var amountInput by rememberSaveable { mutableStateOf("") }
    var depositorSignature by rememberSaveable { mutableStateOf("") }
    var receiverSignature by rememberSaveable { mutableStateOf("") }
    var errorResId by rememberSaveable { mutableStateOf<Int?>(null) }
    var isSavingSetoran by rememberSaveable { mutableStateOf(false) }
    var serverErrorMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var activeSignatureTarget by rememberSaveable { mutableStateOf<SignatureTarget?>(null) }
    var pendingDeleteSetoran by remember { mutableStateOf<SetoranEntity?>(null) }

    // Keep automatic date fresh every 30 seconds while form is idle
    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000L)
            autoDateMillis = System.currentTimeMillis()
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Summary Strip
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SummaryStatCard(
                    label = stringResource(R.string.setor_summary_undeposited),
                    value = formatRupiah(remainingToDeposit),
                    highlighted = remainingToDeposit > 0L,
                    modifier = Modifier.weight(1f)
                )
                SummaryStatCard(
                    label = stringResource(R.string.setor_summary_deposited),
                    value = formatRupiah(totalDeposited),
                    highlighted = false,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Per-Officer Custody Breakdown Strip
        if (officerCustodySummaries.isNotEmpty()) {
            item {
                OfficerCustodyBreakdownCard(
                    summaries = officerCustodySummaries,
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 720.dp)
                )
            }
        }

        // Form Setor Card
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.AccountBalanceWallet,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.setor_form_title),
                                style = MaterialTheme.typography.titleLarge
                            )
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = activeOfficerName,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }

                    // Tanggal Otomatis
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
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }

                    // Penerima Setor
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = receiverName,
                            onValueChange = {
                                receiverName = it
                                errorResId = null
                            },
                            label = { Text(stringResource(R.string.setor_receiver_label)) },
                            placeholder = { Text(stringResource(R.string.setor_receiver_placeholder)) },
                            leadingIcon = {
                                Icon(imageVector = Icons.Rounded.Person, contentDescription = null)
                            },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("setor_receiver_input")
                        )

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            listOf("Bendahara", "Ketua DKM", "Sekretaris").forEach { roleSuggestion ->
                                SuggestionChip(
                                    onClick = {
                                        receiverName = roleSuggestion
                                        errorResId = null
                                    },
                                    label = { Text(roleSuggestion) }
                                )
                            }
                        }
                    }

                    // Jumlah Setor
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(
                            value = amountInput,
                            onValueChange = { raw ->
                                val digits = raw.filter(Char::isDigit)
                                if (digits.length <= 10) {
                                    amountInput = digits
                                    errorResId = null
                                }
                            },
                            label = { Text(stringResource(R.string.setor_amount_label)) },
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
                                .testTag("setor_amount_input")
                        )

                        if (remainingToDeposit > 0L) {
                            SuggestionChip(
                                onClick = {
                                    amountInput = remainingToDeposit.toString()
                                    errorResId = null
                                },
                                label = {
                                    Text(
                                        stringResource(
                                            R.string.setor_fill_remaining,
                                            formatRupiah(remainingToDeposit)
                                        )
                                    )
                                }
                            )
                        }
                    }

                    // Tanda tangan penyetor & penerima
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.setor_sig_depositor_label),
                                style = MaterialTheme.typography.labelLarge
                            )
                            SignatureBoxButton(
                                label = stringResource(R.string.setor_sig_depositor_tap),
                                encodedSignature = depositorSignature,
                                onClick = { activeSignatureTarget = SignatureTarget.DEPOSITOR },
                                testTag = "setor_sig_depositor_box"
                            )
                        }

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.setor_sig_receiver_label),
                                style = MaterialTheme.typography.labelLarge
                            )
                            SignatureBoxButton(
                                label = stringResource(R.string.setor_sig_receiver_tap),
                                encodedSignature = receiverSignature,
                                onClick = { activeSignatureTarget = SignatureTarget.RECEIVER },
                                testTag = "setor_sig_receiver_box"
                            )
                        }
                    }

                    if (!serverErrorMessage.isNullOrBlank()) {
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
                                    text = serverErrorMessage!!,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                        }
                    }

                    if (errorResId != null) {
                        Text(
                            text = stringResource(errorResId!!),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.testTag("setor_form_error")
                        )
                    }

                    Button(
                        onClick = {
                            if (isSavingSetoran) return@Button
                            val amount = amountInput.toLongOrNull() ?: 0L
                            when {
                                receiverName.isBlank() -> errorResId = R.string.setor_error_receiver
                                amount <= 0L -> errorResId = R.string.setor_error_amount
                                depositorSignature.isBlank() -> errorResId = R.string.setor_error_sig_depositor
                                receiverSignature.isBlank() -> errorResId = R.string.setor_error_sig_receiver
                                else -> {
                                    isSavingSetoran = true
                                    serverErrorMessage = null
                                    val submitTime = System.currentTimeMillis()
                                    onSaveSetoran(
                                        submitTime,
                                        receiverName.trim(),
                                        amount,
                                        depositorSignature,
                                        receiverSignature,
                                        {
                                            isSavingSetoran = false
                                            serverErrorMessage = null
                                            autoDateMillis = System.currentTimeMillis()
                                            receiverName = ""
                                            amountInput = ""
                                            depositorSignature = ""
                                            receiverSignature = ""
                                            errorResId = null
                                        },
                                        { err ->
                                            isSavingSetoran = false
                                            serverErrorMessage = err
                                        }
                                    )
                                }
                            }
                        },
                        enabled = !isSavingSetoran,
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("setor_submit_button")
                    ) {
                        if (isSavingSetoran) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.state_saving_infaq))
                        } else {
                            Text(stringResource(R.string.setor_submit_button))
                        }
                    }
                }
            }
        }

        // History Setoran Header
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp)
                    .padding(top = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.History,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.setor_history_title),
                    style = MaterialTheme.typography.titleLarge
                )
            }
        }

        if (history.isEmpty()) {
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 720.dp),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = stringResource(R.string.setor_history_empty_title),
                            style = MaterialTheme.typography.titleMedium,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.setor_history_empty_body),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        } else {
            items(history, key = { it.id }) { item ->
                SetoranHistoryCard(
                    item = item,
                    onEdit = { onEditSetoran(item) },
                    onDelete = { pendingDeleteSetoran = item },
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 720.dp)
                )
            }
        }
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

    when (activeSignatureTarget) {
        SignatureTarget.DEPOSITOR -> {
            SignatureCaptureDialog(
                title = stringResource(R.string.setor_sig_depositor_label),
                initialEncodedSignature = depositorSignature,
                onDismiss = { activeSignatureTarget = null },
                onSave = { encoded ->
                    depositorSignature = encoded
                    errorResId = null
                    activeSignatureTarget = null
                }
            )
        }
        SignatureTarget.RECEIVER -> {
            SignatureCaptureDialog(
                title = stringResource(R.string.setor_sig_receiver_label),
                initialEncodedSignature = receiverSignature,
                onDismiss = { activeSignatureTarget = null },
                onSave = { encoded ->
                    receiverSignature = encoded
                    errorResId = null
                    activeSignatureTarget = null
                }
            )
        }
        null -> Unit
    }
}

@Composable
private fun SummaryStatCard(
    label: String,
    value: String,
    highlighted: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = if (highlighted) {
            MaterialTheme.colorScheme.tertiaryContainer
        } else {
            MaterialTheme.colorScheme.primaryContainer
        }
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (highlighted) {
                    MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f)
                } else {
                    MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                }
            )
            Spacer(modifier = Modifier.height(4.dp))
            AutoFitCurrencyText(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = if (highlighted) {
                    MaterialTheme.colorScheme.onTertiaryContainer
                } else {
                    MaterialTheme.colorScheme.onPrimaryContainer
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun SetoranHistoryCard(
    item: SetoranEntity,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = item.petugasNama,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                        Text(
                            text = formatTanggalOtomatis(item.tanggalMillis),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Penerima: ${item.penerimaSetor}",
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
                    if (!item.verifiedByBendahara) {
                        IconButton(
                            onClick = onEdit,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("edit_setoran_${item.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = stringResource(R.string.action_edit),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("delete_setoran_${item.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.setor_delete_desc),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SignatureThumbnailBox(
                    caption = "TTD Penyetor",
                    encodedSignature = item.tandaTanganPenyetor,
                    modifier = Modifier.weight(1f)
                )
                SignatureThumbnailBox(
                    caption = "TTD Penerima",
                    encodedSignature = item.tandaTanganPenerima,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun SignatureThumbnailBox(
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
                .height(64.dp)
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
private fun OfficerCustodyBreakdownCard(
    summaries: List<OfficerCustodySummary>,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.testTag("setor_officer_custody_card"),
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
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                summaries.forEach { summary ->
                    val hasHeld = summary.kasDiTangan > 0L
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = if (hasHeld) {
                            MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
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
                            SetorOfficerAmountLine(
                                label = stringResource(R.string.petugas_custody_held),
                                value = formatRupiah(summary.kasDiTangan),
                                valueColor = if (hasHeld) {
                                    MaterialTheme.colorScheme.onTertiaryContainer
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                                emphasized = true
                            )
                            SetorOfficerAmountLine(
                                label = stringResource(R.string.petugas_custody_collected),
                                value = formatRupiah(summary.totalTerkumpul),
                                valueColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                emphasized = false
                            )
                            SetorOfficerAmountLine(
                                label = stringResource(R.string.petugas_custody_deposited),
                                value = formatRupiah(summary.totalDisetor),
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
private fun SetorOfficerAmountLine(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color,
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
