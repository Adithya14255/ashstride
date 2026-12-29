package com.ashstride.app.domain

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import kotlin.random.Random

/**
 * One meteor shower. The one a person starts lasts two hours and pays each step a hundred times; the gentle one, which comes by itself
 * when nobody started it, lasts all day and pays less. [ref] is what its XP is filed under, once per shower.
 */
data class MeteorShower(val startMs: Long, val endMs: Long, val date: LocalDate, val times: Int = MeteorRules.TIMES, val ref: String = date.toString()) {
    fun isOn(atMs: Long): Boolean = atMs in startMs until endMs
    val gentle: Boolean get() = times < MeteorRules.TIMES
}

/** The comet of a week, waiting for its shower to be started. If nobody does, it falls by itself in [gentle]. */
data class Comet(val week: LocalDate, val gentle: MeteorShower) {
    /** What the alert about it is remembered by. */
    val alert: String get() = "comet:$week"
}

/**
 * What is written down about meteor showers. Until [sinceMs] they came by surprise, on days drawn from [seed]; those stay as they were,
 * since they have been paid. From then on every week has one comet, and [started] holds the showers somebody began.
 */
data class MeteorLog(val sinceMs: Long?, val seed: Pair<Long, LocalDate>?, val started: List<MeteorShower>) {
    /** Every shower until the day [until], oldest first. */
    fun showers(until: LocalDate, zone: ZoneId): List<MeteorShower> {
        val since = sinceMs ?: return emptyList()
        val first = Instant.ofEpochMilli(since).atZone(zone).toLocalDate()
        val before = seed?.let { (n, anchor) -> MeteorRules.surprises(n, anchor, minOf(until, first), zone).filter { it.startMs < since } }.orEmpty()
        val gentle = generateSequence(MeteorRules.monday(first)) { it.plusWeeks(1) }.takeWhile { !it.plusDays(6).isAfter(until) }.mapNotNull { week ->
            val g = MeteorRules.gentle(week, zone)
            val own = own(week)
            when {
                g.endMs <= since || own != null && own.startMs <= g.startMs -> null
                // Started while the gentle one was already falling: that one ends there.
                own != null -> g.copy(endMs = minOf(g.endMs, own.startMs))
                else -> g
            }
        }
        return (before + gentle + started.filter { !it.date.isAfter(until) }).sortedBy { it.startMs }
    }

    /** The comet that can be started at [atMs], or null when this week's has fallen. */
    fun comet(atMs: Long, zone: ZoneId): Comet? {
        if (sinceMs == null) return null
        val today = Instant.ofEpochMilli(atMs).atZone(zone).toLocalDate()
        val week = MeteorRules.monday(today)
        val gentle = MeteorRules.gentle(week, zone)
        if (own(week) != null || atMs >= gentle.endMs || showers(today, zone).any { it.isOn(atMs) && !it.gentle }) return null
        return Comet(week, gentle)
    }

    private fun own(week: LocalDate): MeteorShower? = started.firstOrNull { it.ref == MeteorRules.ownRef(week) }

    companion object {
        const val SEED = "METEOR_SEED"
        const val WEEKLY = "METEOR_WEEKLY"
        const val STARTED = "METEOR_STARTED"
        val TYPES = listOf(SEED, WEEKLY, STARTED)

        fun started(s: MeteorShower): String = listOf(s.ref, s.startMs, s.endMs, s.date).joinToString("|")

        /** Reads the book's rows, each a type and what it says. A row that makes no sense is left out. */
        fun read(rows: List<Pair<String, String>>): MeteorLog {
            fun day(s: String?): LocalDate? = s?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            return MeteorLog(
                sinceMs = rows.firstOrNull { it.first == WEEKLY }?.second?.toLongOrNull(),
                seed = rows.firstOrNull { it.first == SEED }?.second?.split("|")?.let { p -> (p[0].toLongOrNull() ?: return@let null) to (day(p.getOrNull(1)) ?: return@let null) },
                started = rows.filter { it.first == STARTED }.mapNotNull { (_, ref) ->
                    val p = ref.split("|")
                    if (p.size < 4) null
                    else MeteorShower(p[1].toLongOrNull() ?: return@mapNotNull null, p[2].toLongOrNull() ?: return@mapNotNull null, day(p[3]) ?: return@mapNotNull null, ref = p[0])
                }.distinctBy { it.ref },
            )
        }
    }
}

/** What a shower is and what it pays. The times follow from what is written down, so the app, the alert and the XP always agree on them. */
object MeteorRules {
    /** So long after its end the last steps have arrived from the app that counted them. */
    const val SETTLED_MS = 10 * 60_000L

    /** How much a step is worth during a shower that was started, compared with any other time. */
    const val TIMES = 100
    const val MINUTES = 120

    /** The same for the gentle one, on Sunday from [GENTLE_FROM] until [GENTLE_UNTIL] o'clock. */
    const val GENTLE_TIMES = 10
    const val GENTLE_FROM = 9
    const val GENTLE_UNTIL = 21

    /** Days until the first of the surprise showers there used to be, and between one and the next. */
    val FIRST_GAP = 1..3
    val GAP = 14..35

    /** Nobody walks more than this in two hours, or in a day; what a broken reading claims beyond it pays nothing. */
    const val MAX_STEPS = 24_000
    const val GENTLE_MAX_STEPS = 60_000

    /** Steps are known in slices of a quarter of an hour, so a shower begins and ends with one. */
    private const val SLICE_MS = 15 * 60_000L

    fun monday(day: LocalDate): LocalDate = day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    fun ownRef(week: LocalDate): String = "own:$week"

    /** The shower that begins when somebody starts it at [atMs]: never less than two hours from then, and the slice it is begun in counts whole. */
    fun start(comet: Comet, atMs: Long, zone: ZoneId): MeteorShower {
        val end = atMs + MINUTES * 60_000L
        return MeteorShower(
            Math.floorDiv(atMs, SLICE_MS) * SLICE_MS, (Math.floorDiv(end - 1, SLICE_MS) + 1) * SLICE_MS,
            Instant.ofEpochMilli(atMs).atZone(zone).toLocalDate(), ref = ownRef(comet.week),
        )
    }

    fun gentle(week: LocalDate, zone: ZoneId): MeteorShower {
        val sunday = week.plusDays(6)
        fun at(hour: Int) = sunday.atTime(hour, 0).atZone(zone).toInstant().toEpochMilli()
        return MeteorShower(at(GENTLE_FROM), at(GENTLE_UNTIL), sunday, GENTLE_TIMES, "gentle:$sunday")
    }

    /** Every surprise shower from the day after [anchor] until [until], oldest first. */
    fun surprises(seed: Long, anchor: LocalDate, until: LocalDate, zone: ZoneId): List<MeteorShower> {
        val random = Random(seed)
        val out = ArrayList<MeteorShower>()
        var day = anchor.plusDays(random.nextInt(FIRST_GAP.first, FIRST_GAP.last + 1).toLong())
        while (!day.isAfter(until)) {
            out += shower(day, random.nextInt(0, 1_000), zone)
            day = day.plusDays(random.nextInt(GAP.first, GAP.last + 1).toLong())
        }
        return out
    }

    /** Working days get their shower in the evening, weekends any time of the day. Always on a quarter of an hour, like the step slices. */
    private fun shower(day: LocalDate, draw: Int, zone: ZoneId): MeteorShower {
        val weekend = day.dayOfWeek == DayOfWeek.SATURDAY || day.dayOfWeek == DayOfWeek.SUNDAY
        val first = if (weekend) 9 * 60 else 17 * 60
        val last = if (weekend) 18 * 60 else 19 * 60
        val minute = first + draw % ((last - first) / 15 + 1) * 15
        val start = day.atTime(LocalTime.of(minute / 60, minute % 60)).atZone(zone).toInstant().toEpochMilli()
        return MeteorShower(start, start + MINUTES * 60_000L, day)
    }

    /** The shower that is on at [atMs], or null. */
    fun current(showers: List<MeteorShower>, atMs: Long): MeteorShower? = showers.firstOrNull { it.isOn(atMs) }

    /** The next shower to begin after [atMs], or null. */
    fun next(showers: List<MeteorShower>, atMs: Long): MeteorShower? = showers.firstOrNull { it.startMs > atMs }

    fun steps(shower: MeteorShower, samples: List<StepSample>): Int =
        samples.sumOf { if (shower.isOn(it.epochMs)) it.steps.toLong() else 0L }.coerceIn(0L, most(shower).toLong()).toInt()

    private fun most(shower: MeteorShower): Int = if (shower.gentle) GENTLE_MAX_STEPS else MAX_STEPS

    /**
     * The XP a shower adds for [steps] taken in it. The steps are paid once as ordinary steps with the rest of the day, so this is all
     * the other times, with the same goal multiplier.
     */
    fun bonusXp(shower: MeteorShower, steps: Int, goal: Int): Int = XpEngine.scaled(steps.coerceIn(0, most(shower)) * (shower.times - 1) / XpEngine.STEPS_PER_XP, goal)

    /** Time left as "1:24" (hours and minutes), never "0:00" while the shower is still on. */
    fun left(shower: MeteorShower, atMs: Long): String {
        val minutes = ((shower.endMs - atMs + 59_999) / 60_000).coerceIn(0, (shower.endMs - shower.startMs) / 60_000)
        return "${minutes / 60}:${(minutes % 60).toString().padStart(2, '0')}"
    }
}
