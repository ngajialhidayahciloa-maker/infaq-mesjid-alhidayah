package com.example.ui.screens.petugas

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.VolunteerActivism
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.data.local.DonaturEntity
import com.example.util.formatRupiah
import com.example.util.formatTanggalOtomatis

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DonaturFormDialog(
    initialDonatur: DonaturEntity? = null,
    isSaving: Boolean = false,
    errorMessage: String? = null,
    onDismiss: () -> Unit,
    onSave: (
        tanggalMillis: Long,
        namaDonatur: String,
        asalAlamat: String,
        jumlahDonasi: Long,
        keterangan: String
    ) -> Unit
) {
    val formKey = initialDonatur?.id ?: "new_donatur"
    val autoDateMillis by rememberSaveable(formKey) {
        mutableLongStateOf(initialDonatur?.tanggalMillis ?: System.currentTimeMillis())
    }
    var namaDonatur by rememberSaveable(formKey) { mutableStateOf(initialDonatur?.namaDonatur.orEmpty()) }
    var asalAlamat by rememberSaveable(formKey) { mutableStateOf(initialDonatur?.asalAlamat.orEmpty()) }
    var amountInput by rememberSaveable(formKey) {
        mutableStateOf(initialDonatur?.jumlahDonasi?.takeIf { it > 0L }?.toString().orEmpty())
    }
    var keterangan by rememberSaveable(formKey) { mutableStateOf(initialDonatur?.keterangan.orEmpty()) }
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
                            if (initialDonatur != null) R.string.donatur_edit_form_title else R.string.donatur_form_title
                        ),
                        style = MaterialTheme.typography.titleLarge
                    )
                    TextButton(
                        onClick = onDismiss,
                        enabled = !isSaving,
                        modifier = Modifier.testTag("donatur_form_cancel_button")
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
                            imageVector = Icons.Rounded.VolunteerActivism,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.donatur_rate_banner),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }
                }

                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EventAvailable,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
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

                // Nama Donatur + tombol cepat Hamba Allah
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = namaDonatur,
                        onValueChange = {
                            namaDonatur = it
                            errorResId = null
                        },
                        label = { Text(stringResource(R.string.donatur_name_label)) },
                        placeholder = { Text(stringResource(R.string.donatur_name_placeholder)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("donatur_name_input")
                    )

                    val hambaAllah = stringResource(R.string.donatur_anonymous_chip)
                    SuggestionChip(
                        onClick = {
                            namaDonatur = hambaAllah
                            errorResId = null
                        },
                        icon = {
                            Icon(
                                imageVector = Icons.Rounded.Favorite,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text(hambaAllah) },
                        modifier = Modifier.testTag("donatur_anonymous_chip")
                    )
                }

                OutlinedTextField(
                    value = asalAlamat,
                    onValueChange = { asalAlamat = it },
                    label = { Text(stringResource(R.string.donatur_origin_label)) },
                    placeholder = { Text(stringResource(R.string.donatur_origin_placeholder)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("donatur_origin_input")
                )

                // Jumlah Donasi bebas (tanpa batas kelipatan mingguan)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = amountInput,
                        onValueChange = { raw ->
                            val digits = raw.filter(Char::isDigit)
                            if (digits.length <= 12) {
                                amountInput = digits
                                errorResId = null
                            }
                        },
                        label = { Text(stringResource(R.string.donatur_amount_label)) },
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
                            .testTag("donatur_amount_input")
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        listOf(100_000L, 250_000L, 500_000L, 1_000_000L, 2_500_000L).forEach { preset ->
                            SuggestionChip(
                                onClick = {
                                    amountInput = preset.toString()
                                    errorResId = null
                                },
                                label = { Text(formatRupiah(preset)) }
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = keterangan,
                    onValueChange = { keterangan = it },
                    label = { Text(stringResource(R.string.donatur_note_label)) },
                    placeholder = { Text(stringResource(R.string.donatur_note_placeholder)) },
                    maxLines = 2,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("donatur_note_input")
                )

                if (errorResId != null) {
                    Text(
                        text = stringResource(errorResId!!),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.testTag("donatur_form_error")
                    )
                }

                Button(
                    onClick = {
                        if (isSaving) return@Button
                        val amount = amountInput.toLongOrNull() ?: 0L
                        when {
                            namaDonatur.isBlank() -> errorResId = R.string.donatur_error_name
                            amount <= 0L -> errorResId = R.string.donatur_error_amount
                            else -> onSave(
                                autoDateMillis,
                                namaDonatur.trim(),
                                asalAlamat.trim(),
                                amount,
                                keterangan.trim()
                            )
                        }
                    },
                    enabled = !isSaving,
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("donatur_form_save_button")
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
                                if (initialDonatur != null) R.string.action_save_changes else R.string.donatur_save_button
                            )
                        )
                    }
                }
            }
        }
    }
}
