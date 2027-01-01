package com.ashstride.app.phone

import androidx.test.core.app.ApplicationProvider
import com.ashstride.app.data.BackupRepository
import com.ashstride.app.data.HonestBook
import com.ashstride.app.data.SkyBook
import com.ashstride.app.data.UiPrefs
import com.ashstride.app.data.db.BadgeUnlock
import com.ashstride.app.data.db.ChallengeWeek
import com.ashstride.app.data.db.XpEvent
import com.ashstride.app.data.toBookRows
import com.ashstride.app.domain.Brought
import com.ashstride.app.domain.Challenge
import com.ashstride.app.domain.ChallengeCodec
import com.ashstride.app.domain.ChallengeGenerator
import com.ashstride.app.domain.CompanionRow
import com.ashstride.app.domain.DustGrant
import com.ashstride.app.domain.FeatEngine
import com.ashstride.app.domain.MeteorLog
import com.ashstride.app.domain.Progress
import com.ashstride.app.domain.WarmEgg
import com.ashstride.app.domain.WeekStatus
import com.ashstride.app.domain.WorldBook
import com.ashstride.app.domain.WorldRules
import com.ashstride.app.domain.WorldTier
import com.ashstride.app.domain.toLedger
import com.ashstride.app.ui.AppModel
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Whatever was handed out goes, whatever was walked for stays, and no step, distance or day of the streak is ever touched. */
@RunWith(RobolectricTestRunner::class)
@Config(application = TestApp::class, sdk = [34])
class HonestBookTest {
    private val app: TestApp = ApplicationProvider.getApplicationContext()
    private val db get() = app.db
    private val zone = ZoneId.systemDefault()
    private val day = LocalDate.of(2027, 1, 2)
    private val at = day.atTime(12, 0).atZone(zone).toInstant().toEpochMilli()
    private val week = ChallengeGenerator.weekStartFor(day)
    private val beasts = WorldRules.BEASTS.map { it.beast.key }

    @Before fun history() { app.seedFarAlong(day); runBlocking { db.inventoryDao().set(1, 4) } }

    private suspend fun add(type: String, ref: String, amount: Int = 0, ms: Long = at) = db.xpDao().insert(XpEvent(epochMs = ms, type = type, amount = amount, ref = ref))
    private suspend fun dust(key: String, n: Int, ms: Long = at) = add(WorldBook.DUST, WorldBook.dust(DustGrant(key, n, "x", day)), ms = ms)
    private suspend fun tidy() = HonestBook(db).tidy(day, zone)
    private suspend fun days() = db.dayDao().getAll().sortedBy { it.date }
    private suspend fun level() = Progress.compute(db.dayDao().getAll().toLedger(), day, db.xpDao().getAll().sumOf { it.amount.toLong() }).level.level
    private suspend fun world() = WorldBook.read(db.xpDao().getByTypes(WorldBook.TYPES).toBookRows(), level(), db.dayDao().getAll().toLedger())
    private suspend fun stash() = db.inventoryDao().get()!!.let { it.menders to it.shards }

    /** Everything in the database, without the numbers of the rows. */
    private suspend fun whole() = BackupRepository(app).snapshot().let { b ->
        listOf(b.days.sortedBy { it.date }, b.xp.sortedBy { it.toString() }, b.weeks.sortedBy { it.weekStart }, b.mends, b.badges.sortedBy { it.badgeId }, b.shards, b.menders)
    }

    /** A life earned on foot, also in those weeks: a world that grew, two beasts, one of them along, a shower, a vigil, feats and a trade. */
    private suspend fun earned() {
        val old = at - 40 * 86_400_000L
        add(SkyBook.BORN, "2026-11-20", ms = old); dust("gift", 60, old); dust("past:steps", 9_000, old); dust("steps", 7_000, old)
        add(WorldBook.FED, "3000", ms = old); add(WorldBook.BREAK, WorldTier.SMALL.name, ms = old); add(WorldBook.BREAK, WorldTier.MIDDLE.name, ms = old); add(WorldBook.BREAK, WorldTier.GREAT.name)
        add(WorldBook.EGG, WorldBook.egg(WarmEgg(beasts[0], day.minusDays(30), 0)), ms = old); add(WorldBook.HATCH, beasts[0], 300, old)
        add(WorldBook.EGG, WorldBook.egg(WarmEgg(beasts[1], day.minusDays(20), 0)), ms = old); add(WorldBook.HATCH, beasts[1], 600)
        add(WorldBook.EGG, WorldBook.egg(WarmEgg(beasts[2], day.minusDays(1), 0)))
        add(WorldBook.COMPANION, WorldBook.companion(CompanionRow(beasts[0], day.minusDays(10))), ms = old)
        add(WorldBook.TRAIT, WorldBook.brought(Brought(day.minusDays(1), beasts[0], 120, 0, 0, false)), 120)
        add(WorldBook.GIFT, WorldBook.brought(Brought(day.minusDays(1), beasts[0], 0, 40, 0, true)), ms = at - 1)
        add(MeteorLog.WEEKLY, "$old", ms = old); add(MeteorLog.STARTED, "own:$week|$at|${at + 7_200_000}|$day"); add(MeteorLog.LEVEL, "own:$week|12"); add(SkyBook.METEOR, "own:$week", 200)
        dust("shower:own:$week", 90)
        add(AppModel.XP_TYPE_REWARD, "road_2200"); add(AppModel.XP_TYPE_HONOR, "100")
        val feats = FeatEngine.evaluate(db.dayDao().getAll().toLedger()).records
        db.badgeDao().insertAll(feats.map { BadgeUnlock(it.def.id, "STANDARD", at, it.firstDate.toString()) })
        // Earned once and no longer to be seen in the steps: it was earned on another day than it was noted.
        db.badgeDao().insertAll(listOf(BadgeUnlock("feat_day_km_42", "STANDARD", at, "2026-11-26")))
        val last = week.minusWeeks(1)
        val easy = offers(last).first()
        db.challengeDao().insertAll(listOf(ChallengeWeek(last.toString(), ChallengeCodec.encode(offers(last)), easy.id, WeekStatus.WON, at)))
        add(AppModel.XP_TYPE_CHALLENGE, easy.id, easy.xp); dust("vigil:${easy.id}", 20)
    }

    /** One card that has been met, and one nobody can meet. */
    private suspend fun offers(start: LocalDate): List<Challenge> {
        val all = ChallengeGenerator.offersFor(start, db.dayDao().getAll().toLedger(), 10_000, hourlyAvailable = false)
        return listOf(all.first().copy(type = com.ashstride.app.domain.ChallengeType.WEEKLY_TOTAL, targetSteps = 20_000), all.last().copy(type = com.ashstride.app.domain.ChallengeType.WEEKLY_TOTAL, targetSteps = 900_000, shards = 2))
    }

    /** Everything the trial copy could hand out. */
    private suspend fun handedOut() {
        add("OWN_GIFT", "menders|30", ms = 0); db.inventoryDao().set(1, 4 + 30 + 2)
        add(AppModel.XP_TYPE_REWARD, "month_2026-11"); add(AppModel.XP_TYPE_REWARD, "month_2026-12")
        add("OWN_GIFT", "xp", 500_000, 0)
        add(AppModel.XP_TYPE_HONOR, "-5000", ms = 0)
        dust("gift:own", 20_000, 0)
        add(MeteorLog.STARTED, "gift:$at|$at|${at + 7_200_000}|$day"); add(MeteorLog.LEVEL, "gift:$at|200"); add(SkyBook.METEOR, "gift:$at", 2_600); dust("shower:gift:$at", 270)
        for (k in beasts.drop(2)) add(WorldBook.HATCH, k, 900)
        add(WorldBook.COMPANION, WorldBook.companion(CompanionRow(beasts[11], day)))
        add(WorldBook.TRAIT, WorldBook.brought(Brought(day, beasts[11], 500, 9, 1, false)), 500)
        add(WorldBook.GIFT, WorldBook.brought(Brought(day, beasts[11], 900, 0, 0, true)), 900, at + 1)
        val have = db.badgeDao().getAll().map { it.badgeId }.toSet()
        db.badgeDao().insertAll(FeatEngine.DEFS.filter { it.id !in have }.map { BadgeUnlock(it.id, "STANDARD", at, day.toString()) })
        dust("feat:feat_day_steps_50000", 150)
        val hard = offers(week).last()
        db.challengeDao().insertAll(listOf(ChallengeWeek(week.toString(), ChallengeCodec.encode(offers(week)), hard.id, WeekStatus.WON, at)))
        add(AppModel.XP_TYPE_CHALLENGE, hard.id, hard.xp); dust("vigil:${hard.id}", 150)
        db.inventoryDao().get()!!.let { val p = it.menders * 3 + it.shards + 2; db.inventoryDao().set(p % 3, p / 3) }
    }

    @Test fun `an honest book is left exactly as it is`() = runBlocking {
        earned()
        val before = whole()
        assertNull(tidy())
        assertEquals(before, whole())
    }

    @Test fun `a new phone has nothing to tidy`() = runBlocking {
        db.dayDao().deleteAll(); db.xpDao().deleteAll(); db.mendDao().deleteAll(); db.inventoryDao().set(0, 0)
        assertNull(tidy())
    }

    @Test fun `all that was handed out goes, and all that was earned stays`() = runBlocking {
        earned()
        val before = whole()
        val level = level()
        handedOut()
        assertTrue(level() > level + 50)
        assertEquals(12, world().hatched.size)
        val taken = tidy()
        assertNotNull(taken)
        assertEquals(level, taken!!.level)
        assertEquals(level, level())
        assertTrue("feat_day_steps_50000" in taken.feats && "feat_day_km_42" !in taken.feats)
        // The vigil that was won without walking can still be won.
        val row = db.challengeDao().get(week.toString())!!
        assertEquals(WeekStatus.ACTIVE, row.status)
        assertNull(row.resolvedAtEpochMs)
        val after = whole().toMutableList()
        @Suppress("UNCHECKED_CAST")
        after[2] = (after[2] as List<com.ashstride.app.domain.BackupWeek>).filter { it.weekStart != week.toString() }
        @Suppress("UNCHECKED_CAST") val rows = before[1] as List<Any> to after[1] as List<Any>
        assertEquals("taken by mistake, or left behind", "[] []", "${rows.first - rows.second.toSet()} ${rows.second - rows.first.toSet()}")
        for (i in before.indices) assertEquals("part $i", before[i], after[i])
        assertNull("nothing is left to find", tidy())
    }

    @Test fun `a world that grew on given dust shrinks to what was found for it`() = runBlocking {
        add(SkyBook.BORN, "2026-11-20"); dust("steps", 1_000); dust("gift:own", 90_000, 0)
        add("OWN_GIFT", "xp", 900_000, 0)
        add(WorldBook.FED, "15500")
        for (t in WorldTier.entries.drop(1)) add(WorldBook.BREAK, t.name)
        add(WorldBook.EGG, WorldBook.egg(WarmEgg(beasts[0], day, 0)))
        tidy()
        val w = world()
        assertEquals(WorldTier.MIDDLE, w.tier)
        assertEquals(1_000, w.fed)
        assertEquals(0, w.dust)
        assertNotNull("the egg of a world this size stays", w.egg)
        assertEquals(1, db.xpDao().getByType(WorldBook.FED).size)
        assertEquals(2, db.xpDao().getByType(WorldBook.BREAK).size)
    }

    @Test fun `what was spent cannot be taken back, and nothing falls below zero`() = runBlocking {
        val before = days()
        add("OWN_GIFT", "menders|50", ms = 0); db.inventoryDao().set(1, 3)
        tidy()
        assertEquals(0 to 0, stash())
        assertEquals("the streak keeps every mended day", before, days())
    }

    @Test fun `a shard bought with given honor goes back`() = runBlocking {
        db.dayDao().deleteAll(); app.seedFarAlong(day, 3); db.inventoryDao().set(2, 4)
        add(AppModel.XP_TYPE_HONOR, "-900", ms = 0); add(AppModel.XP_TYPE_HONOR, "100"); add(AppModel.XP_TYPE_HONOR, "100", ms = at + 1)
        val honor = FeatEngine.evaluate(db.dayDao().getAll().toLedger()).honorEarned
        tidy()
        val left = db.xpDao().getByType(AppModel.XP_TYPE_HONOR).size
        assertEquals(minOf(2, honor / 100), left)
        assertEquals((14 - (2 - left)).let { it / 3 to it % 3 }, stash())
    }

    @Test fun `a shower that fell at a given level pays for the real one`() = runBlocking {
        db.dayDao().deleteAll(); db.xpDao().deleteAll(); app.seedFarAlong(day, 20); db.xpDao().deleteAll()
        add("OWN_GIFT", "xp", 400_000, 0); add(MeteorLog.LEVEL, "own:$week|150"); add(SkyBook.METEOR, "own:$week", 1_300)
        val t = tidy()!!
        assertTrue(t.level < 60)
        assertTrue(db.xpDao().getByType(SkyBook.METEOR).single().amount < 900)
        assertTrue(db.xpDao().getByType(MeteorLog.LEVEL).single().ref!!.substringAfter('|').toInt() < 60)
    }

    @Test fun `a beast hatched from an egg whose deed was done stays, one from a cold egg goes`() = runBlocking {
        add(WorldBook.EGG, WorldBook.egg(WarmEgg(beasts[0], day.minusDays(9), 0))); add(WorldBook.HATCH, beasts[0], 300)
        add(WorldBook.EGG, WorldBook.egg(WarmEgg(beasts[1], day, 0))); add(WorldBook.HATCH, beasts[1], 600)
        dust("steps", 900); add(WorldBook.FED, "150")
        tidy()
        val w = world()
        assertEquals(listOf(beasts[0]), w.hatched)
    }

    @Test fun `a backup brings nothing back`() = runBlocking {
        earned(); val level = level(); handedOut()
        val file = BackupRepository(app).snapshot()
        assertEquals(days().size, BackupRepository(app).restore(file))
        assertEquals(level, level())
        assertEquals(4 to 1, stash())
        assertTrue(db.xpDao().getByType("OWN_GIFT").isEmpty())
    }

    @Test fun `the app does it by itself, before it pays or celebrates anything`() = runBlocking {
        earned(); val level = level(); handedOut()
        val before = days()
        val prefs = UiPrefs(app)
        prefs.setSeenLevel(300); prefs.setSeenFeats(FeatEngine.DEFS.map { it.id }.toSet())
        assertFalse(prefs.honest())
        val m = app.model
        withTimeout(20_000) {
            m.snapshot.first { it != null && it.level.level <= level + 3 }
            while (!prefs.honest()) kotlinx.coroutines.delay(20)
            while (db.challengeDao().get(ChallengeGenerator.weekStartFor(LocalDate.now()).toString()) == null) kotlinx.coroutines.delay(20)
            while (m.feats.value.has("feat_day_steps_50000")) kotlinx.coroutines.delay(20)
        }
        kotlinx.coroutines.delay(2_500)
        assertTrue(prefs.seen().level!! in level..level + 3)
        assertFalse("feat_day_steps_50000" in prefs.seenFeats()!!)
        assertTrue(db.xpDao().getAll().none { it.type == "OWN_GIFT" || it.ref.orEmpty().startsWith("month_") || it.ref.orEmpty().contains("gift:") })
        assertTrue(m.celebrations.value.none { it is com.ashstride.app.ui.celebrate.Celebration.FeatEarned })
        assertEquals(before, days())
        synchronized(app.failures) { assertTrue(app.failures.toString(), app.failures.isEmpty()) }
    }
}
