package com.ashstride.app.domain

import java.time.LocalDate
import java.time.YearMonth

/** One day as a star of its own: which star the streak had that evening, how full its ring got and what became of it. */
data class SkyDay(
    val date: LocalDate,
    val state: StarState,
    /** The star the streak had at the end of the day; 0 while there was none. */
    val star: Int,
    /** The streak at the end of the day. */
    val streak: Int,
    val steps: Int,
    val km: Double,
    val goal: Int,
    /** No Mender was needed in the run up to this day, far enough for the flawless form of the star. */
    val pure: Boolean,
    /** Half as much again as the goal, or more. */
    val great: Boolean,
) {
    val fraction: Float get() = if (goal <= 0) 0f else (steps / goal.toFloat()).coerceIn(0f, 1f)
}

object SkyDays {
    fun all(ledger: List<LedgerDay>, today: LocalDate): Map<LocalDate, SkyDay> {
        var before = 0
        var yesterday: LocalDate? = null
        return StreakEngine.timeline(ledger).associate { s ->
            val d = s.day
            val state = StarChart.stateOf(d, d.date, today)
            // Today still belongs to the run of yesterday until it is over.
            val total = if (state == StarState.PENDING && yesterday == d.date.minusDays(1)) before else s.total
            before = s.total
            yesterday = d.date
            val star = FlameEngine.autoStar(total)
            d.date to SkyDay(
                d.date, state, star, total, d.steps, d.distanceKm, d.goal,
                pure = s.total > 0 && s.pure >= FlameEngine.pureUnlockDay(star),
                great = d.met && d.steps >= d.goal * 3 / 2,
            )
        }
    }

    /** The day [date], also when nothing is stored for it. */
    fun of(date: LocalDate, all: Map<LocalDate, SkyDay>, today: LocalDate, goal: Int): SkyDay =
        all[date] ?: SkyDay(date, if (date.isAfter(today)) StarState.FUTURE else if (date == today) StarState.PENDING else StarState.NO_DATA, 0, 0, 0, 0.0, goal, pure = false, great = false)

    /** Steps in each of the twenty-four hours of [date], or null when nothing finer than the day is stored for it. */
    fun hours(date: LocalDate, samples: List<StepSample>, zone: java.time.ZoneId): List<Int>? {
        val from = date.atStartOfDay(zone).toInstant().toEpochMilli()
        val to = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val own = samples.filter { it.epochMs in from until to && it.steps > 0 }
        if (own.isEmpty()) return null
        val out = IntArray(24)
        for (s in own) out[java.time.Instant.ofEpochMilli(s.epochMs).atZone(zone).hour] += s.steps
        return out.toList()
    }

    /** The month as the person looking at it says it in one line. */
    fun line(month: YearMonth, all: Map<LocalDate, SkyDay>): String {
        val days = (1..month.lengthOfMonth()).mapNotNull { all[month.atDay(it)] }
        if (days.isEmpty()) return "No days stored"
        val kept = days.count { it.state == StarState.MET || it.state == StarState.MENDED }
        return "${Words.count(kept, "goal")} met · " + String.format(java.util.Locale.US, "%.0f km", days.sumOf { it.km })
    }
}
