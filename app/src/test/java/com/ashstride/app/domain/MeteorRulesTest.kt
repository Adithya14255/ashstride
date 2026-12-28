package com.ashstride.app.domain

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MeteorRulesTest {
    private val zone = ZoneId.of("Asia/Kolkata")
    private val anchor = LocalDate.of(2026, 12, 28)

    @Test
    fun theFirstShowerComesSoonAndTheOthersAreRare() {
        for (seed in 0L..300L) {
            val all = MeteorRules.showers(seed, anchor, anchor.plusYears(2), zone)
            assertTrue(ChronoUnit.DAYS.between(anchor, all.first().date) in 1..3)
            all.zipWithNext { a, b -> assertTrue(ChronoUnit.DAYS.between(a.date, b.date) in 14..35) }
        }
    }

    @Test
    fun aShowerIsAlwaysTheSameHoweverFarAheadYouLook() {
        val near = MeteorRules.showers(7, anchor, anchor.plusDays(60), zone)
        val far = MeteorRules.showers(7, anchor, anchor.plusDays(900), zone)
        assertEquals(near, far.take(near.size))
    }

    @Test
    fun everyShowerLastsTwoHoursOnQuartersAndNotAtNight() {
        for (z in listOf("Asia/Kolkata", "Europe/London", "America/New_York", "Asia/Kathmandu")) {
            for (s in MeteorRules.showers(11, anchor, anchor.plusYears(20), ZoneId.of(z))) {
                val from = Instant.ofEpochMilli(s.startMs).atZone(ZoneId.of(z))
                val midnight = s.date.atStartOfDay(ZoneId.of(z)).toInstant().toEpochMilli()
                assertEquals(0L, (s.startMs - midnight) % (15 * 60_000))
                assertEquals(2 * 3_600_000L, s.endMs - s.startMs)
                assertEquals(s.date, from.toLocalDate())
                val weekend = s.date.dayOfWeek in listOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)
                val m = from.hour * 60 + from.minute
                assertTrue("$from", if (weekend) m in 9 * 60..18 * 60 else m in 17 * 60..19 * 60)
            }
        }
    }

    @Test
    fun aStepInAShowerIsWorthAHundredTimesItsXp() {
        // 6,000 steps are 60 XP on any other day. The day pays those, the shower the other ninety-nine times.
        assertEquals(60, XpEngine.stepsXp(6_000, 10_000))
        assertEquals(6_000, XpEngine.stepsXp(6_000, 10_000) + MeteorRules.bonusXp(6_000, 10_000))
        assertEquals(12_000, XpEngine.stepsXp(6_000, 20_000) + MeteorRules.bonusXp(6_000, 20_000))
        assertEquals(0, MeteorRules.bonusXp(0, 10_000))
        assertEquals(MeteorRules.bonusXp(24_000, 10_000), MeteorRules.bonusXp(90_000, 10_000))
    }

    @Test
    fun onlyStepsInsideTheTwoHoursCount() {
        val s = MeteorRules.showers(3, anchor, anchor.plusDays(3), zone).first()
        val q = 15 * 60_000L
        val samples = listOf(StepSample(s.startMs - q, 500), StepSample(s.startMs, 1_000), StepSample(s.endMs - q, 2_000), StepSample(s.endMs, 4_000))
        assertEquals(3_000, MeteorRules.steps(s, samples))
        assertEquals(s, MeteorRules.current(listOf(s), s.startMs))
        assertNull(MeteorRules.current(listOf(s), s.endMs))
        assertEquals(s, MeteorRules.next(listOf(s), s.startMs - 1))
        assertNull(MeteorRules.next(listOf(s), s.startMs))
        assertEquals("2:00", MeteorRules.left(s, s.startMs))
        assertEquals("0:01", MeteorRules.left(s, s.endMs - 1))
        assertEquals("1:05", MeteorRules.left(s, s.endMs - 65 * 60_000L))
    }
}
