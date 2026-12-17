package com.ashstride.app.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RingWaveformTest {

    @Test
    fun noAmplitudeMeansNoSpikes() {
        assertEquals(0f, RingWaveform.height(0.3f, 0.2f, 5, 0f), 0f)
    }

    @Test
    fun spikesAreNeverTallerThanTheAmplitudeOrNegative() {
        for (i in 0 until 400) {
            val h = RingWaveform.height(i / 400f, 0.37f, i, 12f)
            assertTrue(h >= 0f && h <= 12.0001f)
        }
    }

    @Test
    fun aWholeStepOfPhaseLoopsExactly() {
        for (i in 0 until 50) {
            assertEquals(RingWaveform.height(i / 50f, 0f, i, 12f), RingWaveform.height(i / 50f, 1f, i, 12f), 0.0005f)
        }
    }

    @Test
    fun theRingHasLoudBurstsAndQuietStretches() {
        val levels = (0 until 200).map { RingWaveform.burst(it / 200f, 0f) }
        assertTrue(levels.max() > 0.85f)
        assertTrue(levels.min() < 0.2f)
    }

    @Test
    fun noiseIsSteadyAndSpread() {
        assertEquals(RingWaveform.noise(7), RingWaveform.noise(7), 0f)
        val v = (0 until 200).map { RingWaveform.noise(it) }
        assertTrue(v.all { it in 0f..1f })
        assertTrue(v.max() - v.min() > 0.8f)
    }
}
