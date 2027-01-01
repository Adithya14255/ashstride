package com.ashstride.app.domain

import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SkyDaysTest {
    private val start = LocalDate.of(2026, 1, 1)
    private fun day(i: Int, steps: Int, mended: Boolean = false) = LedgerDay(start.plusDays(i.toLong()), steps, 7.0, 10_000, mended)

    @Test
    fun everyDayHasTheStarItsStreakHadThatEvening() {
        val days = (0 until 100).map { day(it, 11_000) }
        val all = SkyDays.all(days, start.plusDays(99))
        assertEquals(0, all.getValue(start).star)
        assertEquals(1, all.getValue(start.plusDays(9)).star)
        assertEquals(9, all.getValue(start.plusDays(89)).star)
        assertEquals(10, all.getValue(start.plusDays(99)).star)
        assertTrue(all.values.all { it.pure })
    }

    @Test
    fun missedMendedAndUnfinishedDays() {
        val days = (0 until 12).map { day(it, 11_000) } + day(12, 4_000, mended = true) + day(13, 15_000) + day(14, 3_000)
        val today = start.plusDays(14)
        val all = SkyDays.all(days, today)
        val mended = all.getValue(start.plusDays(12))
        assertEquals(StarState.MENDED, mended.state)
        assertEquals(13, mended.streak)
        assertFalse(mended.pure)
        assertTrue(all.getValue(start.plusDays(13)).great)
        // Today is not lost before it is over.
        val now = all.getValue(today)
        assertEquals(StarState.PENDING, now.state)
        assertEquals(14, now.streak)
        assertEquals(0.3f, now.fraction, 0.001f)
        // Seen from tomorrow it was missed.
        val later = SkyDays.all(days, today.plusDays(1)).getValue(today)
        assertEquals(StarState.MISSED, later.state)
        assertEquals(0, later.streak)
        // A gap yesterday means there is nothing left to keep today.
        val gap = SkyDays.all(days.filter { it.date != start.plusDays(13) }, today).getValue(today)
        assertEquals(0, gap.streak)
    }

    @Test
    fun theHoursOfADayAddUp() {
        val zone = ZoneId.of("Asia/Kolkata")
        val t = start.atStartOfDay(zone).toInstant().toEpochMilli()
        val samples = listOf(StepSample(t - 1, 9), StepSample(t, 10), StepSample(t + 7 * 3_600_000L, 300), StepSample(t + 7 * 3_600_000L + 900_000L, 200), StepSample(t + 24 * 3_600_000L, 7))
        val h = SkyDays.hours(start, samples, zone)!!
        assertEquals(24, h.size)
        assertEquals(10, h[0]); assertEquals(500, h[7]); assertEquals(510, h.sum())
        assertNull(SkyDays.hours(start.plusDays(5), samples, zone))
    }
}
