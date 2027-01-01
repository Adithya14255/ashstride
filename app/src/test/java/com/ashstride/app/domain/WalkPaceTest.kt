package com.ashstride.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WalkPaceTest {
    private fun of(vararg steps: Int) = steps.mapIndexed { i, s -> StepSample(i * 900_000L, s) }

    @Test
    fun aNewPersonWalksAtTheUsualPace() {
        assertEquals(100, WalkPace.perMinute(emptyList()))
        assertEquals(100, WalkPace.perMinute(of(1_500, 1_500, 1_500, 200, 90)))
    }

    @Test
    fun strollsRoundTheHouseAndRunsDoNotChangeThePace() {
        val walks = of(1_650, 1_650, 1_650, 1_650, 1_200, 700)
        assertEquals(110, WalkPace.perMinute(walks))
        assertEquals(110, WalkPace.perMinute(walks + of(40, 90, 150, 300, 2_600, 2_700)))
    }

    @Test
    fun thePaceStaysWithinWhatPeopleWalk() {
        assertEquals(70, WalkPace.perMinute(of(600, 610, 620, 630, 640, 650)))
        assertEquals(129, WalkPace.perMinute(of(1_949, 1_949, 1_949, 1_949, 1_949, 1_949)))
    }

    @Test
    fun minutesAreRoundedUpToFive() {
        assertEquals(0, WalkPace.minutes(0, 100))
        assertEquals(5, WalkPace.minutes(1, 100))
        assertEquals(40, WalkPace.minutes(4_000, 100))
        assertEquals(45, WalkPace.minutes(4_001, 100))
        assertEquals("40 min", WalkPace.words(40))
        assertEquals("1 h", WalkPace.words(60))
        assertEquals("1 h 20 min", WalkPace.words(80))
    }

    @Test
    fun theEveningAlertComesWhileThereIsTimeToWalk() {
        val s = NotifySettings() // 20:00, quiet from 22:00
        assertEquals(20 * 60, NotificationRules.atRiskFrom(s, 30))
        assertEquals(19 * 60 + 30, NotificationRules.atRiskFrom(s, 120))
        assertEquals(15 * 60, NotificationRules.atRiskFrom(s, 600))
        assertEquals(20 * 60, NotificationRules.atRiskFrom(s.copy(quietEnabled = false), 120))
        // An earlier time that was set by hand stays, and quiet hours after midnight count as the end of the day.
        assertEquals(12 * 60, NotificationRules.atRiskFrom(s.copy(atRiskMinutes = 12 * 60), 600))
        assertEquals(20 * 60, NotificationRules.atRiskFrom(s.copy(quietStartMinutes = 30), 200))
        val d = java.time.LocalDate.of(2026, 12, 28)
        assertTrue(NotificationRules.shouldAlertAtRisk(s, 19 * 60 + 30, 0, 12_000, 5, null, d, walkMinutes = 120))
        assertFalse(NotificationRules.shouldAlertAtRisk(s, 19 * 60 + 29, 0, 12_000, 5, null, d, walkMinutes = 120))
    }
}
