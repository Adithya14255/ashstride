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

    private fun everyFigure(): List<Challenge> =
        ChallengeType.values().filter { it != ChallengeType.DAYS_ABOVE }.map { card(it, steps = 1_000, km = 5.0) } +
            (1..7).map { card(ChallengeType.DAYS_ABOVE, steps = 1_000, days = it) }

    @Test
    fun aFigureStaysInsideItsRoundAndItsStarsKeepApart() {
        for (c in everyFigure()) {
            val stars = ShrineSky.figure(c)
            for ((x, y) in stars) assertTrue("${c.type} $x $y", x * x + y * y <= 0.85f * 0.85f)
            for (i in stars.indices) for (j in 0 until i) {
                val d = Math.hypot((stars[i].first - stars[j].first).toDouble(), (stars[i].second - stars[j].second).toDouble())
                assertTrue("${c.type} $i $j $d", d > 0.15)
            }
        }
    }

    @Test
    fun aFigureHasAStarForEveryStepOfItsPlan() {
        for (c in everyFigure()) {
            val plan = ShrineSky.plan(c, null)
            if (plan.shape != TrialShape.PEAK) assertEquals("${c.type}", plan.total, ShrineSky.figure(c).size)
        }
    }

    @Test
    fun theLinesOfAFigureReachEveryStar() {
        for (c in everyFigure()) {
            val n = ShrineSky.figure(c).size
            val reached = hashSetOf(0)
            repeat(n) { for ((a, b) in ShrineSky.lines(c)) { if (a in reached) reached += b; if (b in reached) reached += a } }
            assertEquals("${c.type}", (0 until n).toSet(), reached)
            assertTrue("${c.type}", ShrineSky.chief(c) in -1 until n)
        }
    }

    @Test
    fun theSummitOfTheOneGreatDayIsItsHighestStar() {
        val c = card(ChallengeType.SINGLE_DAY_PEAK, steps = 30_000)
        val stars = ShrineSky.figure(c)
        assertEquals(stars.indices.minByOrNull { stars[it].second }, ShrineSky.chief(c))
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
