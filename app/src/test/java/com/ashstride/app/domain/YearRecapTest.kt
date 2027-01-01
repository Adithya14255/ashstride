package com.ashstride.app.domain

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class YearRecapTest {
    private val km = listOf(0.0, 100.0, 1_000.0, 2_000.0, 9_000.0)

    @Test
    fun theYearAddsUpToTheLedger() {
        val seed = TestData.seed()
        val today = TestData.TODAY
        val r = YearRecapEngine.of(2026, seed, km, today)!!
        val own = seed.filter { it.date.year == 2026 && it.date <= today }
        assertEquals(own.size, r.days)
        assertEquals(own.sumOf { it.steps.toLong() }, r.steps)
        assertEquals(own.sumOf { it.distanceKm }, r.km, 0.001)
        assertEquals(own.maxOf { it.steps }, r.best.steps)
        assertEquals(12, r.months.size)
        assertEquals(r.days, r.months.sumOf { it.days })
        assertEquals(0f, r.months[11].light, 0f)
        assertEquals(StreakEngine.summary(seed, today).total, r.endStreak)
        assertTrue(r.longestStreak >= r.endStreak)
        assertNotNull(r.bestWeekday)
        // A place counts for the year it was reached in, once.
        val before = YearRecapEngine.of(2025, seed, km, today)!!
        assertTrue(before.places.intersect(r.places.toSet()).isEmpty())
        assertEquals(before.places + r.places, (0..r.farthest).toList())
    }

    @Test
    fun aFewDaysAreNoStory() {
        val days = (1..6).map { TestData.d("2026-01-0$it", 12_000) }
        assertNull(YearRecapEngine.of(2026, days, km, LocalDate.of(2026, 1, 6)))
        assertNull(YearRecapEngine.of(2024, TestData.seed(), km, TestData.TODAY))
        val r = YearRecapEngine.of(2026, days + TestData.d("2026-01-07", 12_000), km, LocalDate.of(2026, 1, 7))!!
        assertNull(r.bestWeekday)
        assertEquals(7, r.endStreak)
        assertEquals(listOf(0), r.places)
    }

    @Test
    fun aStreakThatWasBrokenOnTheLastDayIsOverInTheYearThatIsOver() {
        val days = (20..30).map { TestData.d("2025-12-$it", 12_000) } + TestData.d("2025-12-31", 100)
        val r = YearRecapEngine.of(2025, days, km, LocalDate.of(2026, 3, 1))!!
        assertEquals(0, r.endStreak)
        assertEquals(11, r.longestStreak)
        // While the last day is still running, the streak is alive.
        assertEquals(11, YearRecapEngine.of(2025, days, km, LocalDate.of(2025, 12, 31))!!.endStreak)
    }

    @Test
    fun distancesAreComparedWithThingsPeopleKnow() {
        assertEquals("Every road starts like this.", YearRecapEngine.compare(12.0))
        assertEquals("The length of a marathon.", YearRecapEngine.compare(43.0))
        assertEquals("9% of the way round the Earth.", YearRecapEngine.compare(4_007.5 * 0.9).replace("9.0", "9"))
        assertEquals("10% of the way round the Earth.", YearRecapEngine.compare(4_007.5))
    }

    @Test
    fun aMonthIsFullOnlyWhenNoneOfItsDaysIsMissing() {
        fun month(m: Int, days: IntRange) = days.map { TestData.d("2026-%02d-%02d".format(m, it), 12_000) }
        val days = month(1, 1..31) + month(2, 1..27) + month(3, 5..31) + month(4, 1..29) + TestData.d("2026-04-30", 4_000).copy(mended = true)
        val r = YearRecapEngine.of(2026, days, km, LocalDate.of(2026, 5, 2))!!
        assertEquals(listOf(1, 4), r.full)
        // March began on the fifth: every recorded day was kept, but not every day of the month.
        assertEquals(1f, r.months[2].light, 0f)
    }
}
