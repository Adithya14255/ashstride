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
        assertEquals(2, FlameEngine.formsUnlocked(169))
        assertEquals(3, FlameEngine.formsUnlocked(170))
        assertEquals(3, FlameEngine.formsUnlocked(249))
        assertEquals(4, FlameEngine.formsUnlocked(250))
        assertEquals(5, FlameEngine.formsUnlocked(365))
        assertEquals(13, FlameEngine.autoStar(365))
        assertEquals(11, FlameEngine.autoStar(199)) // forms 1-3 unlocked (Collapse, V723 Mon, Sagittarius A*)
    }

    @Test
    fun unlockDaysAreStrictlyIncreasing() {
        for (s in 1 until FlameEngine.STAR_COUNT) {
            assertTrue(FlameEngine.starUnlockDay(s) > FlameEngine.starUnlockDay(s - 1))
        }
        assertEquals(0, FlameEngine.starUnlockDay(0))
        assertEquals(80, FlameEngine.starUnlockDay(8))
        assertEquals(90, FlameEngine.starUnlockDay(9))
        assertEquals(365, FlameEngine.starUnlockDay(13))
    }

    @Test
    fun choiceMustBeUnlockedOtherwiseTheNewestStarShows() {
        assertEquals(2, FlameEngine.info(118, false, choice = 2).star) // an old star is fine
        assertEquals(10, FlameEngine.info(118, false).star)            // auto: V723 Mon
        assertEquals(10, FlameEngine.info(118, false, choice = 12).star) // M87* is still locked
        assertEquals(10, FlameEngine.info(118, false, choice = -1).star)
        assertEquals(9, FlameEngine.info(118, false, choice = 9).star)
        val live = FlameEngine.info(118, true)
        assertEquals(1, FlameEngine.withChoice(live, 1).star)
        assertTrue(FlameEngine.withChoice(live, 1).hasMendSeam)
        assertEquals(10, FlameEngine.withChoice(live, 13).star)
    }

    @Test
    fun unlockedStarsAndTheNextOne() {
        assertEquals(listOf(0, 1, 2), FlameEngine.unlockedStars(25))
        assertEquals(11, FlameEngine.unlockedStars(130).size) // nine stars plus two black hole forms
        assertEquals(1 to 4, FlameEngine.nextUnlock(6))
        assertEquals(9 to 1, FlameEngine.nextUnlock(89))
        assertEquals(10 to 10, FlameEngine.nextUnlock(90))
        assertEquals(13 to 1, FlameEngine.nextUnlock(364))
        assertNull(FlameEngine.nextUnlock(365))
    }

    @Test
    fun starGrowsAcrossItsSpanAndIsFullGrownOnceOvertaken() {
        assertEquals(0f, FlameEngine.heatFor(10, 1), 0.0001f)
        assertEquals(0.5f, FlameEngine.heatFor(15, 1), 0.0001f)
        assertEquals(1f, FlameEngine.heatFor(30, 1), 0.0001f)
        assertEquals(0.5f, FlameEngine.heatFor(135, 10), 0.0001f) // V723 Mon spans days 100 to 169
        assertEquals(1f, FlameEngine.heatFor(400, 13), 0.0001f)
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

    @Test
    fun unmendedFormsUnlockOnTheSameDaysButOnThePureStreak() {
        assertEquals(1, FlameEngine.pureUnlockDay(0))
        assertEquals(90, FlameEngine.pureUnlockDay(9))
        assertEquals(365, FlameEngine.pureUnlockDay(13))
        assertFalse(FlameEngine.isPureUnlocked(10, 99))
        assertTrue(FlameEngine.isPureUnlocked(10, 100))
        assertEquals(listOf(0, 1, 2), FlameEngine.pureStars(25))
        assertEquals("a best pure run of 132 earns the Collapse and V723 Mon forms", 11, FlameEngine.pureStars(132).size)
        assertTrue(FlameEngine.pureStars(0).isEmpty())
    }

    @Test
    fun theNewestStarShowsUnmendedWhileThePureRunHasReachedIt() {
        val clean = FlameEngine.info(118, false, pureStreak = 118, bestPure = 132)
        assertEquals(10, clean.star)
        assertTrue(clean.pure)
        assertFalse(clean.hasMendSeam)
        val mended = FlameEngine.info(251, true, pureStreak = 118, bestPure = 132)
        assertEquals(12, mended.star)
        assertFalse("pure run of 118 has not reached M87* (day 250)", mended.pure)
        assertTrue(mended.hasMendSeam)
    }

    @Test
    fun anUnmendedPickIsAnAchievementAndNeedsOnlyTheBestPureRun() {
        // Streak is mended up to 251 with a pure run of 5 now, but a pure run of 132 was once reached.
        val live = FlameEngine.info(251, true, pureStreak = 5, bestPure = 132)
        val pick = FlameEngine.withChoice(live, 10, pureChoice = true, pureStreak = 5, bestPure = 132, runHasMend = true)
        assertEquals(10, pick.star)
        assertTrue(pick.pure)
        assertFalse("an un-mended form never carries the mend thread", pick.hasMendSeam)
        // The same star in its ordinary form still shows the thread.
        val plain = FlameEngine.withChoice(live, 10, pureChoice = false, pureStreak = 5, bestPure = 132, runHasMend = true)
        assertFalse(plain.pure)
        assertTrue(plain.hasMendSeam)
        // A form that was never earned falls back to the newest star.
        val locked = FlameEngine.withChoice(live, 12, pureChoice = true, pureStreak = 5, bestPure = 132, runHasMend = true)
        assertEquals(12, locked.star)
        assertFalse("M87* itself is unlocked by the 251 streak, but its un-mended form is not", locked.pure)
    }

    @Test
    fun anUnmendedPickStaysWearableAfterTheStreakBreaks() {
        val broken = FlameEngine.info(3, false, pureStreak = 3, bestPure = 132)
        val pick = FlameEngine.withChoice(broken, 10, pureChoice = true, pureStreak = 3, bestPure = 132, runHasMend = false)
        assertEquals(10, pick.star)
        assertTrue(pick.pure)
        // The ordinary form of V723 Mon is locked at a streak of 3, and falls back to the newest star.
        assertEquals(0, FlameEngine.withChoice(broken, 10, pureChoice = false, pureStreak = 3, bestPure = 132).star)
    }

    @Test
    fun theNewestStarCanBeWornFlawlessAfterAMend() {
        // 240 days in all, 5 since the last Mender, 132 the longest run without one.
        assertEquals(11 to false, FlameEngine.resolve(240, 5, 132, -1, false))
        assertEquals("not reached without a Mender", 11 to false, FlameEngine.resolve(240, 5, 132, -1, true))
        assertEquals(11 to true, FlameEngine.resolve(240, 5, 170, -1, true))
        assertEquals("back to the mended form", 11 to false, FlameEngine.resolve(240, 5, 170, -1, false))
        val live = FlameEngine.info(240, runHasMend = true, pureStreak = 5, bestPure = 170)
        assertTrue(live.hasMendSeam)
        val worn = FlameEngine.withChoice(live, -1, pureChoice = true, pureStreak = 5, bestPure = 170, runHasMend = true)
        assertTrue(worn.pure && !worn.hasMendSeam)
    }
}
