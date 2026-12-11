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
class Beast(val month: Int, val name: String, val latin: String, val key: String, val path: List<SkyPoint>) {
    /** The box the animal really occupies inside its picture; the chart zooms to it so the stars get the most room. */
    val frame: SkyFrame = FRAMES[key] ?: SkyFrame(0f, 0f, 1f, 1f)

    private companion object {
        val FRAMES: Map<String, SkyFrame> = mapOf(
            "wolf" to SkyFrame(0.138f, 0.098f, 0.791f, 0.887f),
            "whale" to SkyFrame(0.099f, 0.296f, 0.915f, 0.744f),
            "ram" to SkyFrame(0.159f, 0.141f, 0.813f, 0.878f),
            "bull" to SkyFrame(0.096f, 0.253f, 0.902f, 0.767f),
            "lion" to SkyFrame(0.107f, 0.215f, 0.888f, 0.811f),
            "swan" to SkyFrame(0.114f, 0.149f, 0.917f, 0.851f),
            "scorpion" to SkyFrame(0.161f, 0.138f, 0.897f, 0.847f),
            "pegasus" to SkyFrame(0.154f, 0.068f, 0.832f, 0.917f),
            "eagle" to SkyFrame(0.111f, 0.150f, 0.907f, 0.815f),
            "bear" to SkyFrame(0.158f, 0.277f, 0.888f, 0.742f),
            "hound" to SkyFrame(0.129f, 0.171f, 0.885f, 0.845f),
            "dragon" to SkyFrame(0.183f, 0.106f, 0.854f, 0.908f),
        )
    }
}

/** A box in the unit square of a picture. */
class SkyFrame(val x0: Float, val y0: Float, val x1: Float, val y1: Float) {
    val width: Float get() = x1 - x0
    val height: Float get() = y1 - y0
}

object Constellations {
    private fun path(vararg v: Float): List<SkyPoint> = List(v.size / 2) { SkyPoint(v[it * 2], v[it * 2 + 1]) }

    /** January to December. Real constellations, drawn as animals with their stars joined into one line. */
    val ALL: List<Beast> = listOf(
        Beast(1, "The Wolf", "Lupus", "wolf", path(
        0.738f, 0.110f, 0.663f, 0.183f, 0.590f, 0.289f,
        0.590f, 0.445f, 0.516f, 0.425f, 0.385f, 0.454f,
        0.256f, 0.540f, 0.271f, 0.696f, 0.467f, 0.645f,
        0.590f, 0.632f, 0.659f, 0.586f, 0.705f, 0.788f,
    )),
        Beast(2, "The Whale", "Cetus", "whale", path(
        0.256f, 0.403f, 0.354f, 0.551f, 0.601f, 0.696f,
        0.652f, 0.657f, 0.722f, 0.450f, 0.679f, 0.446f,
        0.513f, 0.462f, 0.404f, 0.459f,
    )),
        Beast(3, "The Ram", "Aries", "ram", path(
        0.725f, 0.669f, 0.432f, 0.608f, 0.387f, 0.607f,
        0.337f, 0.718f, 0.243f, 0.723f, 0.180f, 0.611f,
        0.182f, 0.567f, 0.162f, 0.528f, 0.174f, 0.486f,
        0.191f, 0.462f, 0.251f, 0.397f, 0.295f, 0.428f,
        0.575f, 0.357f,
    )),
        Beast(4, "The Bull", "Taurus", "bull", path(
        0.533f, 0.464f, 0.694f, 0.495f, 0.780f, 0.509f,
        0.814f, 0.508f, 0.827f, 0.543f, 0.674f, 0.733f,
        0.275f, 0.476f, 0.194f, 0.499f, 0.119f, 0.455f,
    )),
        Beast(5, "The Lion", "Leo", "lion", path(
        0.330f, 0.581f, 0.603f, 0.673f, 0.733f, 0.648f,
        0.816f, 0.533f, 0.853f, 0.486f, 0.874f, 0.320f,
        0.719f, 0.221f, 0.687f, 0.251f, 0.579f, 0.608f,
    )),
        Beast(6, "The Swan", "Cygnus", "swan", path(
        0.172f, 0.667f, 0.818f, 0.730f, 0.840f, 0.696f,
        0.822f, 0.685f, 0.719f, 0.619f, 0.629f, 0.566f,
        0.580f, 0.575f, 0.542f, 0.528f, 0.384f, 0.448f,
    )),
        Beast(7, "The Scorpion", "Scorpius", "scorpion", path(
        0.413f, 0.830f, 0.497f, 0.766f, 0.530f, 0.661f,
        0.569f, 0.640f, 0.587f, 0.644f, 0.652f, 0.610f,
        0.641f, 0.560f, 0.657f, 0.549f, 0.785f, 0.457f,
        0.778f, 0.418f, 0.757f, 0.398f, 0.678f, 0.386f,
        0.159f, 0.700f,
    )),
        Beast(8, "The Winged Horse", "Pegasus", "pegasus", path(
        0.790f, 0.639f, 0.380f, 0.699f, 0.346f, 0.665f,
        0.407f, 0.504f, 0.464f, 0.446f, 0.455f, 0.401f,
        0.414f, 0.366f, 0.361f, 0.344f, 0.347f, 0.243f,
        0.377f, 0.202f, 0.453f, 0.248f, 0.526f, 0.394f,
        0.551f, 0.406f, 0.593f, 0.405f, 0.739f, 0.280f,
    )),
        Beast(9, "The Eagle", "Aquila", "eagle", path(
        0.681f, 0.397f, 0.346f, 0.734f, 0.353f, 0.764f,
        0.410f, 0.790f, 0.506f, 0.781f, 0.538f, 0.796f,
        0.566f, 0.805f, 0.760f, 0.460f, 0.840f, 0.414f,
    )),
        Beast(10, "The Great Bear", "Ursa Major", "bear", path(
        0.223f, 0.415f, 0.849f, 0.531f, 0.880f, 0.503f,
        0.880f, 0.482f, 0.835f, 0.374f, 0.565f, 0.319f,
        0.299f, 0.314f,
    )),
        Beast(11, "The Great Hound", "Canis Major", "hound", path(
        0.139f, 0.375f, 0.433f, 0.441f, 0.549f, 0.392f,
        0.705f, 0.367f, 0.745f, 0.393f, 0.752f, 0.453f,
        0.746f, 0.495f, 0.671f, 0.620f, 0.550f, 0.550f,
        0.472f, 0.527f, 0.381f, 0.548f, 0.334f, 0.591f,
    )),
        Beast(12, "The Dragon", "Draco", "dragon", path(
        0.842f, 0.352f, 0.731f, 0.339f, 0.681f, 0.280f,
        0.593f, 0.229f, 0.493f, 0.205f, 0.401f, 0.284f,
        0.407f, 0.361f, 0.429f, 0.516f, 0.322f, 0.637f,
        0.456f, 0.751f, 0.590f, 0.875f, 0.786f, 0.886f,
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

    /**
     * For every star, the distance (in the unit square) to the nearest other star. The chart draws a star no bigger than
     * this allows, so crowded stretches of an animal get small stars and open ones keep large stars.
     */
    fun nearestGaps(stars: List<Star>): FloatArray = FloatArray(stars.size) { i ->
        var best = Float.MAX_VALUE
        for (j in stars.indices) {
            if (j == i) continue
            val d = hypot(stars[i].point.x - stars[j].point.x, stars[i].point.y - stars[j].point.y)
            if (d < best) best = d
        }
        if (best == Float.MAX_VALUE) 1f else best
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
