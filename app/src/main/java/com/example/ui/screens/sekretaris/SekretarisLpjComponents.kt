package com.example.ui.screens.sekretaris

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.util.BkuReportProfile
import com.example.util.LpjKwitansiItem
import com.example.util.SekretarisLpjReport
import com.example.util.formatRupiah
import com.example.util.formatTanggalCetakLpj
import com.example.util.formatTanggalTtdBku

@Composable
fun BkuOfficialSheetPreview(
    report: SekretarisLpjReport,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.testTag("sek_bku_sheet_preview"),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Judul Tengah BKU
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = stringResource(R.string.sek_bku_title),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(R.string.sek_bku_periode_prefix, report.periodLabel),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.primary
                )
            }

            // Identitas Lembaga + Kotak Format BKU
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        BkuMetaLine("Nama Masjid", report.profile.namaMasjid)
                        BkuMetaLine("Kegiatan", report.profile.namaKegiatan)
                        BkuMetaLine("Kecamatan", report.profile.kecamatan)
                        BkuMetaLine("Kabupaten / Kota", report.profile.kabupatenKota)
                        BkuMetaLine("Provinsi", report.profile.provinsi)
                    }
                }

                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f))
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = stringResource(R.string.sek_bku_format_badge),
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
                        Text(
                            text = stringResource(R.string.sek_bku_format_note),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            // Tabel BKU 8 Kolom (Horizontal Scroll agar rapi di semua ukuran layar)
            val hScroll = rememberScrollState()
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(hScroll)
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
            ) {
                // Header Hijau (sesuai format BKU)
                Row(
                    modifier = Modifier
                        .background(MaterialTheme.colorScheme.primary)
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BkuHeaderCell("No\nUrut", 42.dp)
                    BkuHeaderCell("Tanggal", 122.dp)
                    BkuHeaderCell("No Kode", 62.dp)
                    BkuHeaderCell("No Bukti", 82.dp)
                    BkuHeaderCell("Uraian", 210.dp)
                    BkuHeaderCell("Penerimaan\n(Debit)", 110.dp)
                    BkuHeaderCell("Pengeluaran\n(Kredit)", 110.dp)
                    BkuHeaderCell("Saldo", 115.dp)
                }

                // Baris-baris BKU (Baris 1 selalu Saldo Awal)
                report.bkuRows.forEachIndexed { idx, row ->
                    val bgColor = if (idx % 2 == 0) {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                    } else {
                        MaterialTheme.colorScheme.surface
                    }
                    Row(
                        modifier = Modifier
                            .background(bgColor)
                            .padding(vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BkuBodyCell("${row.nomorUrut}", 42.dp, TextAlign.Center)
                        BkuBodyCell(row.tanggalText, 122.dp, TextAlign.Center)
                        BkuBodyCell(row.noKode, 62.dp, TextAlign.Center)
                        BkuBodyCell(row.noBukti, 82.dp, TextAlign.Center)
                        BkuBodyCell(
                            text = row.uraian,
                            width = 210.dp,
                            align = TextAlign.Start,
                            bold = row.isSaldoAwal
                        )
                        BkuBodyCell(
                            text = formatRupiah(row.penerimaanDebit),
                            width = 110.dp,
                            align = TextAlign.End,
                            color = if (row.penerimaanDebit > 0L) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                        BkuBodyCell(
                            text = formatRupiah(row.pengeluaranKredit),
                            width = 110.dp,
                            align = TextAlign.End,
                            color = if (row.pengeluaranKredit > 0L) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                        BkuBodyCell(
                            text = formatRupiah(row.saldo),
                            width = 115.dp,
                            align = TextAlign.End,
                            bold = true,
                            color = if (row.saldo < 0L) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                }

                // Baris Total / Saldo Akhir
                Row(
                    modifier = Modifier
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f))
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BkuBodyCell(
                        text = "JUMLAH / SALDO AKHIR PERIODE",
                        width = 42.dp + 122.dp + 62.dp + 82.dp + 210.dp,
                        align = TextAlign.Start,
                        bold = true
                    )
                    BkuBodyCell(
                        text = formatRupiah(report.totalPemasukanPeriode),
                        width = 110.dp,
                        align = TextAlign.End,
                        bold = true,
                        color = MaterialTheme.colorScheme.primary
                    )
                    BkuBodyCell(
                        text = formatRupiah(report.totalPengeluaranPeriode),
                        width = 110.dp,
                        align = TextAlign.End,
                        bold = true,
                        color = MaterialTheme.colorScheme.error
                    )
                    BkuBodyCell(
                        text = formatRupiah(report.saldoAkhir),
                        width = 115.dp,
                        align = TextAlign.End,
                        bold = true,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }

            // Blok Penandatangan Bawah (sesuai template)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Mengetahui,", style = MaterialTheme.typography.labelSmall)
                    Text(
                        "Ketua DKM",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = report.profile.namaKetuaDkm.ifBlank { "( ........................ )" },
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold)
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.End
                ) {
                    Text(
                        text = formatTanggalTtdBku(report.generatedAtMillis),
                        style = MaterialTheme.typography.labelSmall,
                        textAlign = TextAlign.End
                    )
                    Text(
                        text = "Sekretaris & Bendahara",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        textAlign = TextAlign.End
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    val rightNames = listOf(
                        report.profile.namaBendahara,
                        report.profile.namaSekretaris
                    ).filter { it.isNotBlank() }.joinToString(" / ")
                    Text(
                        text = rightNames.ifBlank { "( ........................ )" },
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        textAlign = TextAlign.End
                    )
                }
            }
        }
    }
}

@Composable
private fun BkuMetaLine(label: String, value: String) {
    Row(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(106.dp)
        )
        Text(
            text = ": $value",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun BkuHeaderCell(text: String, width: Dp) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
        color = MaterialTheme.colorScheme.onPrimary,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .width(width)
            .padding(horizontal = 4.dp)
    )
}

@Composable
private fun BkuBodyCell(
    text: String,
    width: Dp,
    align: TextAlign,
    bold: Boolean = false,
    color: Color = MaterialTheme.colorScheme.onSurface
) {
    Text(
        text = text,
        style = if (bold) {
            MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
        } else {
            MaterialTheme.typography.labelSmall
        },
        color = color,
        textAlign = align,
        modifier = Modifier
            .width(width)
            .padding(horizontal = 6.dp)
    )
}

@Composable
fun KwitansiOtomatisCard(
    kwitansi: LpjKwitansiItem,
    isExporting: Boolean,
    onSavePdf: () -> Unit,
    onSharePdf: () -> Unit,
    onPrint: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accentBg = if (kwitansi.isPemasukan) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.secondary
    }
    val accentContent = if (kwitansi.isPemasukan) {
        MaterialTheme.colorScheme.onPrimary
    } else {
        MaterialTheme.colorScheme.onSecondary
    }

    Surface(
        modifier = modifier.testTag("sek_kwitansi_card_${kwitansi.nomorBukti.lowercase()}"),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        border = BorderStroke(1.2.dp, accentBg.copy(alpha = 0.5f))
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Header Kwitansi
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(accentBg)
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = kwitansi.judulKwitansi,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = accentContent,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.2f)
                ) {
                    Text(
                        text = "${kwitansi.nomorBukti} • Kode ${kwitansi.noKode}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = accentContent,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            // Isi Kwitansi
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                KwitansiFieldRow(label = kwitansi.pihakLabel, value = kwitansi.pihakNama)

                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Text(
                        text = "Uang Sejumlah:",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
                    ) {
                        Text(
                            text = "# ${kwitansi.terbilang} #",
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontStyle = FontStyle.Italic
                            ),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        )
                    }
                }

                KwitansiFieldRow(label = "Untuk Keperluan", value = kwitansi.untukKeperluan)

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Text(
                            text = formatRupiah(kwitansi.jumlah),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                    Text(
                        text = "Ciloa, ${formatTanggalCetakLpj(kwitansi.tanggalMillis)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Tombol Aksi Kwitansi Satuan
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onSavePdf,
                        enabled = !isExporting,
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize(),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.sek_kwitansi_save_one),
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1
                        )
                    }
                    OutlinedButton(
                        onClick = onSharePdf,
                        enabled = !isExporting,
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize(),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.sek_kwitansi_share_one),
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1
                        )
                    }
                    OutlinedButton(
                        onClick = onPrint,
                        enabled = !isExporting,
                        modifier = Modifier
                            .weight(0.9f)
                            .minimumInteractiveComponentSize(),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
                    ) {
                        Icon(Icons.Rounded.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.sek_kwitansi_print_one),
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun KwitansiFieldRow(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = "$label:",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
fun ReportProfileDialog(
    initialProfile: BkuReportProfile,
    onDismiss: () -> Unit,
    onSave: (BkuReportProfile) -> Unit
) {
    var namaMasjid by rememberSaveable { mutableStateOf(initialProfile.namaMasjid) }
    var namaKegiatan by rememberSaveable { mutableStateOf(initialProfile.namaKegiatan) }
    var kecamatan by rememberSaveable { mutableStateOf(initialProfile.kecamatan) }
    var kabupatenKota by rememberSaveable { mutableStateOf(initialProfile.kabupatenKota) }
    var provinsi by rememberSaveable { mutableStateOf(initialProfile.provinsi) }
    var namaKetuaDkm by rememberSaveable { mutableStateOf(initialProfile.namaKetuaDkm) }
    var namaBendahara by rememberSaveable { mutableStateOf(initialProfile.namaBendahara) }
    var namaSekretaris by rememberSaveable { mutableStateOf(initialProfile.namaSekretaris) }

    Dialog(
        onDismissRequest = onDismiss,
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
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.sek_profile_dialog_title),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(R.string.action_cancel))
                    }
                }

                OutlinedTextField(
                    value = namaMasjid,
                    onValueChange = { namaMasjid = it },
                    label = { Text(stringResource(R.string.sek_profile_masjid)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = namaKegiatan,
                    onValueChange = { namaKegiatan = it },
                    label = { Text(stringResource(R.string.sek_profile_kegiatan)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = kecamatan,
                        onValueChange = { kecamatan = it },
                        label = { Text(stringResource(R.string.sek_profile_kecamatan)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = kabupatenKota,
                        onValueChange = { kabupatenKota = it },
                        label = { Text(stringResource(R.string.sek_profile_kabupaten)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = provinsi,
                    onValueChange = { provinsi = it },
                    label = { Text(stringResource(R.string.sek_profile_provinsi)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                OutlinedTextField(
                    value = namaKetuaDkm,
                    onValueChange = { namaKetuaDkm = it },
                    label = { Text(stringResource(R.string.sek_profile_ketua)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = namaBendahara,
                    onValueChange = { namaBendahara = it },
                    label = { Text(stringResource(R.string.sek_profile_bendahara)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = namaSekretaris,
                    onValueChange = { namaSekretaris = it },
                    label = { Text(stringResource(R.string.sek_profile_sekretaris)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Button(
                    onClick = {
                        onSave(
                            BkuReportProfile(
                                namaMasjid = namaMasjid,
                                namaKegiatan = namaKegiatan,
                                kecamatan = kecamatan,
                                kabupatenKota = kabupatenKota,
                                provinsi = provinsi,
                                namaKetuaDkm = namaKetuaDkm,
                                namaBendahara = namaBendahara,
                                namaSekretaris = namaSekretaris
                            )
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("sek_profile_save_button")
                ) {
                    Text(stringResource(R.string.sek_profile_save))
                }
            }
        }
    }
}
