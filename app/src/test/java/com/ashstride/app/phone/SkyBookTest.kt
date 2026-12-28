package com.ashstride.app.phone

import androidx.test.core.app.ApplicationProvider
import com.ashstride.app.data.BackupRepository
import com.ashstride.app.data.SkyBook
import com.ashstride.app.data.db.StepBucket
import com.ashstride.app.data.db.XpEvent
import com.ashstride.app.domain.BackupCodec
import com.ashstride.app.domain.MeteorRules
import com.ashstride.app.domain.MeteorShower
import com.ashstride.app.domain.WorldBook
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
    private suspend fun world(): WorldState = WorldBook.read(app.db.xpDao().getByTypes(WorldBook.TYPES).map { WorldBook.Row(it.type, it.ref!!) }, level, ledger())
    private suspend fun earn() = book.settleWorld(level, ledger(), emptyList(), emptyList(), emptyList(), emptyList())

    /** A book in which a shower ended some hours ago, on a day before today. */
    private suspend fun pastShower(): MeteorShower {
        val from = today.minusDays(60)
        val seed = (1L..5_000L).first { s -> MeteorRules.showers(s, from, today, zone).any { it.date == today.minusDays(3) } }
        app.db.xpDao().insert(XpEvent(epochMs = 1L, type = SkyBook.SEED, amount = 0, ref = "$seed|$from"))
        return book.showers(today, zone).first { it.date == today.minusDays(3) }
    }

    @Test fun `the days of the showers are drawn once`() = runBlocking {
        val first = book.showers(today.plusDays(400), zone)
        assertTrue(first.size >= 10)
        assertEquals(first, book.showers(today.plusDays(400), zone))
        assertEquals(1, rows(SkyBook.SEED).size)
    }

    @Test fun `a shower is paid once, pays more when steps arrive late, and never takes back`() = runBlocking {
        val shower = pastShower()
        app.db.bucketDao().upsertAll(listOf(StepBucket(shower.startMs, 1_000), StepBucket(shower.endMs, 9_999)))
        for (i in 0 until 3) book.settleShowers(ledger(), 10_000, zone)
        val paid = rows(SkyBook.METEOR).single { it.ref == shower.ref }.amount
        assertTrue("$paid", paid >= 990)
        app.db.bucketDao().upsertAll(listOf(StepBucket(shower.startMs, 3_000)))
        book.settleShowers(ledger(), 10_000, zone)
        val more = rows(SkyBook.METEOR).single { it.ref == shower.ref }.amount
        assertTrue(more > paid)
        app.db.bucketDao().upsertAll(listOf(StepBucket(shower.startMs, 10)))
        book.settleShowers(ledger(), 10_000, zone)
        assertEquals(more, rows(SkyBook.METEOR).single { it.ref == shower.ref }.amount)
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

    @Test fun `a backup brings back the world and the showers`() = runBlocking {
        pastShower(); earn(); book.feed(level, 40)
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
