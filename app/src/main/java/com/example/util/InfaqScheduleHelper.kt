package com.example.util

import com.example.data.local.InfaqWeekSlotEntity
import com.example.data.local.KkEntity
import com.example.data.remote.OFFICER_1_ID
import com.example.data.remote.OFFICER_2_ID
import com.example.data.remote.normalizeOfficerId
import java.util.Calendar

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

enum class KkOfficerFilter {
    ALL,
    OFFICER_1,
    OFFICER_2
}

enum class KkBillingFilter {
    ALL,
    DUE_CURRENT_WEEK,
    PAID_CURRENT_WEEK
}

fun currentWeekPeriod(calendar: Calendar = Calendar.getInstance()): WeekPeriod {
    val year = calendar.get(Calendar.YEAR)
    val month = calendar.get(Calendar.MONTH) + 1
    val dayOfMonth = calendar.get(Calendar.DAY_OF_MONTH)
    val week = ((dayOfMonth - 1) / 7 + 1).coerceIn(1, 4)
    return WeekPeriod(tahun = year, bulan = month, mingguKe = week)
}

fun buildPaidPeriodsByKkId(
    paidWeekSlots: List<InfaqWeekSlotEntity>
): Map<String, Set<WeekPeriod>> {
    if (paidWeekSlots.isEmpty()) return emptyMap()
    val grouped = HashMap<String, MutableSet<WeekPeriod>>()
    for (slot in paidWeekSlots) {
        grouped.getOrPut(slot.kkId) { HashSet() }
            .add(WeekPeriod(tahun = slot.tahun, bulan = slot.bulan, mingguKe = slot.mingguKe))
    }
    return grouped
}

fun isKkPaidForWeek(
    kkId: String,
    paidPeriodsByKkId: Map<String, Set<WeekPeriod>>,
    targetWeek: WeekPeriod
): Boolean {
    return targetWeek in (paidPeriodsByKkId[kkId] ?: emptySet())
}

fun filterKkList(
    kkList: List<KkEntity>,
    paidPeriodsByKkId: Map<String, Set<WeekPeriod>>,
    currentWeek: WeekPeriod,
    officerFilter: KkOfficerFilter = KkOfficerFilter.ALL,
    billingFilter: KkBillingFilter = KkBillingFilter.ALL,
    searchQuery: String = ""
): List<KkEntity> {
    val q = searchQuery.trim()
    return kkList.filter { kk ->
        val officerId = normalizeOfficerId(kk.petugasId)
        val matchesOfficer = when (officerFilter) {
            KkOfficerFilter.ALL -> true
            KkOfficerFilter.OFFICER_1 -> officerId == OFFICER_1_ID
            KkOfficerFilter.OFFICER_2 -> officerId == OFFICER_2_ID
        }
        if (!matchesOfficer) return@filter false

        val isPaid = isKkPaidForWeek(kk.id, paidPeriodsByKkId, currentWeek)
        val matchesBilling = when (billingFilter) {
            KkBillingFilter.ALL -> true
            KkBillingFilter.DUE_CURRENT_WEEK -> !isPaid
            KkBillingFilter.PAID_CURRENT_WEEK -> isPaid
        }
        if (!matchesBilling) return@filter false

        if (q.isEmpty()) {
            true
        } else {
            kk.namaKk.contains(q, ignoreCase = true) || kk.rt.contains(q, ignoreCase = true)
        }
    }
}

data class InfaqCoveragePlan(
    val weekCount: Int,
    val surplusAmount: Long,
    val isPartialBelowWeeklyRate: Boolean
)

fun calculateInfaqCoveragePlan(jumlahSetor: Long): InfaqCoveragePlan {
    if (jumlahSetor <= 0L) {
        return InfaqCoveragePlan(weekCount = 0, surplusAmount = 0L, isPartialBelowWeeklyRate = false)
    }
    if (jumlahSetor < WEEKLY_INFAQ_RATE) {
        return InfaqCoveragePlan(
            weekCount = 1,
            surplusAmount = 0L,
            isPartialBelowWeeklyRate = true
        )
    }
    val rawWeeks = (jumlahSetor / WEEKLY_INFAQ_RATE).coerceIn(1L, 260L).toInt()
    val coveredBase = rawWeeks.toLong() * WEEKLY_INFAQ_RATE
    val surplus = (jumlahSetor - coveredBase).coerceAtLeast(0L)
    return InfaqCoveragePlan(
        weekCount = rawWeeks,
        surplusAmount = surplus,
        isPartialBelowWeeklyRate = false
    )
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

fun formatInfaqPeriodSummary(covered: List<WeekPeriod>, jumlahSetor: Long): String {
    val base = formatCoveredPeriodSummary(covered)
    if (base.isEmpty() || jumlahSetor <= 0L) return base
    val plan = calculateInfaqCoveragePlan(jumlahSetor)
    return when {
        plan.isPartialBelowWeeklyRate -> "$base (setor ${formatRupiah(jumlahSetor)})"
        plan.surplusAmount > 0L -> "$base (+ lebihan ${formatRupiah(plan.surplusAmount)})"
        else -> base
    }
}
