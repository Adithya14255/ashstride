package com.ashstride.app.data

import androidx.room.withTransaction
import com.ashstride.app.data.db.AshDatabase
import com.ashstride.app.data.db.Inventory
import com.ashstride.app.data.db.XpEvent
import com.ashstride.app.domain.BadgeVariant
import com.ashstride.app.domain.ChallengeCodec
import com.ashstride.app.domain.ChallengeType
import com.ashstride.app.domain.FeatEngine
import com.ashstride.app.domain.LevelCurve
import com.ashstride.app.domain.MenderRules
import com.ashstride.app.domain.MeteorLog
import com.ashstride.app.domain.Progress
import com.ashstride.app.domain.ShrineEngine
import com.ashstride.app.domain.StepSample
import com.ashstride.app.domain.WeekStatus
import com.ashstride.app.domain.WorldBook
import com.ashstride.app.domain.WorldRules
import com.ashstride.app.domain.WorldTier
import com.ashstride.app.domain.toLedger
import com.ashstride.app.ui.AppModel
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Everything in the app is earned by walking. For a short time a trial copy could hand things out, and what it gave is still in the
 * books of a phone it ran on. This takes that out again, and only that: whatever the steps can show was earned stays. It never touches a
 * step, a distance, or a day of the streak, and does nothing where nothing was handed out.
 */
class HonestBook(private val db: AshDatabase) {
    /** What was taken out: the [level] that is left, and the [feats] and [vigils] that have to be earned again. */
    class Taken(val level: Int, val feats: Set<String>, val vigils: Set<String>)

    /** Safe to repeat: the second time there is nothing left to find. Returns null when nothing was handed out. */
    suspend fun tidy(today: LocalDate, zone: ZoneId): Taken? = db.withTransaction {
        val ledger = db.dayDao().getAll().toLedger()
        val all = db.xpDao().getAll()
        val out = LinkedHashSet<XpEvent>()
        fun drop(test: (XpEvent) -> Boolean) { out += all.filter(test) }
        fun left(type: String) = all.filter { it.type == type && it !in out }

        // Three shards are a Mender, so all of it is counted in shards.
        var shards = 0
        for (r in all) {
            val n = r.ref?.takeIf { r.type == GIVEN && it.startsWith("menders|") }?.substringAfter('|')?.toIntOrNull() ?: continue
            shards += n * MenderRules.SHARDS_PER_MENDER
        }
        shards += all.count { it.isMonthReward() } * MenderRules.SHARDS_PER_MENDER
        drop { it.type == GIVEN || it.isMonthReward() }
        drop { it.type == AppModel.XP_TYPE_HONOR && it.ref?.startsWith("-") == true }
        drop { it.type == WorldBook.DUST && (it.ref.orEmpty().startsWith("gift:") || it.ref.orEmpty().startsWith("shower:gift:")) }
        drop { it.type in SHOWER && it.ref.orEmpty().startsWith("gift:") }

        // A beast hatches from an egg that was kept warm until its deed was done.
        val eggs = all.filter { it.type == WorldBook.EGG }.mapNotNull { r -> r.ref?.let(WorldBook::eggOf) }.associateBy { it.key }
        val beasts = all.filter { r ->
            r.type == WorldBook.HATCH && r.epochMs in THEN && WorldRules.BEASTS.any { it.beast.key == r.ref } &&
                eggs[r.ref]?.let { egg -> WorldRules.hatchProgress(egg, ledger.filter { it.date <= dayOf(r.epochMs, zone) }).done } != true
        }
        if (beasts.isNotEmpty()) {
            val keys = beasts.mapNotNull { it.ref }.toSet()
            val since = beasts.minOf { it.epochMs }
            drop { it in beasts }
            drop { it.isOf(keys) }
            // More beasts find more, so a gift that was opened with them waits to be opened once more.
            drop { it.type == WorldBook.GIFT && it.epochMs >= since }
        }

        // A great feat is earned on the day the steps reach it; one the steps do not show, dated the day it was noted, was handed out.
        val shown = FeatEngine.evaluate(ledger)
        val feats = db.badgeDao().getAll().filter {
            FeatEngine.isFeat(it.badgeId) && it.variant == BadgeVariant.STANDARD.name && it.unlockedAtEpochMs in THEN &&
                it.awardedForDate == dayOf(it.unlockedAtEpochMs, zone).toString() && !shown.has(it.badgeId)
        }
        val featIds = feats.map { it.badgeId }.toSet()
        drop { it.type == WorldBook.DUST && it.ref?.substringBefore('|') in featIds.map { id -> "feat:$id" } }

        val samples = db.bucketDao().getAll().map { StepSample(it.startMs, it.steps) }
        val vigils = db.challengeDao().getAll().mapNotNull { row ->
            val c = ChallengeCodec.decode(row.offersJson).firstOrNull { it.id == row.picked }
            if (c == null || row.status != WeekStatus.WON || (row.resolvedAtEpochMs ?: 0L) !in THEN) return@mapNotNull null
            // A run within an hour or two can only be judged while the quarter hours of its whole week are there.
            val known = c.type != ChallengeType.CONTINUOUS_RUN ||
                samples.any { it.epochMs < c.weekStart.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() }
            if (!known || ShrineEngine.progressOf(c, ledger, samples, zone).done) null else row to c
        }
        for ((_, c) in vigils) {
            val paid = all.filter { it.type == AppModel.XP_TYPE_CHALLENGE && it.ref == c.id }
            if (paid.isNotEmpty()) shards += c.shards
            out += paid
            drop { it.type == WorldBook.DUST && it.ref?.substringBefore('|') == "vigil:${c.id}" }
        }

        if (out.isEmpty() && feats.isEmpty() && vigils.isEmpty()) return@withTransaction null

        // Honor that was spent without being earned takes the shard back that it bought, the last one first.
        val brought = all.filter { it !in out }.toBookRows().filter { it.type == WorldBook.TRAIT || it.type == WorldBook.GIFT }.mapNotNull(WorldBook::broughtOf)
        val kept = db.badgeDao().getAll().filter { FeatEngine.isFeat(it.badgeId) && it !in feats }
            .associate { it.badgeId to (it.awardedForDate?.let(LocalDate::parse) ?: dayOf(it.unlockedAtEpochMs, zone)) }
        val honor = FeatEngine.evaluate(ledger, kept).honorEarned + brought.sumOf { it.honor }
        val trades = left(AppModel.XP_TYPE_HONOR).sortedBy { it.epochMs }.toMutableList()
        while (trades.isNotEmpty() && trades.sumOf { it.ref?.toIntOrNull() ?: 0 } > honor) { out += trades.removeAt(trades.lastIndex); shards++ }

        val lifted = out.any { it.amount > 0 }
        db.xpDao().delete(out.toList())
        db.badgeDao().delete(feats)
        // The vigil goes on where it was; the app itself settles it from here.
        db.challengeDao().insertAll(vigils.map { (row, _) -> row.copy(status = WeekStatus.ACTIVE, resolvedAtEpochMs = null) })
        db.inventoryDao().insertIfAbsent(Inventory())
        val inv = db.inventoryDao().get() ?: Inventory()
        val rest = (inv.menders * MenderRules.SHARDS_PER_MENDER + inv.shards - shards).coerceAtLeast(0)
        if (shards > 0) db.inventoryDao().set(rest % MenderRules.SHARDS_PER_MENDER, rest / MenderRules.SHARDS_PER_MENDER)

        suspend fun level() = if (ledger.isEmpty()) 1 else Progress.compute(ledger, today, db.xpDao().getAll().sumOf { it.amount.toLong() }).level.level
        if (lifted) lowerShowers(level())
        // A beast that leaves takes what it brought along, and the world is measured again.
        while (shrinkWorld(level(), lifted)) Unit
        Taken(level(), featIds, vigils.map { it.second.id }.toSet())
    }

    /** What a shower pays is a part of the level it fell at, so one that fell at a level that was given pays for the real one. */
    private suspend fun lowerShowers(level: Int) {
        for (r in db.xpDao().getByType(MeteorLog.LEVEL)) {
            val ref = r.ref ?: continue
            val was = ref.substringAfterLast('|').toIntOrNull() ?: continue
            if (r.epochMs !in THEN || was <= level) continue
            db.xpDao().update(r.copy(ref = "${ref.substringBeforeLast('|')}|$level"))
            for (p in db.xpDao().getByType(SkyBook.METEOR)) if (p.ref == ref.substringBeforeLast('|')) {
                db.xpDao().update(p.copy(amount = (p.amount * LevelCurve.xpToNext(level) / LevelCurve.xpToNext(was)).toInt()))
            }
        }
    }

    /**
     * The own world is as large as the dust that was really found for it, and no larger than the level allows. Its beasts hatch one after
     * the other, from eggs that lie in a world of a certain size. Returns true when a beast had to leave.
     */
    private suspend fun shrinkWorld(level: Int, lifted: Boolean): Boolean {
        val rows = db.xpDao().getByTypes(WorldBook.TYPES)
        val book = rows.toBookRows()
        val found = book.filter { it.type == WorldBook.DUST }.mapNotNull { WorldBook.grant(it.ref) }.distinctBy { it.key }.sumOf { it.amount } +
            book.filter { it.type == WorldBook.TRAIT || it.type == WorldBook.GIFT }.mapNotNull(WorldBook::broughtOf).sumOf { it.dust }
        val feed = rows.firstOrNull { it.type == WorldBook.FED }
        val fed = feed?.ref?.toIntOrNull() ?: 0
        val breaks = rows.filter { it.type == WorldBook.BREAK }.associateBy { it.ref }
        var tier = WorldTier.DUST
        while (true) {
            val next = tier.next ?: break
            val broke = breaks[next.name] ?: break
            if (next.fromDust > minOf(fed, found) || lifted && broke.epochMs in THEN && next.level > level) break
            tier = next
        }
        val now = minOf(fed, found, tier.next?.fromDust ?: Int.MAX_VALUE)
        db.xpDao().delete(breaks.values.filter { b -> WorldTier.entries.any { it.name == b.ref && it > tier } })
        if (feed != null && now != fed) db.xpDao().update(feed.copy(ref = now.toString()))

        val done = rows.filter { it.type == WorldBook.HATCH }.mapNotNull { it.ref }.toSet()
        val next = WorldRules.BEASTS.indexOfFirst { it.beast.key !in done }.let { if (it < 0) WorldRules.BEASTS.size else it }
        val layer = WorldRules.layer(tier, now)
        val early = WorldRules.BEASTS.filter { it.index > next || !WorldRules.isFound(it, tier, layer) }.map { it.beast.key }.toSet()
        db.xpDao().delete(rows.filter { it.type == WorldBook.EGG && it.epochMs in THEN && it.ref?.substringBefore('|') in early })
        val leaving = rows.filter { it.type == WorldBook.HATCH && it.epochMs in THEN && it.ref in early }
        val keys = leaving.mapNotNull { it.ref }.toSet()
        db.xpDao().delete(leaving + rows.filter { it.isOf(keys) })
        return leaving.isNotEmpty()
    }

    /** The row says that one of these beasts came along, or what it brought. */
    private fun XpEvent.isOf(keys: Set<String>) = when (type) {
        WorldBook.COMPANION -> ref?.substringBefore('|') in keys
        WorldBook.TRAIT, WorldBook.GIFT -> ref?.split('|')?.getOrNull(1) in keys
        else -> false
    }

    private fun XpEvent.isMonthReward() = type == AppModel.XP_TYPE_REWARD && ref?.startsWith("month_") == true
    private fun dayOf(ms: Long, zone: ZoneId): LocalDate = Instant.ofEpochMilli(ms).atZone(zone).toLocalDate()

    companion object {
        private const val GIVEN = "OWN_GIFT"
        private val SHOWER = setOf(MeteorLog.STARTED, MeteorLog.LEVEL, SkyBook.METEOR)

        /** The only time in which anything can have been handed out. What looks the same but is older or newer was earned. */
        private val THEN = Instant.parse("2026-12-31T16:00:00Z").toEpochMilli()..Instant.parse("2027-02-01T00:00:00Z").toEpochMilli()
    }
}
