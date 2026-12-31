package com.ashstride.app.domain

import com.ashstride.app.ui.shrine.GoalText
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The feats of a week, a month and a year, and the way to the next one. */
class GoalsTest {
    private fun days(from: String, to: String, steps: Int = 12_000, km: Double = 9.0): List<LedgerDay> {
        val end = LocalDate.parse(to)
        return generateSequence(LocalDate.parse(from)) { it.plusDays(1) }.takeWhile { it <= end }.map { LedgerDay(it, steps, km, 10_000) }.toList()
    }
    private fun List<LedgerDay>.first(id: String) = FeatEngine.evaluate(this).records.single { it.def.id == id }.firstDate

    @Test fun everyLadderHasFourRisingRungsWithTheirOwnNames() {
        for (l in FeatLadder.values()) {
            val r = FeatEngine.rungs(l)
            assertEquals("$l", 4, r.size)
            assertEquals(listOf(BadgeRim.BRONZE, BadgeRim.SILVER, BadgeRim.GOLD, BadgeRim.PRISMATIC), r.map { it.rim })
            for ((a, b) in r.zipWithNext()) assertTrue("$l", a.threshold < b.threshold && a.honor < b.honor)
            for (d in r) assertTrue("${d.glyph} is too long for its ribbon", d.glyph.length in 1..6)
        }
        assertEquals(FeatEngine.DEFS.size, FeatEngine.DEFS.map { it.id }.toSet().size)
        assertEquals(FeatEngine.DEFS.size, FeatEngine.DEFS.map { it.title }.toSet().size)
    }

    @Test fun whatEachFeatAsksForIsSaidPlainly() {
        fun say(id: String) = FeatEngine.DEFS.single { it.id == id }.description
        assertEquals("30,000 steps in one day", say("feat_day_steps_30000"))
        assertEquals("24.1 km in one day", say("feat_day_km_24"))
        assertEquals("100 km in 7 days", say("feat_week_km_100"))
        assertEquals("500,000 steps in one month", say("feat_month_steps_500000"))
        assertEquals("3,600 km in one year", say("feat_year_km_3600"))
        assertEquals("300 days kept in one year", say("feat_year_days_300"))
        assertEquals("1 fully lit month in one year", say("feat_year_months_1"))
        assertEquals("12 fully lit months in one year", say("feat_year_months_12"))
    }

    @Test fun aHeightIsReachedOnTheDayTheSumGetsThere() {
        val year = days("2026-01-01", "2026-12-31", steps = 14_000, km = 10.5)
        assertEquals(LocalDate.of(2026, 1, 18), year.first("feat_month_steps_250000")) // 18 x 14,000 = 252,000
        assertEquals(LocalDate.of(2026, 1, 18), year.first("feat_month_km_180"))
        assertEquals(LocalDate.of(2026, 4, 10), year.first("feat_year_days_100"))
        assertEquals(LocalDate.of(2026, 12, 31), year.first("feat_year_days_365"))
        assertEquals(LocalDate.of(2026, 1, 31), year.first("feat_year_months_1"))
        assertEquals(LocalDate.of(2026, 6, 30), year.first("feat_year_months_6"))
        assertEquals(LocalDate.of(2026, 12, 31), year.first("feat_year_months_12"))
        val s = FeatEngine.evaluate(year)
        assertTrue(s.has("feat_year_steps_5000000")) // 5,110,000
        assertFalse(s.has("feat_month_steps_500000")) // 434,000 at most
        assertEquals(12.0, s.best(FeatLadder.YEAR_MONTHS), 0.0)
        assertEquals(365.0, s.best(FeatLadder.YEAR_DAYS), 0.0)
    }

    @Test fun nothingIsCarriedFromOneMonthOrYearIntoTheNext() {
        val s = FeatEngine.evaluate(days("2026-12-16", "2027-01-15", steps = 14_000))
        assertFalse(s.has("feat_month_steps_250000"))
        assertEquals(16.0, s.best(FeatLadder.YEAR_DAYS), 0.0)
        assertFalse(s.has("feat_year_months_1"))
    }

    @Test fun aDayThatWasMissedIsNotCounted() {
        val month = days("2026-12-01", "2026-12-31").map { if (it.date.dayOfMonth == 9) it.copy(steps = 900) else it }
        val s = FeatEngine.evaluate(month)
        assertEquals(30.0, s.best(FeatLadder.YEAR_DAYS), 0.0)
        assertEquals(0.0, s.best(FeatLadder.YEAR_MONTHS), 0.0)
    }

    @Test fun anySevenDaysInARowCountForTheKilometres() {
        // Thursday to Wednesday: neither calendar week has more than 48 km of it.
        val s = FeatEngine.evaluate(days("2026-12-10", "2026-12-16", km = 12.0))
        assertEquals(84.0, s.best(FeatLadder.WEEK_DISTANCE), 0.001)
        assertTrue(s.has("feat_week_km_70"))
        // A gap makes it more than seven days.
        assertFalse(FeatEngine.evaluate(days("2026-12-10", "2026-12-13", km = 12.0) + days("2026-12-17", "2026-12-20", km = 12.0)).has("feat_week_km_70"))
    }

    @Test fun honorNeverFallsWhileYouWalk() {
        val all = days("2025-10-01", "2026-12-31").mapIndexed { i, d -> d.copy(steps = 9_000 + (i * 7_919) % 17_000, distanceKm = 6.0 + (i * 31) % 13) }
        var before = 0
        for (n in 1..all.size step 3) {
            val now = FeatEngine.evaluate(all.take(n)).honorEarned
            assertTrue("after $n days: $now < $before", now >= before)
            before = now
        }
    }

    private fun goals(span: FeatSpan, days: List<LedgerDay>, today: String) = GoalRules.of(span, days, FeatEngine.evaluate(days), LocalDate.parse(today))

    @Test fun theNextHeightAndTheWayToIt() {
        // Monday 14 to Friday 18 December 2026: 75,000 steps, and three days left with the Friday itself.
        val g = goals(FeatSpan.WEEK, days("2026-12-14", "2026-12-18", steps = 15_000, km = 11.0), "2026-12-18")
        val steps = g.single { it.ladder == FeatLadder.WEEK_STEPS }
        assertEquals(75_000.0, steps.value, 0.0)
        assertEquals("feat_week_steps_100000", steps.next?.id)
        assertTrue(steps.new && steps.possible)
        assertEquals("8,400 steps a day gets you there", GoalText.way(steps, 3))
        assertEquals("5.0 km a day gets you there", GoalText.way(g.single { it.ladder == FeatLadder.WEEK_DISTANCE }, 3))
        assertEquals("3 days left, today included", GoalText.time(FeatSpan.WEEK, LocalDate.of(2026, 12, 18)))
        assertEquals("Today is the last day", GoalText.time(FeatSpan.WEEK, LocalDate.of(2026, 12, 20)))
    }

    @Test fun whatNobodyCanWalkIsSaidToBeOutOfReach() {
        val g = goals(FeatSpan.MONTH, days("2026-12-01", "2026-12-30", steps = 3_000), "2026-12-30").single { it.ladder == FeatLadder.MONTH_STEPS }
        assertFalse(g.possible)
        assertEquals("Out of reach this month. It starts anew next month.", GoalText.way(g, 2))
    }

    @Test fun daysAndMonthsOfTheYear() {
        // 1 January to 20 December, every day kept, the 20th too: 354 days, 11 left.
        val whole = days("2026-01-01", "2026-12-20")
        var g = goals(FeatSpan.YEAR, whole, "2026-12-20")
        assertEquals("11 more days to keep", GoalText.way(g.single { it.ladder == FeatLadder.YEAR_DAYS }, 12))
        assertEquals("1 more month to fill", GoalText.way(g.single { it.ladder == FeatLadder.YEAR_MONTHS }, 12))
        // One missed day, and neither can be done any more.
        g = goals(FeatSpan.YEAR, whole.map { if (it.date == LocalDate.of(2026, 12, 4)) it.copy(steps = 100) else it }, "2026-12-20")
        assertFalse(g.single { it.ladder == FeatLadder.YEAR_DAYS }.possible)
        assertFalse(g.single { it.ladder == FeatLadder.YEAR_MONTHS }.possible)
        // Everything reached: nothing comes next.
        g = goals(FeatSpan.YEAR, days("2026-01-01", "2026-12-31"), "2026-12-31")
        assertNull(g.single { it.ladder == FeatLadder.YEAR_DAYS }.next)
        assertNull(g.single { it.ladder == FeatLadder.YEAR_MONTHS }.next)
    }

    @Test fun anEmptyLedgerHasGoalsToo() {
        for (span in FeatSpan.values()) {
            val g = goals(span, emptyList(), "2026-12-18")
            assertTrue(g.isNotEmpty() && g.all { it.value == 0.0 && it.next?.rung == 0 && it.new })
        }
    }
}
