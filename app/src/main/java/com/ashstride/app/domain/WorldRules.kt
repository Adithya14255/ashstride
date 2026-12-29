package com.ashstride.app.domain

import java.time.DayOfWeek
import java.time.LocalDate

/**
 * How large your own world has grown. The names follow the old picture of a thousand worlds in one greater world, and a thousand of
 * those in a greater one still. [fromDust] is what must have been fed to it in all, [level] the level you need to break through to it.
 */
enum class WorldTier(val title: String, val line: String, val fromDust: Int, val level: Int) {
    DUST("Dust World", "A whole world inside a speck of dust.", 0, 1),
    SMALL("Small Thousand World", "The dust has settled. There is land, and there is sea.", 150, 10),
    MIDDLE("Middle Thousand World", "Rings, moons and islands gather round it.", 800, 25),
    GREAT("Great Thousand World", "It has a sun of its own, and worlds that follow it.", 2_500, 45),
    UNIVERSE("Universe", "A whole galaxy turns, and it is yours.", 6_000, 70),
    ETERNAL("Eternal Universe", "Galaxies like grains of sand. It will not end.", 14_000, 100),
    ;

    val next: WorldTier? get() = entries.getOrNull(ordinal + 1)
}

/** What an egg asks for, counted from the moment you begin to warm it. */
data class HatchDeed(
    val steps: Int,
    /** Days on which the daily goal was met. */
    val goals: Int = 0,
    /** One day with at least this many steps. */
    val day: Int = 0,
)

/** One of the twelve beasts of the months, as it can hatch in your world. */
class WorldBeast(val beast: Beast, val index: Int, val deed: HatchDeed) {
    /** The world needs this size, and in it this many layers, before the egg is found. */
    val tier: WorldTier = WorldTier.entries[index / 2]
    val layer: Int = if (index % 2 == 0) 1 else 5
    val xp: Int = if (index == 11) 5_000 else 300 * (index + 1)
}

/** One amount of world dust that was earned. [key] is its place in the book: whatever it is for can only ever be paid once. */
data class DustGrant(val key: String, val amount: Int, val label: String, val date: LocalDate) {
    val source: DustSource get() = DustSource.entries.first { it.key == key.removePrefix(WorldRules.PAST).substringBefore(":") || it == DustSource.OTHER }
}

/** What world dust is found with: its [title], and [how] it pays. */
enum class DustSource(val key: String, val title: String, val how: String) {
    STEPS("steps", "Steps", "${WorldRules.PER_THOUSAND} for every 1,000 steps"),
    DAY("day", "Great days", "${WorldRules.GREAT_DAY} for one and a half times your goal, ${WorldRules.DOUBLE_DAY} for twice"),
    WEEK("week", "Full weeks", "${WorldRules.PERFECT_WEEK} for a goal met every day, Monday to Sunday"),
    VIGIL("vigil", "Vigils", "${WorldRules.vigilDust(ChallengeTier.EASY)} to ${WorldRules.vigilDust(ChallengeTier.LEGENDARY)}, the harder the more"),
    PLACE("place", "Places", "${WorldRules.PLACE} for each new one on the journey"),
    STAR("star", "New stars", "${WorldRules.starDust(1)} to ${WorldRules.starDust(FlameEngine.STAR_COUNT - 1)}, the later the more"),
    FEAT("feat", "Great feats", "10 to 150, once for each"),
    SHOWER("shower", "Meteor showers", "${WorldRules.SHOWER}, and 1 more for every 100 steps in it. Less from a gentle one"),
    BEAST("beast", "Your companions", "From their traits and their gifts"),
    GUIDE("guide", "The guide", "${WorldRules.GUIDE_STAR} for each star you read"),
    OTHER("gift", "A gift", "So that nobody begins with nothing"),
}

/** The egg being warmed: when that began and how many steps the day already had. */
data class WarmEgg(val key: String, val since: LocalDate, val stepsBefore: Int)

data class HatchProgress(val steps: Long, val goals: Int, val bestDay: Int, val deed: HatchDeed) {
    val done: Boolean get() = steps >= deed.steps && goals >= deed.goals && bestDay >= deed.day

    /** 0..1: the part that is furthest behind decides. */
    val fraction: Float
        get() = minOf(
            steps / deed.steps.toFloat(),
            if (deed.goals == 0) 1f else goals / deed.goals.toFloat(),
            if (deed.day == 0) 1f else bestDay / deed.day.toFloat(),
        ).coerceIn(0f, 1f)
}

data class WorldState(
    val tier: WorldTier,
    /** Dust fed to the world in all. */
    val fed: Int,
    /** Dust earned and not fed yet. */
    val dust: Int,
    val level: Int,
    /** Keys of the beasts that hatched, first to last. */
    val hatched: List<String>,
    val egg: WarmEgg?,
    val progress: HatchProgress?,
    /** Every grant, newest first. */
    val grants: List<DustGrant>,
    /** Who walks with you, one row for every change, oldest first. */
    val company: List<CompanionRow> = emptyList(),
    /** The moment the first companion came along. */
    val sinceMs: Long = 0L,
    /** What the companions brought: by their traits, and as gifts. */
    val brought: List<Brought> = emptyList(),
) {
    /** 1..9 inside a tier; the Eternal Universe has no last layer. */
    val layer: Int get() = WorldRules.layer(tier, fed)

    /** How far the world is inside its tier, 0..1. */
    val growth: Float get() = WorldRules.growth(tier, fed)

    /** Dust the world can still take before it has to break through, or null when there is no end to it. */
    val room: Int? get() = tier.next?.let { (it.fromDust - fed).coerceAtLeast(0) }
    val full: Boolean get() = room == 0

    /** Dust until the next layer (or, on the ninth, until the tier is full). */
    val toLayer: Int get() = costOf(1)

    /** All dust ever found, by what it was found with. */
    val found: Map<DustSource, Int>
        get() = (grants.map { it.source to it.amount } + (DustSource.BEAST to brought.sumOf { it.dust })).groupBy({ it.first }, { it.second }).mapValues { it.value.sum() }

    /** So many whole layers of this size can be grown with the dust there is. */
    val layersWithin: Int get() { val most = if (tier.next == null) Int.MAX_VALUE else WorldRules.LAYERS + 1 - layer; var n = 0; while (n < most && !full && costOf(n + 1) <= dust) n++; return n }

    /** What the next [layers] layers cost. */
    fun costOf(layers: Int): Int = (WorldRules.layerEnd(tier, layer - 1 + layers) - fed).coerceAtLeast(0)

    fun companion(day: LocalDate): WorldBeast? = Companions.on(company, day)

    /** When the next gift can be opened, or null while nobody walks with you. */
    fun giftAt(day: LocalDate): Long? = Companions.giftAt(company, sinceMs, brought.filter { it.gift }.maxOfOrNull { it.atMs } ?: 0L, day)

    fun giftReady(day: LocalDate, nowMs: Long): Boolean = giftAt(day)?.let { nowMs >= it } ?: false
    val canBreakThrough: Boolean get() = full && level >= (tier.next?.level ?: Int.MAX_VALUE)

    /** The beast whose egg comes next, or null when all twelve have hatched. */
    val next: WorldBeast? get() = WorldRules.BEASTS.getOrNull(hatched.size)

    /** The next egg has been found and can be warmed. */
    val eggFound: Boolean get() = next?.let { WorldRules.isFound(it, tier, layer) } ?: false
    val canHatch: Boolean get() = progress?.done == true

    /** There is something to do in your world right now. */
    val calls: Boolean get() = canBreakThrough || canHatch || (eggFound && egg == null) || (!full && dust >= toLayer) || (hatched.isNotEmpty() && company.isEmpty())
}

object WorldRules {
    const val LAYERS = 9

    /** Before the key of a sum that stands for everything of one kind from before the world was born. */
    const val PAST = "past:"
    private const val ETERNAL_LAYER = 1_000

    /** January to December; the dragon is the last. */
    val BEASTS: List<WorldBeast> = listOf(
        HatchDeed(30_000),
        HatchDeed(50_000, goals = 3),
        HatchDeed(80_000, goals = 5),
        HatchDeed(100_000, day = 15_000),
        HatchDeed(130_000, goals = 10),
        HatchDeed(160_000, day = 18_000),
        HatchDeed(200_000, goals = 14),
        HatchDeed(250_000, day = 20_000),
        HatchDeed(300_000, goals = 21),
        HatchDeed(350_000, day = 25_000),
        HatchDeed(420_000, goals = 30),
        HatchDeed(600_000, goals = 40, day = 30_000),
    ).mapIndexed { i, d -> WorldBeast(Constellations.ALL[i], i, d) }

    fun beast(key: String): WorldBeast = BEASTS.first { it.beast.key == key }

    fun layer(tier: WorldTier, fed: Int): Int {
        val next = tier.next ?: return 1 + (fed - tier.fromDust).coerceAtLeast(0) / ETERNAL_LAYER
        return (1 + (fed - tier.fromDust).coerceAtLeast(0) * LAYERS / (next.fromDust - tier.fromDust)).coerceAtMost(LAYERS)
    }

    /** All the dust it takes to fill layer [layer] of [tier]; layer 0 is where the tier begins. */
    fun layerEnd(tier: WorldTier, layer: Int): Int {
        val next = tier.next ?: return tier.fromDust + layer * ETERNAL_LAYER
        return tier.fromDust + (layer * (next.fromDust - tier.fromDust) + LAYERS - 1) / LAYERS
    }

    fun growth(tier: WorldTier, fed: Int): Float {
        val next = tier.next ?: return ((fed - tier.fromDust) % ETERNAL_LAYER / ETERNAL_LAYER.toFloat()).coerceIn(0f, 1f)
        return ((fed - tier.fromDust) / (next.fromDust - tier.fromDust).toFloat()).coerceIn(0f, 1f)
    }

    fun isFound(b: WorldBeast, tier: WorldTier, layer: Int): Boolean =
        tier.ordinal > b.tier.ordinal || tier == b.tier && layer >= b.layer

    /** So that nobody begins with nothing. */
    const val BIRTH_GIFT = 60

    /** For every thousand steps ever walked. */
    const val PER_THOUSAND = 1

    /** For reading one star of the guide, and for the last of them. */
    const val GUIDE_STAR = 15
    const val GUIDE_ALL = 150

    const val SHOWER = 30
    fun showerDust(shower: MeteorShower, steps: Int): Int = if (shower.gentle) 10 + steps / 1_000 else SHOWER + steps / 100

    fun vigilDust(tier: ChallengeTier): Int = when (tier) {
        ChallengeTier.EASY -> 20
        ChallengeTier.MEDIUM -> 40
        ChallengeTier.HARD -> 70
        ChallengeTier.LEGENDARY -> 150
    }

    const val PERFECT_WEEK = 30
    const val GREAT_DAY = 10
    const val DOUBLE_DAY = 20
    const val PLACE = 50

    fun starDust(star: Int): Int = 20 + 5 * star

    private fun featDust(rim: BadgeRim): Int = when (rim) {
        BadgeRim.PRISMATIC -> 150
        BadgeRim.GOLD -> 60
        BadgeRim.SILVER -> 25
        else -> 10
    }

    /**
     * Everything that dust is paid for, from the first day on record. What was done before the world was [born] is one sum for each kind,
     * because the walking of all the days before counts like any other. Always worked out from the whole history, so that a day read late
     * still pays; the keys keep anything from paying twice.
     */
    fun earned(
        born: LocalDate,
        ledger: List<LedgerDay>,
        vigils: List<WonChallenge>,
        feats: List<FeatRecord>,
        places: List<Pair<String, Double>>,
        showers: List<Pair<MeteorShower, Int>>,
    ): List<DustGrant> {
        val out = ArrayList<DustGrant>()
        val byDate = ledger.associateBy { it.date }
        var before = 0.0
        for (s in StreakEngine.timeline(ledger)) {
            val d = s.day
            val after = before + d.distanceKm
            if (d.met && d.steps >= 2 * d.goal) out += DustGrant("day:${d.date}", DOUBLE_DAY, "Twice your goal", d.date)
            else if (d.met && d.steps * 2 >= d.goal * 3) out += DustGrant("day:${d.date}", GREAT_DAY, "A great day", d.date)
            for (i in 1 until FlameEngine.STAR_COUNT) if (s.total == FlameEngine.starUnlockDay(i)) out += DustGrant("star:$i:${d.date}", starDust(i), "A new star", d.date)
            places.forEachIndexed { i, (name, km) -> if (km > before && km <= after) out += DustGrant("place:$i", PLACE, name, d.date) }
            if (d.date.dayOfWeek == DayOfWeek.SUNDAY && (0L..6L).all { byDate[d.date.minusDays(it)]?.met == true }) {
                out += DustGrant("week:${d.date}", PERFECT_WEEK, "Seven goals in a week", d.date)
            }
            before = after
        }
        for (v in vigils) out += DustGrant("vigil:${v.challenge.id}", vigilDust(v.challenge.tier), "Vigil kept", v.date)
        for (f in feats) out += DustGrant("feat:${f.def.id}", featDust(f.def.rim), f.def.title, f.firstDate)
        for ((shower, steps) in showers) if (steps > 0) out += DustGrant("shower:${shower.ref}", showerDust(shower, steps), if (shower.gentle) "Gentle shower" else "Meteor shower", shower.date)
        val (past, since) = out.partition { it.date.isBefore(born) }
        val sums = past.groupBy { it.source }.map { (kind, all) -> DustGrant(PAST + kind.key, all.sumOf { it.amount }, "Before your world began", born) }
        val steps = (ledger.sumOf { it.steps.toLong() } / 1_000 * PER_THOUSAND).toInt()
        val walked = if (steps > 0) listOf(DustGrant(DustSource.STEPS.key, steps, "Your steps", ledger.last().date)) else emptyList()
        return walked + sums + since
    }

    fun hatchProgress(egg: WarmEgg, ledger: List<LedgerDay>): HatchProgress {
        val deed = beast(egg.key).deed
        val days = ledger.filter { !it.date.isBefore(egg.since) }
        // What the day already had when the egg was taken up does not count again.
        val later = days.filter { it.date.isAfter(egg.since) }
        val first = days.firstOrNull { it.date == egg.since }
        val steps = days.sumOf { it.steps.toLong() } - minOf(egg.stepsBefore, first?.steps ?: 0)
        val goals = later.count { it.met } + if (first != null && first.met && egg.stepsBefore < first.goal) 1 else 0
        val best = maxOf(later.maxOfOrNull { it.steps } ?: 0, first?.steps?.takeIf { deed.day == 0 || egg.stepsBefore < deed.day } ?: 0)
        return HatchProgress(steps.coerceAtLeast(0), goals, best, deed)
    }
}

/**
 * The world is kept in the book of XP events with an amount of zero, so it is part of every backup and needs no table of its own.
 * A row's reference holds what the world needs to know.
 */
object WorldBook {
    const val DUST = "WORLD_DUST"
    const val FED = "WORLD_FED"
    const val BREAK = "WORLD_BREAK"
    const val EGG = "WORLD_EGG"

    /** Carries the XP of the beast. */
    const val HATCH = "WORLD_HATCH"

    /** Who walks with you from a day on. */
    const val COMPANION = "WORLD_COMPANION"

    /** What a companion's trait brought on one day, and a gift it brought. Both may carry XP. */
    const val TRAIT = "WORLD_TRAIT"
    const val GIFT = "WORLD_GIFT"
    val TYPES = listOf(DUST, FED, BREAK, EGG, HATCH, COMPANION, TRAIT, GIFT)

    data class Row(val type: String, val ref: String, val xp: Int = 0, val atMs: Long = 0)

    fun dust(g: DustGrant): String = listOf(g.key, g.amount, g.date, g.label).joinToString("|")

    fun grant(ref: String): DustGrant? {
        val p = ref.split("|", limit = 4)
        if (p.size < 4) return null
        return DustGrant(p[0], p[1].toIntOrNull() ?: return null, p[3], runCatching { LocalDate.parse(p[2]) }.getOrNull() ?: return null)
    }

    fun egg(e: WarmEgg): String = "${e.key}|${e.since}|${e.stepsBefore}"

    private fun eggOf(ref: String): WarmEgg? {
        val p = ref.split("|")
        if (p.size < 3) return null
        return WarmEgg(p[0], runCatching { LocalDate.parse(p[1]) }.getOrNull() ?: return null, p[2].toIntOrNull() ?: return null)
    }

    fun companion(c: CompanionRow): String = "${c.key}|${c.from}"

    fun companionOf(ref: String): CompanionRow? {
        val p = ref.split("|")
        if (p.size < 2 || WorldRules.BEASTS.none { it.beast.key == p[0] }) return null
        return CompanionRow(p[0], runCatching { LocalDate.parse(p[1]) }.getOrNull() ?: return null)
    }

    fun brought(b: Brought): String = "${b.date}|${b.key}|${b.dust}|${b.honor}"

    fun broughtOf(row: Row): Brought? {
        val p = row.ref.split("|")
        if (p.size < 4) return null
        return Brought(runCatching { LocalDate.parse(p[0]) }.getOrNull() ?: return null, p[1], row.xp, p[2].toIntOrNull() ?: return null, p[3].toIntOrNull() ?: return null, row.type == GIFT, row.atMs)
    }

    fun read(rows: List<Row>, level: Int, ledger: List<LedgerDay>): WorldState {
        val grants = rows.filter { it.type == DUST }.mapNotNull { grant(it.ref) }.distinctBy { it.key }
        val fed = rows.filter { it.type == FED }.sumOf { it.ref.toIntOrNull() ?: 0 }
        val broken = rows.filter { it.type == BREAK }.map { it.ref }.toSet()
        // One tier after the other: a gap would mean a tier nobody broke through to.
        val tier = WorldTier.entries.drop(1).takeWhile { it.name in broken }.lastOrNull() ?: WorldTier.DUST
        val done = rows.filter { it.type == HATCH }.map { it.ref }.toSet()
        val hatched = WorldRules.BEASTS.map { it.beast.key }.takeWhile { it in done }
        val next = WorldRules.BEASTS.getOrNull(hatched.size)
        val company = rows.filter { it.type == COMPANION }.mapNotNull { companionOf(it.ref) }.sortedBy { it.from }
        val brought = rows.filter { it.type == TRAIT || it.type == GIFT }.mapNotNull(::broughtOf)
        val egg = rows.filter { it.type == EGG }.mapNotNull { eggOf(it.ref) }.firstOrNull { it.key == next?.beast?.key }
        return WorldState(
            tier = tier,
            fed = fed,
            dust = (grants.sumOf { it.amount } + brought.sumOf { it.dust } - fed).coerceAtLeast(0),
            level = level,
            hatched = hatched,
            egg = egg,
            progress = egg?.let { WorldRules.hatchProgress(it, ledger) },
            grants = grants.sortedByDescending { it.date },
            company = company,
            sinceMs = rows.filter { it.type == COMPANION }.minOfOrNull { it.atMs } ?: 0L,
            brought = brought,
        )
    }
}
