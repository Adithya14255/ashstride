package com.ashstride.app.domain

/**
 * The streak star. (Code names still say "flame" from the first design; the player sees a star cycle.)
 *
 * [star] is what is drawn: 0..8 are tiers 1 to 9 of stellar evolution (Protostar to Pulsar), 9..15 are the seven forms of the
 * tenth tier, the Black Hole cycle. [total] is the streak in days.
 */
data class FlameInfo(
    /** Total streak / 5. Drives the daily streak bonus. */
    val stage: Int,
    /** 0..4: days since the stage began. */
    val dayInStage: Int,
    /** 0.0..1.0 slight daily growth inside a stage, so something changes every day. */
    val growth: Float,
    /** A run containing a mend shows a thin gold-thread ring round the star. */
    val hasMendSeam: Boolean,
    val total: Int,
    /** Index of the star being shown, 0..[FlameEngine.STAR_COUNT] - 1. */
    val star: Int,
)

object FlameEngine {
    const val DAYS_PER_STAGE = 5

    /** Nine stars, one every ten days, then the black hole cycle from day 90. */
    const val TIER_DAYS = 10
    const val TIER_COUNT = 10
    const val BLACK_HOLE_TIER = 9
    const val FIRST_FORM = 9
    const val FORM_COUNT = 7
    const val STAR_COUNT = FIRST_FORM + FORM_COUNT

    /** Streak day on which each black hole form unlocks: Collapse, V723 Mon, M33 X-7, Sagittarius A*, M87*, OJ 287, TON 618 (smallest to largest, after Kurzgesagt's size comparison). */
    val FORM_UNLOCK_DAYS: List<Int> = listOf(90, 100, 130, 170, 220, 280, 365)

    fun stageFor(totalStreak: Int): Int = (if (totalStreak < 0) 0 else totalStreak) / DAYS_PER_STAGE

    /** The tier (0..9) a streak is in. */
    fun tierFor(total: Int): Int = (maxOf(0, total) / TIER_DAYS).coerceAtMost(BLACK_HOLE_TIER)

    /** The streak day a star unlocks on. */
    fun starUnlockDay(star: Int): Int =
        if (star < FIRST_FORM) star * TIER_DAYS else FORM_UNLOCK_DAYS[star - FIRST_FORM]

    fun isUnlocked(star: Int, total: Int): Boolean = star in 0 until STAR_COUNT && total >= starUnlockDay(star)

    /** The newest star a streak has reached. */
    fun autoStar(total: Int): Int {
        var best = 0
        for (s in 0 until STAR_COUNT) if (total >= starUnlockDay(s)) best = s
        return best
    }

    /** Every star a streak has unlocked, oldest first. */
    fun unlockedStars(total: Int): List<Int> = (0 until STAR_COUNT).filter { total >= starUnlockDay(it) }

    /** How many of the seven black hole forms a streak has unlocked. */
    fun formsUnlocked(total: Int): Int = FORM_UNLOCK_DAYS.count { total >= it }

    /** The next star to unlock and the days to go, or null once every star is unlocked. */
    fun nextUnlock(total: Int): Pair<Int, Int>? {
        for (s in 0 until STAR_COUNT) {
            val day = starUnlockDay(s)
            if (day > total) return s to (day - maxOf(0, total))
        }
        return null
    }

    /** How grown a star looks, 0..1: across its own span while it is the newest star, full once a newer one has unlocked. */
    fun heatFor(total: Int, star: Int): Float {
        if (star != autoStar(total)) return 1f
        val from = starUnlockDay(star)
        val to = if (star + 1 < STAR_COUNT) starUnlockDay(star + 1) else return 1f
        return ((total - from).toFloat() / (to - from).toFloat()).coerceIn(0f, 1f)
    }

    /**
     * [choice] is the star the player picked as their indicator, or -1 for "always the newest". A pick that is not
     * unlocked (yet, or any more after a broken streak) falls back to the newest star.
     */
    fun info(totalStreak: Int, runHasMend: Boolean, choice: Int = -1): FlameInfo {
        val total = if (totalStreak < 0) 0 else totalStreak
        val dayInStage = total % DAYS_PER_STAGE
        return FlameInfo(
            stage = total / DAYS_PER_STAGE,
            dayInStage = dayInStage,
            growth = dayInStage / (DAYS_PER_STAGE - 1).toFloat(),
            hasMendSeam = runHasMend,
            total = total,
            star = if (choice >= 0 && isUnlocked(choice, total)) choice else autoStar(total),
        )
    }

    /** The same streak shown with the player's chosen star. */
    fun withChoice(info: FlameInfo, choice: Int): FlameInfo =
        info.copy(star = if (choice >= 0 && isUnlocked(choice, info.total)) choice else autoStar(info.total))
}
