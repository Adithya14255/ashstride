package com.ashstride.app.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.TemporalAdjusters

data class MonthTotal(val month: YearMonth, val steps: Long, val km: Double, val daysMet: Int, val days: Int)

/** Seven days in a row that make a record, whichever weekday they begin on. */
data class WeekTotal(val start: LocalDate, val steps: Long) {
    val end: LocalDate get() = start.plusDays(6)
}

data class StatsSummary(
    val days: Int,
    val totalSteps: Long,
    val totalKm: Double,
    /** Average over completed days (today is excluded because it is still in progress). */
    val averageSteps: Int,
    val daysMet: Int,
    /** Index 0 = Monday ... 6 = Sunday; average steps over completed days. */
    val dayOfWeekAverage: List<Int>,
    /** Last N months ending with the current month, oldest first (months with no data are zero). */
    val monthly: List<MonthTotal>,
    val bestDay: LedgerDay?,
    /** The best seven days in a row: no way of cutting the calendar into weeks can hold more. */
    val bestWeek: WeekTotal?,
    val bestMonth: MonthTotal?,
    val longestDay: LedgerDay?,
)

object StatsEngine {
    /**
     * The seven days in a row with the most steps. A day with nothing stored counts as none walked. This is the one place where a
     * "best week" is worked out: the vigils have weeks of their own, which have changed and may change again, and a record must not
     * depend on where such a week happens to be cut.
     */
    fun bestSevenDays(days: List<LedgerDay>): WeekTotal? {
        val sorted = days.sortedBy { it.date }
        if (sorted.isEmpty()) return null
        var best = WeekTotal(sorted.first().date, -1)
        var sum = 0L
        var from = 0
        for (d in sorted) {
            sum += d.steps
            while (sorted[from].date.isBefore(d.date.minusDays(6))) sum -= sorted[from++].steps
            if (sum > best.steps) best = WeekTotal(maxOf(d.date.minusDays(6), sorted.first().date), sum)
        }
        return best
    }

    fun summarize(days: List<LedgerDay>, today: LocalDate, monthsShown: Int = 12): StatsSummary {
        val past = days.filter { !it.date.isAfter(today) }
        val completed = past.filter { it.date.isBefore(today) }

        val dowSum = LongArray(7)
        val dowCount = IntArray(7)
        for (d in completed) {
            val i = d.date.dayOfWeek.value - 1
            dowSum[i] += d.steps.toLong()
            dowCount[i] += 1
        }
        val dowAvg = List(7) { i -> if (dowCount[i] == 0) 0 else (dowSum[i] / dowCount[i]).toInt() }

        val byMonth = past.groupBy { YearMonth.from(it.date) }
        fun totalOf(ym: YearMonth): MonthTotal {
            val rows = byMonth[ym].orEmpty()
            return MonthTotal(
                month = ym,
                steps = rows.sumOf { it.steps.toLong() },
                km = rows.sumOf { it.distanceKm },
                daysMet = rows.count { it.met },
                days = rows.size,
            )
        }
        val current = YearMonth.from(today)
        val monthly = (monthsShown - 1 downTo 0).map { totalOf(current.minusMonths(it.toLong())) }
        val bestMonth = byMonth.keys.map { totalOf(it) }.maxByOrNull { it.steps }

        val bestWeek = bestSevenDays(past)

        val avg = if (completed.isEmpty()) 0 else (completed.sumOf { it.steps.toLong() } / completed.size).toInt()
        return StatsSummary(
            days = past.size,
            totalSteps = past.sumOf { it.steps.toLong() },
            totalKm = past.sumOf { it.distanceKm },
            averageSteps = avg,
            daysMet = past.count { it.met },
            dayOfWeekAverage = dowAvg,
            monthly = monthly,
            bestDay = past.maxByOrNull { it.steps },
            bestWeek = bestWeek,
            bestMonth = bestMonth,
            longestDay = past.maxByOrNull { it.distanceKm },
        )
    }
}

object CalendarGrid {
    /** Monday-first weeks for [month]; days outside the month are null. */
    fun weeks(month: YearMonth): List<List<LocalDate?>> {
        val cells = ArrayList<LocalDate?>()
        repeat(month.atDay(1).dayOfWeek.value - 1) { cells.add(null) }
        for (d in 1..month.lengthOfMonth()) cells.add(month.atDay(d))
        while (cells.size % 7 != 0) cells.add(null)
        return cells.chunked(7)
    }
}
