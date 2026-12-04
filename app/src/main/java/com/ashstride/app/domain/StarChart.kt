package com.ashstride.app.domain

import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.hypot

/** A point on a star chart, in a unit square: x to the right, y downward. */
data class SkyPoint(val x: Float, val y: Float)

/**
 * The celestial beast of one calendar month. [key] names its picture (drawable `beast_<key>`, a faint glowing drawing of
 * the animal that fills the unit square). [path] is its constellation: one continuous line through the bright stars of that
 * picture, in the unit square. The chart places one star per day at equal distances along it, so every month has exactly
 * as many stars as it has days and the line joining day d-1 to day d follows the beast.
 */
class Beast(val month: Int, val name: String, val latin: String, val key: String, val path: List<SkyPoint>)

object Constellations {
    private fun path(vararg v: Float): List<SkyPoint> = List(v.size / 2) { SkyPoint(v[it * 2], v[it * 2 + 1]) }

    /** January to December. Real constellations, drawn as animals with their stars joined into one line. */
    val ALL: List<Beast> = listOf(
        Beast(1, "The Wolf", "Lupus", "wolf", path(
            0.718f, 0.524f, 0.654f, 0.582f, 0.578f, 0.628f, 0.462f, 0.646f,
            0.445f, 0.861f, 0.160f, 0.797f, 0.207f, 0.721f, 0.271f, 0.692f,
            0.259f, 0.535f, 0.387f, 0.454f, 0.515f, 0.431f, 0.590f, 0.448f,
            0.660f, 0.198f,
        )),
        Beast(2, "The Whale", "Cetus", "whale", path(
            0.894f, 0.307f, 0.814f, 0.479f, 0.666f, 0.419f, 0.706f, 0.459f,
            0.734f, 0.571f, 0.674f, 0.687f, 0.642f, 0.639f, 0.578f, 0.627f,
            0.530f, 0.723f, 0.502f, 0.623f, 0.470f, 0.463f, 0.114f, 0.395f,
        )),
        Beast(3, "The Ram", "Aries", "ram", path(
            0.833f, 0.349f, 0.827f, 0.177f, 0.644f, 0.268f, 0.472f, 0.389f,
            0.598f, 0.452f, 0.655f, 0.578f, 0.489f, 0.635f, 0.523f, 0.744f,
            0.368f, 0.853f, 0.242f, 0.876f, 0.242f, 0.675f, 0.191f, 0.515f,
            0.323f, 0.509f,
        )),
        Beast(4, "The Bull", "Taurus", "bull", path(
            0.121f, 0.454f, 0.275f, 0.282f, 0.386f, 0.357f, 0.419f, 0.375f,
            0.340f, 0.501f, 0.386f, 0.510f, 0.493f, 0.575f, 0.526f, 0.663f,
            0.549f, 0.519f, 0.572f, 0.450f, 0.651f, 0.491f, 0.805f, 0.524f,
            0.665f, 0.747f,
        )),
        Beast(5, "The Lion", "Leo", "lion", path(
            0.154f, 0.606f, 0.404f, 0.576f, 0.375f, 0.424f, 0.567f, 0.444f,
            0.621f, 0.571f, 0.803f, 0.542f, 0.812f, 0.478f, 0.847f, 0.429f,
            0.857f, 0.370f, 0.832f, 0.291f, 0.803f, 0.252f, 0.753f, 0.232f,
            0.699f, 0.331f,
        )),
        Beast(6, "The Swan", "Cygnus", "swan", path(
            0.850f, 0.709f, 0.776f, 0.726f, 0.680f, 0.640f, 0.581f, 0.560f,
            0.472f, 0.583f, 0.328f, 0.698f, 0.495f, 0.514f, 0.555f, 0.390f,
            0.615f, 0.268f,
        )),
        Beast(7, "The Scorpion", "Scorpius", "scorpion", path(
            0.313f, 0.583f, 0.171f, 0.708f, 0.260f, 0.809f, 0.420f, 0.820f,
            0.474f, 0.755f, 0.551f, 0.660f, 0.652f, 0.577f, 0.723f, 0.435f,
            0.657f, 0.405f, 0.580f, 0.281f, 0.818f, 0.316f,
        )),
        Beast(8, "The Winged Horse", "Pegasus", "pegasus", path(
            0.592f, 0.401f, 0.685f, 0.260f, 0.807f, 0.260f, 0.752f, 0.370f,
            0.715f, 0.536f, 0.777f, 0.616f, 0.642f, 0.592f, 0.488f, 0.604f,
            0.353f, 0.727f, 0.365f, 0.665f, 0.359f, 0.592f, 0.347f, 0.536f,
            0.279f, 0.303f,
        )),
        Beast(9, "The Eagle", "Aquila", "eagle", path(
            0.317f, 0.741f, 0.374f, 0.758f, 0.512f, 0.775f, 0.569f, 0.769f,
            0.552f, 0.718f, 0.684f, 0.586f, 0.563f, 0.523f, 0.472f, 0.419f,
        )),
        Beast(10, "The Great Bear", "Ursa Major", "bear", path(
            0.145f, 0.696f, 0.308f, 0.551f, 0.247f, 0.423f, 0.198f, 0.366f,
            0.286f, 0.295f, 0.467f, 0.410f, 0.423f, 0.546f, 0.551f, 0.564f,
            0.670f, 0.498f, 0.811f, 0.489f, 0.869f, 0.463f, 0.719f, 0.326f,
            0.600f, 0.286f,
        )),
        Beast(11, "The Great Hound", "Canis Major", "hound", path(
            0.862f, 0.325f, 0.741f, 0.417f, 0.644f, 0.388f, 0.701f, 0.532f,
            0.546f, 0.560f, 0.529f, 0.440f, 0.426f, 0.446f, 0.311f, 0.434f,
            0.260f, 0.600f, 0.300f, 0.704f, 0.168f, 0.835f, 0.391f, 0.801f,
            0.724f, 0.807f,
        )),
        Beast(12, "The Dragon", "Draco", "dragon", path(
            0.125f, 0.548f, 0.318f, 0.679f, 0.449f, 0.796f, 0.634f, 0.899f,
            0.586f, 0.645f, 0.421f, 0.555f, 0.566f, 0.459f, 0.724f, 0.466f,
            0.848f, 0.383f, 0.738f, 0.370f, 0.683f, 0.315f, 0.497f, 0.239f,
            0.387f, 0.308f,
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
