package com.ashstride.app.domain

import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.hypot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StarChartTest {
    /** JUnit's assertTrue takes the message first; this keeps the call sites readable. */
    private fun check(condition: Boolean, message: String = "") = assertTrue(message, condition)

    private fun day(date: String, steps: Int, goal: Int = 10_000, mended: Boolean = false) =
        LedgerDay(LocalDate.parse(date), steps, 0.0, goal, mended)

    @Test
    fun everyMonthHasExactlyOneBeast() {
        assertEquals(12, Constellations.ALL.size)
        assertEquals((1..12).toList(), Constellations.ALL.map { it.month })
        for (m in 1..12) assertEquals(m, Constellations.forMonth(m).month)
        assertEquals(12, Constellations.ALL.map { it.latin }.toSet().size)
    }

    @Test
    fun everyBeastGivesOneStarPerDayInsideTheUnitSquare() {
        for (beast in Constellations.ALL) {
            check(beast.path.size >= 8, "${beast.latin} needs a real outline")
            for (n in 28..31) {
                val stars = Constellations.starsFor(beast, n)
                assertEquals("${beast.latin} with $n days", n.toLong(), stars.size.toLong())
                for (p in stars) {
                    check(p.x in 0f..1f && p.y in 0f..1f, "${beast.latin} star outside the unit square: $p")
                }
                // Consecutive days are joined by a line, so no two neighbours may sit on top of each other.
                for (i in 1 until stars.size) {
                    val gap = hypot(stars[i].x - stars[i - 1].x, stars[i].y - stars[i - 1].y)
                    check(gap > 0.015f, "${beast.latin} stars ${i} and ${i + 1} are only $gap apart")
                }
                assertEquals(beast.path.first(), stars.first())
                assertEquals(beast.path.last().x, stars.last().x, 0.0001f)
                assertEquals(beast.path.last().y, stars.last().y, 0.0001f)
            }
        }
    }

    @Test
    fun magnitudeFollowsTheDaysOwnGoal() {
        assertEquals(StarMagnitude.SMALL, StarChart.magnitude(10_000, 10_000))
        assertEquals(StarMagnitude.SMALL, StarChart.magnitude(14_999, 10_000))
        assertEquals(StarMagnitude.LARGE, StarChart.magnitude(15_000, 10_000))
        assertEquals(StarMagnitude.LARGE, StarChart.magnitude(19_999, 10_000))
        assertEquals(StarMagnitude.BRILLIANT, StarChart.magnitude(20_000, 10_000))
        assertEquals(StarMagnitude.BRILLIANT, StarChart.magnitude(52_651, 10_000))
        // A bigger goal moves the thresholds with it.
        assertEquals(StarMagnitude.SMALL, StarChart.magnitude(20_000, 15_000))
        assertEquals(StarMagnitude.LARGE, StarChart.magnitude(22_500, 15_000))
        assertEquals(StarMagnitude.SMALL, StarChart.magnitude(50_000, 0))
    }

    @Test
    fun stateOfCoversEveryKindOfDay() {
        val today = LocalDate.parse("2026-11-29")
        assertEquals(StarState.MET, StarChart.stateOf(day("2026-11-10", 11_000), LocalDate.parse("2026-11-10"), today))
        assertEquals(StarState.MISSED, StarChart.stateOf(day("2026-11-11", 4_000), LocalDate.parse("2026-11-11"), today))
        assertEquals(StarState.MENDED, StarChart.stateOf(day("2026-11-12", 4_000, mended = true), LocalDate.parse("2026-11-12"), today))
        assertEquals(StarState.MET, StarChart.stateOf(day("2026-11-13", 12_000, mended = true), LocalDate.parse("2026-11-13"), today))
        assertEquals(StarState.PENDING, StarChart.stateOf(day("2026-11-29", 3_000), today, today))
        assertEquals(StarState.MET, StarChart.stateOf(day("2026-11-29", 10_000), today, today))
        assertEquals(StarState.FUTURE, StarChart.stateOf(null, LocalDate.parse("2026-11-30"), today))
        assertEquals(StarState.NO_DATA, StarChart.stateOf(null, LocalDate.parse("2025-06-01"), today))
        assertEquals(StarState.PENDING, StarChart.stateOf(null, today, today))
    }

    @Test
    fun aMonthHasOneStarPerDayWithTheRightStates() {
        val today = LocalDate.parse("2026-11-29")
        val days = listOf(
            day("2026-11-01", 25_000),
            day("2026-11-02", 3_000),
            day("2026-11-03", 4_000, mended = true),
            day("2026-11-04", 15_500),
        ).associateBy { it.date }
        val stars = StarChart.stars(YearMonth.of(2026, 11), days, today)
        assertEquals(30, stars.size)
        assertEquals((1..30).toList(), stars.map { it.day })
        assertEquals(StarState.MET, stars[0].state)
        assertEquals(StarMagnitude.BRILLIANT, stars[0].magnitude)
        assertEquals(StarState.MISSED, stars[1].state)
        assertEquals(StarState.MENDED, stars[2].state)
        assertEquals(StarMagnitude.SMALL, stars[2].magnitude)
        assertEquals(StarMagnitude.LARGE, stars[3].magnitude)
        check(stars[28].isToday)
        assertEquals(StarState.FUTURE, stars[29].state)
        assertEquals(3, StarChart.litCount(stars))
    }

    @Test
    fun litCountCountsMetAndMendedDays() {
        val today = LocalDate.parse("2026-11-29")
        val days = listOf(day("2026-11-01", 11_000), day("2026-11-02", 1_000), day("2026-11-03", 2_600, mended = true))
            .associateBy { it.date }
        val stars = StarChart.stars(YearMonth.of(2026, 11), days, today)
        assertEquals(2, StarChart.litCount(stars))
    }

    @Test
    fun linksJoinConsecutiveLitDaysAndMendsMakeGoldThreads() {
        val today = LocalDate.parse("2026-11-29")
        val days = listOf(
            day("2026-11-01", 11_000), day("2026-11-02", 12_000), day("2026-11-03", 4_000, mended = true),
            day("2026-11-04", 11_000), day("2026-11-05", 1_000), day("2026-11-06", 11_000),
        ).associateBy { it.date }
        val stars = StarChart.stars(YearMonth.of(2026, 11), days, today)
        val links = StarChart.links(stars)
        assertEquals(listOf(0 to 1, 1 to 2, 2 to 3), links.map { it.from to it.to })
        assertEquals(listOf(false, true, true), links.map { it.gold })
        // Every link joins day d - 1 to day d.
        check(links.all { it.to == it.from + 1 })
    }

    @Test
    fun brightestStarIsTheBiggestMetDayEarliestOnATie() {
        val today = LocalDate.parse("2026-11-29")
        val days = listOf(
            day("2026-11-01", 12_000), day("2026-11-02", 31_000), day("2026-11-03", 31_000), day("2026-11-04", 9_000),
        ).associateBy { it.date }
        val stars = StarChart.stars(YearMonth.of(2026, 11), days, today)
        assertEquals(1, StarChart.brightest(stars))
        val empty = StarChart.stars(YearMonth.of(2026, 11), emptyMap(), today)
        assertNull(StarChart.brightest(empty))
        assertNotNull(StarChart.brightest(stars))
    }

    @Test
    fun aMonthIsFinishedOnceItsLastDayIsBehindUs() {
        val m = YearMonth.of(2026, 10)
        check(StarChart.isFinished(m, LocalDate.parse("2026-11-01")))
        check(!StarChart.isFinished(m, LocalDate.parse("2026-10-31")))
        check(!StarChart.isFinished(YearMonth.of(2026, 11), LocalDate.parse("2026-11-29")))
    }

    @Test
    fun februaryGetsTwentyEightOrTwentyNineStars() {
        val today = LocalDate.parse("2030-01-01")
        assertEquals(28, StarChart.stars(YearMonth.of(2026, 2), emptyMap(), today).size)
        assertEquals(29, StarChart.stars(YearMonth.of(2028, 2), emptyMap(), today).size)
    }
}
