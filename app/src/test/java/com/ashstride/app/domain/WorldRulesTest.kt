package com.ashstride.app.domain

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WorldRulesTest {
    private val born = LocalDate.of(2026, 12, 28) // a Monday
    private fun day(i: Int, steps: Int, km: Double = 8.0, mended: Boolean = false) = LedgerDay(born.plusDays(i.toLong()), steps, km, 10_000, mended)
    private fun fed(n: Int) = WorldBook.Row(WorldBook.FED, "$n")
    private fun gift(n: Int) = WorldBook.Row(WorldBook.DUST, WorldBook.dust(DustGrant("gift", n, "The road behind you", born)))
    private fun broke(t: WorldTier) = WorldBook.Row(WorldBook.BREAK, t.name)

    @Test
    fun theTiersGrowAndSoDoTheirDemands() {
        WorldTier.entries.zipWithNext { a, b -> assertTrue(b.fromDust > a.fromDust && b.level > a.level) }
        WorldTier.entries.zipWithNext { a, b -> if (a.ordinal > 0) assertTrue(b.fromDust - a.fromDust > a.fromDust - WorldTier.entries[a.ordinal - 1].fromDust) }
    }

    @Test
    fun theBeastsComeInTheOrderOfTheMonthsAndTheDragonIsLast() {
        assertEquals((1..12).toList(), WorldRules.BEASTS.map { it.beast.month })
        assertEquals("dragon", WorldRules.BEASTS.last().beast.key)
        WorldRules.BEASTS.zipWithNext { a, b -> assertTrue(b.deed.steps > a.deed.steps); assertTrue(b.xp > a.xp); assertTrue(b.tier.ordinal >= a.tier.ordinal) }
        assertEquals(WorldTier.DUST, WorldRules.BEASTS.first().tier)
        assertEquals(WorldTier.ETERNAL, WorldRules.BEASTS.last().tier)
        // Sensible even for the hardest: a day that people do walk, and steps for a season, not for years.
        assertTrue(WorldRules.BEASTS.all { it.deed.day <= 30_000 && it.deed.steps <= 600_000 && it.deed.goals <= 40 })
    }

    @Test
    fun aFullWorldWaitsForTheLevel() {
        val low = WorldBook.read(listOf(gift(400), fed(150)), 9, emptyList())
        assertEquals(WorldTier.DUST, low.tier)
        assertEquals(9, low.layer)
        assertTrue(low.full)
        assertEquals(0, low.room)
        assertFalse(low.canBreakThrough)
        assertTrue(low.copy(level = 10).canBreakThrough)
        val next = WorldBook.read(listOf(gift(400), fed(150), broke(WorldTier.SMALL)), 10, emptyList())
        assertEquals(WorldTier.SMALL, next.tier)
        assertEquals(1, next.layer)
        assertEquals(250, next.dust)
        assertEquals(650, next.room)
        // A tier nobody broke through to does not count.
        assertEquals(WorldTier.DUST, WorldBook.read(listOf(gift(400), broke(WorldTier.GREAT)), 100, emptyList()).tier)
    }

    @Test
    fun theLastTierHasNoEnd() {
        val rows = WorldTier.entries.drop(1).map(::broke) + gift(90_000) + fed(19_200)
        val s = WorldBook.read(rows, 100, emptyList())
        assertEquals(WorldTier.ETERNAL, s.tier)
        assertNull(s.room)
        assertFalse(s.full || s.canBreakThrough)
        assertEquals(6, s.layer)
        assertEquals(0.2f, s.growth, 0.001f)
    }

    @Test
    fun layersRunFromOneToNine() {
        for (t in WorldTier.entries.dropLast(1)) {
            val seen = (t.fromDust..t.next!!.fromDust).map { WorldRules.layer(t, it) }
            assertEquals((1..9).toList(), seen.distinct())
        }
    }

    @Test
    fun dustIsPaidForWhatWasDoneSinceTheWorldWasBorn() {
        val led = (-10..-1).map { day(it, 25_000) } + (0..6).map { day(it, if (it == 2) 16_000 else if (it == 3) 20_000 else 11_000) }
        val all = WorldRules.earned(born, led, emptyList(), emptyList(), listOf("Here" to 0.0, "There" to 90.0, "Far" to 9_000.0), emptyList())
        assertEquals(341, all.single { it.key == "steps" }.amount) // every thousand steps, from the first day on
        assertEquals(10 * WorldRules.DOUBLE_DAY, all.single { it.key == "past:day" }.amount)
        assertEquals(WorldRules.PERFECT_WEEK, all.single { it.key == "past:week" }.amount)
        val g = all.filter { !it.key.startsWith("past:") && it.key != "steps" }
        assertEquals(setOf("day:2026-12-30", "day:2026-12-31", "place:1", "week:2027-01-03"), g.map { it.key }.toSet())
        assertEquals(WorldRules.GREAT_DAY + WorldRules.DOUBLE_DAY + WorldRules.PLACE + WorldRules.PERFECT_WEEK, g.sumOf { it.amount })
        // Six goals are not seven, and a mended day is not a goal met.
        val broken = led.map { if (it.date == born.plusDays(4)) it.copy(steps = 4_000, mended = true) else it }
        assertFalse(WorldRules.earned(born, broken, emptyList(), emptyList(), emptyList(), emptyList()).any { it.key.startsWith("week") })
    }

    @Test
    fun aNewStarPaysOnceEachTimeItIsReached() {
        val led = (0..25).map { day(it, 11_000) }
        val g = WorldRules.earned(born, led, emptyList(), emptyList(), emptyList(), emptyList()).filter { it.key.startsWith("star") }
        assertEquals(listOf(WorldRules.starDust(1), WorldRules.starDust(2)), g.map { it.amount })
    }

    @Test
    fun anEggIsWarmedOnlyByWhatIsWalkedAfterwards() {
        val ram = WarmEgg("ram", born, 6_000)
        val p = WorldRules.hatchProgress(ram, listOf(day(-1, 40_000), day(0, 14_000), day(1, 12_000), day(2, 3_000)))
        assertEquals(8_000L + 12_000 + 3_000, p.steps)
        assertEquals(2, p.goals) // the goal of the first day was met after the egg was taken up
        assertFalse(p.done)
        assertEquals(1, WorldRules.hatchProgress(ram.copy(stepsBefore = 10_500), listOf(day(0, 14_000), day(1, 12_000))).goals)
        val swan = WarmEgg("swan", born, 18_500)
        assertEquals(9_000, WorldRules.hatchProgress(swan, listOf(day(0, 19_000), day(1, 9_000))).bestDay)
        val done = WorldRules.hatchProgress(WarmEgg("ram", born, 0), (0..6).map { day(it, 12_000) })
        assertTrue(done.done)
        assertEquals(1f, done.fraction, 0f)
        // Fewer steps than before (a corrected reading) never turn into negative ones.
        assertEquals(0L, WorldRules.hatchProgress(ram, listOf(day(0, 2_000))).steps)
    }

    @Test
    fun theBookKeepsEverythingAndReadsOnlyWhatMakesSense() {
        val g = DustGrant("place:4", 50, "The Lost | Caravan", born)
        assertEquals(g, WorldBook.grant(WorldBook.dust(g)))
        assertNull(WorldBook.grant("nonsense"))
        val egg = WorldBook.Row(WorldBook.EGG, WorldBook.egg(WarmEgg("whale", born, 12)))
        val s = WorldBook.read(listOf(gift(10), gift(10), egg, WorldBook.Row(WorldBook.HATCH, "wolf"), WorldBook.Row(WorldBook.HATCH, "dragon")), 5, emptyList())
        assertEquals(10, s.dust) // the same gift twice is one gift
        assertEquals(listOf("wolf"), s.hatched) // the dragon cannot hatch before its time
        assertEquals("whale", s.egg?.key)
        assertEquals(12, s.egg?.stepsBefore)
        assertEquals("whale", s.next?.beast?.key)
    }

    /** With the walking of the real history: how long it takes, so that the numbers stay sensible. */
    @Test
    fun aRealWalkerNeedsMonthsNotDaysAndNotAnAge() {
        val led = TestData.seed()
        val from = led.first().date
        val g = WorldRules.earned(from, led, emptyList(), FeatEngine.evaluate(led).records, emptyList(), emptyList()).sumOf { it.amount }
        val perMonth = g * 30 / led.size
        assertTrue("$perMonth a month", perMonth in 400..1_000)
        // A year and a half of a strong walker reaches the universe and stands before the last size, not beyond it.
        assertTrue("$g in all", g in WorldTier.UNIVERSE.fromDust..WorldTier.ETERNAL.fromDust)
    }

    /** The same walking is worth the same dust, whether the world was there already or not. */
    @Test
    fun whatWasWalkedBeforeTheWorldCountsAsMuch() {
        val led = TestData.seed()
        val feats = FeatEngine.evaluate(led).records
        fun all(born: LocalDate) = WorldRules.earned(born, led, emptyList(), feats, listOf("Here" to 0.0, "There" to 900.0), emptyList())
        val early = all(led.first().date)
        val late = all(led.last().date.plusDays(1))
        assertEquals(early.sumOf { it.amount }, late.sumOf { it.amount })
        assertTrue(late.size <= 6)
        fun by(g: List<DustGrant>) = g.groupBy { it.source }.mapValues { e -> e.value.sumOf { it.amount } }
        assertEquals(by(early), by(late))
    }

    @Test
    fun everyLayerHasItsPriceAndTheyAddUpToTheTier() {
        for (t in WorldTier.entries) for (l in 1..WorldRules.LAYERS) {
            val end = WorldRules.layerEnd(t, l)
            assertTrue(end > WorldRules.layerEnd(t, l - 1))
            assertEquals(l, WorldRules.layer(t, end - 1))
            if (l < WorldRules.LAYERS || t.next == null) assertEquals(l + 1, WorldRules.layer(t, end))
        }
        for (t in WorldTier.entries.dropLast(1)) assertEquals(t.next!!.fromDust, WorldRules.layerEnd(t, WorldRules.LAYERS))
        val s = WorldBook.read(listOf(gift(60)), 5, emptyList())
        assertEquals(17, s.toLayer)
        assertEquals(3, s.layersWithin)
        assertEquals(50, s.costOf(3))
    }
}
