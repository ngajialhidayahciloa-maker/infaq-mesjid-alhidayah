package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
import com.example.data.local.SetoranEntity
import com.example.data.remote.DonaturDepositStatus
import com.example.data.remote.RoleCustodySummary
import com.example.util.formatRupiah
import com.example.util.formatTanggalOtomatis
import com.example.util.formatTanggalSingkat

private enum class RoleSetorSignatureTarget {
    DEPOSITOR,
    RECEIVER
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SetorBendaharaDialog(
    depositorRoleName: String,
    remainingToDeposit: Long,
    initialSetoran: SetoranEntity? = null,
    isSaving: Boolean = false,
    errorMessage: String? = null,
    onDismiss: () -> Unit,
    onSave: (
        tanggalMillis: Long,
        penerimaSetor: String,
        jumlahSetor: Long,
        tandaTanganPenyetor: String,
        tandaTanganPenerima: String
    ) -> Unit
) {
    val formKey = initialSetoran?.id ?: "new_setoran"
    val autoDateMillis by rememberSaveable(formKey) {
        mutableLongStateOf(initialSetoran?.tanggalMillis ?: System.currentTimeMillis())
    }
    var receiverName by rememberSaveable(formKey) {
        mutableStateOf(initialSetoran?.penerimaSetor ?: "Bendahara")
    }
    var amountInput by rememberSaveable(formKey) {
        mutableStateOf(
            initialSetoran?.jumlahSetor?.takeIf { it > 0L }?.toString()
                ?: if (remainingToDeposit > 0L) remainingToDeposit.toString() else ""
        )
    }
    var depositorSignature by rememberSaveable(formKey) {
        mutableStateOf(initialSetoran?.tandaTanganPenyetor.orEmpty())
    }
    var receiverSignature by rememberSaveable(formKey) {
        mutableStateOf(initialSetoran?.tandaTanganPenerima.orEmpty())
    }
    var errorResId by rememberSaveable(formKey) { mutableStateOf<Int?>(null) }
    var activeSignatureTarget by rememberSaveable(formKey) { mutableStateOf<RoleSetorSignatureTarget?>(null) }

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
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(
                                if (initialSetoran != null) {
                                    R.string.setor_edit_form_title
                                } else {
                                    R.string.setor_bendahara_dialog_title
                                }
                            ),
                            style = MaterialTheme.typography.titleLarge
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = depositorRoleName,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    TextButton(
                        onClick = onDismiss,
                        enabled = !isSaving,
                        modifier = Modifier.testTag("setor_bendahara_cancel_button")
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

                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = stringResource(R.string.setor_bendahara_dialog_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    )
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
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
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
                            .testTag("setor_bendahara_receiver_input")
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf("Bendahara", "Ketua DKM").forEach { suggestion ->
                            SuggestionChip(
                                onClick = {
                                    receiverName = suggestion
                                    errorResId = null
                                },
                                label = { Text(suggestion) }
                            )
                        }
                    }
                }

                // Nominal Setor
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
                            .testTag("setor_bendahara_amount_input")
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

                // TTD Penyetor & Penerima
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.setor_bendahara_sig_depositor_label, depositorRoleName),
                            style = MaterialTheme.typography.labelLarge
                        )
                        SignatureBoxButton(
                            label = stringResource(R.string.setor_sig_depositor_tap),
                            encodedSignature = depositorSignature,
                            onClick = { activeSignatureTarget = RoleSetorSignatureTarget.DEPOSITOR },
                            testTag = "setor_bendahara_sig_depositor_box"
                        )
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.setor_bendahara_sig_receiver_label),
                            style = MaterialTheme.typography.labelLarge
                        )
                        SignatureBoxButton(
                            label = stringResource(R.string.setor_sig_receiver_tap),
                            encodedSignature = receiverSignature,
                            onClick = { activeSignatureTarget = RoleSetorSignatureTarget.RECEIVER },
                            testTag = "setor_bendahara_sig_receiver_box"
                        )
                    }
                }

                if (errorResId != null) {
                    Text(
                        text = stringResource(errorResId!!),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.testTag("setor_bendahara_form_error")
                    )
                }

                Button(
                    onClick = {
                        if (isSaving) return@Button
                        val amount = amountInput.toLongOrNull() ?: 0L
                        when {
                            receiverName.isBlank() -> errorResId = R.string.setor_error_receiver
                            amount <= 0L -> errorResId = R.string.setor_error_amount
                            depositorSignature.isBlank() -> errorResId = R.string.setor_error_sig_depositor
                            receiverSignature.isBlank() -> errorResId = R.string.setor_error_sig_receiver
                            else -> {
                                onSave(
                                    if (initialSetoran != null) autoDateMillis else System.currentTimeMillis(),
                                    receiverName.trim(),
                                    amount,
                                    depositorSignature,
                                    receiverSignature
                                )
                            }
                        }
                    },
                    enabled = !isSaving,
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("setor_bendahara_submit_button")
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
                                if (initialSetoran != null) {
                                    R.string.action_save_changes
                                } else {
                                    R.string.setor_bendahara_submit
                                }
                            )
                        )
                    }
                }
            }
        }
    }

    when (activeSignatureTarget) {
        RoleSetorSignatureTarget.DEPOSITOR -> {
            SignatureCaptureDialog(
                title = stringResource(R.string.setor_bendahara_sig_depositor_label, depositorRoleName),
                initialEncodedSignature = depositorSignature,
                onDismiss = { activeSignatureTarget = null },
                onSave = { encoded ->
                    depositorSignature = encoded
                    errorResId = null
                    activeSignatureTarget = null
                }
            )
        }
        RoleSetorSignatureTarget.RECEIVER -> {
            SignatureCaptureDialog(
                title = stringResource(R.string.setor_bendahara_sig_receiver_label),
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
fun DonaturDepositStatusBadge(
    status: DonaturDepositStatus,
    modifier: Modifier = Modifier
) {
    val (labelRes, icon, containerColor, contentColor) = when (status) {
        DonaturDepositStatus.DIRECT_BENDAHARA -> QuadStyle(
            R.string.donatur_status_direct_bendahara,
            Icons.Rounded.VerifiedUser,
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer
        )
        DonaturDepositStatus.VERIFIED_BY_BENDAHARA -> QuadStyle(
            R.string.donatur_status_verified,
            Icons.Rounded.CheckCircle,
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer
        )
        DonaturDepositStatus.PENDING_BENDAHARA_VERIFICATION -> QuadStyle(
            R.string.donatur_status_pending,
            Icons.Rounded.HourglassTop,
            MaterialTheme.colorScheme.tertiaryContainer,
            MaterialTheme.colorScheme.onTertiaryContainer
        )
        DonaturDepositStatus.PARTIAL_DEPOSIT -> QuadStyle(
            R.string.donatur_status_partial,
            Icons.Rounded.HourglassTop,
            MaterialTheme.colorScheme.tertiaryContainer,
            MaterialTheme.colorScheme.onTertiaryContainer
        )
        DonaturDepositStatus.UNDEPOSITED -> QuadStyle(
            R.string.donatur_status_undeposited,
            Icons.Rounded.WarningAmber,
            MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.78f),
            MaterialTheme.colorScheme.onErrorContainer
        )
    }

    Surface(
        modifier = modifier,
        color = containerColor,
        shape = RoundedCornerShape(8.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = stringResource(labelRes),
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private data class QuadStyle(
    val labelRes: Int,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val containerColor: androidx.compose.ui.graphics.Color,
    val contentColor: androidx.compose.ui.graphics.Color
)

@Composable
fun RoleCustodyActionCard(
    title: String,
    summary: RoleCustodySummary,
    onSetorClick: () -> Unit,
    modifier: Modifier = Modifier,
    buttonTestTag: String = "role_setor_bendahara_button"
) {
    val hasPendingCash = summary.kasDiTangan > 0L
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        border = BorderStroke(
            width = 1.dp,
            color = if (hasPendingCash) {
                MaterialTheme.colorScheme.tertiary.copy(alpha = 0.55f)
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
                        text = title,
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                Text(
                    text = formatRupiah(summary.totalTerkumpul),
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                RoleMiniMetric(
                    label = stringResource(R.string.donatur_status_undeposited),
                    value = formatRupiah(summary.kasDiTangan),
                    containerColor = if (hasPendingCash) {
                        MaterialTheme.colorScheme.tertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                    },
                    contentColor = if (hasPendingCash) {
                        MaterialTheme.colorScheme.onTertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                RoleMiniMetric(
                    label = stringResource(R.string.ben_kas_badge_pending),
                    value = formatRupiah(summary.menungguVerifikasi),
                    containerColor = if (summary.menungguVerifikasi > 0L) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                    },
                    contentColor = if (summary.menungguVerifikasi > 0L) {
                        MaterialTheme.colorScheme.onSecondaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                RoleMiniMetric(
                    label = stringResource(R.string.petugas_custody_verified),
                    value = formatRupiah(summary.totalTerverifikasi),
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Button(
                onClick = onSetorClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .testTag(buttonTestTag)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AccountBalanceWallet,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.action_setor_bendahara))
            }
        }
    }
}

@Composable
private fun RoleMiniMetric(
    label: String,
    value: String,
    containerColor: androidx.compose.ui.graphics.Color,
    contentColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = containerColor
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = contentColor.copy(alpha = 0.85f),
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            AutoFitCurrencyText(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = contentColor,
                textAlign = TextAlign.End,
                contentAlignment = Alignment.CenterEnd
            )
        }
    }
}

@Composable
fun SetoranProofDetailsBlock(
    item: SetoranEntity,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            color = if (item.verifiedByBendahara) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
            } else {
                MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f)
            },
            shape = RoundedCornerShape(10.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (item.verifiedByBendahara) {
                            Icons.Rounded.VerifiedUser
                        } else {
                            Icons.Rounded.HourglassTop
                        },
                        contentDescription = null,
                        tint = if (item.verifiedByBendahara) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onTertiaryContainer
                        },
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(
                            if (item.verifiedByBendahara) {
                                R.string.setor_proof_verified_badge
                            } else {
                                R.string.setor_proof_pending_badge
                            }
                        ),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = if (item.verifiedByBendahara) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onTertiaryContainer
                        }
                    )
                }
                if (item.verifiedByBendahara && item.verifiedAtMillis != null) {
                    Text(
                        text = "Disahkan: ${formatTanggalSingkat(item.verifiedAtMillis)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                    )
                }
                if (item.catatanBendahara.isNotBlank()) {
                    Text(
                        text = "Catatan Bendahara: ${item.catatanBendahara}",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (item.verifiedByBendahara) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onTertiaryContainer
                        }
                    )
                }
            }
        }

        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            ProofSignaturePreviewBox(
                caption = "TTD Penyetor",
                encodedSignature = item.tandaTanganPenyetor,
                modifier = Modifier.weight(1f)
            )
            ProofSignaturePreviewBox(
                caption = "TTD Penerima",
                encodedSignature = item.tandaTanganPenerima,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun ProofSignaturePreviewBox(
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
                .height(58.dp)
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
