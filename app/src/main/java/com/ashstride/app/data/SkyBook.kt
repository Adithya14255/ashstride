package com.ashstride.app.data

import androidx.room.withTransaction
import com.ashstride.app.data.db.AshDatabase
import com.ashstride.app.data.db.XpEvent
import com.ashstride.app.domain.Brought
import com.ashstride.app.domain.CompanionRow
import com.ashstride.app.domain.Companions
import com.ashstride.app.domain.DustGrant
import com.ashstride.app.domain.FeatRecord
import com.ashstride.app.domain.LedgerDay
import com.ashstride.app.domain.MeteorLog
import com.ashstride.app.domain.MeteorRules
import com.ashstride.app.domain.MeteorShower
import com.ashstride.app.domain.StepSample
import com.ashstride.app.domain.WarmEgg
import com.ashstride.app.domain.WonChallenge
import com.ashstride.app.domain.WorldBook
import com.ashstride.app.domain.WorldRules
import com.ashstride.app.domain.WorldState
import com.ashstride.app.domain.toLedger
import java.time.LocalDate
import java.time.ZoneId

/**
 * Meteor showers and the own world, as they are written down: rows of the XP book, so every backup has them. Each write looks at what
 * is stored first and happens in one transaction, so nothing can be paid, fed or hatched twice.
 */
class SkyBook(private val db: AshDatabase) {
    private suspend fun rows(type: String) = db.xpDao().getByType(type)
    private suspend fun write(type: String, ref: String, amount: Int = 0) =
        db.xpDao().insert(XpEvent(epochMs = System.currentTimeMillis(), type = type, amount = amount, ref = ref))

    /** What the book says about showers. The first time it is asked, the weekly comets begin. */
    suspend fun meteors(): MeteorLog = db.withTransaction {
        if (rows(MeteorLog.WEEKLY).isEmpty()) write(MeteorLog.WEEKLY, System.currentTimeMillis().toString())
        db.xpDao().getByTypes(MeteorLog.TYPES).toMeteorLog()
    }

    suspend fun showers(until: LocalDate, zone: ZoneId): List<MeteorShower> = meteors().showers(until, zone)

    /** Lets this week's comet fall now. False when it has fallen already. */
    suspend fun startShower(nowMs: Long, zone: ZoneId): Boolean = db.withTransaction {
        val comet = meteors().comet(nowMs, zone) ?: return@withTransaction false
        write(MeteorLog.STARTED, MeteorLog.started(MeteorRules.start(comet, nowMs, zone)))
        true
    }

    /** What a shower has paid: [xp] for the [steps] taken in it. */
    class Paid(val shower: MeteorShower, val steps: Int, val xp: Int)

    /**
     * Pays the XP of every recent shower for the steps known by now. A reading that comes back smaller takes nothing away. The level a
     * shower falls at is written down the first time, so what it pays does not grow with the levels that come after it.
     */
    suspend fun settleShowers(levelNow: Int, zone: ZoneId): List<Paid> {
        val now = System.currentTimeMillis()
        val today = LocalDate.now(zone)
        val samples = db.bucketDao().getAll().map { StepSample(it.startMs, it.steps) }
        val recent = showers(today, zone).filter { it.startMs <= now && !it.date.isBefore(today.minusDays(RECENT_DAYS)) }
        return recent.map { fallen ->
            val shower = if (fallen.level != null) fallen else fallen.copy(level = levelNow).also { write(MeteorLog.LEVEL, MeteorLog.level(it, levelNow)) }
            val steps = MeteorRules.steps(shower, samples)
            val xp = MeteorRules.bonusXp(shower, steps, levelNow)
            val paid = db.withTransaction {
                val old = rows(METEOR).firstOrNull { it.ref == shower.ref }
                if (old == null) { if (xp > 0) write(METEOR, shower.ref, xp) } else if (xp > old.amount) db.xpDao().update(old.copy(amount = xp))
                maxOf(xp, old?.amount ?: 0)
            }
            Paid(shower, steps, paid)
        }
    }

    /** The day the own world was born; the first time, that is today, with a small gift. What was walked before is paid by [WorldRules.earned]. */
    private suspend fun born(): LocalDate {
        rows(BORN).firstOrNull()?.ref?.let { r -> runCatching { LocalDate.parse(r) }.getOrNull()?.let { return it } }
        val today = LocalDate.now()
        write(BORN, today.toString())
        write(WorldBook.DUST, WorldBook.dust(DustGrant("gift", WorldRules.BIRTH_GIFT, "A gift to begin with", today)))
        return today
    }

    /** Writes down all world dust that was earned since and is not in the book yet. */
    suspend fun settleWorld(
        ledger: List<LedgerDay>, vigils: List<WonChallenge>, feats: List<FeatRecord>, places: List<Pair<String, Double>>, showers: List<Pair<MeteorShower, Int>>,
    ) = db.withTransaction {
        val earned = WorldRules.earned(born(), ledger, vigils, feats, places, showers)
        val stored = rows(WorldBook.DUST).mapNotNull { r -> r.ref?.let(WorldBook::grant)?.let { it.key to (it to r) } }.toMap()
        for (g in earned) {
            val old = stored[g.key]
            if (old == null) write(WorldBook.DUST, WorldBook.dust(g))
            else if (g.amount > old.first.amount) db.xpDao().update(old.second.copy(ref = WorldBook.dust(g)))
        }
        settleTraits(ledger, vigils)
    }

    private suspend fun company(): List<CompanionRow> = rows(WorldBook.COMPANION).mapNotNull { r -> r.ref?.let(WorldBook::companionOf) }.sortedBy { it.from }

    /** One row for every day a trait paid. Like the dust, it can still grow while the day goes on, and never shrinks. */
    private suspend fun settleTraits(ledger: List<LedgerDay>, vigils: List<WonChallenge>) {
        val paid = Companions.traits(company(), ledger, vigils)
        if (paid.isEmpty()) return
        val stored = rows(WorldBook.TRAIT).mapNotNull { r -> WorldBook.broughtOf(WorldBook.Row(r.type, r.ref ?: "", r.amount))?.let { it.date to (it to r) } }.toMap()
        for (b in paid) {
            val old = stored[b.date]
            if (old == null) { write(WorldBook.TRAIT, WorldBook.brought(b), b.xp); continue }
            val (was, row) = old
            val now = was.copy(xp = maxOf(was.xp, b.xp), dust = maxOf(was.dust, b.dust), honor = maxOf(was.honor, b.honor))
            if (now != was) db.xpDao().update(row.copy(ref = WorldBook.brought(now), amount = now.xp))
        }
    }

    /** The beast [key] walks with you: at once if nobody does yet, otherwise from tomorrow. Returns the first day, or null when it cannot. */
    suspend fun walkWith(level: Int, key: String, today: LocalDate): LocalDate? = db.withTransaction {
        if (key !in state(level).hatched) return@withTransaction null
        val company = company()
        val from = Companions.startOf(company, today)
        val later = rows(WorldBook.COMPANION).filter { r -> r.ref?.let(WorldBook::companionOf)?.from == from }
        val same = Companions.on(company.filter { it.from.isBefore(from) }, from)?.beast?.key == key
        // Choosing today's companion again takes back a change that was meant for tomorrow.
        if (later.isNotEmpty()) db.xpDao().update(later.first().copy(ref = WorldBook.companion(CompanionRow(key, from))))
        else if (!same) write(WorldBook.COMPANION, WorldBook.companion(CompanionRow(key, from)))
        from
    }

    /** Opens the gift that is there. What is in it was settled before, so trying again cannot change it. */
    suspend fun openGift(level: Int, today: LocalDate): Brought? = db.withTransaction {
        val w = state(level)
        val at = w.giftAt(today) ?: return@withTransaction null
        if (System.currentTimeMillis() < at) return@withTransaction null
        val key = w.companion(today)?.beast?.key ?: return@withTransaction null
        val b = Companions.gift(at, w.hatched.size)
        val got = Brought(today, key, b.xp, b.dust, b.honor, gift = true)
        write(WorldBook.GIFT, WorldBook.brought(got), got.xp)
        got
    }

    /** All honor that traits and gifts brought. */
    suspend fun honorBrought(): Int = db.xpDao().getByTypes(listOf(WorldBook.TRAIT, WorldBook.GIFT)).toBookRows().mapNotNull(WorldBook::broughtOf).sumOf { it.honor }

    /** World dust for the star [key] of the guide, and for the whole of it with the last of [all] its stars; each pays once. Returns what this one paid. */
    suspend fun readGuide(key: String, all: List<String>): Int = db.withTransaction {
        val stored = rows(WorldBook.DUST).mapNotNull { r -> r.ref?.let(WorldBook::grant)?.key }.toSet()
        val today = LocalDate.now()
        var paid = 0
        val whole = all.all { it == key || "guide:$it" in stored }
        for ((k, n) in listOfNotNull("guide:$key" to WorldRules.GUIDE_STAR, if (whole) "guide:all" to WorldRules.GUIDE_ALL else null)) if (k !in stored) {
            write(WorldBook.DUST, WorldBook.dust(DustGrant(k, n, "Read in the guide", today)))
            paid += n
        }
        paid
    }

    private suspend fun state(level: Int): WorldState =
        WorldBook.read(db.xpDao().getByTypes(WorldBook.TYPES).toBookRows(), level, db.dayDao().getAll().toLedger())

    /** Feeds up to [amount] dust. Returns how much the world took. */
    suspend fun feed(level: Int, amount: Int): Int = db.withTransaction {
        val s = state(level)
        val take = minOf(amount, s.dust, s.room ?: Int.MAX_VALUE).coerceAtLeast(0)
        if (take > 0) {
            // One row holds everything that was fed, so feeding little by little does not fill the book.
            val row = rows(WorldBook.FED).firstOrNull()
            if (row == null) write(WorldBook.FED, take.toString()) else db.xpDao().update(row.copy(ref = ((row.ref?.toIntOrNull() ?: 0) + take).toString()))
        }
        take
    }

    suspend fun breakThrough(level: Int): Boolean = db.withTransaction {
        val s = state(level)
        val next = s.tier.next
        if (next == null || !s.canBreakThrough) false else { write(WorldBook.BREAK, next.name); true }
    }

    suspend fun warmEgg(level: Int): Boolean = db.withTransaction {
        val s = state(level)
        val next = s.next
        if (next == null || s.egg != null || !s.eggFound) false else {
            val today = LocalDate.now()
            write(WorldBook.EGG, WorldBook.egg(WarmEgg(next.beast.key, today, db.dayDao().getAll().firstOrNull { it.date == today.toString() }?.steps ?: 0)))
            true
        }
    }

    suspend fun hatch(level: Int): Boolean = db.withTransaction {
        val s = state(level)
        val next = s.next
        if (next == null || !s.canHatch) false else { write(WorldBook.HATCH, next.beast.key, next.xp); true }
    }

    companion object {
        const val METEOR = "METEOR"
        const val BORN = "WORLD_BORN"

        /** The quarter-hour steps a shower is paid from are kept for at least this long. */
        private const val RECENT_DAYS = 14L
    }
}

fun List<XpEvent>.toMeteorLog(): MeteorLog = MeteorLog.read(mapNotNull { e -> e.ref?.let { e.type to it } })

fun List<XpEvent>.toBookRows(): List<WorldBook.Row> = mapNotNull { e -> e.ref?.let { WorldBook.Row(e.type, it, e.amount, e.epochMs) } }
