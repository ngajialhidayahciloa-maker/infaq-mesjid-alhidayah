package com.example.util

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream

private const val PAGE_WIDTH = 595
private const val PAGE_HEIGHT = 842
private const val MARGIN_LEFT = 28f
private const val MARGIN_RIGHT = 567f
private const val CONTENT_WIDTH = MARGIN_RIGHT - MARGIN_LEFT
private const val BOTTOM_LIMIT = 792f

private fun wrapPdfText(text: String, paint: Paint, maxWidth: Float): List<String> {
    if (text.isBlank()) return listOf("-")
    val words = text.trim().split(Regex("\\s+"))
    val lines = mutableListOf<String>()
    var current = StringBuilder()
    for (word in words) {
        val candidate = if (current.isEmpty()) word else "$current $word"
        if (paint.measureText(candidate) <= maxWidth) {
            current = StringBuilder(candidate)
        } else {
            if (current.isNotEmpty()) {
                lines.add(current.toString())
            }
            if (paint.measureText(word) <= maxWidth) {
                current = StringBuilder(word)
            } else {
                var chunk = StringBuilder()
                for (ch in word) {
                    val testChunk = "$chunk$ch"
                    if (paint.measureText(testChunk) <= maxWidth) {
                        chunk.append(ch)
                    } else {
                        if (chunk.isNotEmpty()) lines.add(chunk.toString())
                        chunk = StringBuilder(ch.toString())
                    }
                }
                current = chunk
            }
        }
    }
    if (current.isNotEmpty()) {
        lines.add(current.toString())
    }
    return lines.ifEmpty { listOf("-") }
}

fun buildLpjPdfDocument(
    report: SekretarisLpjReport,
    includeKwitansi: Boolean = true
): PdfDocument {
    val pdf = PdfDocument()
    var pageNumber = 1
    var currentPage = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
    var canvas = currentPage.canvas
    var cursorY = 40f

    val bkuGreen = Color.rgb(0, 118, 12)
    val darkText = Color.rgb(24, 30, 26)
    val mutedText = Color.rgb(88, 96, 90)

    val paintTitleCenter = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = darkText
        textSize = 13.5f
        typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    val paintSubtitleCenter = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = darkText
        textSize = 11f
        typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    val paintMetaLeft = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = darkText
        textSize = 8.4f
        typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
    }
    val paintMetaBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = darkText
        textSize = 8.4f
        typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
    }
    val paintSection = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = bkuGreen
        textSize = 10.5f
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    val paintBody = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = darkText
        textSize = 7.7f
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
    }
    val paintBodyBold = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = darkText
        textSize = 7.7f
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    val paintBodyCenter = Paint(paintBody).apply { textAlign = Paint.Align.CENTER }
    val paintBodyRight = Paint(paintBody).apply { textAlign = Paint.Align.RIGHT }
    val paintBodyBoldRight = Paint(paintBodyBold).apply { textAlign = Paint.Align.RIGHT }
    val paintSmallMuted = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = mutedText
        textSize = 7.5f
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
    }
    val paintTableHeader = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 7.6f
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    val paintHeaderFill = Paint().apply {
        color = bkuGreen
        style = Paint.Style.FILL
    }
    val paintAltRowFill = Paint().apply {
        color = Color.rgb(245, 247, 245)
        style = Paint.Style.FILL
    }
    val paintSummaryFill = Paint().apply {
        color = Color.rgb(228, 242, 230)
        style = Paint.Style.FILL
    }
    val paintBorderThin = Paint().apply {
        color = Color.rgb(190, 200, 192)
        strokeWidth = 0.7f
        style = Paint.Style.STROKE
    }
    val paintBorderBox = Paint().apply {
        color = Color.rgb(70, 80, 74)
        strokeWidth = 0.9f
        style = Paint.Style.STROKE
    }
    val paintWhiteLine = Paint().apply {
        color = Color.argb(140, 255, 255, 255)
        strokeWidth = 0.7f
        style = Paint.Style.STROKE
    }

    fun drawPageFooter() {
        canvas.drawLine(MARGIN_LEFT, 808f, MARGIN_RIGHT, 808f, paintBorderThin)
        canvas.drawText(
            "${report.profile.namaMasjid} • BKU & LPJ (${report.periodLabel})",
            MARGIN_LEFT,
            820f,
            paintSmallMuted
        )
        val rightMuted = Paint(paintSmallMuted).apply { textAlign = Paint.Align.RIGHT }
        canvas.drawText("Halaman $pageNumber", MARGIN_RIGHT, 820f, rightMuted)
    }

    fun startNewPage() {
        drawPageFooter()
        pdf.finishPage(currentPage)
        pageNumber += 1
        currentPage = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create())
        canvas = currentPage.canvas
        cursorY = 38f
    }

    fun ensureSpace(neededHeight: Float, onPageBreak: (() -> Unit)? = null) {
        if (cursorY + neededHeight > BOTTOM_LIMIT) {
            startNewPage()
            onPageBreak?.invoke()
        }
    }

    // =========================================================================
    // HALAMAN 1+: BUKU KAS UMUM (FORMAT SESUAI TEMPLATE PENGGUNA)
    // =========================================================================
    val centerX = PAGE_WIDTH / 2f
    canvas.drawText("BUKU KAS UMUM", centerX, cursorY, paintTitleCenter)
    cursorY += 15f
    canvas.drawText("Periode : ${report.periodLabel}", centerX, cursorY, paintSubtitleCenter)
    cursorY += 20f

    // Identitas kiri & Kotak Format kanan
    val metaStartY = cursorY
    val labelX = MARGIN_LEFT
    val colonX = MARGIN_LEFT + 92f
    val valueX = MARGIN_LEFT + 100f

    val identityRows = listOf(
        "Nama Masjid" to report.profile.namaMasjid,
        "Kegiatan" to report.profile.namaKegiatan,
        "Kecamatan" to report.profile.kecamatan,
        "Kabupaten / Kota" to report.profile.kabupatenKota,
        "Provinsi" to report.profile.provinsi
    )
    var leftY = metaStartY
    identityRows.forEach { (k, v) ->
        canvas.drawText(k, labelX, leftY, paintMetaLeft)
        canvas.drawText(": $v", colonX, leftY, paintMetaLeft)
        leftY += 12f
    }

    // Kotak kanan (Format BKU DKM)
    val boxLeft = MARGIN_RIGHT - 154f
    val boxTop = metaStartY - 10f
    val boxRight = MARGIN_RIGHT
    val boxTopRowBottom = boxTop + 17f
    val boxBottom = boxTop + 56f
    canvas.drawRect(boxLeft, boxTop, boxRight, boxBottom, paintBorderBox)
    canvas.drawLine(boxLeft, boxTopRowBottom, boxRight, boxTopRowBottom, paintBorderBox)
    canvas.drawText("Format BKU DKM", boxLeft + 7f, boxTop + 12f, paintMetaBold)
    canvas.drawText("Diisi oleh Sekretaris / Bendahara", boxLeft + 7f, boxTopRowBottom + 14f, paintMetaLeft)
    canvas.drawText("Disimpan di Arsip DKM", boxLeft + 7f, boxTopRowBottom + 31f, paintMetaLeft)

    cursorY = maxOf(leftY, boxBottom) + 12f

    // 8 Kolom BKU: No Urut | Tanggal | No Kode | No Bukti | Uraian | Penerimaan (Debit) | Pengeluaran (Kredit) | Saldo
    val cNoW = 24f
    val cTglW = 68f
    val cKodeW = 36f
    val cBuktiW = 52f
    val cUraianW = 167f
    val cDebitW = 64f
    val cKreditW = 64f
    val cSaldoW = CONTENT_WIDTH - cNoW - cTglW - cKodeW - cBuktiW - cUraianW - cDebitW - cKreditW

    fun drawBkuTableHeader() {
        val headerH = 26f
        canvas.drawRect(MARGIN_LEFT, cursorY, MARGIN_RIGHT, cursorY + headerH, paintHeaderFill)
        var x = MARGIN_LEFT
        canvas.drawText("No", x + cNoW / 2f, cursorY + 11f, paintTableHeader)
        canvas.drawText("Urut", x + cNoW / 2f, cursorY + 21f, paintTableHeader)
        x += cNoW
        canvas.drawLine(x, cursorY, x, cursorY + headerH, paintWhiteLine)

        canvas.drawText("Tanggal", x + cTglW / 2f, cursorY + 16f, paintTableHeader)
        x += cTglW
        canvas.drawLine(x, cursorY, x, cursorY + headerH, paintWhiteLine)

        canvas.drawText("No Kode", x + cKodeW / 2f, cursorY + 16f, paintTableHeader)
        x += cKodeW
        canvas.drawLine(x, cursorY, x, cursorY + headerH, paintWhiteLine)

        canvas.drawText("No Bukti", x + cBuktiW / 2f, cursorY + 16f, paintTableHeader)
        x += cBuktiW
        canvas.drawLine(x, cursorY, x, cursorY + headerH, paintWhiteLine)

        canvas.drawText("Uraian", x + cUraianW / 2f, cursorY + 16f, paintTableHeader)
        x += cUraianW
        canvas.drawLine(x, cursorY, x, cursorY + headerH, paintWhiteLine)

        canvas.drawText("Penerimaan", x + cDebitW / 2f, cursorY + 11f, paintTableHeader)
        canvas.drawText("(Debit)", x + cDebitW / 2f, cursorY + 21f, paintTableHeader)
        x += cDebitW
        canvas.drawLine(x, cursorY, x, cursorY + headerH, paintWhiteLine)

        canvas.drawText("Pengeluaran", x + cKreditW / 2f, cursorY + 11f, paintTableHeader)
        canvas.drawText("(Kredit)", x + cKreditW / 2f, cursorY + 21f, paintTableHeader)
        x += cKreditW
        canvas.drawLine(x, cursorY, x, cursorY + headerH, paintWhiteLine)

        canvas.drawText("Saldo", x + cSaldoW / 2f, cursorY + 16f, paintTableHeader)
        cursorY += headerH
    }

    drawBkuTableHeader()

    report.bkuRows.forEachIndexed { idx, row ->
        val dateLines = wrapPdfText(row.tanggalText, paintBody, cTglW - 6f)
        val uraianLines = wrapPdfText(row.uraian, paintBody, cUraianW - 8f)
        val linesNeeded = maxOf(dateLines.size, uraianLines.size, 1)
        val rowHeight = (linesNeeded * 10.5f) + 8f

        ensureSpace(rowHeight) {
            drawBkuTableHeader()
        }

        if (idx % 2 == 0) {
            canvas.drawRect(MARGIN_LEFT, cursorY, MARGIN_RIGHT, cursorY + rowHeight, paintAltRowFill)
        }
        canvas.drawRect(MARGIN_LEFT, cursorY, MARGIN_RIGHT, cursorY + rowHeight, paintBorderThin)

        var x = MARGIN_LEFT
        canvas.drawText("${row.nomorUrut}", x + cNoW / 2f, cursorY + 12f, paintBodyCenter)
        x += cNoW
        canvas.drawLine(x, cursorY, x, cursorY + rowHeight, paintBorderThin)

        dateLines.forEachIndexed { lIdx, line ->
            canvas.drawText(line, x + cTglW / 2f, cursorY + 12f + (lIdx * 10.5f), paintBodyCenter)
        }
        x += cTglW
        canvas.drawLine(x, cursorY, x, cursorY + rowHeight, paintBorderThin)

        canvas.drawText(row.noKode, x + cKodeW / 2f, cursorY + 12f, paintBodyCenter)
        x += cKodeW
        canvas.drawLine(x, cursorY, x, cursorY + rowHeight, paintBorderThin)

        canvas.drawText(row.noBukti, x + cBuktiW / 2f, cursorY + 12f, paintBodyCenter)
        x += cBuktiW
        canvas.drawLine(x, cursorY, x, cursorY + rowHeight, paintBorderThin)

        val uraianPaint = if (row.isSaldoAwal) paintBodyBold else paintBody
        uraianLines.forEachIndexed { lIdx, line ->
            canvas.drawText(line, x + 4f, cursorY + 12f + (lIdx * 10.5f), uraianPaint)
        }
        x += cUraianW
        canvas.drawLine(x, cursorY, x, cursorY + rowHeight, paintBorderThin)

        canvas.drawText(formatRupiah(row.penerimaanDebit), x + cDebitW - 4f, cursorY + 12f, paintBodyRight)
        x += cDebitW
        canvas.drawLine(x, cursorY, x, cursorY + rowHeight, paintBorderThin)

        canvas.drawText(formatRupiah(row.pengeluaranKredit), x + cKreditW - 4f, cursorY + 12f, paintBodyRight)
        x += cKreditW
        canvas.drawLine(x, cursorY, x, cursorY + rowHeight, paintBorderThin)

        canvas.drawText(formatRupiah(row.saldo), MARGIN_RIGHT - 4f, cursorY + 12f, paintBodyBoldRight)

        cursorY += rowHeight
    }

    // Baris Total / Saldo Akhir BKU
    ensureSpace(22f)
    val totalRowH = 21f
    canvas.drawRect(MARGIN_LEFT, cursorY, MARGIN_RIGHT, cursorY + totalRowH, paintSummaryFill)
    canvas.drawRect(MARGIN_LEFT, cursorY, MARGIN_RIGHT, cursorY + totalRowH, paintBorderBox)
    val debitColStart = MARGIN_LEFT + cNoW + cTglW + cKodeW + cBuktiW + cUraianW
    val kreditColStart = debitColStart + cDebitW
    val saldoColStart = kreditColStart + cKreditW
    canvas.drawText("JUMLAH / SALDO AKHIR PERIODE", MARGIN_LEFT + 8f, cursorY + 13.5f, paintBodyBold)
    canvas.drawLine(debitColStart, cursorY, debitColStart, cursorY + totalRowH, paintBorderBox)
    canvas.drawText(
        formatRupiah(report.totalPemasukanPeriode),
        kreditColStart - 4f,
        cursorY + 13.5f,
        paintBodyBoldRight
    )
    canvas.drawLine(kreditColStart, cursorY, kreditColStart, cursorY + totalRowH, paintBorderBox)
    canvas.drawText(
        formatRupiah(report.totalPengeluaranPeriode),
        saldoColStart - 4f,
        cursorY + 13.5f,
        paintBodyBoldRight
    )
    canvas.drawLine(saldoColStart, cursorY, saldoColStart, cursorY + totalRowH, paintBorderBox)
    canvas.drawText(
        formatRupiah(report.saldoAkhir),
        MARGIN_RIGHT - 4f,
        cursorY + 13.5f,
        paintBodyBoldRight
    )
    cursorY += totalRowH + 18f

    // Blok Tanda Tangan BKU (sesuai gambar + lengkap 3 peran DKM)
    ensureSpace(88f)
    val signCenterPaint = Paint(paintMetaLeft).apply { textAlign = Paint.Align.CENTER }
    val signBoldCenterPaint = Paint(paintMetaBold).apply { textAlign = Paint.Align.CENTER }
    val col1X = MARGIN_LEFT + (CONTENT_WIDTH / 6f)
    val col2X = MARGIN_LEFT + (CONTENT_WIDTH / 2f)
    val col3X = MARGIN_RIGHT - (CONTENT_WIDTH / 6f)

    canvas.drawText("Mengetahui,", col1X, cursorY, signCenterPaint)
    canvas.drawText("Diperiksa Oleh,", col2X, cursorY, signCenterPaint)
    canvas.drawText(formatTanggalTtdBku(report.generatedAtMillis), col3X, cursorY, signCenterPaint)
    cursorY += 12f
    canvas.drawText("Ketua DKM", col1X, cursorY, signBoldCenterPaint)
    canvas.drawText("Bendahara Pembangunan", col2X, cursorY, signBoldCenterPaint)
    canvas.drawText("Sekretaris Pembangunan", col3X, cursorY, signBoldCenterPaint)
    cursorY += 42f

    fun formattedSigner(name: String): String {
        return if (name.isBlank()) "( _____________________ )" else "( ${name.uppercase()} )"
    }
    canvas.drawText(formattedSigner(report.profile.namaKetuaDkm), col1X, cursorY, signBoldCenterPaint)
    canvas.drawText(formattedSigner(report.profile.namaBendahara), col2X, cursorY, signBoldCenterPaint)
    canvas.drawText(formattedSigner(report.profile.namaSekretaris), col3X, cursorY, signBoldCenterPaint)
    cursorY += 22f

    // =========================================================================
    // BAGIAN II: RINGKASAN LPJ & REKAPITULASI PENGGUNAAN DANA
    // =========================================================================
    ensureSpace(170f)
    canvas.drawText("RINGKASAN PERTANGGUNGJAWABAN PENGGUNAAN DANA (LPJ)", MARGIN_LEFT, cursorY, paintSection)
    cursorY += 10f

    fun drawKvRow(label: String, value: String, highlight: Boolean = false) {
        ensureSpace(20f)
        if (highlight) {
            canvas.drawRect(MARGIN_LEFT, cursorY, MARGIN_RIGHT, cursorY + 18f, paintSummaryFill)
        }
        canvas.drawRect(MARGIN_LEFT, cursorY, MARGIN_RIGHT, cursorY + 18f, paintBorderThin)
        val pL = if (highlight) paintBodyBold else paintBody
        val pR = if (highlight) paintBodyBoldRight else paintBodyRight
        canvas.drawText(label, MARGIN_LEFT + 8f, cursorY + 12f, pL)
        canvas.drawText(value, MARGIN_RIGHT - 8f, cursorY + 12f, pR)
        cursorY += 18f
    }

    drawKvRow("Saldo Awal Periode", formatRupiah(report.saldoAwal))
    drawKvRow("Infaq Mingguan Warga / KK (${report.infaqKkCount}x)", formatRupiah(report.infaqKkTotal))
    drawKvRow("Sumbangan Donatur (${report.donaturCount}x)", formatRupiah(report.donaturTotal))
    drawKvRow("Pemasukan Lainnya (${report.pemasukanLainCount}x)", formatRupiah(report.pemasukanLainTotal))
    drawKvRow("Total Dana Tersedia (Saldo Awal + Pemasukan)", formatRupiah(report.totalDanaTersedia), highlight = true)
    cursorY += 10f

    if (report.pengeluaranPerKategori.isNotEmpty()) {
        ensureSpace(50f)
        canvas.drawText("REKAPITULASI PENGELUARAN PER KATEGORI", MARGIN_LEFT, cursorY, paintSection)
        cursorY += 8f
        report.pengeluaranPerKategori.forEach { cat ->
            drawKvRow(
                "[${cat.noKode}] ${cat.kategori} (${cat.jumlahTransaksi} transaksi • ${cat.persen}%)",
                formatRupiah(cat.totalNominal)
            )
        }
        drawKvRow("TOTAL PENGELUARAN PERIODE", formatRupiah(report.totalPengeluaranPeriode), highlight = true)
        drawKvRow("SALDO AKHIR PERIODE", formatRupiah(report.saldoAkhir), highlight = true)
    }

    // =========================================================================
    // BAGIAN III: LAMPIRAN KWITANSI OTOMATIS (2 KWITANSI PER HALAMAN A4)
    // =========================================================================
    if (includeKwitansi && report.kwitansiList.isNotEmpty()) {
        startNewPage()
        canvas.drawText("LAMPIRAN KWITANSI PENGELUARAN / BKK (${report.kwitansiList.size} BUKTI TRANSAKSI)", MARGIN_LEFT, cursorY, paintSection)
        cursorY += 12f

        val slipHeight = 326f
        val slipGap = 24f
        val dashedCutPaint = Paint().apply {
            color = Color.rgb(150, 160, 154)
            strokeWidth = 0.8f
            style = Paint.Style.STROKE
            pathEffect = DashPathEffect(floatArrayOf(6f, 4f), 0f)
        }

        report.kwitansiList.forEachIndexed { idx, kw ->
            if (cursorY + slipHeight > BOTTOM_LIMIT) {
                startNewPage()
            }
            drawKwitansiSlipOnCanvas(
                canvas = canvas,
                kw = kw,
                profile = report.profile,
                topY = cursorY,
                slipHeight = slipHeight
            )
            cursorY += slipHeight
            if (idx < report.kwitansiList.lastIndex && cursorY + slipGap + slipHeight <= BOTTOM_LIMIT) {
                val midY = cursorY + (slipGap / 2f)
                canvas.drawLine(MARGIN_LEFT, midY, MARGIN_RIGHT, midY, dashedCutPaint)
                cursorY += slipGap
            } else {
                cursorY += 12f
            }
        }
    }

    drawPageFooter()
    pdf.finishPage(currentPage)
    return pdf
}

fun buildSingleKwitansiPdfDocument(
    kw: LpjKwitansiItem,
    profile: BkuReportProfile
): PdfDocument {
    val pdf = PdfDocument()
    val page = pdf.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, 1).create())
    drawKwitansiSlipOnCanvas(
        canvas = page.canvas,
        kw = kw,
        profile = profile,
        topY = 44f,
        slipHeight = 340f
    )
    pdf.finishPage(page)
    return pdf
}

private fun drawKwitansiSlipOnCanvas(
    canvas: Canvas,
    kw: LpjKwitansiItem,
    profile: BkuReportProfile,
    topY: Float,
    slipHeight: Float
) {
    val accentColor = if (kw.isPemasukan) Color.rgb(0, 118, 12) else Color.rgb(15, 76, 58)
    val left = MARGIN_LEFT
    val right = MARGIN_RIGHT
    val bottom = topY + slipHeight

    val borderOuter = Paint().apply {
        color = accentColor
        strokeWidth = 1.6f
        style = Paint.Style.STROKE
    }
    val borderInner = Paint().apply {
        color = Color.rgb(175, 190, 180)
        strokeWidth = 0.8f
        style = Paint.Style.STROKE
    }
    val fillHeader = Paint().apply {
        color = accentColor
        style = Paint.Style.FILL
    }
    val fillTerbilang = Paint().apply {
        color = Color.rgb(240, 247, 241)
        style = Paint.Style.FILL
    }
    val fillNominal = Paint().apply {
        color = Color.rgb(230, 243, 233)
        style = Paint.Style.FILL
    }
    val paintHdrTitle = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 9.5f
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    val paintHdrBadge = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 8.5f
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        textAlign = Paint.Align.RIGHT
    }
    val paintLabel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(75, 85, 78)
        textSize = 8.6f
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
    }
    val paintValue = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(22, 28, 24)
        textSize = 8.8f
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    val paintTerbilang = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(15, 76, 58)
        textSize = 8.8f
        typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD_ITALIC)
    }
    val paintNominal = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = accentColor
        textSize = 12f
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    val paintSign = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(40, 48, 43)
        textSize = 8.2f
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        textAlign = Paint.Align.CENTER
    }

    // Frame kwitansi
    canvas.drawRect(left, topY, right, bottom, borderOuter)
    val hdrHeight = 32f
    canvas.drawRect(left, topY, right, topY + hdrHeight, fillHeader)
    canvas.drawText(
        "${kw.judulKwitansi} • ${profile.namaMasjid.uppercase()}",
        left + 12f,
        topY + 20f,
        paintHdrTitle
    )
    canvas.drawText(
        "No. Bukti: ${kw.nomorBukti} | Kode: ${kw.noKode}",
        right - 12f,
        topY + 20f,
        paintHdrBadge
    )

    var y = topY + hdrHeight + 20f
    val fieldLabelX = left + 14f
    val fieldValueX = left + 136f
    val valueMaxWidth = (right - 14f) - fieldValueX

    // Baris 1: Telah Terima Dari / Dibayarkan Kepada
    canvas.drawText(kw.pihakLabel, fieldLabelX, y, paintLabel)
    canvas.drawText(":", fieldValueX - 10f, y, paintLabel)
    val pihakLines = wrapPdfText(kw.pihakNama, paintValue, valueMaxWidth).take(2)
    pihakLines.forEachIndexed { idx, line ->
        canvas.drawText(line, fieldValueX, y + (idx * 12f), paintValue)
    }
    y += (pihakLines.size * 12f) + 10f

    // Baris 2: Uang Sejumlah (Terbilang)
    canvas.drawText("Uang Sejumlah", fieldLabelX, y + 4f, paintLabel)
    canvas.drawText(":", fieldValueX - 10f, y + 4f, paintLabel)
    val terbilangLines = wrapPdfText("# ${kw.terbilang} #", paintTerbilang, valueMaxWidth - 14f).take(3)
    val boxH = (terbilangLines.size * 12.5f) + 10f
    canvas.drawRect(fieldValueX - 2f, y - 9f, right - 14f, y - 9f + boxH, fillTerbilang)
    canvas.drawRect(fieldValueX - 2f, y - 9f, right - 14f, y - 9f + boxH, borderInner)
    terbilangLines.forEachIndexed { idx, line ->
        canvas.drawText(line, fieldValueX + 6f, y + 4f + (idx * 12.5f), paintTerbilang)
    }
    y += boxH + 10f

    // Baris 3: Untuk Pembayaran / Keperluan
    canvas.drawText("Untuk Keperluan", fieldLabelX, y, paintLabel)
    canvas.drawText(":", fieldValueX - 10f, y, paintLabel)
    val purposeLines = wrapPdfText(kw.untukKeperluan, paintValue, valueMaxWidth).take(3)
    purposeLines.forEachIndexed { idx, line ->
        canvas.drawText(line, fieldValueX, y + (idx * 12f), paintValue)
    }

    // Area bawah: Kotak Nominal (kiri) & Tanggal + Tanda Tangan (kanan)
    val footerTop = bottom - 98f
    canvas.drawLine(left + 12f, footerTop - 8f, right - 12f, footerTop - 8f, borderInner)

    val nomBoxLeft = left + 14f
    val nomBoxRight = left + 206f
    val nomBoxTop = footerTop + 12f
    val nomBoxBottom = nomBoxTop + 42f
    canvas.drawRect(nomBoxLeft, nomBoxTop, nomBoxRight, nomBoxBottom, fillNominal)
    canvas.drawRect(nomBoxLeft, nomBoxTop, nomBoxRight, nomBoxBottom, borderOuter)
    canvas.drawText("Jumlah Nominal:", nomBoxLeft + 10f, nomBoxTop + 14f, paintLabel)
    canvas.drawText(formatRupiah(kw.jumlah), nomBoxLeft + 10f, nomBoxTop + 32f, paintNominal)

    val sigLeftX = left + 292f
    val sigRightX = right - 74f
    canvas.drawText(
        "Ciloa, ${formatTanggalCetakLpj(kw.tanggalMillis)}",
        (sigLeftX + sigRightX) / 2f,
        footerTop + 8f,
        paintSign
    )
    val roleLeft = if (kw.isPemasukan) "Penyetor," else "Bendahara / Sekretaris,"
    val roleRight = if (kw.isPemasukan) "Penerima / Petugas," else "Penerima Dana,"
    canvas.drawText(roleLeft, sigLeftX, footerTop + 22f, paintSign)
    canvas.drawText(roleRight, sigRightX, footerTop + 22f, paintSign)

    val lineY = bottom - 22f
    canvas.drawText("( _______________ )", sigLeftX, lineY, paintSign)
    canvas.drawText("( _______________ )", sigRightX, lineY, paintSign)
}

fun writeLpjPdfToStream(
    report: SekretarisLpjReport,
    outputStream: OutputStream,
    includeKwitansi: Boolean = true
) {
    val pdf = buildLpjPdfDocument(report = report, includeKwitansi = includeKwitansi)
    try {
        pdf.writeTo(outputStream)
    } finally {
        pdf.close()
    }
}

fun exportLpjPdfToCache(
    context: Context,
    report: SekretarisLpjReport,
    includeKwitansi: Boolean = true
): File {
    val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
    val outFile = File(exportDir, report.suggestedFileName)
    FileOutputStream(outFile).use { stream ->
        writeLpjPdfToStream(report, stream, includeKwitansi)
    }
    return outFile
}

fun writeSingleKwitansiPdfToStream(
    kw: LpjKwitansiItem,
    profile: BkuReportProfile,
    outputStream: OutputStream
) {
    val pdf = buildSingleKwitansiPdfDocument(kw = kw, profile = profile)
    try {
        pdf.writeTo(outputStream)
    } finally {
        pdf.close()
    }
}

fun exportSingleKwitansiPdfToCache(
    context: Context,
    kw: LpjKwitansiItem,
    profile: BkuReportProfile
): File {
    val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
    val outFile = File(exportDir, kw.suggestedFileName)
    FileOutputStream(outFile).use { stream ->
        writeSingleKwitansiPdfToStream(kw, profile, stream)
    }
    return outFile
}

fun printLpjDocument(
    context: Context,
    report: SekretarisLpjReport,
    includeKwitansi: Boolean = true
) {
    printPdfWithJob(context, report.suggestedFileName) { out ->
        writeLpjPdfToStream(report, out, includeKwitansi)
    }
}

fun printSingleKwitansiDocument(
    context: Context,
    kw: LpjKwitansiItem,
    profile: BkuReportProfile
) {
    printPdfWithJob(context, kw.suggestedFileName) { out ->
        writeSingleKwitansiPdfToStream(kw, profile, out)
    }
}

private fun printPdfWithJob(
    context: Context,
    jobName: String,
    writeBlock: (OutputStream) -> Unit
) {
    val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
    val adapter = object : PrintDocumentAdapter() {
        override fun onLayout(
            oldAttributes: PrintAttributes?,
            newAttributes: PrintAttributes?,
            cancellationSignal: CancellationSignal?,
            callback: LayoutResultCallback,
            extras: Bundle?
        ) {
            if (cancellationSignal?.isCanceled == true) {
                callback.onLayoutCancelled()
                return
            }
            val info = PrintDocumentInfo.Builder(jobName)
                .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                .setPageCount(PrintDocumentInfo.PAGE_COUNT_UNKNOWN)
                .build()
            callback.onLayoutFinished(info, true)
        }

        override fun onWrite(
            pages: Array<out PageRange>?,
            destination: ParcelFileDescriptor,
            cancellationSignal: CancellationSignal?,
            callback: WriteResultCallback
        ) {
            try {
                FileOutputStream(destination.fileDescriptor).use { out ->
                    writeBlock(out)
                }
                callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
            } catch (e: Exception) {
                callback.onWriteFailed(e.message)
            }
        }
    }
    printManager.print(jobName, adapter, null)
}
