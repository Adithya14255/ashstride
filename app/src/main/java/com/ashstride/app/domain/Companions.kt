package com.ashstride.app.domain

import java.time.DayOfWeek
import java.time.LocalDate
import kotlin.random.Random

/** The beast [key] walks with you from the day [from] on, until another one does. */
data class CompanionRow(val key: String, val from: LocalDate)

/** XP, world dust and honor a companion brought: by its trait on [date], or as a [gift]. */
data class Brought(val date: LocalDate, val key: String, val xp: Int, val dust: Int, val honor: Int, val gift: Boolean, val atMs: Long = 0)

/** Something a trait or a gift is worth. It is never steps, distance or a day of the streak. */
data class Bounty(val xp: Int = 0, val dust: Int = 0, val honor: Int = 0) {
    val isNothing: Boolean get() = xp <= 0 && dust <= 0 && honor <= 0
}

/** What a trait can look at: one day, the XP it paid, and what else happened on it. */
class TraitDay(val day: LedgerDay, val xp: Int, val streak: Int, val vigilDust: Int, val fullWeek: Boolean)

/** What a beast does while it walks with you. [name] and [line] are what the person reads. */
enum class Trait(val key: String, val title: String, val line: String, private val pays: (TraitDay) -> Bounty) {
    WOLF("wolf", "Pace of the pack", "10% more XP, every day.", { Bounty(xp = it.xp / 10) }),
    WHALE("whale", "Deep breath", "Half as much world dust again for your steps.", { Bounty(dust = it.day.steps / 2_000) }),
    RAM("ram", "Never gives up", "8 world dust each time you meet your goal.", { Bounty(dust = if (it.day.met) 8 else 0) }),
    BULL("bull", "Workhorse", "20% more XP, Monday to Friday.", { Bounty(xp = if (it.day.date.dayOfWeek < DayOfWeek.SATURDAY) it.xp / 5 else 0) }),
    LION("lion", "Pride", "3 honor for each day of 1.5 times your goal.", { Bounty(honor = if (it.great) 3 else 0) }),
    SWAN("swan", "Weekend wings", "50% more XP on Saturday and Sunday.", { Bounty(xp = if (it.day.date.dayOfWeek >= DayOfWeek.SATURDAY) it.xp / 2 else 0) }),
    SCORPION("scorpion", "Sharp focus", "A vigil kept pays its dust twice, and 10 honor.", { Bounty(dust = it.vigilDust, honor = if (it.vigilDust > 0) 10 else 0) }),
    PEGASUS("pegasus", "Tailwind", "1% more XP for every 10 days of your streak, up to 25%.", { Bounty(xp = it.xp * (it.streak / 10).coerceAtMost(25) / 100) }),
    EAGLE("eagle", "High flight", "20 world dust for each day of 1.5 times your goal.", { Bounty(dust = if (it.great) 20 else 0) }),
    BEAR("bear", "Winter store", "A full week pays 80 world dust and 5 honor more.", { if (it.fullWeek) Bounty(dust = 80, honor = 5) else Bounty() }),
    HOUND("hound", "Good nose", "It finds a gift every day instead of every third.", { Bounty() }),
    DRAGON("dragon", "Heart of the world", "20% more XP, half as much dust again for your steps, and 1 honor for each goal met.", { Bounty(it.xp / 5, it.day.steps / 2_000, if (it.day.met) 1 else 0) }),
    ;

    fun on(day: TraitDay): Bounty = pays(day)

    companion object {
        fun of(key: String): Trait = entries.first { it.key == key }
    }
}

private val TraitDay.great: Boolean get() = day.met && day.steps * 2L >= day.goal * 3L

/** One beast at a time walks with you. It adds what its trait says to every day, and finds a gift now and then. */
object Companions {
    private const val DAY_MS = 86_400_000L

    fun on(company: List<CompanionRow>, day: LocalDate): WorldBeast? = company.lastOrNull { !it.from.isAfter(day) }?.let { WorldRules.beast(it.key) }

    /** The first one comes along at once; a change begins tomorrow, so that nobody has to pick again and again to fit the day. */
    fun startOf(company: List<CompanionRow>, today: LocalDate): LocalDate = if (on(company, today) == null) today else today.plusDays(1)

    /** What the companion of each day brought by its trait. Days with nothing are left out. */
    fun traits(company: List<CompanionRow>, ledger: List<LedgerDay>, vigils: List<WonChallenge>): List<Brought> {
        val first = company.firstOrNull()?.from ?: return emptyList()
        val byDate = ledger.associateBy { it.date }
        val kept = vigils.groupBy({ it.date }, { WorldRules.vigilDust(it.challenge.tier) }).mapValues { it.value.sum() }
        return StreakEngine.timeline(ledger).filter { !it.day.date.isBefore(first) }.mapNotNull { s ->
            val date = s.day.date
            val beast = on(company, date) ?: return@mapNotNull null
            val sunday = date.dayOfWeek == DayOfWeek.SUNDAY && (0L..6L).all { byDate[date.minusDays(it)]?.met == true }
            val b = Trait.of(beast.beast.key).on(TraitDay(s.day, XpEngine.dayXp(s).total, s.total, kept[date] ?: 0, sunday))
            if (b.isNothing) null else Brought(date, beast.beast.key, b.xp, b.dust, b.honor, gift = false)
        }
    }

    fun giftDays(key: String): Int = if (key == Trait.HOUND.key) 1 else 3

    /** When the next gift is there: some days after the last one was opened, or after the first companion came along. */
    fun giftAt(company: List<CompanionRow>, companionSinceMs: Long, lastGiftMs: Long, today: LocalDate): Long? {
        val beast = on(company, today) ?: return null
        return maxOf(companionSinceMs, lastGiftMs) + giftDays(beast.beast.key) * DAY_MS
    }

    /** What is in it. More beasts in your world find more; about one in eight is a treasure and holds three times as much. */
    fun gift(seed: Long, hatched: Int): Bounty {
        val r = Random(seed)
        val many = 1 + hatched
        val times = if (r.nextInt(8) == 0) 3 else 1
        return when (r.nextInt(5)) {
            0, 1 -> Bounty(dust = (15 + 5 * many + r.nextInt(16)) * times)
            2, 3 -> Bounty(xp = (60 + 20 * many + 10 * r.nextInt(8)) * times)
            else -> Bounty(honor = (2 + many / 3 + r.nextInt(3)) * times)
        }
    }
}
