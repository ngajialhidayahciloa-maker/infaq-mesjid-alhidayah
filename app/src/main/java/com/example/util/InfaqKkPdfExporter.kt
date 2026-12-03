package com.example.util

import android.content.Context
import android.graphics.Color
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

private const val KK_PAGE_WIDTH = 595
private const val KK_PAGE_HEIGHT = 842
private const val KK_MARGIN_LEFT = 28f
private const val KK_MARGIN_RIGHT = 567f
private const val KK_CONTENT_WIDTH = KK_MARGIN_RIGHT - KK_MARGIN_LEFT
private const val KK_BOTTOM_LIMIT = 792f

private fun wrapKkPdfText(text: String, paint: Paint, maxWidth: Float): List<String> {
    if (text.isBlank()) return listOf("-")
    val words = text.trim().split(Regex("\\s+"))
    val lines = mutableListOf<String>()
    var current = StringBuilder()
    for (word in words) {
        val candidate = if (current.isEmpty()) word else "$current $word"
        if (paint.measureText(candidate) <= maxWidth) {
            current = StringBuilder(candidate)
        } else {
            if (current.isNotEmpty()) lines.add(current.toString())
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
    if (current.isNotEmpty()) lines.add(current.toString())
    return lines.ifEmpty { listOf("-") }
}

fun buildIuranKkReportPdfDocument(report: SekretarisIuranKkReport): PdfDocument {
    val pdf = PdfDocument()
    var pageNumber = 1
    var currentPage = pdf.startPage(PdfDocument.PageInfo.Builder(KK_PAGE_WIDTH, KK_PAGE_HEIGHT, pageNumber).create())
    var canvas = currentPage.canvas
    var cursorY = 40f

    val green = Color.rgb(0, 118, 12)
    val darkText = Color.rgb(24, 30, 26)
    val mutedText = Color.rgb(88, 96, 90)

    val paintTitleCenter = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = darkText
        textSize = 13f
        typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    val paintSubtitleCenter = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = darkText
        textSize = 10.2f
        typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    val paintMeta = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = darkText
        textSize = 8.4f
        typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
    }
    val paintMetaBold = Paint(paintMeta).apply {
        typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
    }
    val paintBody = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = darkText
        textSize = 7.7f
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
    }
    val paintBodyBold = Paint(paintBody).apply {
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    val paintBodyMuted = Paint(paintBody).apply {
        color = mutedText
    }
    val paintBodyCenter = Paint(paintBody).apply { textAlign = Paint.Align.CENTER }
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
        color = green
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

    fun drawFooter() {
        canvas.drawLine(KK_MARGIN_LEFT, 808f, KK_MARGIN_RIGHT, 808f, paintBorderThin)
        canvas.drawText(
            "${report.profile.namaMasjid} • Rincian Iuran per KK (${report.periodLabel})",
            KK_MARGIN_LEFT,
            820f,
            paintSmallMuted
        )
        val rightMuted = Paint(paintSmallMuted).apply { textAlign = Paint.Align.RIGHT }
        canvas.drawText("Halaman $pageNumber", KK_MARGIN_RIGHT, 820f, rightMuted)
    }

    fun startNewPage() {
        drawFooter()
        pdf.finishPage(currentPage)
        pageNumber += 1
        currentPage = pdf.startPage(PdfDocument.PageInfo.Builder(KK_PAGE_WIDTH, KK_PAGE_HEIGHT, pageNumber).create())
        canvas = currentPage.canvas
        cursorY = 38f
    }

    fun ensureSpace(neededHeight: Float, onPageBreak: (() -> Unit)? = null) {
        if (cursorY + neededHeight > KK_BOTTOM_LIMIT) {
            startNewPage()
            onPageBreak?.invoke()
        }
    }

    val centerX = KK_PAGE_WIDTH / 2f
    canvas.drawText("RINCIAN & REKAPITULASI IURAN INFAQ PER KK", centerX, cursorY, paintTitleCenter)
    cursorY += 14f
    canvas.drawText("Periode : ${report.periodLabel}", centerX, cursorY, paintSubtitleCenter)
    cursorY += 18f

    val metaStartY = cursorY
    val labelX = KK_MARGIN_LEFT
    val colonX = KK_MARGIN_LEFT + 92f
    val identityRows = listOf(
        "Nama Masjid" to report.profile.namaMasjid,
        "Kegiatan" to report.profile.namaKegiatan,
        "Filter Data" to report.filterDescription,
        "Tanggal Cetak" to formatTanggalCetakLpj(report.generatedAtMillis)
    )
    var leftY = metaStartY
    identityRows.forEach { (k, v) ->
        canvas.drawText(k, labelX, leftY, paintMeta)
        canvas.drawText(": $v", colonX, leftY, paintMeta)
        leftY += 12f
    }

    val boxLeft = KK_MARGIN_RIGHT - 168f
    val boxTop = metaStartY - 10f
    val boxRight = KK_MARGIN_RIGHT
    val boxBottom = boxTop + 52f
    canvas.drawRect(boxLeft, boxTop, boxRight, boxBottom, paintSummaryFill)
    canvas.drawRect(boxLeft, boxTop, boxRight, boxBottom, paintBorderBox)
    canvas.drawText("Ringkasan Iuran KK", boxLeft + 8f, boxTop + 13f, paintMetaBold)
    canvas.drawText(
        "KK: ${report.totalKkDalamLaporan} (${report.totalKkSudahBayar} setor, ${report.totalKkBelumBayar} belum)",
        boxLeft + 8f,
        boxTop + 26f,
        paintMeta
    )
    canvas.drawText(
        "Total: ${formatRupiah(report.totalIuranMasuk)} (${report.totalTransaksi}x)",
        boxLeft + 8f,
        boxTop + 40f,
        paintMetaBold
    )

    cursorY = maxOf(leftY, boxBottom) + 12f

    // 6 Kolom: No | Nama KK | RT | Petugas | Rincian Setoran & Periode | Total Iuran
    val cNoW = 24f
    val cNamaW = 104f
    val cRtW = 32f
    val cPetugasW = 66f
    val cTotalW = 82f
    val cRincianW = KK_CONTENT_WIDTH - cNoW - cNamaW - cRtW - cPetugasW - cTotalW

    fun drawTableHeader() {
        val headerH = 24f
        canvas.drawRect(KK_MARGIN_LEFT, cursorY, KK_MARGIN_RIGHT, cursorY + headerH, paintHeaderFill)
        var x = KK_MARGIN_LEFT
        canvas.drawText("No", x + cNoW / 2f, cursorY + 15f, paintTableHeader)
        x += cNoW
        canvas.drawLine(x, cursorY, x, cursorY + headerH, paintWhiteLine)

        canvas.drawText("Nama KK", x + cNamaW / 2f, cursorY + 15f, paintTableHeader)
        x += cNamaW
        canvas.drawLine(x, cursorY, x, cursorY + headerH, paintWhiteLine)

        canvas.drawText("RT", x + cRtW / 2f, cursorY + 15f, paintTableHeader)
        x += cRtW
        canvas.drawLine(x, cursorY, x, cursorY + headerH, paintWhiteLine)

        canvas.drawText("Petugas", x + cPetugasW / 2f, cursorY + 15f, paintTableHeader)
        x += cPetugasW
        canvas.drawLine(x, cursorY, x, cursorY + headerH, paintWhiteLine)

        canvas.drawText("Rincian Iuran & Periode", x + cRincianW / 2f, cursorY + 15f, paintTableHeader)
        x += cRincianW
        canvas.drawLine(x, cursorY, x, cursorY + headerH, paintWhiteLine)

        canvas.drawText("Total Iuran", x + cTotalW / 2f, cursorY + 15f, paintTableHeader)
        cursorY += headerH
    }

    drawTableHeader()

    if (report.rows.isEmpty()) {
        val emptyH = 26f
        canvas.drawRect(KK_MARGIN_LEFT, cursorY, KK_MARGIN_RIGHT, cursorY + emptyH, paintBorderThin)
        canvas.drawText(
            "Tidak ada data KK atau setoran infaq yang cocok pada periode/filter ini.",
            centerX,
            cursorY + 16f,
            paintBodyCenter
        )
        cursorY += emptyH
    } else {
        report.rows.forEachIndexed { idx, row ->
            val namaLines = wrapKkPdfText(row.namaKk, paintBodyBold, cNamaW - 8f)
            val petugasLines = wrapKkPdfText(row.petugasNama, paintBody, cPetugasW - 8f)
            val rincianLines = if (row.transaksiList.isEmpty()) {
                listOf("Belum ada setoran pada periode ini")
            } else {
                row.transaksiList.flatMap { tx ->
                    wrapKkPdfText(
                        "• ${tx.tanggalText} (${formatRupiah(tx.jumlahSetor)}): ${tx.keteranganPeriode}",
                        paintBody,
                        cRincianW - 8f
                    )
                }
            }
            val linesNeeded = maxOf(namaLines.size, petugasLines.size, rincianLines.size, 1)
            val rowHeight = (linesNeeded * 10.5f) + 8f

            ensureSpace(rowHeight) {
                drawTableHeader()
            }

            if (idx % 2 == 0) {
                canvas.drawRect(KK_MARGIN_LEFT, cursorY, KK_MARGIN_RIGHT, cursorY + rowHeight, paintAltRowFill)
            }
            canvas.drawRect(KK_MARGIN_LEFT, cursorY, KK_MARGIN_RIGHT, cursorY + rowHeight, paintBorderThin)

            var x = KK_MARGIN_LEFT
            canvas.drawText("${row.nomorUrut}", x + cNoW / 2f, cursorY + 12f, paintBodyCenter)
            x += cNoW
            canvas.drawLine(x, cursorY, x, cursorY + rowHeight, paintBorderThin)

            namaLines.forEachIndexed { lIdx, line ->
                canvas.drawText(line, x + 4f, cursorY + 12f + (lIdx * 10.5f), paintBodyBold)
            }
            x += cNamaW
            canvas.drawLine(x, cursorY, x, cursorY + rowHeight, paintBorderThin)

            canvas.drawText(row.rt, x + cRtW / 2f, cursorY + 12f, paintBodyCenter)
            x += cRtW
            canvas.drawLine(x, cursorY, x, cursorY + rowHeight, paintBorderThin)

            petugasLines.forEachIndexed { lIdx, line ->
                canvas.drawText(line, x + 4f, cursorY + 12f + (lIdx * 10.5f), paintBody)
            }
            x += cPetugasW
            canvas.drawLine(x, cursorY, x, cursorY + rowHeight, paintBorderThin)

            val rincianPaint = if (row.transaksiList.isEmpty()) paintBodyMuted else paintBody
            rincianLines.forEachIndexed { lIdx, line ->
                canvas.drawText(line, x + 4f, cursorY + 12f + (lIdx * 10.5f), rincianPaint)
            }
            x += cRincianW
            canvas.drawLine(x, cursorY, x, cursorY + rowHeight, paintBorderThin)

            canvas.drawText(formatRupiah(row.totalIuran), KK_MARGIN_RIGHT - 4f, cursorY + 12f, paintBodyBoldRight)

            cursorY += rowHeight
        }
    }

    ensureSpace(24f)
    val totalRowH = 22f
    canvas.drawRect(KK_MARGIN_LEFT, cursorY, KK_MARGIN_RIGHT, cursorY + totalRowH, paintSummaryFill)
    canvas.drawRect(KK_MARGIN_LEFT, cursorY, KK_MARGIN_RIGHT, cursorY + totalRowH, paintBorderBox)
    val totalColStart = KK_MARGIN_RIGHT - cTotalW
    canvas.drawText(
        "TOTAL IURAN (${report.totalKkSudahBayar}/${report.totalKkDalamLaporan} KK • ${report.totalTransaksi}x SETOR)",
        KK_MARGIN_LEFT + 8f,
        cursorY + 14f,
        paintBodyBold
    )
    canvas.drawLine(totalColStart, cursorY, totalColStart, cursorY + totalRowH, paintBorderBox)
    canvas.drawText(formatRupiah(report.totalIuranMasuk), KK_MARGIN_RIGHT - 4f, cursorY + 14f, paintBodyBoldRight)
    cursorY += totalRowH + 18f

    ensureSpace(88f)
    val signCenterPaint = Paint(paintMeta).apply { textAlign = Paint.Align.CENTER }
    val signBoldCenterPaint = Paint(paintMetaBold).apply { textAlign = Paint.Align.CENTER }
    val col1X = KK_MARGIN_LEFT + (KK_CONTENT_WIDTH / 6f)
    val col2X = KK_MARGIN_LEFT + (KK_CONTENT_WIDTH / 2f)
    val col3X = KK_MARGIN_RIGHT - (KK_CONTENT_WIDTH / 6f)

    canvas.drawText("Mengetahui,", col1X, cursorY, signCenterPaint)
    canvas.drawText("Diperiksa Oleh,", col2X, cursorY, signCenterPaint)
    canvas.drawText(formatTanggalTtdBku(report.generatedAtMillis), col3X, cursorY, signCenterPaint)
    cursorY += 12f
    canvas.drawText("Ketua DKM", col1X, cursorY, signBoldCenterPaint)
    canvas.drawText("Bendahara Pembangunan", col2X, cursorY, signBoldCenterPaint)
    canvas.drawText("Sekretaris Pembangunan", col3X, cursorY, signBoldCenterPaint)
    cursorY += 40f

    fun formattedSigner(name: String): String =
        if (name.isBlank()) "( _____________________ )" else "( ${name.uppercase()} )"
    canvas.drawText(formattedSigner(report.profile.namaKetuaDkm), col1X, cursorY, signBoldCenterPaint)
    canvas.drawText(formattedSigner(report.profile.namaBendahara), col2X, cursorY, signBoldCenterPaint)
    canvas.drawText(formattedSigner(report.profile.namaSekretaris), col3X, cursorY, signBoldCenterPaint)

    drawFooter()
    pdf.finishPage(currentPage)
    return pdf
}

fun buildSingleKkIuranPdfDocument(
    row: KkIuranSummaryRow,
    periodLabel: String,
    profile: BkuReportProfile,
    generatedAtMillis: Long = System.currentTimeMillis()
): PdfDocument {
    val pdf = PdfDocument()
    var pageNumber = 1
    var currentPage = pdf.startPage(PdfDocument.PageInfo.Builder(KK_PAGE_WIDTH, KK_PAGE_HEIGHT, pageNumber).create())
    var canvas = currentPage.canvas
    var cursorY = 44f

    val green = Color.rgb(0, 118, 12)
    val darkText = Color.rgb(24, 30, 26)
    val mutedText = Color.rgb(88, 96, 90)

    val paintTitleCenter = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = darkText
        textSize = 13f
        typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    val paintSubCenter = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = green
        textSize = 10f
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    val paintLabel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = mutedText
        textSize = 8.6f
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
    }
    val paintValue = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = darkText
        textSize = 8.8f
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    val paintBody = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = darkText
        textSize = 8f
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
    }
    val paintBodyBold = Paint(paintBody).apply {
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
    }
    val paintBodyCenter = Paint(paintBody).apply { textAlign = Paint.Align.CENTER }
    val paintBodyBoldRight = Paint(paintBodyBold).apply { textAlign = Paint.Align.RIGHT }
    val paintTableHeader = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        textSize = 8f
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    val paintHeaderFill = Paint().apply {
        color = green
        style = Paint.Style.FILL
    }
    val paintSummaryFill = Paint().apply {
        color = Color.rgb(228, 242, 230)
        style = Paint.Style.FILL
    }
    val paintAltRowFill = Paint().apply {
        color = Color.rgb(245, 247, 245)
        style = Paint.Style.FILL
    }
    val paintBorderThin = Paint().apply {
        color = Color.rgb(190, 200, 192)
        strokeWidth = 0.7f
        style = Paint.Style.STROKE
    }
    val paintBorderBox = Paint().apply {
        color = green
        strokeWidth = 1.1f
        style = Paint.Style.STROKE
    }
    val paintWhiteLine = Paint().apply {
        color = Color.argb(140, 255, 255, 255)
        strokeWidth = 0.7f
        style = Paint.Style.STROKE
    }
    val paintSmallMuted = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = mutedText
        textSize = 7.5f
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
    }

    fun drawFooter() {
        canvas.drawLine(KK_MARGIN_LEFT, 808f, KK_MARGIN_RIGHT, 808f, paintBorderThin)
        canvas.drawText(
            "${profile.namaMasjid} • Kartu Rincian Iuran ${row.namaKk} (RT ${row.rt})",
            KK_MARGIN_LEFT,
            820f,
            paintSmallMuted
        )
        val rightMuted = Paint(paintSmallMuted).apply { textAlign = Paint.Align.RIGHT }
        canvas.drawText("Halaman $pageNumber", KK_MARGIN_RIGHT, 820f, rightMuted)
    }

    fun startNewPage() {
        drawFooter()
        pdf.finishPage(currentPage)
        pageNumber += 1
        currentPage = pdf.startPage(PdfDocument.PageInfo.Builder(KK_PAGE_WIDTH, KK_PAGE_HEIGHT, pageNumber).create())
        canvas = currentPage.canvas
        cursorY = 40f
    }

    fun ensureSpace(neededHeight: Float, onPageBreak: (() -> Unit)? = null) {
        if (cursorY + neededHeight > KK_BOTTOM_LIMIT) {
            startNewPage()
            onPageBreak?.invoke()
        }
    }

    val centerX = KK_PAGE_WIDTH / 2f
    canvas.drawText("KARTU RINCIAN IURAN INFAQ WARGA (PER KK)", centerX, cursorY, paintTitleCenter)
    cursorY += 14f
    canvas.drawText("${profile.namaMasjid.uppercase()} • ${profile.namaKegiatan}", centerX, cursorY, paintSubCenter)
    cursorY += 18f

    // Kotak Identitas KK
    val infoTop = cursorY
    val infoBottom = infoTop + 62f
    canvas.drawRect(KK_MARGIN_LEFT, infoTop, KK_MARGIN_RIGHT, infoBottom, paintAltRowFill)
    canvas.drawRect(KK_MARGIN_LEFT, infoTop, KK_MARGIN_RIGHT, infoBottom, paintBorderBox)

    val colLeftLabel = KK_MARGIN_LEFT + 10f
    val colLeftVal = KK_MARGIN_LEFT + 96f
    val colRightLabel = KK_MARGIN_LEFT + 286f
    val colRightVal = KK_MARGIN_LEFT + 372f

    canvas.drawText("Nama KK", colLeftLabel, infoTop + 17f, paintLabel)
    canvas.drawText(": ${row.namaKk}", colLeftVal, infoTop + 17f, paintValue)
    canvas.drawText("RT / Wilayah", colLeftLabel, infoTop + 33f, paintLabel)
    canvas.drawText(": RT ${row.rt}", colLeftVal, infoTop + 33f, paintValue)
    canvas.drawText("Petugas", colLeftLabel, infoTop + 49f, paintLabel)
    canvas.drawText(": ${row.petugasNama}", colLeftVal, infoTop + 49f, paintValue)

    canvas.drawText("Periode", colRightLabel, infoTop + 17f, paintLabel)
    canvas.drawText(": $periodLabel", colRightVal, infoTop + 17f, paintValue)
    canvas.drawText("Jml Setor", colRightLabel, infoTop + 33f, paintLabel)
    canvas.drawText(": ${row.jumlahTransaksi}x (${row.totalMinggu} mgg)", colRightVal, infoTop + 33f, paintValue)
    canvas.drawText("Total Iuran", colRightLabel, infoTop + 49f, paintLabel)
    canvas.drawText(": ${formatRupiah(row.totalIuran)}", colRightVal, infoTop + 49f, paintValue)

    cursorY = infoBottom + 14f

    // Tabel Rincian Transaksi KK
    val cNoW = 26f
    val cTglW = 70f
    val cMggW = 52f
    val cPetugasW = 86f
    val cNomW = 88f
    val cKetW = KK_CONTENT_WIDTH - cNoW - cTglW - cMggW - cPetugasW - cNomW

    fun drawSingleHeader() {
        val h = 24f
        canvas.drawRect(KK_MARGIN_LEFT, cursorY, KK_MARGIN_RIGHT, cursorY + h, paintHeaderFill)
        var x = KK_MARGIN_LEFT
        canvas.drawText("No", x + cNoW / 2f, cursorY + 15f, paintTableHeader)
        x += cNoW
        canvas.drawLine(x, cursorY, x, cursorY + h, paintWhiteLine)

        canvas.drawText("Tanggal", x + cTglW / 2f, cursorY + 15f, paintTableHeader)
        x += cTglW
        canvas.drawLine(x, cursorY, x, cursorY + h, paintWhiteLine)

        canvas.drawText("Periode / Keterangan", x + cKetW / 2f, cursorY + 15f, paintTableHeader)
        x += cKetW
        canvas.drawLine(x, cursorY, x, cursorY + h, paintWhiteLine)

        canvas.drawText("Minggu", x + cMggW / 2f, cursorY + 15f, paintTableHeader)
        x += cMggW
        canvas.drawLine(x, cursorY, x, cursorY + h, paintWhiteLine)

        canvas.drawText("Petugas", x + cPetugasW / 2f, cursorY + 15f, paintTableHeader)
        x += cPetugasW
        canvas.drawLine(x, cursorY, x, cursorY + h, paintWhiteLine)

        canvas.drawText("Jumlah (Rp)", x + cNomW / 2f, cursorY + 15f, paintTableHeader)
        cursorY += h
    }

    drawSingleHeader()

    if (row.transaksiList.isEmpty()) {
        val h = 28f
        canvas.drawRect(KK_MARGIN_LEFT, cursorY, KK_MARGIN_RIGHT, cursorY + h, paintBorderThin)
        canvas.drawText("Belum ada catatan setoran infaq untuk KK ini pada periode terpilih.", centerX, cursorY + 17f, paintBodyCenter)
        cursorY += h
    } else {
        row.transaksiList.forEachIndexed { idx, tx ->
            val ketLines = wrapKkPdfText(tx.keteranganPeriode, paintBody, cKetW - 8f)
            val petLines = wrapKkPdfText(tx.petugasNama, paintBody, cPetugasW - 8f)
            val linesNeeded = maxOf(ketLines.size, petLines.size, 1)
            val rowH = (linesNeeded * 11f) + 8f
            ensureSpace(rowH) { drawSingleHeader() }

            if (idx % 2 == 0) {
                canvas.drawRect(KK_MARGIN_LEFT, cursorY, KK_MARGIN_RIGHT, cursorY + rowH, paintAltRowFill)
            }
            canvas.drawRect(KK_MARGIN_LEFT, cursorY, KK_MARGIN_RIGHT, cursorY + rowH, paintBorderThin)

            var x = KK_MARGIN_LEFT
            canvas.drawText("${idx + 1}", x + cNoW / 2f, cursorY + 13f, paintBodyCenter)
            x += cNoW
            canvas.drawLine(x, cursorY, x, cursorY + rowH, paintBorderThin)

            canvas.drawText(tx.tanggalText, x + cTglW / 2f, cursorY + 13f, paintBodyCenter)
            x += cTglW
            canvas.drawLine(x, cursorY, x, cursorY + rowH, paintBorderThin)

            ketLines.forEachIndexed { lIdx, line ->
                canvas.drawText(line, x + 4f, cursorY + 13f + (lIdx * 11f), paintBody)
            }
            x += cKetW
            canvas.drawLine(x, cursorY, x, cursorY + rowH, paintBorderThin)

            canvas.drawText("${tx.jumlahMinggu} mgg", x + cMggW / 2f, cursorY + 13f, paintBodyCenter)
            x += cMggW
            canvas.drawLine(x, cursorY, x, cursorY + rowH, paintBorderThin)

            petLines.forEachIndexed { lIdx, line ->
                canvas.drawText(line, x + 4f, cursorY + 13f + (lIdx * 11f), paintBody)
            }
            x += cPetugasW
            canvas.drawLine(x, cursorY, x, cursorY + rowH, paintBorderThin)

            canvas.drawText(formatRupiah(tx.jumlahSetor), KK_MARGIN_RIGHT - 4f, cursorY + 13f, paintBodyBoldRight)
            cursorY += rowH
        }
    }

    ensureSpace(30f)
    val totalH = 22f
    canvas.drawRect(KK_MARGIN_LEFT, cursorY, KK_MARGIN_RIGHT, cursorY + totalH, paintSummaryFill)
    canvas.drawRect(KK_MARGIN_LEFT, cursorY, KK_MARGIN_RIGHT, cursorY + totalH, paintBorderBox)
    val nomStart = KK_MARGIN_RIGHT - cNomW
    canvas.drawText("TOTAL IURAN MASUK (${row.jumlahTransaksi}x SETOR)", KK_MARGIN_LEFT + 8f, cursorY + 14.5f, paintBodyBold)
    canvas.drawLine(nomStart, cursorY, nomStart, cursorY + totalH, paintBorderBox)
    canvas.drawText(formatRupiah(row.totalIuran), KK_MARGIN_RIGHT - 4f, cursorY + 14.5f, paintBodyBoldRight)
    cursorY += totalH + 8f

    canvas.drawText("Terbilang: # ${terbilangRupiah(row.totalIuran)} #", KK_MARGIN_LEFT, cursorY + 8f, paintBodyBold)
    cursorY += 28f

    ensureSpace(78f)
    val signCenter = Paint(paintBody).apply { textAlign = Paint.Align.CENTER }
    val signBoldCenter = Paint(paintBodyBold).apply { textAlign = Paint.Align.CENTER }
    val sigX = KK_MARGIN_RIGHT - 110f
    canvas.drawText("Ciloa, ${formatTanggalCetakLpj(generatedAtMillis)}", sigX, cursorY, signCenter)
    cursorY += 12f
    canvas.drawText("Sekretaris Pembangunan,", sigX, cursorY, signBoldCenter)
    cursorY += 36f
    val sekName = profile.namaSekretaris.ifBlank { "_______________________" }
    canvas.drawText("( ${sekName.uppercase()} )", sigX, cursorY, signBoldCenter)

    drawFooter()
    pdf.finishPage(currentPage)
    return pdf
}

fun writeIuranKkReportPdfToStream(report: SekretarisIuranKkReport, outputStream: OutputStream) {
    val pdf = buildIuranKkReportPdfDocument(report)
    try {
        pdf.writeTo(outputStream)
    } finally {
        pdf.close()
    }
}

fun exportIuranKkReportPdfToCache(context: Context, report: SekretarisIuranKkReport): File {
    val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
    val outFile = File(exportDir, report.suggestedFileName)
    FileOutputStream(outFile).use { stream ->
        writeIuranKkReportPdfToStream(report, stream)
    }
    return outFile
}

fun printIuranKkReportDocument(context: Context, report: SekretarisIuranKkReport) {
    printKkPdfWithJob(context, report.suggestedFileName) { out ->
        writeIuranKkReportPdfToStream(report, out)
    }
}

fun writeSingleKkIuranPdfToStream(
    row: KkIuranSummaryRow,
    periodLabel: String,
    profile: BkuReportProfile,
    outputStream: OutputStream
) {
    val pdf = buildSingleKkIuranPdfDocument(row = row, periodLabel = periodLabel, profile = profile)
    try {
        pdf.writeTo(outputStream)
    } finally {
        pdf.close()
    }
}

fun exportSingleKkIuranPdfToCache(
    context: Context,
    row: KkIuranSummaryRow,
    periodLabel: String,
    profile: BkuReportProfile
): File {
    val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
    val outFile = File(exportDir, row.suggestedFileName)
    FileOutputStream(outFile).use { stream ->
        writeSingleKkIuranPdfToStream(row, periodLabel, profile, stream)
    }
    return outFile
}

fun printSingleKkIuranDocument(
    context: Context,
    row: KkIuranSummaryRow,
    periodLabel: String,
    profile: BkuReportProfile
) {
    printKkPdfWithJob(context, row.suggestedFileName) { out ->
        writeSingleKkIuranPdfToStream(row, periodLabel, profile, out)
    }
}

private fun printKkPdfWithJob(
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
