package com.ashstride.app.domain

import kotlin.math.ceil

/** Turns steps into minutes of walking, at the pace this person really walks. */
object WalkPace {
    /** Steps a minute for someone we know nothing about yet: an easy, steady walk. */
    const val USUAL = 100
    private const val SLOWEST = 70
    private const val FASTEST = 130

    /** A quarter of an hour with at least this many steps was mostly spent walking. */
    private const val WALKING_SLICE = 600

    /** A quarter of an hour of running says nothing about how fast somebody walks. */
    private const val RUNNING_SLICE = 1_950
    private const val FEW = 6
    private const val SLICE_MINUTES = 15

    /** Steps a minute, from the quarter hours in which the person was walking. Most of those are only partly walked, so the brisker ones count. */
    fun perMinute(samples: List<StepSample>): Int {
        val walks = samples.map { it.steps }.filter { it in WALKING_SLICE until RUNNING_SLICE }.sorted()
        if (walks.size < FEW) return USUAL
        return (walks[(walks.size - 1) * 3 / 4] / SLICE_MINUTES).coerceIn(SLOWEST, FASTEST)
    }

    /** Minutes for [steps], rounded up to five. */
    fun minutes(steps: Int, perMinute: Int): Int =
        if (steps <= 0) 0 else ceil(steps / perMinute.coerceAtLeast(1).toDouble() / 5.0).toInt() * 5

    /** "40 min", "1 h", "1 h 20 min". */
    fun words(minutes: Int): String = when {
        minutes < 60 -> "$minutes min"
        minutes % 60 == 0 -> "${minutes / 60} h"
        else -> "${minutes / 60} h ${minutes % 60} min"
    }
}
