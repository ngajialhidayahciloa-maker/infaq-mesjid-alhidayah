package com.example.ui.screens.sekretaris

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.R
import com.example.data.remote.MasjidWorkspace
import com.example.ui.SekLpjSubView
import com.example.ui.SekretarisUiState
import com.example.util.BkuReportProfile
import com.example.util.INDONESIAN_MONTHS
import com.example.util.KkIuranStatusFilter
import com.example.util.KkIuranSummaryRow
import com.example.util.LpjCategoryBreakdown
import com.example.util.LpjExpenseRow
import com.example.util.LpjKwitansiItem
import com.example.util.LpjPeriodFilter
import com.example.util.SekretarisIuranKkReport
import com.example.util.SekretarisLpjReport
import com.example.util.buildSekretarisIuranKkReport
import com.example.util.buildSekretarisLpjReport
import com.example.util.exportIuranKkReportPdfToCache
import com.example.util.exportLpjPdfToCache
import com.example.util.exportSingleKkIuranPdfToCache
import com.example.util.exportSingleKwitansiPdfToCache
import com.example.util.formatRupiah
import com.example.util.formatTanggalPendek
import com.example.util.monthName
import com.example.util.printIuranKkReportDocument
import com.example.util.printLpjDocument
import com.example.util.printSingleKkIuranDocument
import com.example.util.printSingleKwitansiDocument
import com.example.util.writeIuranKkReportPdfToStream
import com.example.util.writeLpjPdfToStream
import com.example.util.writeSingleKkIuranPdfToStream
import com.example.util.writeSingleKwitansiPdfToStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SekretarisLpjTab(
    uiState: SekretarisUiState,
    reportProfile: BkuReportProfile,
    onSaveReportProfile: (BkuReportProfile) -> Unit,
    onSavedPdf: () -> Unit,
    onSavedKwitansiPdf: () -> Unit,
    onExportError: () -> Unit,
    modifier: Modifier = Modifier,
    workspace: MasjidWorkspace? = null,
    selectedSubView: SekLpjSubView = SekLpjSubView.BKU,
    onSelectSubView: (SekLpjSubView) -> Unit = {},
    onSavedIuranKkPdf: () -> Unit = onSavedPdf
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val now = remember { Calendar.getInstance() }
    val currentMonth = remember { now.get(Calendar.MONTH) + 1 }
    val currentYear = remember { now.get(Calendar.YEAR) }
    val years = remember(currentYear) { ((currentYear - 2)..(currentYear + 2)).toList() }

    var selectedFilter by rememberSaveable { mutableStateOf(LpjPeriodFilter.SEMUA) }
    var selectedMonth by rememberSaveable { mutableIntStateOf(currentMonth) }
    var selectedYear by rememberSaveable { mutableIntStateOf(currentYear) }
    var includeKwitansiInPdf by rememberSaveable { mutableStateOf(true) }
    var showProfileDialog by rememberSaveable { mutableStateOf(false) }

    var iuranSearchQuery by rememberSaveable { mutableStateOf("") }
    var iuranSelectedRt by rememberSaveable { mutableStateOf<String?>(null) }
    var iuranStatusFilter by rememberSaveable { mutableStateOf(KkIuranStatusFilter.SEMUA) }

    var monthMenuExpanded by remember { mutableStateOf(false) }
    var yearMenuExpanded by remember { mutableStateOf(false) }
    var isExporting by remember { mutableStateOf(false) }
    var pendingSingleKwitansi by remember { mutableStateOf<LpjKwitansiItem?>(null) }
    var pendingSingleKkRow by remember { mutableStateOf<KkIuranSummaryRow?>(null) }

    val report: SekretarisLpjReport = remember(
        uiState,
        reportProfile,
        workspace,
        selectedFilter,
        selectedMonth,
        selectedYear
    ) {
        buildSekretarisLpjReport(
            filter = selectedFilter,
            selectedMonth = selectedMonth,
            selectedYear = selectedYear,
            infaqEntries = uiState.infaqEntries,
            donaturEntries = uiState.donaturEntries,
            pemasukanLainEntries = uiState.pemasukanLainEntries,
            pengeluaranEntries = uiState.pengeluaranEntries,
            profile = reportProfile,
            workspace = workspace
        )
    }

    val iuranKkReport: SekretarisIuranKkReport = remember(
        uiState.kkList,
        uiState.infaqEntries,
        reportProfile,
        workspace,
        selectedFilter,
        selectedMonth,
        selectedYear,
        iuranSelectedRt,
        iuranStatusFilter,
        iuranSearchQuery
    ) {
        buildSekretarisIuranKkReport(
            filter = selectedFilter,
            selectedMonth = selectedMonth,
            selectedYear = selectedYear,
            kkList = uiState.kkList,
            infaqEntries = uiState.infaqEntries,
            profile = reportProfile,
            selectedRt = iuranSelectedRt,
            statusFilter = iuranStatusFilter,
            searchQuery = iuranSearchQuery,
            workspace = workspace
        )
    }

    val createFullPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isExporting = true
                val succeeded = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            writeLpjPdfToStream(report, out, includeKwitansiInPdf)
                        } ?: error("Output stream unavailable")
                    }.isSuccess
                }
                isExporting = false
                if (succeeded) onSavedPdf() else onExportError()
            }
        }
    }

    val createIuranKkPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isExporting = true
                val succeeded = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            writeIuranKkReportPdfToStream(iuranKkReport, out)
                        } ?: error("Output stream unavailable")
                    }.isSuccess
                }
                isExporting = false
                if (succeeded) onSavedIuranKkPdf() else onExportError()
            }
        }
    }

    val createSingleKkIuranLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val kkTarget = pendingSingleKkRow
        pendingSingleKkRow = null
        if (uri != null && kkTarget != null) {
            scope.launch {
                isExporting = true
                val succeeded = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            writeSingleKkIuranPdfToStream(
                                row = kkTarget,
                                periodLabel = iuranKkReport.periodLabel,
                                profile = report.profile,
                                outputStream = out
                            )
                        } ?: error("Output stream unavailable")
                    }.isSuccess
                }
                isExporting = false
                if (succeeded) onSavedIuranKkPdf() else onExportError()
            }
        }
    }

    val createSingleKwitansiLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val kwTarget = pendingSingleKwitansi
        pendingSingleKwitansi = null
        if (uri != null && kwTarget != null) {
            scope.launch {
                isExporting = true
                val succeeded = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            writeSingleKwitansiPdfToStream(kwTarget, report.profile, out)
                        } ?: error("Output stream unavailable")
                    }.isSuccess
                }
                isExporting = false
                if (succeeded) onSavedKwitansiPdf() else onExportError()
            }
        }
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Filter Periode, Pengaturan Kop/TTD, & Tombol Ekspor PDF Lengkap
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = selectedFilter == LpjPeriodFilter.SEMUA,
                            onClick = { selectedFilter = LpjPeriodFilter.SEMUA },
                            label = { Text(stringResource(R.string.ben_laporan_period_all)) },
                            modifier = Modifier.testTag("sek_lpj_filter_semua")
                        )
                        FilterChip(
                            selected = selectedFilter == LpjPeriodFilter.BULAN_INI,
                            onClick = { selectedFilter = LpjPeriodFilter.BULAN_INI },
                            label = { Text(stringResource(R.string.ben_laporan_period_this_month)) },
                            modifier = Modifier.testTag("sek_lpj_filter_bulan_ini")
                        )
                        FilterChip(
                            selected = selectedFilter == LpjPeriodFilter.PILIH_BULAN,
                            onClick = { selectedFilter = LpjPeriodFilter.PILIH_BULAN },
                            label = { Text(stringResource(R.string.ben_laporan_period_custom)) },
                            modifier = Modifier.testTag("sek_lpj_filter_pilih_bulan")
                        )
                    }

                    TextButton(
                        onClick = { showProfileDialog = true },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("sek_lpj_edit_profile_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EditNote,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.sek_profile_button))
                    }
                }

                if (selectedFilter == LpjPeriodFilter.PILIH_BULAN) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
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
                                        }
                                    )
                                }
                            }
                        }
                    }
                }

                // Opsi sertakan lampiran kwitansi otomatis di PDF (khusus BKU & LPJ)
                if (selectedSubView == SekLpjSubView.BKU || selectedSubView == SekLpjSubView.LPJ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(R.string.sek_bku_include_kwitansi),
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = includeKwitansiInPdf,
                                onCheckedChange = { includeKwitansiInPdf = it },
                                modifier = Modifier.testTag("sek_lpj_include_kwitansi_switch")
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            if (selectedSubView == SekLpjSubView.IURAN_KK) {
                                createIuranKkPdfLauncher.launch(iuranKkReport.suggestedFileName)
                            } else {
                                createFullPdfLauncher.launch(report.suggestedFileName)
                            }
                        },
                        enabled = !isExporting,
                        modifier = Modifier
                            .weight(1.1f)
                            .minimumInteractiveComponentSize()
                            .testTag("sek_lpj_save_pdf_button"),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.sek_lpj_btn_save_pdf),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                isExporting = true
                                val isIuranKk = selectedSubView == SekLpjSubView.IURAN_KK
                                val result = withContext(Dispatchers.IO) {
                                    runCatching {
                                        val file = if (isIuranKk) {
                                            exportIuranKkReportPdfToCache(context, iuranKkReport)
                                        } else {
                                            exportLpjPdfToCache(context, report, includeKwitansiInPdf)
                                        }
                                        FileProvider.getUriForFile(
                                            context,
                                            "${context.packageName}.fileprovider",
                                            file
                                        )
                                    }
                                }
                                isExporting = false
                                result.onSuccess { pdfUri ->
                                    val subject = if (isIuranKk) {
                                        "Rincian Iuran KK ${report.profile.namaMasjid} - ${iuranKkReport.periodLabel}"
                                    } else {
                                        "BKU & LPJ ${report.profile.namaMasjid} - ${report.periodLabel}"
                                    }
                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "application/pdf"
                                        putExtra(Intent.EXTRA_STREAM, pdfUri)
                                        putExtra(Intent.EXTRA_SUBJECT, subject)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(Intent.createChooser(shareIntent, null))
                                }.onFailure {
                                    onExportError()
                                }
                            }
                        },
                        enabled = !isExporting,
                        modifier = Modifier
                            .weight(1.1f)
                            .minimumInteractiveComponentSize()
                            .testTag("sek_lpj_share_pdf_button"),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.sek_lpj_btn_share_pdf),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            runCatching {
                                if (selectedSubView == SekLpjSubView.IURAN_KK) {
                                    printIuranKkReportDocument(context, iuranKkReport)
                                } else {
                                    printLpjDocument(context, report, includeKwitansiInPdf)
                                }
                            }.onFailure { onExportError() }
                        },
                        enabled = !isExporting,
                        modifier = Modifier
                            .weight(0.8f)
                            .minimumInteractiveComponentSize()
                            .testTag("sek_lpj_print_button"),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp)
                    ) {
                        Icon(Icons.Rounded.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.sek_lpj_btn_print),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (isExporting) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }

                // Sub-View Switcher: BKU | LPJ | Iuran KK | Kwitansi
                SingleChoiceSegmentedButtonRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sek_lpj_subview_switcher")
                ) {
                    val options = listOf(
                        SekLpjSubView.BKU to stringResource(R.string.sek_lpj_view_bku),
                        SekLpjSubView.LPJ to stringResource(R.string.sek_lpj_view_lpj),
                        SekLpjSubView.IURAN_KK to stringResource(R.string.sek_lpj_view_iuran_kk),
                        SekLpjSubView.KWITANSI to stringResource(R.string.sek_lpj_view_kwitansi)
                    )
                    options.forEachIndexed { idx, (view, label) ->
                        SegmentedButton(
                            shape = SegmentedButtonDefaults.itemShape(index = idx, count = options.size),
                            onClick = { onSelectSubView(view) },
                            selected = selectedSubView == view,
                            icon = {},
                            modifier = Modifier.testTag("sek_lpj_subview_${view.name.lowercase()}")
                        ) {
                            Text(
                                text = label,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }
            }
        }

        when (selectedSubView) {
            SekLpjSubView.BKU -> {
                item {
                    BkuOfficialSheetPreview(
                        report = report,
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 760.dp)
                    )
                }
            }

            SekLpjSubView.LPJ -> {
                item {
                    LpjSectionCard(
                        title = stringResource(R.string.sek_lpj_sec_ringkasan),
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 720.dp)
                            .testTag("sek_lpj_summary_card")
                    ) {
                        LpjKeyValueRow(stringResource(R.string.sek_lpj_saldo_awal), formatRupiah(report.saldoAwal))
                        LpjKeyValueRow(
                            stringResource(R.string.sek_lpj_pemasukan_periode),
                            "+ ${formatRupiah(report.totalPemasukanPeriode)}",
                            valueColor = MaterialTheme.colorScheme.primary
                        )
                        LpjKeyValueRow(
                            stringResource(R.string.sek_lpj_dana_tersedia),
                            formatRupiah(report.totalDanaTersedia),
                            bold = true
                        )
                        LpjKeyValueRow(
                            stringResource(R.string.sek_lpj_pengeluaran_periode),
                            "- ${formatRupiah(report.totalPengeluaranPeriode)}",
                            valueColor = MaterialTheme.colorScheme.error
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        LpjKeyValueRow(
                            stringResource(R.string.sek_lpj_saldo_akhir),
                            formatRupiah(report.saldoAkhir),
                            bold = true,
                            valueColor = if (report.saldoAkhir < 0L) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.primary
                            }
                        )
                    }
                }

                item {
                    LpjSectionCard(
                        title = stringResource(R.string.sek_lpj_sec_sumber),
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 720.dp)
                    ) {
                        LpjKeyValueRow("Infaq KK (${report.infaqKkCount} transaksi)", formatRupiah(report.infaqKkTotal))
                        LpjKeyValueRow("Donatur (${report.donaturCount} donatur)", formatRupiah(report.donaturTotal))
                        LpjKeyValueRow("Pemasukan Lain (${report.pemasukanLainCount} catatan)", formatRupiah(report.pemasukanLainTotal))
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        LpjKeyValueRow(
                            stringResource(R.string.sek_lpj_pemasukan_periode),
                            formatRupiah(report.totalPemasukanPeriode),
                            bold = true,
                            valueColor = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                item {
                    LpjSectionCard(
                        title = stringResource(R.string.sek_lpj_sec_kategori),
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 720.dp)
                    ) {
                        if (report.pengeluaranPerKategori.isEmpty()) {
                            Text(
                                text = stringResource(R.string.sek_lpj_empty_pengeluaran),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            report.pengeluaranPerKategori.forEach { cat ->
                                LpjCategoryProgressRow(cat)
                            }
                        }
                    }
                }

                item {
                    Text(
                        text = stringResource(R.string.sek_lpj_sec_rincian),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 720.dp)
                            .padding(top = 4.dp)
                    )
                }

                if (report.pengeluaranRuntut.isEmpty()) {
                    item {
                        LpjEmptyBox(
                            text = stringResource(R.string.sek_lpj_empty_pengeluaran),
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 720.dp)
                        )
                    }
                } else {
                    items(report.pengeluaranRuntut, key = { "exp_${it.nomorUrut}_${it.noBukti}" }) { row ->
                        LpjExpensePreviewCard(
                            row = row,
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 720.dp)
                        )
                    }
                }
            }

            SekLpjSubView.IURAN_KK -> {
                item {
                    SekretarisIuranKkHeaderBlock(
                        report = iuranKkReport,
                        searchQuery = iuranSearchQuery,
                        onSearchQueryChange = { iuranSearchQuery = it },
                        selectedRt = iuranSelectedRt,
                        onSelectRt = { iuranSelectedRt = it },
                        statusFilter = iuranStatusFilter,
                        onSelectStatusFilter = { iuranStatusFilter = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 720.dp)
                    )
                }

                if (iuranKkReport.rows.isEmpty()) {
                    item {
                        LpjEmptyBox(
                            text = stringResource(R.string.sek_iuran_kk_empty),
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 720.dp)
                        )
                    }
                } else {
                    items(iuranKkReport.rows, key = { "iuran_kk_${it.kkKey}" }) { row ->
                        KkIuranSummaryCard(
                            row = row,
                            isExporting = isExporting,
                            onSavePdf = {
                                pendingSingleKkRow = row
                                createSingleKkIuranLauncher.launch(row.suggestedFileName)
                            },
                            onSharePdf = {
                                scope.launch {
                                    isExporting = true
                                    val result = withContext(Dispatchers.IO) {
                                        runCatching {
                                            val file = exportSingleKkIuranPdfToCache(
                                                context = context,
                                                row = row,
                                                periodLabel = iuranKkReport.periodLabel,
                                                profile = report.profile
                                            )
                                            FileProvider.getUriForFile(
                                                context,
                                                "${context.packageName}.fileprovider",
                                                file
                                            )
                                        }
                                    }
                                    isExporting = false
                                    result.onSuccess { uri ->
                                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = "application/pdf"
                                            putExtra(Intent.EXTRA_STREAM, uri)
                                            putExtra(
                                                Intent.EXTRA_SUBJECT,
                                                "Rincian Iuran ${row.namaKk} (RT ${row.rt}) - ${iuranKkReport.periodLabel}"
                                            )
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        context.startActivity(Intent.createChooser(shareIntent, null))
                                    }.onFailure {
                                        onExportError()
                                    }
                                }
                            },
                            onPrint = {
                                runCatching {
                                    printSingleKkIuranDocument(
                                        context = context,
                                        row = row,
                                        periodLabel = iuranKkReport.periodLabel,
                                        profile = report.profile
                                    )
                                }.onFailure { onExportError() }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 720.dp)
                        )
                    }
                }
            }

            SekLpjSubView.KWITANSI -> {
                item {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 720.dp),
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.25f))
                    ) {
                        Text(
                            text = stringResource(R.string.sek_kwitansi_expense_only_note, report.kwitansiList.size),
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                        )
                    }
                }

                if (report.kwitansiList.isEmpty()) {
                    item {
                        LpjEmptyBox(
                            text = stringResource(R.string.sek_kwitansi_empty),
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 720.dp)
                        )
                    }
                } else {
                    items(report.kwitansiList, key = { it.nomorBukti }) { kw ->
                        KwitansiOtomatisCard(
                            kwitansi = kw,
                            isExporting = isExporting,
                            onSavePdf = {
                                pendingSingleKwitansi = kw
                                createSingleKwitansiLauncher.launch(kw.suggestedFileName)
                            },
                            onSharePdf = {
                                scope.launch {
                                    isExporting = true
                                    val result = withContext(Dispatchers.IO) {
                                        runCatching {
                                            val file = exportSingleKwitansiPdfToCache(context, kw, report.profile)
                                            FileProvider.getUriForFile(
                                                context,
                                                "${context.packageName}.fileprovider",
                                                file
                                            )
                                        }
                                    }
                                    isExporting = false
                                    result.onSuccess { uri ->
                                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = "application/pdf"
                                            putExtra(Intent.EXTRA_STREAM, uri)
                                            putExtra(Intent.EXTRA_SUBJECT, "Kwitansi ${kw.nomorBukti} - ${report.profile.namaMasjid}")
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        context.startActivity(Intent.createChooser(shareIntent, null))
                                    }.onFailure {
                                        onExportError()
                                    }
                                }
                            },
                            onPrint = {
                                runCatching { printSingleKwitansiDocument(context, kw, report.profile) }
                                    .onFailure { onExportError() }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 720.dp)
                        )
                    }
                }
            }
        }
    }

    if (showProfileDialog) {
        ReportProfileDialog(
            initialProfile = reportProfile,
            onDismiss = { showProfileDialog = false },
            onSave = { updated ->
                onSaveReportProfile(updated)
                showProfileDialog = false
            }
        )
    }
}

@Composable
private fun LpjSectionCard(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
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
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary
            )
            content()
        }
    }
}

@Composable
private fun LpjKeyValueRow(
    label: String,
    value: String,
    bold: Boolean = false,
    valueColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = if (bold) {
                MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold)
            } else {
                MaterialTheme.typography.bodyMedium
            },
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = value,
            style = if (bold) {
                MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold)
            } else {
                MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
            },
            color = valueColor
        )
    }
}

@Composable
private fun LpjCategoryProgressRow(cat: LpjCategoryBreakdown) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "[${cat.noKode}] ${cat.kategori} (${cat.jumlahTransaksi}x)",
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "${formatRupiah(cat.totalNominal)} (${cat.persen}%)",
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.error
            )
        }
        LinearProgressIndicator(
            progress = { (cat.persen / 100f).coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp)),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.surfaceVariant
        )
    }
}

@Composable
private fun LpjExpensePreviewCard(
    row: LpjExpenseRow,
    modifier: Modifier = Modifier
) {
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
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "#${row.nomorUrut} • ${row.noBukti} (Kode ${row.noKode}) • ${formatTanggalPendek(row.tanggalMillis)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = formatRupiah(row.jumlah),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.error
                )
            }
            Text(
                text = "[${row.kategori}] ${row.uraian}",
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
            val details = listOfNotNull(
                row.penerima.takeIf { it.isNotBlank() }?.let { "Toko/Penerima: $it" },
                row.keterangan.takeIf { it.isNotBlank() }
            ).joinToString(" • ")
            if (details.isNotBlank()) {
                Text(
                    text = details,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = "Kumulatif keluar: ${formatRupiah(row.kumulatifKeluar)}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f)
            )
        }
    }
}

@Composable
private fun LpjEmptyBox(
    text: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(18.dp)
        )
    }
}
