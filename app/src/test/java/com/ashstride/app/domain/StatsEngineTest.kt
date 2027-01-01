package com.ashstride.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class StatsEngineTest {
    private fun day(date: String, steps: Int, goal: Int = 10_000) =
        LedgerDay(LocalDate.parse(date), steps, steps * 0.001, goal)

    private val today = LocalDate.of(2026, 11, 30)
    private val ledger = listOf(
        day("2026-11-16", 10_000), // Monday
        day("2026-11-17", 20_000), // Tuesday
        day("2026-11-23", 6_000),  // Monday
    )

    @Test fun totalsAndAverages() {
        val s = StatsEngine.summarize(ledger, today)
        assertEquals(3, s.days)
        assertEquals(36_000L, s.totalSteps)
        assertEquals(12_000, s.averageSteps)
        assertEquals(2, s.daysMet)
    }

    @Test fun dayOfWeekAverageIsMondayFirst() {
        val s = StatsEngine.summarize(ledger, today)
        assertEquals(8_000, s.dayOfWeekAverage[0])
        assertEquals(20_000, s.dayOfWeekAverage[1])
        assertEquals(0, s.dayOfWeekAverage[2])
    }

    @Test fun recordsAreFound() {
        val s = StatsEngine.summarize(ledger, today)
        assertEquals(20_000, s.bestDay?.steps)
        assertEquals(30_000L, s.bestWeek?.steps)
        assertEquals(LocalDate.of(2026, 11, 16), s.bestWeek?.start)
        assertEquals(36_000L, s.bestMonth?.steps)
    }

    @Test fun monthlyHasTwelveEntriesEndingThisMonth() {
        val s = StatsEngine.summarize(ledger, today)
        assertEquals(12, s.monthly.size)
        assertEquals(YearMonth.of(2026, 11), s.monthly.last().month)
        assertEquals(36_000L, s.monthly.last().steps)
        assertEquals(0L, s.monthly.first().steps)
    }

    @Test fun todayIsExcludedFromAveragesButCountedInTotals() {
        val withToday = ledger + day("2026-11-30", 4_000)
        val s = StatsEngine.summarize(withToday, today)
        assertEquals(40_000L, s.totalSteps)
        assertEquals(12_000, s.averageSteps)
    }

    @Test fun emptyLedgerIsSafe() {
        val s = StatsEngine.summarize(emptyList(), today)
        assertEquals(0, s.days)
        assertEquals(0, s.averageSteps)
        assertNull(s.bestDay)
        assertNull(s.bestWeek)
    }

    @Test fun calendarStartsOnMonday() {
        val nov = CalendarGrid.weeks(YearMonth.of(2026, 11)) // 1 Nov 2026 is a Sunday
        assertEquals(6, nov.size)
        assertNull(nov[0][5])
        assertEquals(LocalDate.of(2026, 11, 1), nov[0][6])
        val feb = CalendarGrid.weeks(YearMonth.of(2027, 2)) // 1 Feb 2027 is a Monday, 28 days
        assertEquals(4, feb.size)
        assertEquals(LocalDate.of(2027, 2, 1), feb[0][0])
    }

    /** However the calendar is cut into weeks, the record can never be smaller than one of them. */
    @Test fun theBestWeekIsTheBestSevenDaysInARow() {
        val days = TestData.seed()
        val best = StatsEngine.bestSevenDays(days)!!
        assertEquals(7L, java.time.temporal.ChronoUnit.DAYS.between(best.start, best.end) + 1)
        assertEquals(best.steps, days.filter { it.date >= best.start && it.date <= best.end }.sumOf { it.steps.toLong() })
        for (first in java.time.DayOfWeek.entries) {
            val weeks = days.groupBy { it.date.with(java.time.temporal.TemporalAdjusters.previousOrSame(first)) }.values.map { w -> w.sumOf { it.steps.toLong() } }
            org.junit.Assert.assertTrue("$first", weeks.max() <= best.steps)
        }
        // The page with the feats says the same as the page with the records and the card.
        assertEquals(best.steps.toDouble(), FeatEngine.evaluate(days).best(FeatLadder.WEEK_STEPS), 0.0)
        assertEquals(best, StatsEngine.summarize(days, TestData.TODAY).bestWeek)
    }

    @Test fun aWeekRoundTheTimeTheVigilsMovedToMondayIsWhole() {
        // 23 to 29 November 2026: the old record weeks cut this one in two.
        val days = (23..29).map { day("2026-11-$it", if (it == 26) 52_626 else 15_000) }
        val best = StatsEngine.summarize(days, LocalDate.of(2026, 12, 28)).bestWeek!!
        assertEquals(142_626L, best.steps)
        assertEquals(LocalDate.of(2026, 11, 23), best.start)
    }

    @Test fun daysWithNothingStoredCountAsNone() {
        val best = StatsEngine.bestSevenDays(listOf(day("2026-01-01", 5), day("2026-01-07", 6), day("2026-01-08", 7), day("2026-02-01", 9)))!!
        assertEquals(13L, best.steps)
        assertEquals(LocalDate.of(2026, 1, 2), best.start)
    }
}
