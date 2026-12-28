package com.ashstride.app.domain

/** How a weekly trial is drawn as a small constellation. */
enum class TrialShape {
    /** One star per day: "5 days at goal". */
    DAYS,

    /** An arc that fills from end to end: weekly totals, distance, weekend. */
    ARC,

    /** A single star that brightens: one great day. */
    PEAK,

    /** A streak of light: continuous run. */
    STREAK,
}

/**
 * What to draw for a trial's progress. [lit] stars are fully lit out of [total]; [partial] (0..1) is how bright the next
 * star already is (for [TrialShape.PEAK] it is the brightness of the only star).
 */
data class TrialSkyPlan(val shape: TrialShape, val total: Int, val lit: Int, val partial: Float)

/** A history mark for a settled week: won = lit star, lost = cold star, skipped = empty ring. */
enum class TrialMark { LIT, COLD, EMPTY }

/**
 * Pure helpers for the Observatory. The UI only draws; every decision about how many stars
 * light up, which figure they form or where a won vigil's star sits is made here so it can be tested.
 */
object ShrineSky {
    const val ARC_STARS = 8
    const val STREAK_STARS = 6

    fun shapeOf(type: ChallengeType): TrialShape = when (type) {
        ChallengeType.DAYS_ABOVE -> TrialShape.DAYS
        ChallengeType.SINGLE_DAY_PEAK -> TrialShape.PEAK
        ChallengeType.CONTINUOUS_RUN -> TrialShape.STREAK
        ChallengeType.WEEKLY_TOTAL, ChallengeType.DISTANCE, ChallengeType.WEEKEND_ONLY -> TrialShape.ARC
    }

    fun plan(challenge: Challenge, progress: ChallengeProgress?): TrialSkyPlan {
        val shape = shapeOf(challenge.type)
        val fraction = progress?.fraction?.toFloat() ?: 0f
        val done = progress?.done ?: false
        return when (shape) {
            TrialShape.DAYS -> {
                val total = maxOf(1, challenge.targetDays)
                val lit = (progress?.current?.toInt() ?: 0).coerceIn(0, total)
                TrialSkyPlan(shape, total, lit, 0f)
            }
            TrialShape.PEAK -> TrialSkyPlan(shape, 1, if (done) 1 else 0, if (done) 1f else fraction)
            TrialShape.ARC -> spread(shape, ARC_STARS, fraction, done)
            TrialShape.STREAK -> spread(shape, STREAK_STARS, fraction, done)
        }
    }

    private fun spread(shape: TrialShape, total: Int, fraction: Float, done: Boolean): TrialSkyPlan {
        if (done) return TrialSkyPlan(shape, total, total, 0f)
        val exact = fraction.coerceIn(0f, 1f) * total
        val lit = exact.toInt().coerceIn(0, total)
        val partial = if (lit >= total) 0f else (exact - lit).coerceIn(0f, 1f)
        return TrialSkyPlan(shape, total, lit, partial)
    }

    fun markOf(status: String): TrialMark = when (status) {
        WeekStatus.WON -> TrialMark.LIT
        WeekStatus.LOST -> TrialMark.COLD
        else -> TrialMark.EMPTY
    }

    /**
     * The constellation of a vigil as seen in the eyepiece, in a circle of radius 1 around (0, 0) with y downwards. Every kind of
     * task has a figure of its own, and the stars are listed in the order in which progress lights them: a winding road for a
     * weekly total, one star a day for days at goal, a summit for one great day, a long arc for distance, two linked diamonds for
     * Saturday and Sunday, a comet for a walk in one stretch.
     */
    fun figure(challenge: Challenge): List<Pair<Float, Float>> = when (challenge.type) {
        ChallengeType.WEEKLY_TOTAL -> listOf(
            -0.60f to 0.52f, -0.26f to 0.60f, 0.06f to 0.46f, -0.10f to 0.20f, -0.32f to -0.04f, -0.08f to -0.26f, 0.24f to -0.32f, 0.48f to -0.56f,
        )
        ChallengeType.DAYS_ABOVE -> {
            val n = maxOf(1, challenge.targetDays)
            List(n) { i ->
                val x = if (n == 1) 0f else -0.62f + 1.24f * i / (n - 1)
                x to (if (i % 2 == 0) 0.22f else -0.22f) - 0.12f * x
            }
        }
        ChallengeType.SINGLE_DAY_PEAK -> SUMMIT
        ChallengeType.DISTANCE -> List(ARC_STARS) { i ->
            val a = Math.toRadians(205.0 + 130.0 * i / (ARC_STARS - 1))
            (0.70f * Math.cos(a).toFloat()) to (0.36f + 0.78f * Math.sin(a).toFloat())
        }
        ChallengeType.WEEKEND_ONLY -> listOf(
            -0.60f to 0.16f, -0.36f to -0.16f, -0.36f to 0.46f, -0.12f to 0.12f, 0.12f to -0.12f, 0.36f to -0.46f, 0.36f to 0.16f, 0.60f to -0.16f,
        )
        ChallengeType.CONTINUOUS_RUN -> listOf(
            -0.62f to 0.50f, -0.42f to 0.40f, -0.21f to 0.26f, 0.00f to 0.08f, 0.20f to -0.14f, 0.44f to -0.44f,
        )
    }

    /** Which stars of [figure] are joined by a line. */
    fun lines(challenge: Challenge): List<Pair<Int, Int>> = when (challenge.type) {
        ChallengeType.WEEKEND_ONLY -> listOf(0 to 1, 0 to 2, 1 to 3, 2 to 3, 3 to 4, 4 to 5, 4 to 6, 5 to 7, 6 to 7)
        else -> (1 until figure(challenge).size).map { it - 1 to it }
    }

    /** The star of [figure] that stands out: the summit of the one great day, the head of the comet. -1 where all are alike. */
    fun chief(challenge: Challenge): Int = when (challenge.type) {
        ChallengeType.SINGLE_DAY_PEAK -> 3
        ChallengeType.CONTINUOUS_RUN -> STREAK_STARS - 1
        else -> -1
    }

    private val SUMMIT = listOf(-0.58f to 0.34f, -0.36f to 0.08f, -0.12f to 0.18f, 0f to -0.44f, 0.18f to 0.16f, 0.40f to 0f, 0.62f to 0.32f)

    /** How many rungs of a feat ladder are reached: the stars lit on its ladder of four. */
    fun ladderLit(summary: FeatSummary, ladder: FeatLadder): Int =
        FeatEngine.rungs(ladder).count { summary.has(it.id) }

    /**
     * Positions (unit square) for the personal trial sky: one star per won trial. The first n points are the same for
     * every larger n, so a new win adds a star without moving the old ones.
     */
    fun skyPoints(n: Int): List<Pair<Float, Float>> {
        val rnd = java.util.Random(77L)
        val out = ArrayList<Pair<Float, Float>>(n)
        val minGap = 0.11f
        for (i in 0 until n) {
            var best = Pair(0.08f + rnd.nextFloat() * 0.84f, 0.12f + rnd.nextFloat() * 0.76f)
            var tries = 0
            while (tries < 60 && out.any { gap(it, best) < minGap }) {
                best = Pair(0.08f + rnd.nextFloat() * 0.84f, 0.12f + rnd.nextFloat() * 0.76f)
                tries++
            }
            out.add(best)
        }
        return out
    }

    private fun gap(a: Pair<Float, Float>, b: Pair<Float, Float>): Float =
        Math.hypot((a.first - b.first).toDouble(), (a.second - b.second).toDouble()).toFloat()
}
