package com.example.util

import androidx.compose.ui.geometry.Offset
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val indonesianLocale: Locale = Locale.Builder()
    .setLanguage("id")
    .setRegion("ID")
    .build()

val INDONESIAN_MONTHS = listOf(
    "Januari",
    "Februari",
    "Maret",
    "April",
    "Mei",
    "Juni",
    "Juli",
    "Agustus",
    "September",
    "Oktober",
    "November",
    "Desember"
)

fun formatRupiah(amount: Long): String {
    val formatter = NumberFormat.getNumberInstance(indonesianLocale)
    return "Rp ${formatter.format(amount)}"
}

fun formatTanggalOtomatis(millis: Long): String {
    val sdf = SimpleDateFormat("EEEE, dd MMM yyyy • HH:mm", indonesianLocale)
    return sdf.format(Date(millis))
}

fun formatTanggalSingkat(millis: Long): String {
    val sdf = SimpleDateFormat("dd MMM yyyy, HH:mm", indonesianLocale)
    return sdf.format(Date(millis))
}

fun monthName(month1Based: Int): String {
    return INDONESIAN_MONTHS.getOrElse(month1Based - 1) { "Januari" }
}

/**
 * Serializes normalized signature strokes ([0f..1f] coordinates) into a compact string.
 * Format: "x1,y1;x2,y2|x3,y3;x4,y4"
 */
fun encodeSignatureStrokes(strokes: List<List<Offset>>): String {
    return strokes
        .filter { it.isNotEmpty() }
        .joinToString("|") { stroke ->
            stroke.joinToString(";") { point ->
                val x = point.x.coerceIn(0f, 1f)
                val y = point.y.coerceIn(0f, 1f)
                "${"%.4f".format(Locale.US, x)},${"%.4f".format(Locale.US, y)}"
            }
        }
}

fun decodeSignatureStrokes(encoded: String): List<List<Offset>> {
    if (encoded.isBlank()) return emptyList()
    return encoded.split("|").mapNotNull { strokeStr ->
        val points = strokeStr.split(";").mapNotNull { ptStr ->
            val parts = ptStr.split(",")
            if (parts.size == 2) {
                val x = parts[0].toFloatOrNull()
                val y = parts[1].toFloatOrNull()
                if (x != null && y != null) Offset(x, y) else null
            } else {
                null
            }
        }
        points.takeIf { it.isNotEmpty() }
    }
}
