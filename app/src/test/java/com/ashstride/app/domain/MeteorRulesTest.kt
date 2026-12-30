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
    fun theOldSurprisesStayWhereTheyWere() {
        for (seed in 0L..300L) {
            val all = MeteorRules.surprises(seed, anchor, anchor.plusYears(2), zone)
            assertTrue(ChronoUnit.DAYS.between(anchor, all.first().date) in 1..3)
            all.zipWithNext { a, b -> assertTrue(ChronoUnit.DAYS.between(a.date, b.date) in 14..35) }
        }
    }

    @Test
    fun aShowerIsAlwaysTheSameHoweverFarAheadYouLook() {
        val near = MeteorRules.surprises(7, anchor, anchor.plusDays(60), zone)
        val far = MeteorRules.surprises(7, anchor, anchor.plusDays(900), zone)
        assertEquals(near, far.take(near.size))
    }

    @Test
    fun everyShowerLastsTwoHoursOnQuartersAndNotAtNight() {
        for (z in listOf("Asia/Kolkata", "Europe/London", "America/New_York", "Asia/Kathmandu")) {
            for (s in MeteorRules.surprises(11, anchor, anchor.plusYears(20), ZoneId.of(z))) {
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

    private val any = MeteorShower(0L, 7_200_000L, anchor)
    private val week = LocalDate.of(2027, 1, 4) // a Monday
    private fun at(day: LocalDate, hour: Int, minute: Int = 0, z: ZoneId = zone) = day.atTime(hour, minute).atZone(z).toInstant().toEpochMilli()
    private fun log(since: Long, vararg own: MeteorShower) = MeteorLog(since, null, own.toList())

    @Test
    fun everyWeekHasOneCometThatFallsOnSundayIfNobodyStartsIt() {
        for (z in listOf("Asia/Kolkata", "Europe/London", "America/New_York", "Asia/Kathmandu", "Australia/Lord_Howe").map(ZoneId::of)) {
            val all = log(at(week, 8, z = z)).showers(week.plusDays(363), z)
            assertEquals(52, all.size)
            for (s in all) {
                assertEquals(DayOfWeek.SUNDAY, s.date.dayOfWeek)
                assertTrue(s.gentle)
                assertEquals(12 * 3_600_000L, s.endMs - s.startMs)
            }
            for (d in 0L..6L) assertEquals(week, log(0L).comet(at(week.plusDays(d), 8, z = z), z)?.week)
        }
    }

    @Test
    fun startedOnceItIsGoneUntilMonday() {
        val now = at(week.plusDays(2), 18, 7)
        val before = log(at(week, 8))
        val own = MeteorRules.start(before.comet(now, zone)!!, now, zone)
        assertEquals(at(week.plusDays(2), 18), own.startMs)
        assertEquals(at(week.plusDays(2), 20, 15), own.endMs)
        assertEquals(false, own.gentle)
        val after = log(at(week, 8), own)
        for (d in 2L..6L) assertNull(after.comet(at(week.plusDays(d), 23), zone))
        assertEquals(week.plusWeeks(1), after.comet(at(week.plusWeeks(1), 0), zone)?.week)
        // The gentle one of that week does not come, the one of the next week does.
        assertEquals(listOf(own.ref, "gentle:${week.plusDays(13)}"), after.showers(week.plusDays(13), zone).map { it.ref })
        // What is written down is read again as it was.
        assertEquals(after, MeteorLog.read(listOf(MeteorLog.WEEKLY to "${at(week, 8)}", MeteorLog.STARTED to MeteorLog.started(own), MeteorLog.STARTED to "nonsense", MeteorLog.SEED to "x|y")))
    }

    @Test
    fun onSundayItCanStillBeStartedAndTheGentleOneEndsThere() {
        val sunday = week.plusDays(6)
        val before = log(at(week, 8))
        val now = at(sunday, 15)
        val own = MeteorRules.start(before.comet(now, zone)!!, now, zone)
        assertEquals(2 * 3_600_000L, own.endMs - own.startMs)
        val (gentle, strong) = log(at(week, 8), own).showers(sunday, zone)
        assertEquals(at(sunday, 9), gentle.startMs)
        assertEquals(own.startMs, gentle.endMs)
        assertEquals(own, strong)
        assertNull(before.comet(at(sunday, 21), zone))
        val early = MeteorRules.start(before.comet(at(sunday, 7), zone)!!, at(sunday, 7), zone)
        assertEquals(listOf(early), log(at(week, 8), early).showers(sunday, zone))
    }

    @Test
    fun whatCameBeforeTheCometsStaysAndNothingIsPaidForAWeekThatWasOver() {
        val since = at(week.plusDays(6), 22)
        val old = MeteorRules.surprises(11, week.minusDays(90), week.plusDays(6), zone)
        val log = MeteorLog(since, 11L to week.minusDays(90), emptyList())
        assertEquals(old, log.showers(week.plusDays(6), zone))
        assertNull(log.comet(since, zone))
        assertEquals("gentle:${week.plusDays(13)}", log.showers(week.plusDays(80), zone)[old.size].ref)
        assertTrue(MeteorLog.read(emptyList()).showers(week, zone).isEmpty())
        // While an old surprise is still on, the new comet waits.
        assertNull(MeteorLog(old.last().startMs + 60_000, 11L to week.minusDays(90), emptyList()).comet(old.last().startMs + 120_000, zone))
    }

    @Test
    fun theGentleOnePaysLessForAWholeDayThanTwoGoodHours() {
        val gentle = MeteorRules.gentle(week, zone)
        for (level in 1..140) {
            assertTrue(MeteorRules.bonusXp(gentle, 20_000, level) <= MeteorRules.bonusXp(any, 8_000, level))
            assertTrue(MeteorRules.bonusXp(gentle, 90_000, level) <= LevelCurve.xpToNext(level) / 2)
        }
        assertTrue(WorldRules.showerDust(gentle, 20_000) < WorldRules.showerDust(any, 1_000))
        assertEquals("12:00", MeteorRules.left(gentle, gentle.startMs))
    }

    @Test
    fun theCometIsAnnouncedOnceAWeekAndNotAtNight() {
        val c = Comet(week, MeteorRules.gentle(week, zone)); val on = NotifySettings()
        assertTrue(NotificationRules.shouldAlertComet(on, 11 * 60, c, "comet:${week.minusWeeks(1)}"))
        assertEquals(false, NotificationRules.shouldAlertComet(on, 11 * 60, c, c.alert))
        assertEquals(false, NotificationRules.shouldAlertComet(on, 10 * 60, c, null))
        assertEquals(false, NotificationRules.shouldAlertComet(on, 23 * 60, c, null))
        assertEquals(false, NotificationRules.shouldAlertComet(on.copy(meteorsEnabled = false), 12 * 60, c, null))
        assertEquals(false, NotificationRules.shouldAlertComet(on, 12 * 60, null, null))
    }

    @Test
    fun aShowerIsWorthTheSamePartOfEveryLevel() {
        for (level in 1..140) {
            val whole = LevelCurve.xpToNext(level)
            assertEquals((whole / 2).toInt(), MeteorRules.bonusXp(any, 10_000, level))
            assertEquals((whole / 5).toInt(), MeteorRules.bonusXp(MeteorRules.gentle(week, zone), 10_000, level))
            assertEquals(0, MeteorRules.bonusXp(any, 0, level))
        }
        assertEquals(1_166, MeteorRules.bonusXp(any, 10_000, 92))
    }

    @Test
    fun noShowerEverBringsMoreThanOneLevel() {
        for (level in 1..140) for (part in 0..99 step 9) {
            val before = LevelCurve.xpToReach(level) + LevelCurve.xpToNext(level) * part / 100
            val after = before + MeteorRules.bonusXp(any, 1_000_000, level)
            assertTrue("level $level, $part %", LevelCurve.infoFor(after).level <= level + 1)
        }
    }

    @Test
    fun whatItPaysHangsOnTheLevelItFellAt() {
        val own = MeteorRules.start(log(at(week, 8)).comet(at(week, 18), zone)!!, at(week, 18), zone)
        val read = MeteorLog.read(listOf(
            MeteorLog.WEEKLY to "${at(week, 8)}", MeteorLog.STARTED to MeteorLog.started(own),
            MeteorLog.LEVEL to MeteorLog.level(own, 10), MeteorLog.LEVEL to MeteorLog.level(own, 50), MeteorLog.LEVEL to "nonsense", MeteorLog.LEVEL to "x|0",
        ))
        val s = read.showers(week.plusDays(1), zone).single()
        assertEquals(10, s.level)
        assertEquals(MeteorRules.bonusXp(own, 10_000, 10), MeteorRules.bonusXp(s, 10_000, 90))
    }

    @Test
    fun onlyStepsInsideTheTwoHoursCount() {
        val s = MeteorRules.surprises(3, anchor, anchor.plusDays(3), zone).first()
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
