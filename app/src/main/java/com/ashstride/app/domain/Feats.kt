package com.ashstride.app.domain

import java.time.LocalDate

/** The time a feat has to be done in: it begins again with every new one. */
enum class FeatSpan(val label: String, val now: String) {
    DAY("Day", "Today"), WEEK("Week", "This week"), MONTH("Month", "This month"), YEAR("Year", "This year");

    /** The first and the last day of the one that [day] lies in. Weeks run from Monday to Sunday. */
    fun around(day: LocalDate): ClosedRange<LocalDate> = when (this) {
        DAY -> day..day
        WEEK -> day.minusDays(day.dayOfWeek.value - 1L).let { it..it.plusDays(6) }
        MONTH -> day.withDayOfMonth(1)..day.withDayOfMonth(day.lengthOfMonth())
        YEAR -> day.withDayOfYear(1)..day.withDayOfYear(day.lengthOfYear())
    }
}

enum class FeatUnit { STEPS, KM, DAYS, MONTHS }

/** The ladders of great feats: how much of something in how long a time. */
enum class FeatLadder(val label: String, val span: FeatSpan, val unit: FeatUnit) {
    DAY_STEPS("Steps in one day", FeatSpan.DAY, FeatUnit.STEPS),
    DAY_DISTANCE("Distance in one day", FeatSpan.DAY, FeatUnit.KM),
    WEEK_STEPS("Steps in 7 days", FeatSpan.WEEK, FeatUnit.STEPS),
    WEEK_DISTANCE("Distance in 7 days", FeatSpan.WEEK, FeatUnit.KM),
    MONTH_STEPS("Steps in one month", FeatSpan.MONTH, FeatUnit.STEPS),
    MONTH_DISTANCE("Distance in one month", FeatSpan.MONTH, FeatUnit.KM),
    YEAR_STEPS("Steps in one year", FeatSpan.YEAR, FeatUnit.STEPS),
    YEAR_DISTANCE("Distance in one year", FeatSpan.YEAR, FeatUnit.KM),
    YEAR_DAYS("Days kept in one year", FeatSpan.YEAR, FeatUnit.DAYS),
    YEAR_MONTHS("Fully lit months in one year", FeatSpan.YEAR, FeatUnit.MONTHS),
}

/** One rung of a ladder. [threshold] is counted in the unit of the ladder. */
data class FeatDef(
    val id: String,
    val ladder: FeatLadder,
    /** 0 = lowest rung of its ladder. */
    val rung: Int,
    val threshold: Double,
    val title: String,
    /** Short text on the badge: "30k", "24km". */
    val glyph: String,
    val rim: BadgeRim,
    /** Honor the first time this rung is reached. Repeats pay less (see [HonorRules.repeatHonor]). */
    val honor: Int,
) {
    /** "30,000 steps in one day", "24.1 km in one day", "120,000 steps in 7 days", "300 days kept in one year". */
    val description: String
        get() {
            val time = when (ladder.span) { FeatSpan.DAY -> "one day"; FeatSpan.WEEK -> "7 days"; FeatSpan.MONTH -> "one month"; FeatSpan.YEAR -> "one year" }
            return amount(threshold) + " in " + time
        }

    /** "You walked 30,000 steps in one day." */
    val done: String
        get() = when (ladder.unit) {
            FeatUnit.STEPS, FeatUnit.KM -> "You walked $description."
            FeatUnit.DAYS -> "You kept your goal on ${threshold.toInt()} days of one year."
            FeatUnit.MONTHS -> "You kept every day of ${if (threshold.toInt() == 1) "a whole month" else "${threshold.toInt()} months in one year"}."
        }

    /** "120,000 steps", "24.1 km", "300 days kept", "3 fully lit months". */
    fun amount(v: Double): String = when (ladder.unit) {
        FeatUnit.STEPS -> String.format(java.util.Locale.US, "%,d steps", v.toLong())
        FeatUnit.KM -> kmText(v) + " km"
        FeatUnit.DAYS -> "${v.toInt()} days kept"
        FeatUnit.MONTHS -> if (v.toInt() == 1) "1 fully lit month" else "${v.toInt()} fully lit months"
    }

    private fun kmText(v: Double): String = if (v == Math.floor(v)) String.format(java.util.Locale.US, "%,d", v.toInt()) else String.format(java.util.Locale.US, "%.1f", v)
}

/** A rung that has been reached at least once. [times] counts every day (or week) that reached it. */
data class FeatRecord(
    val def: FeatDef,
    val firstDate: LocalDate,
    val times: Int,
    /** Honor this rung has paid so far, first time plus diminishing repeats. */
    val honorEarned: Int,
)

data class FeatSummary(
    val records: List<FeatRecord>,
    val honorEarned: Int,
    /** The most there has been on each ladder, over the whole ledger. */
    val bests: Map<FeatLadder, Double>,
) {
    fun best(ladder: FeatLadder): Double = bests[ladder] ?: 0.0

    fun has(id: String): Boolean = records.any { it.def.id == id }

    companion object {
        val EMPTY = FeatSummary(emptyList(), 0, emptyMap())
    }
}

/**
 * Great feats: ledger-derived like badges, so they are recomputed (never counted) and survive imports, mends and
 * restores. Every feat is also put on record (badge_unlock) the first time, and stays earned from then on. Each rung gives
 * a badge the first time and honor every time it is reached. Honor for repeats halves each time but never drops below a guaranteed floor (one fifth of the first-time value).
 *
 * Only the highest rung reached in one day, week, month or year pays a repeat, so one 50,000-step day does not pay four rungs again; a lower
 * rung that has never been reached before is still unlocked (and paid once) by that day.
 */
object FeatEngine {
    private const val KM_15_MILES = 24.14
    private const val KM_MARATHON = 42.195

    private val RIMS = listOf(BadgeRim.BRONZE, BadgeRim.SILVER, BadgeRim.GOLD, BadgeRim.PRISMATIC)
    private val HONOR = listOf(10, 25, 60, 150)
    /** The same walk already pays on the ladder of steps, so its kilometres pay half. */
    private val HALF = listOf(5, 12, 30, 75)

    val DEFS: List<FeatDef> = listOf(
        FeatDef("feat_day_steps_20000", FeatLadder.DAY_STEPS, 0, 20_000.0, "Long Day", "20k", BadgeRim.BRONZE, 10),
        FeatDef("feat_day_steps_30000", FeatLadder.DAY_STEPS, 1, 30_000.0, "Tireless", "30k", BadgeRim.SILVER, 25),
        FeatDef("feat_day_steps_40000", FeatLadder.DAY_STEPS, 2, 40_000.0, "Iron Legs", "40k", BadgeRim.GOLD, 60),
        FeatDef("feat_day_steps_50000", FeatLadder.DAY_STEPS, 3, 50_000.0, "Legend of the Road", "50k", BadgeRim.PRISMATIC, 150),

        FeatDef("feat_day_km_15", FeatLadder.DAY_DISTANCE, 0, 15.0, "Long Walk", "15km", BadgeRim.BRONZE, 10),
        FeatDef("feat_day_km_24", FeatLadder.DAY_DISTANCE, 1, KM_15_MILES, "Cross-Country", "24km", BadgeRim.SILVER, 25),
        FeatDef("feat_day_km_35", FeatLadder.DAY_DISTANCE, 2, 35.0, "Long Haul", "35km", BadgeRim.GOLD, 60),
        FeatDef("feat_day_km_42", FeatLadder.DAY_DISTANCE, 3, KM_MARATHON, "The Marathon", "42km", BadgeRim.PRISMATIC, 150),

        FeatDef("feat_week_steps_100000", FeatLadder.WEEK_STEPS, 0, 100_000.0, "Big Week", "100k", BadgeRim.BRONZE, 10),
        FeatDef("feat_week_steps_120000", FeatLadder.WEEK_STEPS, 1, 120_000.0, "Strong Week", "120k", BadgeRim.SILVER, 25),
        FeatDef("feat_week_steps_140000", FeatLadder.WEEK_STEPS, 2, 140_000.0, "Iron Week", "140k", BadgeRim.GOLD, 60),
        FeatDef("feat_week_steps_170000", FeatLadder.WEEK_STEPS, 3, 170_000.0, "Epic Week", "170k", BadgeRim.PRISMATIC, 150),
    ) +
        ladder(FeatLadder.WEEK_DISTANCE, "feat_week_km_", listOf(70, 85, 100, 125), listOf("Long Week", "Far Week", "Hundred Kilometres", "Beyond the Map"), HALF) { "${it}km" } +
        ladder(FeatLadder.MONTH_STEPS, "feat_month_steps_", listOf(250_000, 300_000, 400_000, 500_000), listOf("Big Month", "Strong Month", "Iron Month", "Half a Million")) { "${it / 1000}k" } +
        ladder(FeatLadder.MONTH_DISTANCE, "feat_month_km_", listOf(180, 220, 290, 360), listOf("Long Month", "Far Month", "Month of Roads", "Across the Country"), HALF) { "${it}km" } +
        ladder(FeatLadder.YEAR_STEPS, "feat_year_steps_", listOf(2_000_000, 3_000_000, 4_000_000, 5_000_000), listOf("Big Year", "Strong Year", "Iron Year", "Epic Year")) { "${it / 1_000_000}M" } +
        ladder(FeatLadder.YEAR_DISTANCE, "feat_year_km_", listOf(1_500, 2_200, 2_900, 3_600), listOf("Long Year", "Far Year", "Year of Roads", "Coast to Coast"), HALF) { "${it}km" } +
        ladder(FeatLadder.YEAR_DAYS, "feat_year_days_", listOf(100, 200, 300, 365), listOf("A Hundred Days", "Two Hundred Days", "Three Hundred Days", "Every Single Day")) { "${it}d" } +
        ladder(FeatLadder.YEAR_MONTHS, "feat_year_months_", listOf(1, 3, 6, 12), listOf("First Full Month", "Three Full Months", "Half the Year", "All Twelve")) { "$it/12" }

    private fun ladder(ladder: FeatLadder, id: String, at: List<Int>, titles: List<String>, honor: List<Int> = HONOR, glyph: (Int) -> String): List<FeatDef> =
        at.mapIndexed { i, v -> FeatDef(id + v, ladder, i, v.toDouble(), titles[i], glyph(v), RIMS[i], honor[i]) }

    fun rungs(ladder: FeatLadder): List<FeatDef> = DEFS.filter { it.ladder == ladder }.sortedBy { it.rung }

    /**
     * The feats of the ledger plus the ones already on record ([kept]: feat id to the date it was earned). A feat that was
     * earned once stays earned, whatever a later sync says about that day.
     */
    fun evaluate(days: List<LedgerDay>, kept: Map<String, LocalDate>): FeatSummary {
        val s = evaluate(days)
        val lost = DEFS.filter { it.id in kept && !s.has(it.id) }.map { FeatRecord(it, kept.getValue(it.id), 1, it.honor) }
        if (lost.isEmpty()) return s
        return s.copy(
            records = (s.records + lost).sortedWith(compareBy<FeatRecord>({ it.firstDate }, { it.def.id })),
            honorEarned = s.honorEarned + lost.sumOf { it.honorEarned },
        )
    }

    /**
     * Dates for feats the app has celebrated ([shown]) but can no longer find in the ledger or on record. The day itself is
     * not known any more, so each gets the best day (or week) of its ladder.
     */
    fun recover(days: List<LedgerDay>, shown: Set<String>, kept: Set<String>): Map<String, LocalDate> {
        val sorted = days.sortedBy { it.date }
        val s = evaluate(sorted)
        val out = LinkedHashMap<String, LocalDate>()
        for (def in DEFS) {
            if (def.id !in shown || def.id in kept || s.has(def.id)) continue
            val best = seen(def.ladder, sorted).maxByOrNull { it.value }?.date
            if (best != null) out[def.id] = best
        }
        return out
    }

    fun isFeat(id: String): Boolean = DEFS.any { it.id == id }

    /** One time a ladder can be climbed in: [value] is how far it went, and [on] says on which day it reached a height. */
    private class Try(val date: LocalDate, val value: Double, val on: (Double) -> LocalDate = { date })

    fun evaluate(days: List<LedgerDay>): FeatSummary {
        val sorted = days.sortedBy { it.date }
        val records = ArrayList<FeatRecord>()
        val bests = LinkedHashMap<FeatLadder, Double>()
        var honor = 0
        for (l in FeatLadder.values()) {
            val tries = seen(l, sorted)
            honor += walk(l, tries, records)
            bests[l] = tries.maxOfOrNull { it.value } ?: 0.0
        }
        return FeatSummary(records.sortedWith(compareBy<FeatRecord>({ it.firstDate }, { it.def.id })), honor, bests)
    }

    private fun seen(ladder: FeatLadder, sorted: List<LedgerDay>): List<Try> = when (ladder) {
        FeatLadder.DAY_STEPS -> sorted.map { Try(it.date, it.steps.toDouble()) }
        FeatLadder.DAY_DISTANCE -> sorted.map { Try(it.date, it.distanceKm) }
        FeatLadder.WEEK_STEPS -> weekStepObservations(sorted).map { Try(it.first, it.second) }
        FeatLadder.WEEK_DISTANCE -> sums(sorted, { ChallengeGenerator.statWeekStartFor(it) }) { it.distanceKm }.let { weeks -> weeks + listOfNotNull(bestSevenKm(sorted)?.takeIf { b -> weeks.none { it.value >= b.value } }) }
        FeatLadder.MONTH_STEPS -> sums(sorted, { it.withDayOfMonth(1) }) { it.steps.toDouble() }
        FeatLadder.MONTH_DISTANCE -> sums(sorted, { it.withDayOfMonth(1) }) { it.distanceKm }
        FeatLadder.YEAR_STEPS -> sums(sorted, { it.withDayOfYear(1) }) { it.steps.toDouble() }
        FeatLadder.YEAR_DISTANCE -> sums(sorted, { it.withDayOfYear(1) }) { it.distanceKm }
        FeatLadder.YEAR_DAYS -> sums(sorted, { it.withDayOfYear(1) }) { if (it.counts) 1.0 else 0.0 }
        FeatLadder.YEAR_MONTHS -> LitMonths.of(sorted).groupBy { it.year }.values.map { m -> Try(m.first().atEndOfMonth(), m.size.toDouble()) { h -> m[h.toInt() - 1].atEndOfMonth() } }
    }

    /** What each week, month or year adds up to. A height is reached on the very day the sum gets there, not when the time is over. */
    private fun sums(sorted: List<LedgerDay>, start: (LocalDate) -> LocalDate, value: (LedgerDay) -> Double): List<Try> =
        sorted.groupBy { start(it.date) }.values.map { days ->
            Try(days.first().date, days.sumOf(value)) { height ->
                var sum = 0.0
                days.firstOrNull { sum += value(it); sum >= height }?.date ?: days.last().date
            }
        }

    /** The most kilometres in any seven days in a row: like the steps, they need not begin with the week. */
    private fun bestSevenKm(sorted: List<LedgerDay>): Try? {
        var from = 0
        var sum = 0.0
        var best: Try? = null
        for (d in sorted) {
            sum += d.distanceKm
            while (sorted[from].date <= d.date.minusDays(7)) sum -= sorted[from++].distanceKm
            if (sum > (best?.value ?: 0.0)) best = Try(d.date, sum)
        }
        return best
    }

    /** Totals per record week (Sat–Fri or Mon–Sun), plus a 7-day rolling peak when it exceeds any record week (bridge / cutover). */
    internal fun weekStepObservations(sorted: List<LedgerDay>): List<Pair<LocalDate, Double>> {
        val weeks = LinkedHashMap<LocalDate, Double>()
        for (d in sorted) {
            val ws = ChallengeGenerator.statWeekStartFor(d.date)
            weeks[ws] = (weeks[ws] ?: 0.0) + d.steps
        }
        val stat = weeks.entries.sortedBy { it.key }.map { it.key to it.value }
        val roll = bestRolling7ConsecutiveDays(sorted) ?: return stat
        val statMax = stat.maxOfOrNull { it.second } ?: 0.0
        if (roll.second <= statMax) return stat
        return stat + roll
    }

    /** The best seven days in a row, with the last of them: that is when the feat was earned. */
    internal fun bestRolling7ConsecutiveDays(sorted: List<LedgerDay>): Pair<LocalDate, Double>? =
        StatsEngine.bestSevenDays(sorted)?.let { minOf(it.end, sorted.last().date) to it.steps.toDouble() }

    private fun walk(ladder: FeatLadder, tries: List<Try>, out: MutableList<FeatRecord>): Int {
        val defs = rungs(ladder)
        val first = arrayOfNulls<LocalDate>(defs.size)
        val times = IntArray(defs.size)
        val paid = IntArray(defs.size)
        val honor = IntArray(defs.size)
        for (t in tries) {
            var top = -1
            for (i in defs.indices) if (t.value >= defs[i].threshold) top = i
            if (top < 0) continue
            for (r in 0..top) {
                times[r] += 1
                if (first[r] == null) {
                    first[r] = t.on(defs[r].threshold)
                    paid[r] = 1
                    honor[r] += defs[r].honor
                } else if (r == top) {
                    paid[r] += 1
                    honor[r] += HonorRules.repeatHonor(defs[r].honor, paid[r])
                }
            }
        }
        var total = 0
        for (i in defs.indices) {
            val f = first[i] ?: continue
            out.add(FeatRecord(defs[i], f, times[i], honor[i]))
            total += honor[i]
        }
        return total
    }
}

/** One ladder in the day, week, month or year that is running: how far it has got and what comes next on it. */
data class Goal(
    val ladder: FeatLadder,
    val value: Double,
    /** The next rung above [value], or null when all are done this time. */
    val next: FeatDef?,
    /** That rung has never been reached before, so it brings a badge. */
    val new: Boolean,
    /** What has to come on each day that is left, today included, to get there. */
    val daily: Double,
    /** Whether that can still be done by somebody on foot. */
    val possible: Boolean,
)

object GoalRules {
    /** More than this on every day that is left is no goal but a joke. */
    private const val MOST_STEPS = 45_000.0
    private const val MOST_KM = 35.0

    /** The days left of the time that is running, today included. */
    fun daysLeft(span: FeatSpan, today: LocalDate): Int = (span.around(today).endInclusive.toEpochDay() - today.toEpochDay()).toInt() + 1

    fun of(span: FeatSpan, days: List<LedgerDay>, feats: FeatSummary, today: LocalDate): List<Goal> {
        val time = span.around(today)
        val now = days.filter { it.date in time }
        val left = daysLeft(span, today)
        // Today still counts as a day that can be kept, unless it is already.
        val open = if (now.any { it.date == today && it.counts }) left - 1 else left
        return FeatLadder.values().filter { it.span == span }.map { l ->
            val value = when (l.unit) {
                FeatUnit.STEPS -> now.sumOf { it.steps.toLong() }.toDouble()
                FeatUnit.KM -> now.sumOf { it.distanceKm }
                FeatUnit.DAYS -> now.count { it.counts }.toDouble()
                FeatUnit.MONTHS -> LitMonths.of(now).size.toDouble()
            }
            val next = FeatEngine.rungs(l).firstOrNull { it.threshold > value }
            val missing = (next?.threshold ?: value) - value
            Goal(
                l, value, next, next != null && !feats.has(next.id), missing / left,
                possible = when (l.unit) {
                    FeatUnit.STEPS -> missing / left <= MOST_STEPS || span == FeatSpan.DAY
                    FeatUnit.KM -> missing / left <= MOST_KM || span == FeatSpan.DAY
                    FeatUnit.DAYS -> missing <= open
                    FeatUnit.MONTHS -> missing <= monthsLeft(now, today)
                },
            )
        }
    }

    /** The months of the year that can still become fully lit: all to come, and the one that runs if nothing is missing in it so far. */
    private fun monthsLeft(year: List<LedgerDay>, today: LocalDate): Int {
        val kept = year.filter { it.counts && it.date.month == today.month }.map { it.date.dayOfMonth }.toSet()
        val whole = (1 until today.dayOfMonth).all { it in kept }
        val closed = today.dayOfMonth == today.lengthOfMonth() && today.dayOfMonth in kept
        return 12 - today.monthValue + if (whole && !closed) 1 else 0
    }
}

/** Honor is the proof of effort that feats pay. It buys Mender Shards at the shrine. */
object HonorRules {
    /** Honor for one Mender Shard. */
    const val SHARD_COST = 100

    /** At most this many shards can be bought per challenge week (Monday to Sunday), so Menders stay hard to earn. */
    const val WEEKLY_LIMIT = 2

    /** Share of the first-time honor that every repeat still pays at minimum, as a divisor (1/5). */
    private const val FLOOR_DIVISOR = 5

    /** Honor for the [occurrence]-th time a rung pays (1 = first time). Halves each time, never below the floor. */
    fun repeatHonor(base: Int, occurrence: Int): Int {
        if (occurrence <= 1) return base
        val floor = maxOf(1, base / FLOOR_DIVISOR)
        var v = base
        var n = 1
        while (n < occurrence && v > floor) {
            v /= 2
            n += 1
        }
        return maxOf(floor, v)
    }

    fun balance(earned: Int, spent: Int): Int = (earned - spent).coerceAtLeast(0)

    fun canRedeem(balance: Int, redeemedThisWeek: Int): Boolean =
        balance >= SHARD_COST && redeemedThisWeek < WEEKLY_LIMIT
}
