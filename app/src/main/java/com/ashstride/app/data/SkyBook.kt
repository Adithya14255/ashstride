package com.ashstride.app.data

import androidx.room.withTransaction
import com.ashstride.app.data.db.AshDatabase
import com.ashstride.app.data.db.XpEvent
import com.ashstride.app.domain.DustGrant
import com.ashstride.app.domain.FeatRecord
import com.ashstride.app.domain.LedgerDay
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
import kotlin.random.Random

/**
 * Meteor showers and the own world, as they are written down: rows of the XP book, so every backup has them. Each write looks at what
 * is stored first and happens in one transaction, so nothing can be paid, fed or hatched twice.
 */
class SkyBook(private val db: AshDatabase) {
    private suspend fun rows(type: String) = db.xpDao().getByType(type)
    private suspend fun write(type: String, ref: String, amount: Int = 0) =
        db.xpDao().insert(XpEvent(epochMs = System.currentTimeMillis(), type = type, amount = amount, ref = ref))

    /** Draws the days of the showers the first time it is asked, and gives the ones up to [until]. */
    suspend fun showers(until: LocalDate, zone: ZoneId): List<MeteorShower> {
        val ref = db.withTransaction {
            rows(SEED).firstOrNull()?.ref ?: "${Random.nextLong()}|${LocalDate.now(zone)}".also { write(SEED, it) }
        }
        return showersOf(ref, until, zone)
    }

    /** Pays the XP of every recent shower for the steps known by now. A reading that comes back smaller takes nothing away. */
    suspend fun settleShowers(ledger: List<LedgerDay>, goalNow: Int, zone: ZoneId): List<Pair<MeteorShower, Int>> {
        val now = System.currentTimeMillis()
        val today = LocalDate.now(zone)
        val samples = db.bucketDao().getAll().map { StepSample(it.startMs, it.steps) }
        val recent = showers(today, zone).filter { it.startMs <= now && !it.date.isBefore(today.minusDays(RECENT_DAYS)) }
        return recent.map { shower ->
            val steps = MeteorRules.steps(shower, samples)
            val xp = MeteorRules.bonusXp(steps, ledger.firstOrNull { it.date == shower.date }?.goal ?: goalNow)
            db.withTransaction {
                val old = rows(METEOR).firstOrNull { it.ref == shower.ref }
                if (old == null) { if (xp > 0) write(METEOR, shower.ref, xp) } else if (xp > old.amount) db.xpDao().update(old.copy(amount = xp))
            }
            shower to steps
        }
    }

    /** The day the own world was born; the first time, that is today, with a gift for the way walked before. */
    private suspend fun born(level: Int): LocalDate {
        rows(BORN).firstOrNull()?.ref?.let { r -> runCatching { LocalDate.parse(r) }.getOrNull()?.let { return it } }
        val today = LocalDate.now()
        write(BORN, today.toString())
        write(WorldBook.DUST, WorldBook.dust(DustGrant("gift", WorldRules.birthGift(level), "The road behind you", today)))
        return today
    }

    /** Writes down all world dust that was earned since and is not in the book yet. */
    suspend fun settleWorld(
        level: Int, ledger: List<LedgerDay>, vigils: List<WonChallenge>, feats: List<FeatRecord>, places: List<Pair<String, Double>>, showers: List<Pair<MeteorShower, Int>>,
    ) = db.withTransaction {
        val earned = WorldRules.earned(born(level), ledger, vigils, feats, places, showers)
        val stored = rows(WorldBook.DUST).mapNotNull { r -> r.ref?.let(WorldBook::grant)?.let { it.key to (it to r) } }.toMap()
        for (g in earned) {
            val old = stored[g.key]
            if (old == null) write(WorldBook.DUST, WorldBook.dust(g))
            else if (g.amount > old.first.amount) db.xpDao().update(old.second.copy(ref = WorldBook.dust(g)))
        }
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
        const val SEED = "METEOR_SEED"
        const val METEOR = "METEOR"
        const val BORN = "WORLD_BORN"

        /** The quarter-hour steps a shower is paid from are kept for at least this long. */
        private const val RECENT_DAYS = 14L

        fun showersOf(ref: String, until: LocalDate, zone: ZoneId): List<MeteorShower> {
            val p = ref.split("|")
            val seed = p.getOrNull(0)?.toLongOrNull() ?: return emptyList()
            val anchor = p.getOrNull(1)?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: return emptyList()
            return MeteorRules.showers(seed, anchor, until, zone)
        }
    }
}

fun List<XpEvent>.toBookRows(): List<WorldBook.Row> = mapNotNull { e -> e.ref?.let { WorldBook.Row(e.type, it) } }
