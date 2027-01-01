package com.ashstride.app.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

/** One month of the year as the recap tells it. */
data class RecapMonth(val month: Int, val days: Int, val daysCounted: Int, val steps: Long, /** Every day of the calendar month was kept. */ val full: Boolean) {
    /** Share of the days that counted for the streak: how brightly its animal shines. */
    val light: Float get() = if (days == 0) 0f else daysCounted / days.toFloat()
}

/** Everything the story of a year is told from. */
data class YearRecap(
    val year: Int,
    val days: Int,
    val steps: Long,
    val km: Double,
    val goalsMet: Int,
    val months: List<RecapMonth>,
    val best: LedgerDay,
    /** The weekday with the highest average, or null with less than two weeks of days. */
    val bestWeekday: DayOfWeek?,
    val bestWeekdaySteps: Int,
    /** Numbers of the places on the road that were reached in this year. */
    val places: List<Int>,
    /** The furthest place reached by the end of the year. */
    val farthest: Int,
    val longestStreak: Int,
    /** The streak at the end of the year, and the star it had. */
    val endStreak: Int,
    val star: Int,
) {
    /** The months of which not one day is missing. */
    val full: List<Int> get() = months.filter { it.full }.map { it.month }
    val average: Int get() = if (days == 0) 0 else (steps / days).toInt()
}

object YearRecapEngine {
    /** Fewer days than this are not a story yet. */
    const val LEAST_DAYS = 7
    const val EARTH_KM = 40_075.0

    fun of(year: Int, ledger: List<LedgerDay>, waypointKm: List<Double>, today: LocalDate): YearRecap? {
        val upTo = ledger.filter { it.date.year <= year && !it.date.isAfter(today) }.sortedBy { it.date }
        val days = upTo.filter { it.date.year == year }
        if (days.size < LEAST_DAYS) return null
        val months = (1..12).map { m ->
            val own = days.filter { it.date.monthValue == m }
            RecapMonth(m, own.size, own.count { it.counts }, own.sumOf { it.steps.toLong() }, own.count { it.counts } >= YearMonth.of(year, m).lengthOfMonth())
        }
        val weekday = if (days.size < 14) null else days.groupBy { it.date.dayOfWeek }.mapValues { (_, l) -> l.map { it.steps }.average() }.maxByOrNull { it.value }
        val before = upTo.filter { it.date.year < year }.sumOf { it.distanceKm }
        val after = before + days.sumOf { it.distanceKm }
        val states = StreakEngine.timeline(upTo).filter { it.day.date.year == year }
        // Today is not over: while it is still below its goal the streak stands where yesterday left it. A year that is over is over.
        val end = if (today.year == year) StreakEngine.summary(upTo, today).total
        else states.lastOrNull()?.takeIf { it.day.date == LocalDate.of(year, 12, 31) }?.total ?: 0
        return YearRecap(
            year = year,
            days = days.size,
            steps = days.sumOf { it.steps.toLong() },
            km = after - before,
            goalsMet = days.count { it.met },
            months = months,
            best = days.maxBy { it.steps },
            bestWeekday = weekday?.key,
            bestWeekdaySteps = weekday?.value?.toInt() ?: 0,
            places = waypointKm.indices.filter { waypointKm[it] <= after && (waypointKm[it] > before || before == 0.0 && waypointKm[it] == 0.0) },
            farthest = waypointKm.indices.lastOrNull { waypointKm[it] <= after } ?: 0,
            longestStreak = maxOf(end, states.maxOfOrNull { it.total } ?: 0),
            endStreak = end,
            star = FlameEngine.autoStar(end),
        )
    }

    /** What a distance is like, in words anybody can picture. */
    fun compare(km: Double): String {
        val round = km / EARTH_KM * 100
        return when {
            km < 42.2 -> "Every road starts like this."
            km < 84.4 -> "The length of a marathon."
            km < 400 -> "${(km / 42.195).toInt()} marathons, one after another."
            else -> "${if (round < 10) String.format(java.util.Locale.US, "%.1f", round) else round.toInt().toString()}% of the way round the Earth."
        }
    }
}
