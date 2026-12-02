package com.ashstride.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FlameEngineTest {

    @Test
    fun stageIsTotalStreakDividedByFive() {
        assertEquals(0, FlameEngine.stageFor(0))
        assertEquals(0, FlameEngine.stageFor(4))
        assertEquals(1, FlameEngine.stageFor(5))
        assertEquals(23, FlameEngine.stageFor(118))
        assertEquals(0, FlameEngine.stageFor(-3))
    }

    @Test
    fun aNewStarEveryTenDaysUpToTheBlackHole() {
        assertEquals(0, FlameEngine.autoStar(0))   // Protostar
        assertEquals(0, FlameEngine.autoStar(9))
        assertEquals(1, FlameEngine.autoStar(10))  // Brown Dwarf
        assertEquals(4, FlameEngine.autoStar(49))  // Blue Giant
        assertEquals(6, FlameEngine.autoStar(60))  // Supernova
        assertEquals(8, FlameEngine.autoStar(89))  // Pulsar
        assertEquals(9, FlameEngine.autoStar(90))  // Black hole: Collapse
        assertEquals(0, FlameEngine.autoStar(-5))
        assertEquals(9, FlameEngine.tierFor(95))
        assertEquals(3, FlameEngine.tierFor(30))
    }

    @Test
    fun blackHoleFormsUnlockOnTheirDays() {
        assertEquals(0, FlameEngine.formsUnlocked(89))
        assertEquals(1, FlameEngine.formsUnlocked(90))
        assertEquals(2, FlameEngine.formsUnlocked(100))
        assertEquals(2, FlameEngine.formsUnlocked(129))
        assertEquals(3, FlameEngine.formsUnlocked(130))
        assertEquals(4, FlameEngine.formsUnlocked(170))
        assertEquals(5, FlameEngine.formsUnlocked(220))
        assertEquals(6, FlameEngine.formsUnlocked(280))
        assertEquals(7, FlameEngine.formsUnlocked(365))
        assertEquals(15, FlameEngine.autoStar(365))
        assertEquals(12, FlameEngine.autoStar(199)) // forms 1-4 unlocked (Collapse, V723 Mon, M33 X-7, Sagittarius A*)
    }

    @Test
    fun unlockDaysAreStrictlyIncreasing() {
        for (s in 1 until FlameEngine.STAR_COUNT) {
            assertTrue(FlameEngine.starUnlockDay(s) > FlameEngine.starUnlockDay(s - 1))
        }
        assertEquals(0, FlameEngine.starUnlockDay(0))
        assertEquals(80, FlameEngine.starUnlockDay(8))
        assertEquals(90, FlameEngine.starUnlockDay(9))
        assertEquals(365, FlameEngine.starUnlockDay(15))
    }

    @Test
    fun choiceMustBeUnlockedOtherwiseTheNewestStarShows() {
        assertEquals(2, FlameEngine.info(118, false, choice = 2).star) // an old star is fine
        assertEquals(10, FlameEngine.info(118, false).star)            // auto: V723 Mon
        assertEquals(10, FlameEngine.info(118, false, choice = 14).star) // OJ 287 is still locked
        assertEquals(10, FlameEngine.info(118, false, choice = -1).star)
        assertEquals(9, FlameEngine.info(118, false, choice = 9).star)
        val live = FlameEngine.info(118, true)
        assertEquals(1, FlameEngine.withChoice(live, 1).star)
        assertTrue(FlameEngine.withChoice(live, 1).hasMendSeam)
        assertEquals(10, FlameEngine.withChoice(live, 15).star)
    }

    @Test
    fun unlockedStarsAndTheNextOne() {
        assertEquals(listOf(0, 1, 2), FlameEngine.unlockedStars(25))
        assertEquals(12, FlameEngine.unlockedStars(130).size) // nine stars plus three black hole forms
        assertEquals(1 to 4, FlameEngine.nextUnlock(6))
        assertEquals(9 to 1, FlameEngine.nextUnlock(89))
        assertEquals(10 to 10, FlameEngine.nextUnlock(90))
        assertEquals(15 to 1, FlameEngine.nextUnlock(364))
        assertNull(FlameEngine.nextUnlock(365))
    }

    @Test
    fun starGrowsAcrossItsSpanAndIsFullGrownOnceOvertaken() {
        assertEquals(0f, FlameEngine.heatFor(10, 1), 0.0001f)
        assertEquals(0.5f, FlameEngine.heatFor(15, 1), 0.0001f)
        assertEquals(1f, FlameEngine.heatFor(30, 1), 0.0001f)
        assertEquals(0.5f, FlameEngine.heatFor(115, 10), 0.0001f) // V723 Mon spans days 100 to 129
        assertEquals(1f, FlameEngine.heatFor(400, 15), 0.0001f)
    }

    @Test
    fun streakDaysGrowTheStarSlightlyEveryDay() {
        assertEquals(0f, FlameEngine.info(10, false).growth, 0.0001f)
        assertEquals(0.5f, FlameEngine.info(12, false).growth, 0.0001f)
        assertEquals(1f, FlameEngine.info(14, false).growth, 0.0001f)
        assertEquals(0f, FlameEngine.info(15, false).growth, 0.0001f)
        assertEquals(2, FlameEngine.info(12, false).dayInStage)
    }

    @Test
    fun mendSeamFollowsTheRun() {
        assertTrue(FlameEngine.info(251, true).hasMendSeam)
        assertFalse(FlameEngine.info(118, false).hasMendSeam)
    }
}
