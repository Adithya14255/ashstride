package com.ashstride.app.domain

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlin.random.Random

/** One meteor shower: two hours in which every step is worth a hundred times its XP. */
data class MeteorShower(val startMs: Long, val endMs: Long, val date: LocalDate) {
    fun isOn(atMs: Long): Boolean = atMs in startMs until endMs

    /** What its XP is filed under, once per shower. */
    val ref: String get() = date.toString()
}

/**
 * Meteor showers are rare and come by surprise. The days and hours follow from a [seed] drawn once on this phone, so nothing has to
 * run in the background to decide them, and the app, the alert and the XP always agree on when a shower was.
 */
object MeteorRules {
    /** So long after its end the last steps have arrived from the app that counted them. */
    const val SETTLED_MS = 10 * 60_000L

    /** How much a step is worth during a shower, compared with any other time. */
    const val TIMES = 100
    const val MINUTES = 120

    /** Days until the first shower, and between one shower and the next. */
    val FIRST_GAP = 1..3
    val GAP = 14..35

    /** Nobody walks more than this in two hours; what a broken reading claims beyond it pays nothing. */
    const val MAX_STEPS = 24_000

    /** Every shower from the day after [anchor] until [until], oldest first. */
    fun showers(seed: Long, anchor: LocalDate, until: LocalDate, zone: ZoneId): List<MeteorShower> {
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
        samples.sumOf { if (shower.isOn(it.epochMs)) it.steps.toLong() else 0L }.coerceIn(0L, MAX_STEPS.toLong()).toInt()

    /**
     * The XP a shower adds for [steps] taken in it. The steps are paid once as ordinary steps with the rest of the day, so this is the
     * other ninety-nine times, with the same goal multiplier.
     */
    fun bonusXp(steps: Int, goal: Int): Int = XpEngine.scaled(steps.coerceIn(0, MAX_STEPS) * (TIMES - 1) / XpEngine.STEPS_PER_XP, goal)

    /** Time left as "1:24" (hours and minutes), never "0:00" while the shower is still on. */
    fun left(shower: MeteorShower, atMs: Long): String {
        val minutes = ((shower.endMs - atMs + 59_999) / 60_000).coerceIn(0, MINUTES.toLong())
        return "${minutes / 60}:${(minutes % 60).toString().padStart(2, '0')}"
    }
}
