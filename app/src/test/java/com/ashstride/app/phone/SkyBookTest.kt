package com.ashstride.app.phone

import androidx.test.core.app.ApplicationProvider
import com.ashstride.app.data.BackupRepository
import com.ashstride.app.data.SkyBook
import com.ashstride.app.data.db.StepBucket
import com.ashstride.app.data.db.XpEvent
import com.ashstride.app.data.toBookRows
import com.ashstride.app.domain.BackupCodec
import com.ashstride.app.domain.DustSource
import com.ashstride.app.domain.MeteorLog
import com.ashstride.app.domain.MeteorRules
import com.ashstride.app.domain.MeteorShower
import com.ashstride.app.domain.WorldBook
import com.ashstride.app.domain.WorldRules
import com.ashstride.app.domain.WorldState
import com.ashstride.app.domain.WorldTier
import com.ashstride.app.domain.toLedger
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Showers and the own world in the real database: nothing is ever paid, fed or hatched twice, and a backup holds all of it. */
@RunWith(RobolectricTestRunner::class)
@Config(application = TestApp::class, sdk = [34])
class SkyBookTest {
    private val app: TestApp = ApplicationProvider.getApplicationContext()
    private val book = SkyBook(app.db)
    private val zone = ZoneId.systemDefault()
    private val today = LocalDate.now(zone)
    private val level = 120

    @Before fun history() = app.seedFarAlong()

    private suspend fun ledger() = app.db.dayDao().getAll().toLedger()
    private suspend fun rows(type: String) = app.db.xpDao().getByType(type)
    private suspend fun world(): WorldState = WorldBook.read(app.db.xpDao().getByTypes(WorldBook.TYPES).toBookRows(), level, ledger())
    private suspend fun earn() = book.settleWorld(ledger(), emptyList(), emptyList(), emptyList(), emptyList())

    /** A book in which a shower ended some hours ago, on a day before today. */
    private suspend fun pastShower(): MeteorShower {
        val from = today.minusDays(60)
        val seed = (1L..5_000L).first { s -> MeteorRules.surprises(s, from, today, zone).any { it.date == today.minusDays(3) } }
        app.db.xpDao().insert(XpEvent(epochMs = 1L, type = MeteorLog.SEED, amount = 0, ref = "$seed|$from"))
        return book.showers(today, zone).first { it.date == today.minusDays(3) }
    }

    @Test fun `there is a comet every week, and one shower to start with it`() = runBlocking {
        val first = book.showers(today.plusDays(400), zone)
        assertTrue(first.size in 56..58)
        assertEquals(first, book.showers(today.plusDays(400), zone))
        assertEquals(1, rows(MeteorLog.WEEKLY).size)
        val now = today.plusDays(9).atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
        assertTrue(book.startShower(now, zone))
        assertFalse(book.startShower(now + 60_000, zone))
        assertFalse(book.startShower(now + 3 * 3_600_000, zone))
        assertEquals(1, rows(MeteorLog.STARTED).size)
        assertTrue(book.startShower(now + 7 * 86_400_000L, zone))
        assertEquals(2, rows(MeteorLog.STARTED).size)
    }

    @Test fun `a shower that was started pays for the steps in it, once`() = runBlocking {
        val from = System.currentTimeMillis() - 5 * 3_600_000L
        app.db.xpDao().insert(XpEvent(epochMs = 1L, type = MeteorLog.WEEKLY, amount = 0, ref = "${from - 20 * 86_400_000L}"))
        val comet = book.meteors().comet(from, zone)
        // On a Sunday night there is none; the rules' own test covers that hour.
        org.junit.Assume.assumeTrue(comet != null)
        assertTrue(book.startShower(from, zone))
        val own = book.showers(today, zone).first { it.ref == MeteorRules.ownRef(comet!!.week) }
        app.db.bucketDao().upsertAll(listOf(StepBucket(own.startMs - 900_000, 7_777), StepBucket(own.startMs, 1_000), StepBucket(own.endMs, 9_999)))
        for (i in 0 until 3) book.settleShowers(92, zone)
        val paid = rows(SkyBook.METEOR).filter { it.ref == own.ref }.map { it.amount }
        assertEquals(1, paid.size)
        // A twentieth of level 92 for 1,000 steps, also when many levels have come since.
        assertEquals(116, paid.single())
        book.settleShowers(120, zone)
        assertEquals(116, rows(SkyBook.METEOR).single { it.ref == own.ref }.amount)
        assertEquals(1, rows(MeteorLog.LEVEL).count { it.ref!!.startsWith(own.ref) })
    }

    @Test fun `a shower is paid once, pays more when steps arrive late, and never takes back`() = runBlocking {
        val shower = pastShower()
        app.db.bucketDao().upsertAll(listOf(StepBucket(shower.startMs, 1_000), StepBucket(shower.endMs, 9_999)))
        for (i in 0 until 3) book.settleShowers(92, zone)
        val paid = rows(SkyBook.METEOR).single { it.ref == shower.ref }.amount
        assertEquals(116, paid)
        app.db.bucketDao().upsertAll(listOf(StepBucket(shower.startMs, 3_000)))
        book.settleShowers(92, zone)
        val more = rows(SkyBook.METEOR).single { it.ref == shower.ref }.amount
        assertTrue(more > paid)
        app.db.bucketDao().upsertAll(listOf(StepBucket(shower.startMs, 10)))
        book.settleShowers(92, zone)
        assertEquals(more, rows(SkyBook.METEOR).single { it.ref == shower.ref }.amount)
    }

    @Test fun `what an earlier shower paid by the old rules stays`() = runBlocking {
        val shower = pastShower()
        app.db.xpDao().insert(XpEvent(epochMs = 1L, type = SkyBook.METEOR, amount = 9_900, ref = shower.ref))
        app.db.bucketDao().upsertAll(listOf(StepBucket(shower.startMs, 10_000)))
        val said = book.settleShowers(92, zone).single { it.shower.ref == shower.ref }
        assertEquals(9_900, said.xp)
        assertEquals(9_900, rows(SkyBook.METEOR).single { it.ref == shower.ref }.amount)
    }

    @Test fun `dust is written down once however often it is looked for`() = runBlocking {
        earn()
        val once = world().dust
        val count = rows(WorldBook.DUST).size
        assertTrue(once > 0)
        for (i in 0 until 3) earn()
        assertEquals(once, world().dust)
        assertEquals(count, rows(WorldBook.DUST).size)
        assertEquals(1, rows(SkyBook.BORN).size)
    }

    @Test fun `a world takes no more dust than there is, and grows one tier at a time`() = runBlocking {
        earn()
        val had = world().dust
        var fed = 0
        while (true) { val took = book.feed(level, 100_000); if (took == 0) break; fed += took }
        assertEquals(had, fed + world().dust)
        assertEquals(1, rows(WorldBook.FED).size)
        app.db.xpDao().insert(XpEvent(epochMs = 1L, type = WorldBook.DUST, amount = 0, ref = "big|10000000|$today|A test"))
        while (book.feed(level, 10_000_000) > 0) Unit
        assertTrue(world().canBreakThrough)
        assertTrue(book.breakThrough(level))
        assertEquals(WorldTier.entries[1], world().tier)
        assertFalse("twice in a row", book.breakThrough(level))
        assertFalse("without the level", book.breakThrough(1))
    }

    @Test fun `an egg hatches once and only when it is ready`() = runBlocking {
        earn()
        assertFalse(book.hatch(level))
        app.db.xpDao().insert(XpEvent(epochMs = 1L, type = WorldBook.DUST, amount = 0, ref = "big|10000000|$today|A test"))
        for (i in 0 until 4) { while (book.feed(level, 10_000_000) > 0) Unit; if (world().eggFound) break; book.breakThrough(level) }
        assertTrue(book.warmEgg(level))
        assertFalse("one egg at a time", book.warmEgg(level))
        if (!world().canHatch) assertFalse(book.hatch(level))
        // As if it had been kept warm for a long time.
        val egg = rows(WorldBook.EGG).single()
        app.db.xpDao().update(egg.copy(ref = egg.ref!!.split("|").let { "${it[0]}|${today.minusDays(200)}|0" }))
        assertTrue(world().canHatch)
        assertTrue(book.hatch(level))
        assertFalse(book.hatch(level))
        assertEquals(1, world().hatched.size)
        assertTrue(rows(WorldBook.HATCH).single().amount > 0)
    }

    /** As it was in 0.16.0: the world was born days ago with a small gift, and nothing from before counted. */
    @Test fun `a world from before gets the dust of the whole history and loses nothing`() = runBlocking {
        app.db.xpDao().insert(XpEvent(epochMs = 1L, type = SkyBook.BORN, amount = 0, ref = today.minusDays(2).toString()))
        app.db.xpDao().insert(XpEvent(epochMs = 1L, type = WorldBook.DUST, amount = 0, ref = "gift|284|${today.minusDays(2)}|The road behind you"))
        app.db.xpDao().insert(XpEvent(epochMs = 1L, type = WorldBook.FED, amount = 0, ref = "284"))
        app.db.xpDao().insert(XpEvent(epochMs = 1L, type = WorldBook.BREAK, amount = 0, ref = WorldTier.SMALL.name))
        earn(); earn()
        val w = world()
        val steps = ledger().sumOf { it.steps.toLong() }
        assertEquals((steps / 1_000).toInt(), w.found[DustSource.STEPS])
        assertEquals(284, w.found[DustSource.OTHER])
        assertTrue(w.found.getValue(DustSource.WEEK) >= 30 * 40)
        assertTrue("${w.dust} dust for $steps steps", w.dust > steps / 1_000)
        assertEquals(WorldTier.SMALL, w.tier)
        assertEquals(284, w.fed)
    }

    @Test fun `a layer costs what its button says`() = runBlocking {
        earn()
        for (i in 0 until 60) {
            val w = world()
            if (w.canBreakThrough) { assertTrue(book.breakThrough(level)); assertEquals(1, world().layer); continue }
            if (w.layersWithin == 0) { assertTrue(w.toLayer > w.dust); return@runBlocking }
            assertEquals(w.toLayer, book.feed(level, w.toLayer))
            val next = world()
            if (next.full) assertEquals(9, w.layer) else assertEquals(w.layer + 1, next.layer)
        }
    }

    private suspend fun hatched(vararg keys: String) { for (k in keys) app.db.xpDao().insert(XpEvent(epochMs = 1L, type = WorldBook.HATCH, amount = 0, ref = k)) }

    @Test fun `the companion begins today, and another one tomorrow`() = runBlocking {
        earn(); hatched("wolf", "whale")
        assertEquals(null, book.walkWith(level, "dragon", today))
        assertEquals(today, book.walkWith(level, "wolf", today))
        assertEquals("wolf", world().companion(today)?.beast?.key)
        assertEquals(today.plusDays(1), book.walkWith(level, "whale", today))
        assertEquals("wolf", world().companion(today)?.beast?.key)
        assertEquals("whale", world().companion(today.plusDays(1))?.beast?.key)
        // Back to the first before the day is over: nothing changes tomorrow.
        book.walkWith(level, "wolf", today)
        assertEquals("wolf", world().companion(today.plusDays(1))?.beast?.key)
        assertEquals(2, rows(WorldBook.COMPANION).size)
    }

    @Test fun `a trait pays once a day and touches nothing that was walked`() = runBlocking {
        earn(); hatched("wolf", "whale")
        app.db.xpDao().insert(XpEvent(epochMs = 1L, type = WorldBook.COMPANION, amount = 0, ref = "wolf|${today.minusDays(5)}"))
        val before = ledger()
        for (i in 0 until 3) earn()
        val paid = rows(WorldBook.TRAIT)
        assertTrue(paid.size in 4..6)
        assertTrue(paid.all { it.amount > 0 })
        assertEquals(paid.size, paid.map { it.ref!!.substringBefore('|') }.toSet().size)
        assertEquals(before, ledger())
        assertEquals(paid.sumOf { it.amount }, world().brought.sumOf { it.xp })
    }

    @Test fun `a gift waits its days, is opened once, and the next one waits again`() = runBlocking {
        earn(); hatched("wolf")
        assertEquals(null, book.openGift(level, today))
        book.walkWith(level, "wolf", today)
        assertEquals("not yet", null, book.openGift(level, today))
        val row = rows(WorldBook.COMPANION).single()
        app.db.xpDao().update(row.copy(ref = "wolf|${today.minusDays(4)}", epochMs = System.currentTimeMillis() - 4 * 86_400_000L))
        assertTrue(world().giftReady(today, System.currentTimeMillis()))
        val got = book.openGift(level, today)!!
        assertTrue(got.xp + got.dust + got.honor > 0)
        assertEquals("only one", null, book.openGift(level, today))
        assertFalse(world().giftReady(today, System.currentTimeMillis()))
        assertEquals(listOf(got.xp), rows(WorldBook.GIFT).map { it.amount })
        assertEquals(got.honor, book.honorBrought())
    }

    @Test fun `each star of the guide pays once, and the last one for the whole map`() = runBlocking {
        val all = listOf("a", "b", "c")
        assertEquals(WorldRules.GUIDE_STAR, book.readGuide("a", all))
        assertEquals(0, book.readGuide("a", all))
        assertEquals(WorldRules.GUIDE_STAR, book.readGuide("c", all))
        assertEquals(WorldRules.GUIDE_STAR + WorldRules.GUIDE_ALL, book.readGuide("b", all))
        assertEquals(0, book.readGuide("b", all))
    }

    @Test fun `a backup brings back the world and the showers`() = runBlocking {
        pastShower(); earn(); book.feed(level, 40); hatched("wolf"); book.walkWith(level, "wolf", today); earn(); book.readGuide("steps", listOf("steps", "x"))
        val before = world()
        val showers = book.showers(today, zone)
        val repo = BackupRepository(app)
        val text = repo.exportJson()
        app.db.xpDao().deleteAll()
        repo.restore(BackupCodec.decode(text))
        assertEquals(before, world())
        assertEquals(showers, book.showers(today, zone))
    }
}
