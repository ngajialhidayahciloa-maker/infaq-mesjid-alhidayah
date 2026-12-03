package com.example.ui.screens.pengurus

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AddCard
import androidx.compose.material.icons.rounded.Architecture
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VolunteerActivism
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.PengurusUiState
import com.example.ui.components.AutoFitCurrencyText
import com.example.ui.components.RoleCustodyActionCard
import com.example.util.formatRupiah
import com.example.util.monthName

@Composable
fun PengurusRingkasanTab(
    uiState: PengurusUiState,
    onAddDonatur: () -> Unit = {},
    onSetorKeBendahara: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Banner Baca-Saja (Kontrol DKM)
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp)
                    .testTag("peng_readonly_banner"),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.75f)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Visibility,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.peng_readonly_banner),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                }
            }
        }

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
                        .testTag("peng_add_donatur_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VolunteerActivism,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.action_add_donatur),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                OutlinedButton(
                    onClick = onSetorKeBendahara,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("peng_setor_bendahara_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AccountBalanceWallet,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.action_setor_bendahara),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        if (uiState.pengurusCustody.totalTerkumpul > 0L || uiState.pengurusCustody.totalDisetor > 0L) {
            item {
                RoleCustodyActionCard(
                    title = stringResource(R.string.role_custody_pengurus_title),
                    summary = uiState.pengurusCustody,
                    onSetorClick = onSetorKeBendahara,
                    buttonTestTag = "peng_custody_setor_button",
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 720.dp)
                )
            }
        }

        if (uiState.pendingPengeluaranCount > 0) {
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 720.dp)
                        .testTag("peng_pending_approval_banner"),
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.78f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.HourglassTop,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(
                                R.string.sek_pengeluaran_pending_info,
                                formatRupiah(uiState.pendingPengeluaranTotal),
                                uiState.pendingPengeluaranCount
                            ),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }
        }

        // Hero Kartu Keuangan Utama (Total Terkumpul & Sisa Saldo)
        item {
            val isNegative = uiState.sisaSaldo < 0L
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp)
                    .testTag("peng_hero_card"),
                shape = RoundedCornerShape(22.dp),
                color = if (isNegative) {
                    MaterialTheme.colorScheme.errorContainer
                } else {
                    MaterialTheme.colorScheme.primaryContainer
                },
                border = BorderStroke(
                    width = 1.dp,
                    color = if (isNegative) {
                        MaterialTheme.colorScheme.error.copy(alpha = 0.35f)
                    } else {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                    }
                )
            ) {
                val contentColor = if (isNegative) {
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
                                text = stringResource(R.string.peng_total_terkumpul),
                                style = MaterialTheme.typography.labelLarge,
                                color = contentColor.copy(alpha = 0.85f)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            AutoFitCurrencyText(
                                text = formatRupiah(uiState.totalDanaTerkumpul),
                                style = MaterialTheme.typography.headlineLarge.copy(
                                    fontWeight = FontWeight.Bold
                                ),
                                color = contentColor,
                                minFontSize = 18.sp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("peng_total_terkumpul_text")
                            )
                        }

                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    if (isNegative) {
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
                                tint = if (isNegative) {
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
                        ControlSubPill(
                            label = stringResource(R.string.peng_sisa_saldo),
                            value = formatRupiah(uiState.sisaSaldo),
                            valueColor = if (isNegative) MaterialTheme.colorScheme.error else contentColor,
                            labelColor = contentColor.copy(alpha = 0.8f),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("peng_sisa_saldo_pill")
                        )
                        ControlSubPill(
                            label = stringResource(R.string.peng_total_pengeluaran),
                            value = formatRupiah(uiState.totalPengeluaran),
                            valueColor = if (uiState.totalPengeluaran > 0L) {
                                MaterialTheme.colorScheme.error
                            } else {
                                contentColor
                            },
                            labelColor = contentColor.copy(alpha = 0.8f),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("peng_pengeluaran_pill")
                        )
                    }
                }
            }
        }

        // Breakdown Sumber Dana & Pengeluaran
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ControlMetricCard(
                        icon = Icons.Rounded.Groups,
                        title = stringResource(R.string.sek_dasbor_jumlah_infaq),
                        amount = formatRupiah(uiState.totalInfaqKk),
                        caption = "${uiState.countInfaqKk} catatan",
                        iconTint = MaterialTheme.colorScheme.primary,
                        iconBg = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.weight(1f)
                    )
                    ControlMetricCard(
                        icon = Icons.Rounded.VolunteerActivism,
                        title = stringResource(R.string.sek_dasbor_jumlah_donatur),
                        amount = formatRupiah(uiState.totalDonatur),
                        caption = "${uiState.countDonatur} donatur",
                        iconTint = MaterialTheme.colorScheme.onTertiaryContainer,
                        iconBg = MaterialTheme.colorScheme.tertiaryContainer,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ControlMetricCard(
                        icon = Icons.Rounded.AddCard,
                        title = stringResource(R.string.sek_dasbor_pemasukan_lain),
                        amount = formatRupiah(uiState.totalPemasukanLain),
                        caption = "${uiState.countPemasukanLain} catatan",
                        iconTint = MaterialTheme.colorScheme.onSecondaryContainer,
                        iconBg = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.weight(1f)
                    )
                    ControlMetricCard(
                        icon = Icons.Rounded.Payments,
                        title = stringResource(R.string.sek_dasbor_jumlah_pengeluaran),
                        amount = formatRupiah(uiState.totalPengeluaran),
                        caption = "${uiState.countPengeluaran} transaksi",
                        iconTint = MaterialTheme.colorScheme.error,
                        iconBg = MaterialTheme.colorScheme.errorContainer,
                        amountColor = MaterialTheme.colorScheme.error,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Pengawasan Posisi Kas (Petugas vs Bendahara)
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp)
                    .testTag("peng_custody_card"),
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
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.peng_custody_title),
                            style = MaterialTheme.typography.titleMedium
                        )
                    }

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CustodyMiniTile(
                            label = stringResource(R.string.peng_custody_verified),
                            value = formatRupiah(uiState.kasTerverifikasiDiBendahara),
                            highlighted = false,
                            modifier = Modifier.fillMaxWidth()
                        )
                        CustodyMiniTile(
                            label = stringResource(R.string.peng_custody_pending),
                            value = formatRupiah(uiState.menungguVerifikasiBendahara),
                            highlighted = uiState.menungguVerifikasiBendahara > 0L,
                            modifier = Modifier.fillMaxWidth()
                        )
                        CustodyMiniTile(
                            label = stringResource(R.string.peng_custody_petugas),
                            value = formatRupiah(uiState.diTanganPetugas),
                            highlighted = uiState.diTanganPetugas > 0L,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    if (uiState.officerCustodySummaries.isNotEmpty()) {
                        Text(
                            text = stringResource(R.string.petugas_custody_breakdown_title),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            uiState.officerCustodySummaries.forEach { summary ->
                                val hasHeld = summary.kasDiTangan > 0L
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("peng_custody_${summary.officerId}"),
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (hasHeld) {
                                        MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f)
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
                                        CustodyAmountLine(
                                            label = stringResource(R.string.petugas_custody_held),
                                            value = formatRupiah(summary.kasDiTangan),
                                            valueColor = if (hasHeld) {
                                                MaterialTheme.colorScheme.onTertiaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.primary
                                            },
                                            emphasized = true
                                        )
                                        CustodyAmountLine(
                                            label = stringResource(R.string.petugas_custody_collected),
                                            value = formatRupiah(summary.totalTerkumpul),
                                            valueColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            emphasized = false
                                        )
                                        CustodyAmountLine(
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

                    val roleSummaries = listOf(uiState.sekretarisCustody, uiState.pengurusCustody)
                    if (roleSummaries.any { it.totalTerkumpul > 0L || it.totalDisetor > 0L }) {
                        Text(
                            text = stringResource(R.string.role_custody_breakdown_title),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            roleSummaries.forEach { summary ->
                                val hasHeld = summary.kasDiTangan > 0L
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("peng_role_custody_${summary.collectorId}"),
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (hasHeld) {
                                        MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.55f)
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
                                            text = summary.collectorName,
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        CustodyAmountLine(
                                            label = stringResource(R.string.petugas_custody_held),
                                            value = formatRupiah(summary.kasDiTangan),
                                            valueColor = if (hasHeld) {
                                                MaterialTheme.colorScheme.onTertiaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.primary
                                            },
                                            emphasized = true
                                        )
                                        CustodyAmountLine(
                                            label = stringResource(R.string.petugas_custody_deposited),
                                            value = formatRupiah(summary.totalDisetor),
                                            valueColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            emphasized = false
                                        )
                                        CustodyAmountLine(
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
        }

        // Capaian Target Anggaran Pembangunan (RAB)
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp)
                    .testTag("peng_rab_card"),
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
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Architecture,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.peng_rab_title),
                            style = MaterialTheme.typography.titleMedium
                        )
                    }

                    if (uiState.totalTargetAnggaran > 0L) {
                        LinearProgressIndicator(
                            progress = { uiState.progresAnggaranFraction },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                        Text(
                            text = stringResource(
                                R.string.peng_rab_summary,
                                formatRupiah(uiState.totalDanaTerkumpul),
                                formatRupiah(uiState.totalTargetAnggaran),
                                uiState.progresAnggaranPersen
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Text(
                            text = stringResource(R.string.peng_rab_empty),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Partisipasi KK Bulan Ini
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp)
                    .testTag("peng_partisipasi_card"),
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
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Groups,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(
                                R.string.peng_partisipasi_title,
                                monthName(uiState.currentMonth),
                                uiState.currentYear
                            ),
                            style = MaterialTheme.typography.titleMedium
                        )
                    }

                    LinearProgressIndicator(
                        progress = { uiState.partisipasiBulanIniFraction },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = MaterialTheme.colorScheme.secondary,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )

                    Text(
                        text = stringResource(
                            R.string.peng_partisipasi_count,
                            uiState.kkSudahBayarBulanIni,
                            uiState.totalKkTerdaftar,
                            uiState.partisipasiBulanIniPersen
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun ControlSubPill(
    label: String,
    value: String,
    valueColor: Color,
    labelColor: Color,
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
                color = labelColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            AutoFitCurrencyText(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = valueColor,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun ControlMetricCard(
    icon: ImageVector,
    title: String,
    amount: String,
    caption: String,
    iconTint: Color,
    iconBg: Color,
    modifier: Modifier = Modifier,
    amountColor: Color = MaterialTheme.colorScheme.onSurface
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
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(iconBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            AutoFitCurrencyText(
                text = amount,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = amountColor,
                modifier = Modifier.fillMaxWidth()
            )

            Text(
                text = caption,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
            )
        }
    }
}

@Composable
private fun CustodyMiniTile(
    label: String,
    value: String,
    highlighted: Boolean,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = if (highlighted) {
            MaterialTheme.colorScheme.tertiaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
        }
    ) {
        val textColor = if (highlighted) {
            MaterialTheme.colorScheme.onTertiaryContainer
        } else {
            MaterialTheme.colorScheme.onSurface
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = textColor.copy(alpha = 0.85f),
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            AutoFitCurrencyText(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = textColor,
                textAlign = TextAlign.End,
                contentAlignment = Alignment.CenterEnd
            )
        }
    }
}

@Composable
private fun CustodyAmountLine(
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
