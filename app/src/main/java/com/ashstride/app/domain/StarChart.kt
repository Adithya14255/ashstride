package com.ashstride.app.domain

import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.hypot

/** A point on a star chart, in a unit square: x to the right, y downward. */
data class SkyPoint(val x: Float, val y: Float)

/**
 * The celestial beast of one calendar month. [path] is the stylised outline of the figure as one continuous stroke in
 * the unit square. The chart places one star per day at equal distances along it, so every month has exactly as many
 * stars as it has days and the line joining day d-1 to day d follows the beast.
 */
class Beast(val month: Int, val name: String, val latin: String, val path: List<SkyPoint>)

object Constellations {
    private fun path(vararg v: Float): List<SkyPoint> = List(v.size / 2) { SkyPoint(v[it * 2], v[it * 2 + 1]) }

    /** January to December. Real constellations, redrawn as one-stroke figures. */
    val ALL: List<Beast> = listOf(
        Beast(1, "The Wolf", "Lupus", path(
            0.93f, 0.26f, 0.84f, 0.40f, 0.66f, 0.38f, 0.48f, 0.36f, 0.36f, 0.28f, 0.32f, 0.12f, 0.26f, 0.24f,
            0.18f, 0.30f, 0.07f, 0.42f, 0.18f, 0.48f, 0.30f, 0.50f, 0.38f, 0.64f, 0.36f, 0.90f, 0.46f, 0.90f,
            0.50f, 0.66f, 0.62f, 0.64f, 0.70f, 0.90f, 0.80f, 0.90f, 0.82f, 0.58f,
        )),
        Beast(2, "The Whale", "Cetus", path(
            0.06f, 0.24f, 0.17f, 0.42f, 0.07f, 0.62f, 0.24f, 0.50f, 0.42f, 0.34f, 0.64f, 0.28f, 0.84f, 0.36f,
            0.94f, 0.52f, 0.82f, 0.62f, 0.66f, 0.74f, 0.50f, 0.80f, 0.40f, 0.94f, 0.34f, 0.76f, 0.30f, 0.60f,
        )),
        Beast(3, "The Ram", "Aries", path(
            0.22f, 0.52f, 0.12f, 0.34f, 0.24f, 0.14f, 0.44f, 0.14f, 0.54f, 0.30f, 0.68f, 0.30f, 0.82f, 0.42f,
            0.92f, 0.58f, 0.84f, 0.70f, 0.68f, 0.66f, 0.56f, 0.80f, 0.46f, 0.94f, 0.30f, 0.88f, 0.26f, 0.68f,
        )),
        Beast(4, "The Bull", "Taurus", path(
            0.06f, 0.12f, 0.16f, 0.28f, 0.32f, 0.40f, 0.40f, 0.58f, 0.46f, 0.76f, 0.50f, 0.92f, 0.56f, 0.76f,
            0.62f, 0.58f, 0.70f, 0.40f, 0.86f, 0.28f, 0.96f, 0.12f,
        )),
        Beast(5, "The Lion", "Leo", path(
            0.08f, 0.62f, 0.12f, 0.40f, 0.24f, 0.26f, 0.34f, 0.14f, 0.46f, 0.22f, 0.44f, 0.40f, 0.54f, 0.46f,
            0.70f, 0.40f, 0.86f, 0.46f, 0.92f, 0.58f, 0.80f, 0.62f, 0.78f, 0.88f, 0.68f, 0.88f, 0.64f, 0.66f,
            0.46f, 0.66f, 0.40f, 0.88f, 0.30f, 0.88f, 0.30f, 0.68f,
        )),
        Beast(6, "The Swan", "Cygnus", path(
            0.18f, 0.10f, 0.12f, 0.26f, 0.24f, 0.40f, 0.20f, 0.58f, 0.34f, 0.78f, 0.60f, 0.84f, 0.88f, 0.66f,
            0.94f, 0.48f, 0.80f, 0.38f, 0.62f, 0.46f, 0.44f, 0.56f,
        )),
        Beast(7, "The Scorpion", "Scorpius", path(
            0.10f, 0.10f, 0.22f, 0.20f, 0.30f, 0.30f, 0.36f, 0.46f, 0.34f, 0.62f, 0.42f, 0.78f, 0.58f, 0.88f,
            0.76f, 0.84f, 0.88f, 0.70f, 0.90f, 0.52f, 0.82f, 0.36f, 0.86f, 0.22f,
        )),
        Beast(8, "The Winged Horse", "Pegasus", path(
            0.06f, 0.36f, 0.12f, 0.18f, 0.26f, 0.30f, 0.38f, 0.10f, 0.60f, 0.08f, 0.58f, 0.30f, 0.86f, 0.34f,
            0.94f, 0.52f, 0.86f, 0.90f, 0.74f, 0.64f, 0.52f, 0.66f, 0.40f, 0.92f, 0.32f, 0.62f, 0.20f, 0.50f,
        )),
        Beast(9, "The Eagle", "Aquila", path(
            0.50f, 0.94f, 0.40f, 0.70f, 0.18f, 0.62f, 0.04f, 0.44f, 0.24f, 0.34f, 0.40f, 0.30f, 0.46f, 0.10f,
            0.54f, 0.08f, 0.60f, 0.30f, 0.76f, 0.34f, 0.96f, 0.44f, 0.82f, 0.62f, 0.60f, 0.70f, 0.56f, 0.82f,
        )),
        Beast(10, "The Great Bear", "Ursa Major", path(
            0.06f, 0.44f, 0.16f, 0.34f, 0.28f, 0.38f, 0.40f, 0.30f, 0.58f, 0.26f, 0.78f, 0.30f, 0.92f, 0.40f,
            0.92f, 0.62f, 0.88f, 0.88f, 0.78f, 0.88f, 0.76f, 0.66f, 0.60f, 0.68f, 0.50f, 0.90f, 0.40f, 0.90f,
            0.40f, 0.66f, 0.24f, 0.62f, 0.12f, 0.58f,
        )),
        Beast(11, "The Great Hound", "Canis Major", path(
            0.05f, 0.36f, 0.14f, 0.26f, 0.18f, 0.10f, 0.28f, 0.26f, 0.44f, 0.36f, 0.64f, 0.34f, 0.82f, 0.30f,
            0.94f, 0.12f, 0.90f, 0.46f, 0.84f, 0.64f, 0.90f, 0.90f, 0.80f, 0.90f, 0.70f, 0.68f, 0.50f, 0.68f,
            0.44f, 0.90f, 0.34f, 0.90f, 0.32f, 0.62f, 0.20f, 0.52f,
        )),
        Beast(12, "The Dragon", "Draco", path(
            0.10f, 0.12f, 0.26f, 0.08f, 0.34f, 0.20f, 0.24f, 0.32f, 0.12f, 0.42f, 0.20f, 0.54f, 0.40f, 0.52f,
            0.60f, 0.46f, 0.78f, 0.36f, 0.90f, 0.46f, 0.82f, 0.62f, 0.64f, 0.68f, 0.50f, 0.78f, 0.58f, 0.90f,
            0.80f, 0.92f,
        )),
    )

    /** The beast of a calendar month, 1 = January. */
    fun forMonth(month: Int): Beast = ALL[(month - 1).coerceIn(0, 11)]

    /**
     * [count] star positions along the beast's outline at equal distances, the first on the start of the stroke and the
     * last on its end. Day d of a month is element d - 1.
     */
    fun starsFor(beast: Beast, count: Int): List<SkyPoint> {
        val p = beast.path
        if (count <= 0) return emptyList()
        val cum = FloatArray(p.size)
        for (i in 1 until p.size) cum[i] = cum[i - 1] + hypot(p[i].x - p[i - 1].x, p[i].y - p[i - 1].y)
        val total = cum[p.size - 1]
        return List(count) { k ->
            val target = if (count == 1) 0f else total * k / (count - 1)
            var i = 1
            while (i < p.size - 1 && cum[i] < target) i++
            val seg = cum[i] - cum[i - 1]
            val t = if (seg <= 0f) 0f else ((target - cum[i - 1]) / seg).coerceIn(0f, 1f)
            SkyPoint(p[i - 1].x + (p[i].x - p[i - 1].x) * t, p[i - 1].y + (p[i].y - p[i - 1].y) * t)
        }
    }
}

/** How big a star is drawn, like real magnitudes: more steps, brighter star. */
enum class StarMagnitude { SMALL, LARGE, BRILLIANT }

/** What a day looks like in the sky. */
enum class StarState {
    /** Goal met: a lit star. */
    MET,

    /** Repaired with a Mender: a gold star on a gold thread. */
    MENDED,

    /** Goal missed: an unlit outline star. */
    MISSED,

    /** Today, goal not met yet: an unlit star that pulses. */
    PENDING,

    /** Not yet lived: a tiny faint dot. */
    FUTURE,

    /** A day before the ledger begins: a fainter dot still. */
    NO_DATA,
}

class Star(
    val day: Int,
    val date: LocalDate,
    val point: SkyPoint,
    val state: StarState,
    val magnitude: StarMagnitude,
    val steps: Int,
    val isToday: Boolean,
) {
    val lit: Boolean get() = state == StarState.MET || state == StarState.MENDED
}

/** A line between the stars of two consecutive lit days. A mended day makes it a gold thread. */
class StarLink(val from: Int, val to: Int, val gold: Boolean)

/** Pure rules of the star chart (the Streak screen draws, it never decides). */
object StarChart {
    /** From this multiple of the day's goal a star is drawn large (1.5 x goal) ... */
    const val LARGE_PERCENT = 150

    /** ... and from this one brilliant, with diffraction spikes (2 x goal). */
    const val BRILLIANT_PERCENT = 200

    fun magnitude(steps: Int, goal: Int): StarMagnitude {
        if (goal <= 0) return StarMagnitude.SMALL
        val scaled = steps.toLong() * 100L
        return when {
            scaled >= goal.toLong() * BRILLIANT_PERCENT -> StarMagnitude.BRILLIANT
            scaled >= goal.toLong() * LARGE_PERCENT -> StarMagnitude.LARGE
            else -> StarMagnitude.SMALL
        }
    }

    fun stateOf(day: LedgerDay?, date: LocalDate, today: LocalDate): StarState = when {
        date.isAfter(today) -> StarState.FUTURE
        day == null -> if (date == today) StarState.PENDING else StarState.NO_DATA
        day.met -> StarState.MET
        day.mended -> StarState.MENDED
        date == today -> StarState.PENDING
        else -> StarState.MISSED
    }

    /** One star per day of [month], in day order. */
    fun stars(month: YearMonth, byDate: Map<LocalDate, LedgerDay>, today: LocalDate): List<Star> {
        val n = month.lengthOfMonth()
        val points = Constellations.starsFor(Constellations.forMonth(month.monthValue), n)
        return List(n) { i ->
            val date = month.atDay(i + 1)
            val day = byDate[date]
            val state = stateOf(day, date, today)
            Star(
                day = i + 1,
                date = date,
                point = points[i],
                state = state,
                magnitude = if (state == StarState.MET && day != null) magnitude(day.steps, day.goal) else StarMagnitude.SMALL,
                steps = day?.steps ?: 0,
                isToday = date == today,
            )
        }
    }

    /** Lines joining the star of day d to the star of day d - 1 whenever both days are lit. */
    fun links(stars: List<Star>): List<StarLink> {
        val out = ArrayList<StarLink>()
        for (i in 1 until stars.size) {
            val a = stars[i - 1]
            val b = stars[i]
            if (a.lit && b.lit) out.add(StarLink(i - 1, i, gold = a.state == StarState.MENDED || b.state == StarState.MENDED))
        }
        return out
    }

    /** Index in [stars] of the month's brightest star (most steps on a day that met its goal, earliest on a tie), or null. */
    fun brightest(stars: List<Star>): Int? {
        var best: Int? = null
        for (i in stars.indices) {
            val s = stars[i]
            if (s.state != StarState.MET) continue
            val b = best
            if (b == null || s.steps > stars[b].steps) best = i
        }
        return best
    }

    /** A month whose last day is behind us has its whole beast inked in. */
    fun isFinished(month: YearMonth, today: LocalDate): Boolean = month.atEndOfMonth().isBefore(today)

    fun litCount(stars: List<Star>): Int = stars.count { it.lit }
}
