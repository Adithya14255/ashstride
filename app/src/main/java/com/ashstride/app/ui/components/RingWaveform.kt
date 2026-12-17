package com.ashstride.app.ui.components

import kotlin.math.PI
import kotlin.math.floor
import kotlin.math.sin

/**
 * The steps ring of TON 618 drawn like an audio waveform: a clean line with fine spikes standing out on both sides of it, in
 * slow bursts that drift round the ring. This is only the arithmetic: how tall the spike at one place is.
 */
internal object RingWaveform {
    /** A fixed pseudo-random number in 0..1 for spike [index]. */
    fun noise(index: Int): Float {
        val s = sin(index * 12.9898 + 78.233) * 43758.5453
        return (s - floor(s)).toFloat()
    }

    /** How loud the ring is [turn] (0..1) of the way round: slow bursts with quieter stretches between, 0..1. */
    fun burst(turn: Float, phase: Float): Float {
        val a = 0.5 + 0.5 * sin(2.0 * PI * (2.0 * turn - phase))
        val b = 0.5 + 0.5 * sin(2.0 * PI * (3.0 * turn + 1.0 * phase + 0.2))
        return (0.12 + 0.88 * (a * a * 0.75 + 0.25 * a * b)).toFloat().coerceIn(0f, 1f)
    }

    /**
     * The height of the glint at [index], [turn] of the way round, at [phase] (a whole number of phase steps loops exactly).
     * [amp] is the tallest. Each glint rises and falls on its own beat, between 6 and 10 beats per phase step, like the bars of a
     * music track, inside the slow bursts that drift round the ring.
     */
    fun height(turn: Float, phase: Float, index: Int, amp: Float): Float {
        if (amp <= 0f) return 0f
        val grain = 0.30f + 0.70f * noise(index)
        val beats = 6 + index % 5
        val pulse = 0.5f + 0.5f * sin(2.0 * PI * (beats * phase + noise(index + 997))).toFloat()
        return amp * burst(turn, phase) * grain * (0.15f + 0.85f * pulse)
    }
}
