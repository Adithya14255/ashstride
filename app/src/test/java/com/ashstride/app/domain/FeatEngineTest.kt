package com.ashstride.app.domain

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FeatEngineTest {
    private val start = LocalDate.of(2026, 11, 21) // a Saturday

    private fun day(offset: Int, steps: Int, km: Double = steps * 0.00077) =
        LedgerDay(start.plusDays(offset.toLong()), steps, km, 10_000)

    @Test
    fun nothingWhenNoBigDays() {
        val s = FeatEngine.evaluate(listOf(day(0, 12_000), day(1, 15_000)))
        assertTrue(s.records.isEmpty())
        assertEquals(0, s.honorEarned)
        assertEquals(15_000.0, s.bestDaySteps, 0.0)
    }

    @Test
    fun firstTimePaysFullHonorAndLowerRungsUnlockToo() {
        // One 52,000-step day: every step rung unlocks and pays its first-time honor (10 + 25 + 60 + 150).
        val s = FeatEngine.evaluate(listOf(day(0, 52_000, 20.0)))
        for (id in listOf("feat_day_steps_20000", "feat_day_steps_30000", "feat_day_steps_40000", "feat_day_steps_50000")) assertTrue(id, s.has(id))
        // Distance 20 km reaches the 15 km rung only: +10. Week total 52,000 reaches nothing on the week ladder.
        assertEquals(10 + 25 + 60 + 150 + 10, s.honorEarned)
    }

    @Test
    fun repeatsPayLessDownToAFloor() {
        assertEquals(10, HonorRules.repeatHonor(10, 1))
        assertEquals(5, HonorRules.repeatHonor(10, 2))
        assertEquals(2, HonorRules.repeatHonor(10, 3))
        assertEquals(2, HonorRules.repeatHonor(10, 50))
        assertEquals(150, HonorRules.repeatHonor(150, 1))
        assertEquals(75, HonorRules.repeatHonor(150, 2))
        assertEquals(30, HonorRules.repeatHonor(150, 40))
        assertTrue(HonorRules.repeatHonor(25, 99) >= 5)
    }

    @Test
    fun onlyTheHighestRungOfADayPaysARepeat() {
        // Day 0: a 20k day (rung 1 first time = 10). Day 1: a 30k day: rung 2 first time (25); rung 1 is a lower rung
        // that was already earned, so it does not pay again.
        val s = FeatEngine.evaluate(listOf(day(0, 21_000, 5.0), day(1, 31_000, 5.0)))
        val steps = s.records.filter { it.def.ladder == FeatLadder.DAY_STEPS }
        assertEquals(10, steps.first { it.def.rung == 0 }.honorEarned)
        assertEquals(2, steps.first { it.def.rung == 0 }.times)
        assertEquals(25, steps.first { it.def.rung == 1 }.honorEarned)
    }

    @Test
    fun repeatingTheSameRungHalves() {
        val s = FeatEngine.evaluate(listOf(day(0, 21_000, 5.0), day(2, 22_000, 5.0), day(3, 23_000, 5.0)))
        val r = s.records.first { it.def.id == "feat_day_steps_20000" }
        assertEquals(3, r.times)
        assertEquals(10 + 5 + 2, r.honorEarned)
    }

    @Test
    fun distanceLadderUsesKilometres() {
        val s = FeatEngine.evaluate(listOf(day(0, 31_000, 24.5)))
        assertTrue(s.has("feat_day_km_15"))
        assertTrue(s.has("feat_day_km_24"))
        assertFalse(s.has("feat_day_km_35"))
    }

    @Test
    fun weekLadderSumsSaturdayToFriday() {
        // 7 days of 15,000 = 105,000 in one Saturday-Friday week: Century Week.
        val days = (0..6).map { day(it, 15_000, 8.0) }
        val s = FeatEngine.evaluate(days)
        assertTrue(s.has("feat_week_steps_100000"))
        assertFalse(s.has("feat_week_steps_120000"))
        // Steps split across two stat weeks with a gap: no stat bucket and no full 7-day calendar window reaches 100k.
        val split = listOf(0, 1, 2, 3, 7, 8, 9, 10).map { day(it, 15_000, 8.0) }
        assertFalse(FeatEngine.evaluate(split).has("feat_week_steps_100000"))
    }

    @Test
    fun ironWeekInSevenStatDays() {
        val days = (0..6).map { day(it, 20_000, 12.0) }
        val s = FeatEngine.evaluate(days)
        assertTrue(s.has("feat_week_steps_140000"))
        assertFalse(s.has("feat_week_steps_170000"))
    }

    @Test
    fun rollingSevenDaysCountsAcrossAWeekCutover() {
        // Seven consecutive days spanning the bridge stub (Nov 25–Dec 1): stat weeks split the total; rolling 7 does not.
        val base = LocalDate.of(2026, 11, 25)
        val days = (0..6).map { LedgerDay(base.plusDays(it.toLong()), 20_000, 12.0, 10_000) }
        val s = FeatEngine.evaluate(days)
        assertTrue(s.has("feat_week_steps_140000"))
        assertEquals(140_000.0, s.bestWeekSteps, 0.0)
    }

    @Test
    fun theNineDayBridgeWeekIsNotOneFeatWeek() {
        // Sat 21 to Sun 29 Nov 2026 is one 9-day CHALLENGE week. Nine days of 14,000 = 126,000 must not read as a 120k week.
        val days = (0..8).map { day(it, 14_000, 8.0) }
        val s = FeatEngine.evaluate(days)
        assertFalse(s.has("feat_week_steps_100000"))
        assertFalse(s.has("feat_week_steps_120000"))
        assertEquals(98_000.0, s.bestWeekSteps, 0.0) // Sat 21 to Fri 27
    }

    @Test
    fun nextRungIsTheLowestUnearned() {
        val s = FeatEngine.evaluate(listOf(day(0, 31_000, 5.0)))
        assertEquals("feat_day_steps_40000", FeatEngine.nextRung(s, FeatLadder.DAY_STEPS)?.id)
        assertEquals("feat_day_km_15", FeatEngine.nextRung(s, FeatLadder.DAY_DISTANCE)?.id)
    }

    @Test
    fun honorRedeemRules() {
        assertEquals(0, HonorRules.balance(50, 80))
        assertEquals(40, HonorRules.balance(140, 100))
        assertFalse(HonorRules.canRedeem(99, 0))
        assertTrue(HonorRules.canRedeem(100, 0))
        assertTrue(HonorRules.canRedeem(500, HonorRules.WEEKLY_LIMIT - 1))
        assertFalse(HonorRules.canRedeem(500, HonorRules.WEEKLY_LIMIT))
    }

    @Test
    fun aFeatOnRecordStaysEarnedWhenItsDayShrinks() {
        val days = listOf(day(0, 12_000), day(5, 52_651, 40.5))
        assertFalse(FeatEngine.evaluate(days).has("feat_day_km_42"))
        val s = FeatEngine.evaluate(days, mapOf("feat_day_km_42" to start.plusDays(5), "feat_day_km_35" to start))
        val r = s.records.single { it.def.id == "feat_day_km_42" }
        assertEquals(start.plusDays(5), r.firstDate)
        assertEquals(150, r.honorEarned)
        assertEquals(FeatEngine.evaluate(days).honorEarned + 150, s.honorEarned) // the 35 km one is in the ledger: not paid twice
        assertEquals(null, FeatEngine.nextRung(s, FeatLadder.DAY_DISTANCE))
        assertEquals(FeatEngine.evaluate(days), FeatEngine.evaluate(days, emptyMap()))
    }

    @Test
    fun aCelebratedFeatThatWasLostIsRecoveredOnItsBestDay() {
        val days = listOf(day(0, 12_000), day(5, 52_651, 40.5))
        val seen = setOf("feat_day_km_42", "feat_day_km_35", "feat_week_steps_100000")
        assertEquals(
            mapOf("feat_day_km_42" to start.plusDays(5), "feat_week_steps_100000" to FeatEngine.weekStepObservations(days).maxByOrNull { it.second }!!.first),
            FeatEngine.recover(days, seen, emptySet()),
        )
        assertTrue(FeatEngine.recover(days, seen, seen).isEmpty())
        assertTrue(FeatEngine.recover(days, emptySet(), emptySet()).isEmpty())
    }
}
