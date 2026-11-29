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
 * Pure helpers for the star shrine (Cosmic Lantern batch 2). The UI only draws; every decision about how many stars
 * light up, which scene a chapter uses or where a won trial's star sits is made here so it can be tested.
 */
object ShrineSky {
    const val ARC_STARS = 8
    const val STREAK_STARS = 6
    const val SCENE_COUNT = 7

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

    /** Index 0..6 of the shrine scene for a chapter id such as "c3". Unknown ids use the first scene. */
    fun sceneIndex(chapterId: String): Int {
        val n = chapterId.removePrefix("c").toIntOrNull() ?: return 0
        return (n - 1).coerceIn(0, SCENE_COUNT - 1)
    }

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
