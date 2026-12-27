package com.ashstride.app.sync

import com.ashstride.app.data.db.DayEntry
import com.ashstride.app.data.db.StepBucket
import com.ashstride.app.domain.FeatEngine
import com.ashstride.app.domain.toLedger
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** An Android update makes the app read every day again. Nothing that comes back may shrink a day or take a badge away. */
class LedgerKeepsDaysTest {
    private val marathon = LocalDate.of(2026, 11, 26)
    private val later = LocalDate.of(2026, 12, 26)
    private val steps = 52_651

    private fun row(steps: Int, km: Double, date: LocalDate = marathon, source: String = SyncPlanner.SOURCE_HC) =
        DayEntry(date = date.toString(), steps = steps, distanceKm = km, source = source, goal = 10_000)

    private fun hasMarathon(r: DayEntry) = FeatEngine.evaluate(listOf(r).toLedger()).has("feat_day_km_42")

    /** One automatic re-read of [old], and the row that is stored afterwards. */
    private fun reread(old: DayEntry, steps: Int, hcKm: Double, buckets: List<Int> = emptyList()): DayEntry =
        SyncPlanner.buildRow(marathon, old, steps, SyncPlanner.kmOrEstimate(steps, hcKm, buckets), 10_000, today = later) ?: old

    @Test
    fun theMarathonDaySurvivesAReReadThatHasLostItsJog() {
        // What went wrong: without its 15-minute buckets the same day is worked out as a plain walk, under a marathon.
        val withoutJog = SyncPlanner.kmOrEstimate(steps, 37.0)
        assertTrue(withoutJog < 42.195)
        assertFalse(hasMarathon(row(steps, withoutJog)))
        // Now the stored day stands.
        val kept = reread(row(steps, 44.4), steps, 37.0)
        assertEquals(44.4, kept.distanceKm, 0.0)
        assertTrue(hasMarathon(kept))
    }

    @Test
    fun anEmptyOrPartialHealthConnectNeverShrinksADay() {
        assertEquals(row(steps, 44.4), reread(row(steps, 44.4), 0, 0.0))
        assertEquals(row(steps, 44.4), reread(row(steps, 44.4), 9_000, 6.0))
        // Today as well: Health Connect was emptied at noon and starts again from nothing.
        val today = row(15_000, 11.6, later)
        assertNull(SyncPlanner.buildRow(later, today, 500, 0.4, 10_000, today = later))
    }

    @Test
    fun aDayStillGrows() {
        val r = reread(row(8_000, 6.2), 12_000, 9.5)
        assertEquals(12_000, r.steps)
        assertEquals(9.5, r.distanceKm, 1e-9)
    }

    @Test
    fun aReReadWithTheJogBringsTheDistanceBack() {
        val lost = row(steps, steps * SyncPlanner.KM_PER_STEP)
        val r = reread(lost, steps, 37.0, listOf(2_600, 2_550, 2_550))
        assertTrue(hasMarathon(r))
    }

    @Test
    fun aRideCannotRaiseADayThatIsOver() {
        assertEquals(row(8_000, 6.2), reread(row(8_000, 6.2), 8_000, 60.0))
        // A real run may.
        assertEquals(12.0, reread(row(8_000, 6.2), 8_000, 12.0).distanceKm, 1e-9)
    }

    @Test
    fun aSourceThePersonChoseMayLowerADayButNotEmptyIt() {
        val old = row(20_000, 15.4)
        val r = SyncPlanner.buildRow(marathon, old, 12_000, 9.3, 10_000, replace = true, today = later)!!
        assertEquals(12_000, r.steps)
        assertEquals(9.3, r.distanceKm, 0.0)
        assertNull(SyncPlanner.buildRow(marathon, old, 0, 0.0, 10_000, replace = true, today = later))
        // The same steps keep the better distance.
        assertNull(SyncPlanner.buildRow(marathon, old, 20_000, 14.0, 10_000, replace = true, today = later))
        assertNull(SyncPlanner.buildRow(marathon, row(100, 0.1, source = SyncPlanner.SOURCE_IMPORTED), 900, 0.7, 10_000, replace = true, today = later))
    }

    @Test
    fun bucketsKeepTheFullerDay() {
        val day = 86_400_000L
        val dayOf = { ms: Long -> LocalDate.ofEpochDay(ms / day) }
        val stored = listOf(StepBucket(0, 2_500), StepBucket(900_000, 2_400), StepBucket(day, 100))
        val fresh = listOf(StepBucket(0, 300), StepBucket(day, 100), StepBucket(day + 900_000, 700), StepBucket(2 * day, 50))
        val merged = SyncPlanner.mergeBuckets(stored, fresh, replace = false, dayOf = dayOf)
        assertEquals(listOf(2_500, 2_400, 100, 700, 50), merged.map { it.steps })
        assertEquals(stored, SyncPlanner.mergeBuckets(stored, emptyList(), replace = false, dayOf = dayOf))
        assertEquals(listOf(300, 100, 700, 50), SyncPlanner.mergeBuckets(stored, fresh, replace = true, dayOf = dayOf).map { it.steps })
        assertEquals(listOf(5, 6), SyncPlanner.fullerDay(listOf(5, 6), listOf(10)))
        assertEquals(listOf(12), SyncPlanner.fullerDay(listOf(5, 6), listOf(12)))
    }

    @Test
    fun theLostMarathonDayIsPutRight() {
        val lost = row(steps, steps * SyncPlanner.KM_PER_STEP)
        val fixed = ConfirmedDays.corrected(lost)!!
        assertEquals(44.4, fixed.distanceKm, 0.0)
        assertEquals(steps, fixed.steps)
        assertTrue(hasMarathon(fixed))
        assertNull(ConfirmedDays.corrected(fixed)) // once
        assertNull(ConfirmedDays.corrected(row(steps, 44.9))) // never lowers
        assertNull(ConfirmedDays.corrected(row(9_000, 7.0))) // someone else's 26 November
        assertNull(ConfirmedDays.corrected(row(steps, 40.5, marathon.plusDays(1))))
    }
}
