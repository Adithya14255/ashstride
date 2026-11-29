package com.ashstride.app.domain

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ShrineSkyTest {
    private val ws: LocalDate = LocalDate.of(2026, 11, 30)

    private fun card(type: ChallengeType, steps: Int = 0, days: Int = 0, km: Double = 0.0) =
        Challenge("2026-11-30:EASY", ws, ChallengeTier.EASY, type, 300, 0, BadgeRim.BRONZE, targetSteps = steps, targetDays = days, targetKm = km)

    @Test
    fun daysAboveLightsOneStarPerDay() {
        val c = card(ChallengeType.DAYS_ABOVE, steps = 10_000, days = 5)
        val p = ShrineSky.plan(c, ChallengeProgress(3.0, 5.0))
        assertEquals(TrialShape.DAYS, p.shape)
        assertEquals(5, p.total)
        assertEquals(3, p.lit)
        assertEquals(0f, p.partial, 0f)
        assertEquals(5, ShrineSky.plan(c, ChallengeProgress(7.0, 5.0)).lit)
    }

    @Test
    fun arcFillsInStepsAndTheNextStarGlowsPartly() {
        val c = card(ChallengeType.WEEKLY_TOTAL, steps = 80_000)
        val p = ShrineSky.plan(c, ChallengeProgress(40_000.0, 80_000.0))
        assertEquals(TrialShape.ARC, p.shape)
        assertEquals(ShrineSky.ARC_STARS, p.total)
        assertEquals(4, p.lit)
        assertEquals(0f, p.partial, 0.001f)
        val q = ShrineSky.plan(c, ChallengeProgress(45_000.0, 80_000.0))
        assertEquals(4, q.lit)
        assertEquals(0.5f, q.partial, 0.001f)
        val done = ShrineSky.plan(c, ChallengeProgress(90_000.0, 80_000.0))
        assertEquals(ShrineSky.ARC_STARS, done.lit)
        assertEquals(0f, done.partial, 0f)
    }

    @Test
    fun peakIsOneStarThatBrightens() {
        val c = card(ChallengeType.SINGLE_DAY_PEAK, steps = 30_000)
        val half = ShrineSky.plan(c, ChallengeProgress(15_000.0, 30_000.0))
        assertEquals(1, half.total)
        assertEquals(0, half.lit)
        assertEquals(0.5f, half.partial, 0.001f)
        val done = ShrineSky.plan(c, ChallengeProgress(31_000.0, 30_000.0))
        assertEquals(1, done.lit)
        assertEquals(1f, done.partial, 0f)
    }

    @Test
    fun everyChallengeTypeHasAShapeAndNoProgressMeansNothingLit() {
        for (t in ChallengeType.values()) {
            val c = card(t, steps = 1_000, days = 3, km = 5.0)
            val p = ShrineSky.plan(c, null)
            assertTrue(p.total >= 1)
            assertEquals(0, p.lit)
            assertEquals(0f, p.partial, 0f)
        }
        assertEquals(TrialShape.STREAK, ShrineSky.shapeOf(ChallengeType.CONTINUOUS_RUN))
        assertEquals(TrialShape.ARC, ShrineSky.shapeOf(ChallengeType.DISTANCE))
        assertEquals(TrialShape.ARC, ShrineSky.shapeOf(ChallengeType.WEEKEND_ONLY))
    }

    @Test
    fun historyMarksFollowTheStatus() {
        assertEquals(TrialMark.LIT, ShrineSky.markOf(WeekStatus.WON))
        assertEquals(TrialMark.COLD, ShrineSky.markOf(WeekStatus.LOST))
        assertEquals(TrialMark.EMPTY, ShrineSky.markOf(WeekStatus.SKIPPED))
        assertEquals(TrialMark.EMPTY, ShrineSky.markOf(WeekStatus.ACTIVE))
    }

    @Test
    fun sevenChaptersMapToSevenScenes() {
        assertEquals((0..6).toList(), (1..7).map { ShrineSky.sceneIndex("c$it") })
        assertEquals(0, ShrineSky.sceneIndex("nonsense"))
        assertEquals(6, ShrineSky.sceneIndex("c9"))
    }

    @Test
    fun featLaddersLightOneStarPerRungReached() {
        val none = FeatSummary.EMPTY
        for (l in FeatLadder.values()) assertEquals(0, ShrineSky.ladderLit(none, l))
        val two = FeatSummary(
            records = FeatEngine.rungs(FeatLadder.DAY_STEPS).take(2).map { FeatRecord(it, ws, 1, it.honor) },
            honorEarned = 0, bestDaySteps = 0.0, bestDayKm = 0.0, bestWeekSteps = 0.0,
        )
        assertEquals(2, ShrineSky.ladderLit(two, FeatLadder.DAY_STEPS))
        assertEquals(0, ShrineSky.ladderLit(two, FeatLadder.WEEK_STEPS))
    }

    @Test
    fun trialSkyPointsStayInsideAndNeverMoveWhenAStarIsAdded() {
        val few = ShrineSky.skyPoints(5)
        val many = ShrineSky.skyPoints(20)
        assertEquals(5, few.size)
        assertEquals(20, many.size)
        assertEquals(few, many.take(5))
        for (p in many) assertTrue(p.first in 0f..1f && p.second in 0f..1f)
        assertEquals(0, ShrineSky.skyPoints(0).size)
    }
}
