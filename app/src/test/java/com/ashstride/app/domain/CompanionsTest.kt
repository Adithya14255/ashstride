package com.ashstride.app.domain

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CompanionsTest {
    private val monday = LocalDate.of(2026, 12, 28)
    private fun day(i: Int, steps: Int, mended: Boolean = false) = LedgerDay(monday.plusDays(i.toLong()), steps, steps / 1300.0, 10_000, mended)
    private val week = listOf(12_000, 15_000, 4_000, 21_000, 9_000, 14_000, 16_000).mapIndexed { i, s -> day(i, s) }
    private fun with(key: String, led: List<LedgerDay> = week, vigils: List<WonChallenge> = emptyList()) = Companions.traits(listOf(CompanionRow(key, monday)), led, vigils)

    @Test
    fun everyBeastHasOneTrait() = assertEquals(WorldRules.BEASTS.map { it.beast.key }, Trait.entries.map { it.key })

    @Test
    fun theTraitsPayWhatTheySay() {
        val xp = StreakEngine.timeline(week).associate { it.day.date to XpEngine.dayXp(it).total }
        fun x(i: Int) = xp.getValue(monday.plusDays(i.toLong()))
        assertEquals((0..6).map { x(it) / 10 }, with("wolf").map { it.xp })
        assertEquals(week.map { it.steps / 2_000 }, with("whale").map { it.dust })
        assertEquals(5 * 8, with("ram").sumOf { it.dust })
        assertEquals((0..4).map { x(it) / 5 }, with("bull").map { it.xp })
        assertEquals(3 * 3, with("lion").sumOf { it.honor })
        assertEquals(listOf(x(5) / 2, x(6) / 2), with("swan").map { it.xp })
        assertEquals(3 * 20, with("eagle").sumOf { it.dust })
        assertTrue(with("bear").isEmpty())
        assertEquals(listOf(80 to 5), with("bear", (0..6).map { day(it, 11_000) }).map { it.dust to it.honor })
        assertTrue(with("pegasus").isEmpty()) // no ten days yet
        val long = (0..20).map { day(it, 11_000) }
        assertEquals(XpEngine.dayXp(StreakEngine.timeline(long).last()).total * 2 / 100, with("pegasus", long).last().xp)
        assertEquals(5, with("dragon").sumOf { it.honor })
        assertTrue(with("hound").isEmpty())
    }

    @Test
    fun aMendedDayPaysNoXp() = assertTrue(with("wolf", listOf(day(0, 12_000), day(1, 5_000, mended = true))).none { it.date == monday.plusDays(1) && it.xp > 0 })

    @Test
    fun onlyTheCompanionOfTheDayCounts() {
        val c = listOf(CompanionRow("whale", monday.plusDays(1)), CompanionRow("ram", monday.plusDays(4)))
        assertNull(Companions.on(c, monday))
        val b = Companions.traits(c, week, emptyList())
        assertEquals(listOf("whale", "whale", "whale", "ram", "ram"), b.map { it.key })
        assertEquals(monday.plusDays(1), Companions.startOf(c, monday.plusDays(0)).plusDays(1))
        assertEquals(monday.plusDays(4), Companions.startOf(c, monday.plusDays(3)))
    }

    @Test
    fun giftsComeByTheClockAndAreAlwaysWorthSomething() {
        val c = listOf(CompanionRow("wolf", monday))
        val day = 86_400_000L
        assertEquals(10 * day + 3 * day, Companions.giftAt(c, 10 * day, 0, monday))
        assertEquals(20 * day + 3 * day, Companions.giftAt(c, 10 * day, 20 * day, monday))
        assertEquals(21 * day, Companions.giftAt(listOf(CompanionRow("hound", monday)), 10 * day, 20 * day, monday))
        assertNull(Companions.giftAt(emptyList(), 0, 0, monday))
        val all = (0L..2_000L).map { Companions.gift(it, 3) }
        assertTrue(all.all { listOf(it.xp, it.dust, it.honor).count { n -> n > 0 } == 1 })
        assertEquals(Companions.gift(77, 3), Companions.gift(77, 3))
        fun mean(n: Int) = (0L..2_000L).map { Companions.gift(it, n) }.sumOf { it.dust }
        assertTrue(mean(12) > mean(1))
    }
}
