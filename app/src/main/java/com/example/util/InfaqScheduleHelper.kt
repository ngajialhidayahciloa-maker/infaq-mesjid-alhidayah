package com.example.util

const val WEEKLY_INFAQ_RATE: Long = 20_000L

data class WeekPeriod(
    val tahun: Int,
    val bulan: Int,
    val mingguKe: Int
) {
    fun nextWeek(): WeekPeriod {
        return if (mingguKe < 4) {
            WeekPeriod(tahun = tahun, bulan = bulan, mingguKe = mingguKe + 1)
        } else {
            if (bulan >= 12) {
                WeekPeriod(tahun = tahun + 1, bulan = 1, mingguKe = 1)
            } else {
                WeekPeriod(tahun = tahun, bulan = bulan + 1, mingguKe = 1)
            }
        }
    }

    fun shortLabel(): String = "Minggu $mingguKe ${monthName(bulan).take(3)} $tahun"
    fun fullLabel(): String = "Minggu ke-$mingguKe ${monthName(bulan)} $tahun"
}

enum class InfaqDurationPreset(
    val label: String,
    val weeks: Int
) {
    ONE_WEEK("1 Minggu", 1),
    ONE_MONTH("1 Bulan (4 Mgg)", 4),
    TWO_MONTHS("2 Bulan (8 Mgg)", 8),
    THREE_MONTHS("3 Bulan (12 Mgg)", 12),
    ONE_YEAR("1 Tahun (48 Mgg)", 48);

    val totalAmount: Long
        get() = weeks * WEEKLY_INFAQ_RATE
}

fun computeCoveredWeeks(
    startYear: Int,
    startMonth: Int,
    startWeek: Int,
    weekCount: Int
): List<WeekPeriod> {
    if (weekCount <= 0) return emptyList()
    val result = ArrayList<WeekPeriod>(weekCount)
    var current = WeekPeriod(tahun = startYear, bulan = startMonth, mingguKe = startWeek)
    repeat(weekCount) {
        result.add(current)
        current = current.nextWeek()
    }
    return result
}

fun formatCoveredPeriodSummary(covered: List<WeekPeriod>): String {
    if (covered.isEmpty()) return ""
    if (covered.size == 1) return covered.first().fullLabel()
    val first = covered.first()
    val last = covered.last()
    return if (first.tahun == last.tahun && first.bulan == last.bulan) {
        "Minggu ${first.mingguKe}–${last.mingguKe} ${monthName(first.bulan)} ${first.tahun} (${covered.size} minggu)"
    } else {
        "${first.shortLabel()} s/d ${last.shortLabel()} (${covered.size} minggu)"
    }
}
