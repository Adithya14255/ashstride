package com.ashstride.app.ui

import androidx.room.withTransaction
import com.ashstride.app.AshstrideApp
import com.ashstride.app.data.HonestBook
import com.ashstride.app.data.SkyBook
import com.ashstride.app.data.UiPrefs
import com.ashstride.app.data.db.BadgeUnlock
import com.ashstride.app.data.db.ChallengeWeek
import com.ashstride.app.data.db.Inventory
import com.ashstride.app.data.db.MendLog
import com.ashstride.app.data.db.XpEvent
import com.ashstride.app.data.toBookRows
import com.ashstride.app.data.toMeteorLog
import com.ashstride.app.domain.BadgeCatalog
import com.ashstride.app.domain.BadgeEntry
import com.ashstride.app.domain.BadgeEvaluator
import com.ashstride.app.domain.BadgeVariant
import com.ashstride.app.domain.Brought
import com.ashstride.app.domain.CareerStats
import com.ashstride.app.domain.Challenge
import com.ashstride.app.domain.ChallengeCodec
import com.ashstride.app.domain.ChallengeGenerator
import com.ashstride.app.domain.ChallengeTier
import com.ashstride.app.domain.Comet
import com.ashstride.app.domain.FeatEngine
import com.ashstride.app.domain.FeatSummary
import com.ashstride.app.domain.FlameEngine
import com.ashstride.app.domain.FlameInfo
import com.ashstride.app.domain.HonorRules
import com.ashstride.app.domain.JourneyEngine
import com.ashstride.app.domain.JourneyPosition
import com.ashstride.app.domain.LedgerDay
import com.ashstride.app.domain.LitMonths
import com.ashstride.app.domain.MendCheck
import com.ashstride.app.domain.MenderRules
import com.ashstride.app.domain.MenderStash
import com.ashstride.app.domain.MeteorLog
import com.ashstride.app.domain.MeteorRules
import com.ashstride.app.domain.MeteorShower
import com.ashstride.app.domain.Progress
import com.ashstride.app.domain.ProgressSnapshot
import com.ashstride.app.domain.RerollRules
import com.ashstride.app.domain.RetrieveCheck
import com.ashstride.app.domain.RewardRules
import com.ashstride.app.domain.ShardReward
import com.ashstride.app.domain.ShrineEngine
import com.ashstride.app.domain.SkyDay
import com.ashstride.app.domain.SkyDays
import com.ashstride.app.domain.StatsEngine
import com.ashstride.app.domain.StatsSummary
import com.ashstride.app.domain.StepSample
import com.ashstride.app.domain.Story
import com.ashstride.app.domain.StoryParser
import com.ashstride.app.domain.StreakEngine
import com.ashstride.app.domain.Tier
import com.ashstride.app.domain.WalkPace
import com.ashstride.app.domain.WeekStatus
import com.ashstride.app.domain.WonChallenge
import com.ashstride.app.domain.WorldBook
import com.ashstride.app.domain.WorldRules
import com.ashstride.app.domain.WorldState
import com.ashstride.app.domain.toLedger
import com.ashstride.app.notify.MeteorAlarm
import com.ashstride.app.sync.ConfirmedDays
import com.ashstride.app.sync.SyncPrefs
import com.ashstride.app.ui.celebrate.Celebration
import com.ashstride.app.ui.guide.GuideTopic
import com.ashstride.app.widget.Widgets
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/** A shower while it is on: what was walked in it so far and the XP that has added. */
data class MeteorNow(val shower: MeteorShower, val steps: Int, val xp: Int)

/** So many feats one after the other get a moment each. */
private const val MOST_FEATS_AT_ONCE = 3

/** Holds app-wide state for the screens. All rules live in the domain package; this only wires data to it. */
class AppModel(private val app: AshstrideApp) {
    private val db = app.db
    private val prefs = SyncPrefs(app)
    val uiPrefs = UiPrefs(app)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default + app.calm)

    /** Always the newest value. When reading fails, it tries again a little later: a page must not stay empty for good, and the app must not close over it. */
    private fun <T> Flow<T>.kept(first: T): StateFlow<T> =
        retryWhen { e, tries -> app.failed(e); delay(minOf(30_000L, 500L * (tries + 1))); e is Exception }.stateIn(scope, SharingStarted.Eagerly, first)

    private val settleLock = Mutex()
    private val rewardLock = Mutex()

    private val _today = MutableStateFlow(LocalDate.now())
    val today: StateFlow<LocalDate> = _today

    /** Parsed from assets/story.json on first use. */
    val story: Story by lazy {
        app.assets.open("story.json").bufferedReader().use { StoryParser.parse(it.readText()) }
    }

    val ledger: StateFlow<List<LedgerDay>> =
        db.dayDao().observeAll().map { rows -> rows.toLedger() }.flowOn(Dispatchers.Default)
            .kept(emptyList())

    /** Whether the introduction was seen, or null until that is known. It is read ahead of the pages, so that a new phone begins with it. */
    val welcomed: StateFlow<Boolean?> = uiPrefs.welcomedFlow.kept(null)

    /** When steps were last read from Health Connect successfully (null before the first sync). */
    val lastSyncedAt: StateFlow<Long?> = prefs.lastSyncEpochMs.kept(null)
    val goal: StateFlow<Int> = prefs.goalFlow.kept(SyncPrefs.DEFAULT_GOAL)

    val inventory: StateFlow<Inventory> =
        db.inventoryDao().observe().map { it ?: Inventory() }
            .kept(Inventory())

    val snapshot: StateFlow<ProgressSnapshot?> =
        combine(ledger, _today, db.xpDao().observeTotal()) { l, t, x ->
            if (l.isEmpty()) null else Progress.compute(l, t, x)
        }.flowOn(Dispatchers.Default).kept(null)

    /** The star the player picked as their indicator, or -1 for "always the newest unlocked". */
    val indicator: StateFlow<Int> = uiPrefs.indicatorFlow.kept(UiPrefs.AUTO_STAR)

    /** Whether the picked star is worn in its flawless form. */
    val indicatorPure: StateFlow<Boolean> = uiPrefs.indicatorPureFlow.kept(false)

    /**
     * The streak star as the player wants to see it: their chosen star (in the form they chose) if it is available, else the
     * newest one, shown flawless by itself while the current pure streak has reached it.
     */
    val flame: StateFlow<FlameInfo?> =
        combine(snapshot, indicator, indicatorPure) { s, pick, pure ->
            s?.let {
                FlameEngine.withChoice(it.flame, pick, pure, it.streak.pure, it.streak.bestPure, it.streak.runHasMend)
            }
        }.kept(null)

    suspend fun setIndicator(star: Int, pure: Boolean = false) = uiPrefs.setIndicator(star, pure)

    /**
     * Changes the form of the star that is shown now, flawless or not. "Always the newest" stays on, except when the running
     * streak is itself flawless: the plain form can then only be had by picking this very star.
     */
    suspend fun wearForm(pure: Boolean) {
        val star = flame.value?.star ?: return
        val pick = indicator.value
        val runIsPure = (snapshot.value?.streak?.pure ?: 0) >= FlameEngine.pureUnlockDay(star)
        uiPrefs.setIndicator(if (pick == star || !pure && runIsPure) star else UiPrefs.AUTO_STAR, pure)
    }

    val stats: StateFlow<StatsSummary?> =
        combine(ledger, _today) { l, t -> if (l.isEmpty()) null else StatsEngine.summarize(l, t) }
            .flowOn(Dispatchers.Default).kept(null)

    // ---- Journey -------------------------------------------------------------------------------

    val journey: StateFlow<JourneyPosition?> =
        ledger.map { l ->
            if (l.isEmpty()) null else JourneyEngine.position(story, l.sumOf { it.distanceKm })
        }.flowOn(Dispatchers.Default).kept(null)

    // ---- Shrine --------------------------------------------------------------------------------

    private val weekRows: StateFlow<List<ChallengeWeek>> =
        db.challengeDao().observeAll().kept(emptyList())

    /** Steps a minute when walking, from the quarter hours of the last weeks. */
    val pace: StateFlow<Int> by lazy { samples.map { WalkPace.perMinute(it) }.kept(WalkPace.USUAL) }

    /** Every stored day as a star of its own. */
    val skyDays: StateFlow<Map<LocalDate, SkyDay>> =
        combine(ledger, _today) { l, t -> SkyDays.all(l, t) }.flowOn(Dispatchers.Default).kept(emptyMap())

    /** Steps in quarter hours, for the last weeks. */
    val samples: StateFlow<List<StepSample>> =
        db.bucketDao().observeAll().map { rows -> rows.map { StepSample(it.startMs, it.steps) } }
            .flowOn(Dispatchers.Default).kept(emptyList())

    val shrine: StateFlow<ShrineState?> =
        combine(weekRows, ledger, samples, _today) { rows, l, s, t ->
            if (l.isEmpty()) null else ShrineState.build(rows, l, s, t, ZoneId.systemDefault())
        }.flowOn(Dispatchers.Default).kept(null)

    /** Weekly wins, newest first. They feed the badge list, XP and the profile. */
    val wins: StateFlow<List<WonChallenge>> =
        weekRows.map { rows ->
            val zone = ZoneId.systemDefault()
            rows.filter { it.status == WeekStatus.WON }.mapNotNull { r ->
                val c = ChallengeCodec.decode(r.offersJson).firstOrNull { it.id == r.picked }
                if (c == null) null else {
                    val date = r.resolvedAtEpochMs?.let { Instant.ofEpochMilli(it).atZone(zone).toLocalDate() } ?: c.weekStart
                    WonChallenge(c, date)
                }
            }
        }.flowOn(Dispatchers.Default).kept(emptyList())

    // ---- Meteor showers and the own world --------------------------------------------------------

    private val book = SkyBook(db)
    private val minute = MutableStateFlow(System.currentTimeMillis())

    private val meteors: StateFlow<MeteorLog> =
        db.xpDao().observeByTypes(MeteorLog.TYPES).map { it.toMeteorLog() }.distinctUntilChanged().flowOn(Dispatchers.Default).kept(MeteorLog(null, null, emptyList()))

    private val showers: StateFlow<List<MeteorShower>> =
        combine(meteors, _today) { log, t -> log.showers(t.plusDays(1), ZoneId.systemDefault()) }.flowOn(Dispatchers.Default).kept(emptyList())

    /** This week's comet while its shower can still be started, or null. */
    val comet: StateFlow<Comet?> =
        combine(meteors, minute) { log, now -> log.comet(now, ZoneId.systemDefault()) }.flowOn(Dispatchers.Default).kept(null)

    /** Starts the shower of this week's comet. False when that is no longer possible. */
    suspend fun startShower(): Boolean = withContext(Dispatchers.IO + NonCancellable) {
        // To the end in one go, also when the page it was started on is left at that moment.
        val now = System.currentTimeMillis()
        val began = book.startShower(now, ZoneId.systemDefault())
        minute.value = now
        if (began) settleSky()
        began
    }

    /** The meteor shower that is on right now, with what it has brought so far, or null. */
    val meteor: StateFlow<MeteorNow?> =
        combine(showers, minute, samples, snapshot) { all, now, s, me ->
            MeteorRules.current(all, now)?.let { m ->
                val steps = MeteorRules.steps(m, s)
                MeteorNow(m, steps, MeteorRules.bonusXp(m, steps, me?.level?.level ?: 1))
            }
        }.flowOn(Dispatchers.Default).kept(null)

    /** Changes when a shower begins, and again a little after its end, when its sum is known. */
    private val showerClock: Flow<Int> =
        combine(showers, minute) { all, now -> all.count { it.startMs <= now } + all.count { it.endMs + MeteorRules.SETTLED_MS < now } }.distinctUntilChanged()

    val world: StateFlow<WorldState?> =
        combine(db.xpDao().observeByTypes(WorldBook.TYPES), snapshot, ledger) { rows, s, l ->
            if (s == null || rows.isEmpty()) null else WorldBook.read(rows.toBookRows(), s.level.level, l)
        }.flowOn(Dispatchers.Default).kept(null)

    suspend fun feedWorld(amount: Int): Int = withContext(Dispatchers.IO) { book.feed(levelNow(), amount) }
    suspend fun breakThrough(): Boolean = withContext(Dispatchers.IO) { book.breakThrough(levelNow()) }
    suspend fun warmEgg(): Boolean = withContext(Dispatchers.IO) { book.warmEgg(levelNow()) }
    suspend fun hatch(): Boolean = withContext(Dispatchers.IO) { book.hatch(levelNow()) }
    suspend fun walkWith(key: String): LocalDate? = withContext(Dispatchers.IO) { book.walkWith(levelNow(), key, _today.value) }.also { settleSky() }
    suspend fun openGift(): Brought? = withContext(Dispatchers.IO) { book.openGift(levelNow(), _today.value) }

    /** The stars of the guide that were read, or null until that is known. They are kept with the dust they paid. */
    val guideRead: StateFlow<Set<String>?> =
        db.xpDao().observeByType(WorldBook.DUST).map { rows ->
            rows.mapNotNull { r -> r.ref?.let(WorldBook::grant)?.key }.filter { it.startsWith("guide:") }.map { it.removePrefix("guide:") }.toSet()
        }.flowOn(Dispatchers.Default).kept(null)

    /** Lights a star of the guide. Returns the world dust it paid: nothing when it was lit already. */
    suspend fun readGuide(topic: GuideTopic): Int = withContext(Dispatchers.IO) {
        book.readGuide(topic.key, GuideTopic.entries.map { it.key })
    }

    /** The minute it is, for everything that waits for a time of the day. */
    val now: StateFlow<Long> get() = minute

    private fun levelNow(): Int = snapshot.value?.level?.level ?: 1

    /** Pays what showers have brought and writes down new world dust. Safe to call at any time. */
    private suspend fun settleSky() = withContext(Dispatchers.IO) {
        rewardLock.withLock {
            val l = db.dayDao().getAll().toLedger()
            val level = snapshot.value?.level?.level
            if (l.isEmpty() || level == null) return@withLock
            val zone = ZoneId.systemDefault()
            val paid = book.settleShowers(level, zone)
            val found = FeatEngine.evaluate(l, keptFeats(db.badgeDao().getAll())).records
            book.settleWorld(l, wins.value, found, story.waypoints.map { it.name to it.km }, paid.map { it.shower to it.steps })
            MeteorAlarm.set(app)

            val now = System.currentTimeMillis()
            val on = paid.firstOrNull { it.shower.isOn(now) }?.shower
            if (on != null && uiPrefs.showerSeen() != on.ref) {
                uiPrefs.setShowerSeen(on.ref)
                _celebrations.value = _celebrations.value + Celebration.MeteorBegins(on)
            }
            // A little later than the end, so that the last steps have arrived from the app that counted them.
            val over = paid.lastOrNull { now > it.shower.endMs + MeteorRules.SETTLED_MS && it.steps > 0 }
            if (over != null && uiPrefs.showerOver() != over.shower.ref) {
                uiPrefs.setShowerOver(over.shower.ref)
                _celebrations.value = _celebrations.value + Celebration.MeteorBrought(over.shower, over.steps, over.xp, WorldRules.showerDust(over.shower, over.steps))
            }
        }
    }

    // ---- Badges and profile --------------------------------------------------------------------

    // ---- Great feats and honor -----------------------------------------------------------------

    /** Great feats are computed from the ledger, like badges, together with the ones on record: once earned, always earned. */
    val feats: StateFlow<FeatSummary> =
        combine(ledger, db.badgeDao().observeAll()) { l, kept -> if (l.isEmpty()) FeatSummary.EMPTY else FeatEngine.evaluate(l, keptFeats(kept)) }
            .flowOn(Dispatchers.Default).kept(FeatSummary.EMPTY)

    /** Honor earned by feats minus honor already spent at the shrine (spends live in xp_event, so backups carry them). */
    val honor: StateFlow<HonorState> =
        combine(feats, db.xpDao().observeByType(XP_TYPE_HONOR), _today, world) { f, events, t, w ->
            val weekStartMs = ChallengeGenerator.weekStartFor(t).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
            var spent = 0
            var thisWeek = 0
            for (e in events) {
                spent += e.ref?.toIntOrNull() ?: 0
                if (e.epochMs >= weekStartMs) thisWeek += 1
            }
            val earned = f.honorEarned + (w?.brought?.sumOf { it.honor } ?: 0)
            HonorState(earned, spent, HonorRules.balance(earned, spent), thisWeek)
        }.flowOn(Dispatchers.Default).kept(HonorState(0, 0, 0, 0))

    val badgeEntries: StateFlow<List<BadgeEntry>> =
        combine(snapshot, wins, feats) { s, w, f -> BadgeCatalog.entries(s?.badges ?: emptyList(), w, f.records) }
            .flowOn(Dispatchers.Default).kept(emptyList())

    val mendsUsed: StateFlow<Int> =
        db.mendDao().observeCount().kept(0)

    val career: StateFlow<CareerStats?> =
        combine(snapshot, stats, wins, mendsUsed, journey) { s, st, w, m, j ->
            if (s == null || st == null || j == null) null else CareerStats(
                level = s.level.level,
                tier = s.level.tier,
                bestTotalStreak = s.streak.bestTotal,
                bestPureStreak = s.streak.bestPure,
                totalSteps = st.totalSteps,
                totalKm = st.totalKm,
                challengesWon = w.size,
                legendaryWon = w.count { it.challenge.tier == ChallengeTier.LEGENDARY },
                mendersUsed = m,
                journeyFraction = j.fraction,
            )
        }.flowOn(Dispatchers.Default).kept(null)

    val profileName: StateFlow<String> =
        uiPrefs.nameFlow.kept(UiPrefs.DEFAULT_NAME)
    val profileTitleId: StateFlow<String?> =
        uiPrefs.titleFlow.kept(null)
    val equippedBadge: StateFlow<String?> =
        uiPrefs.equippedFlow.kept(null)
    val showcase: StateFlow<List<String>> =
        uiPrefs.showcaseFlow.kept(emptyList())

    // ---- Celebrations --------------------------------------------------------------------------

    private val _celebrations = MutableStateFlow<List<Celebration>>(emptyList())
    val celebrations: StateFlow<List<Celebration>> = _celebrations

    fun dismissCelebration() {
        _celebrations.value = _celebrations.value.drop(1)
    }

    /** True while the app is on screen; set by MainActivity. */
    @Volatile var inForeground = false

    private var lastSyncAt = 0L

    /** Reads new steps from Health Connect now, at most every 20 seconds. */
    fun syncNow() {
        val now = System.currentTimeMillis()
        if (now - lastSyncAt < 20_000) return
        lastSyncAt = now
        scope.launch {
            try {
                app.healthSync.sync()
            } catch (e: Exception) {
                // The next tick tries again.
            }
        }
    }

    init {
        scope.launch {
            while (true) {
                delay(60_000)
                refreshToday()
                if (inForeground) syncNow()
            }
        }
        // The home-screen widget follows the data: redraw it a moment after any change to the ledger or the date.
        scope.launch {
            combine(ledger, _today) { l, t -> l to t }.collectLatest {
                delay(1_500)
                try {
                    Widgets.refresh(app)
                } catch (e: Exception) {
                    // Decoration; the 15-minute job redraws it anyway.
                }
            }
        }
        val honest = scope.launch {
            try {
                keepHonest()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // All or nothing: the next start tries again.
                app.failed(e)
            }
        }
        // Settle finished weeks and open this week's cards whenever the ledger, the step buckets or the date change.
        scope.launch {
            honest.join()
            combine(ledger, samples, _today) { l, s, t -> Triple(l.size, s.size, t) }.collect {
                try {
                    settleWeeks()
                } catch (e: Exception) {
                    // Best effort: the next change tries again.
                }
                try {
                    settleRewards()
                } catch (e: Exception) {
                    // Best effort as well; a reward is only marked paid inside the same transaction that pays it.
                }
            }
        }
        // Showers and world dust follow the steps, the level, and the clock: a shower begins and ends by itself.
        scope.launch {
            honest.join()
            combine(snapshot, samples, wins, showerClock) { s, _, _, _ -> s }.collectLatest { s ->
                if (s == null) return@collectLatest
                delay(400)
                try {
                    settleSky()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    // Best effort: every row is written in one piece, and the next change tries again.
                }
            }
        }
        scope.launch {
            honest.join()
            combine(snapshot, weekRows, journey) { s, w, j -> Triple(s, w, j) }.collect { (s, w, j) ->
                if (s != null && j != null) {
                    try {
                        checkCelebrations(s, w, j)
                    } catch (e: Exception) {
                        // Celebrations are decoration; never let one break the app.
                    }
                }
            }
        }
    }

    /** Once, before anything is paid or celebrated: takes out of the books what was never earned (see [HonestBook]). */
    private suspend fun keepHonest() {
        if (uiPrefs.honest()) return
        val taken = withContext(Dispatchers.IO) { HonestBook(db).tidy(LocalDate.now(), ZoneId.systemDefault()) }
        if (taken != null) {
            // What is paid and celebrated next goes by these, so they have to know first.
            withTimeoutOrNull(10_000) {
                snapshot.first { s -> s != null && s.level.level <= taken.level }
                if (taken.vigils.isNotEmpty()) weekRows.first { w -> w.isNotEmpty() && w.none { it.status == WeekStatus.WON && it.picked in taken.vigils } }
                wins.first { w -> w.none { it.challenge.id in taken.vigils } }
            }
            // What is earned from here on is celebrated as if for the first time.
            uiPrefs.seen().level?.let { if (it > taken.level) uiPrefs.setSeenLevel(taken.level) }
            uiPrefs.seenFeats()?.let { uiPrefs.setSeenFeats(it - taken.feats) }
        }
        uiPrefs.setHonest()
    }

    fun refreshToday() {
        _today.value = LocalDate.now()
        minute.value = System.currentTimeMillis()
    }

    /** New goal applies from today on; earlier days keep the goal they had. */
    suspend fun setGoal(goal: Int) = withContext(Dispatchers.IO) {
        prefs.setGoal(goal)
        db.dayDao().updateGoalFrom(LocalDate.now().toString(), goal)
    }

    /** Spends one Mender on [date]. Re-checks every rule against fresh data inside one transaction. Returns true if applied. */
    suspend fun mend(date: LocalDate): Boolean = withContext(Dispatchers.IO) {
        db.withTransaction {
            val inv = db.inventoryDao().get() ?: Inventory()
            val ledgerNow = db.dayDao().getAll().toLedger()
            val check = StreakEngine.checkMend(ledgerNow, date, LocalDate.now())
            if (inv.menders <= 0 || check != MendCheck.OK) {
                false
            } else {
                val now = System.currentTimeMillis()
                val stash = MenderRules.use(MenderStash(inv.shards, inv.menders))
                db.dayDao().markMended(date.toString(), now)
                db.mendDao().insert(MendLog(date.toString(), now))
                db.inventoryDao().set(stash.shards, stash.menders)
                true
            }
        }
    }

    /**
     * Takes the Mender off a mended day and puts it back in the stash, so it can be used on another day. The day stops
     * counting for the streak (so the mended streak gets shorter) unless its steps reach the goal anyway. Re-checks
     * against fresh data inside one transaction. Returns true if a Mender was taken back.
     */
    suspend fun retrieveMender(date: LocalDate): Boolean = withContext(Dispatchers.IO) {
        db.withTransaction {
            val ledgerNow = db.dayDao().getAll().toLedger()
            if (StreakEngine.checkRetrieve(ledgerNow, date) != RetrieveCheck.OK) {
                false
            } else {
                db.inventoryDao().insertIfAbsent(Inventory())
                val inv = db.inventoryDao().get() ?: Inventory()
                val stash = MenderRules.giveBack(MenderStash(inv.shards, inv.menders))
                db.dayDao().clearMended(date.toString())
                db.mendDao().delete(date.toString())
                db.inventoryDao().set(stash.shards, stash.menders)
                true
            }
        }
    }

    // ---- Shrine actions ------------------------------------------------------------------------

    /**
     * Locks in [challengeId] for the week starting [weekStart]. Only works while the week is OPEN and still
     * inside the pick window, and the database update itself refuses a second pick. A card that is already
     * complete is settled straight away.
     */
    suspend fun pickChallenge(weekStart: LocalDate, challengeId: String): Boolean {
        val ok = withContext(Dispatchers.IO) {
            db.withTransaction {
                val row = db.challengeDao().get(weekStart.toString())
                if (row == null) {
                    false
                } else {
                    val offers = ChallengeCodec.decode(row.offersJson)
                    val valid = offers.any { it.id == challengeId } &&
                        ShrineEngine.canPick(row.status, weekStart, LocalDate.now())
                    valid && db.challengeDao().pick(row.weekStart, challengeId, WeekStatus.ACTIVE) > 0
                }
            }
        }
        if (ok) settleWeeks()
        return ok
    }

    /**
     * Swaps the card [challengeId] of the week starting [weekStart] for another task of the same tier, while the week has no pick and
     * [RerollRules] leaves a reroll. The number used is stored with the cards, in the same write, so it can never be spent twice.
     */
    suspend fun rerollChallenge(weekStart: LocalDate, challengeId: String): Boolean = withContext(Dispatchers.IO) {
        val now = snapshot.value ?: return@withContext false
        settleLock.withLock {
            val days = db.dayDao().getAll().toLedger()
            val hourly = db.bucketDao().getAll().isNotEmpty()
            val goalNow = prefs.goal()
            db.withTransaction {
                val row = db.challengeDao().get(weekStart.toString()) ?: return@withTransaction false
                if (!ShrineEngine.canPick(row.status, weekStart, LocalDate.now())) return@withTransaction false
                val offers = ChallengeCodec.decode(row.offersJson)
                if (offers.none { it.id == challengeId } || RerollRules.left(offers, now.streak.total, now.level.level) <= 0) return@withTransaction false
                val next = offers.map { if (it.id == challengeId) ChallengeGenerator.reroll(it, days, goalNow, hourly) else it }
                db.challengeDao().replaceOffers(row.weekStart, ChallengeCodec.encode(next)) > 0
            }
        }
    }

    /**
     * Idempotent. Settles every unfinished week (a complete card wins at once, an incomplete one loses only
     * when its week is over, an unpicked week is skipped), pays rewards exactly once inside the same
     * transaction, then opens this week's cards if they do not exist yet.
     */
    private suspend fun settleWeeks() = withContext(Dispatchers.IO) {
        settleLock.withLock {
            val ledgerNow = db.dayDao().getAll().toLedger()
            if (ledgerNow.isNotEmpty()) {
                val today = LocalDate.now()
                val zone = ZoneId.systemDefault()
                val buckets = db.bucketDao().getAll().map { StepSample(it.startMs, it.steps) }
                val goalNow = prefs.goal()
                db.withTransaction {
                    db.inventoryDao().insertIfAbsent(Inventory())
                    // Shards that waited behind the old limit of two Menders become Menders now.
                    val held = db.inventoryDao().get() ?: Inventory()
                    val settled = MenderRules.addShards(MenderStash(held.shards, held.menders), 0)
                    if (settled != MenderStash(held.shards, held.menders)) db.inventoryDao().set(settled.shards, settled.menders)
                    for (row in db.challengeDao().getAll()) {
                        if (WeekStatus.isSettled(row.status)) continue
                        val offers = ChallengeCodec.decode(row.offersJson)
                        val picked = offers.firstOrNull { it.id == row.picked }
                        val weekStart = LocalDate.parse(row.weekStart)
                        val over = ShrineEngine.isOver(weekStart, today)
                        val progress = if (picked == null) null else ShrineEngine.progressOf(picked, ledgerNow, buckets, zone)
                        val next = ShrineEngine.nextStatus(row.status, picked, progress, over)
                        if (WeekStatus.isSettled(next)) {
                            val now = System.currentTimeMillis()
                            db.challengeDao().resolve(row.weekStart, next, now)
                            if (next == WeekStatus.WON && picked != null) award(picked, now)
                        }
                    }
                    val currentStart = ChallengeGenerator.weekStartFor(today)
                    // Cards written by an older balance table are redrawn once, but only if nothing was picked.
                    val staleRow = db.challengeDao().get(currentStart.toString())
                    if (staleRow != null && staleRow.status == WeekStatus.OPEN && uiPrefs.offersVersion() < ChallengeGenerator.GENERATOR_VERSION) {
                        val fresh = ChallengeGenerator.offersFor(currentStart, ledgerNow, goalNow, hourlyAvailable = buckets.isNotEmpty())
                        db.challengeDao().replaceOffers(currentStart.toString(), ChallengeCodec.encode(fresh))
                    }
                    if (db.challengeDao().get(currentStart.toString()) == null) {
                        val offers = ChallengeGenerator.offersFor(currentStart, ledgerNow, goalNow, hourlyAvailable = buckets.isNotEmpty())
                        db.challengeDao().insert(ChallengeWeek(currentStart.toString(), ChallengeCodec.encode(offers)))
                    }
                }
                if (uiPrefs.offersVersion() < ChallengeGenerator.GENERATOR_VERSION) {
                    uiPrefs.setOffersVersion(ChallengeGenerator.GENERATOR_VERSION)
                }
            }
        }
    }

    /** Pays a won challenge: XP event (once per challenge id) and Mender Shards (3 shards = 1 Mender, no limit). */
    private suspend fun award(c: Challenge, now: Long) {
        if (db.xpDao().countFor(XP_TYPE_CHALLENGE, c.id) > 0) return
        db.xpDao().insert(XpEvent(epochMs = now, type = XP_TYPE_CHALLENGE, amount = c.xp, ref = c.id))
        if (c.shards > 0) {
            val inv = db.inventoryDao().get() ?: Inventory()
            val stash = MenderRules.addShards(MenderStash(inv.shards, inv.menders), c.shards)
            db.inventoryDao().set(stash.shards, stash.menders)
        }
    }

    /**
     * Pays Mender Shards for the big milestones (long pure streaks, lifetime steps, distance destinations), once each.
     * The first run only marks everything already earned as paid (see [RewardRules.PAY_BACKLOG]).
     */
    private suspend fun settleRewards() = withContext(Dispatchers.IO) {
        rewardLock.withLock {
            db.withTransaction { ConfirmedDays.apply(db.dayDao()) }
            val ledgerNow = db.dayDao().getAll().toLedger()
            if (ledgerNow.isEmpty()) return@withLock
            val earned = RewardRules.earned(BadgeEvaluator.evaluate(ledgerNow), ledgerNow.sumOf { it.distanceKm })
            val baselined = uiPrefs.rewardsBaselined()
            val paid = ArrayList<ShardReward>()
            db.withTransaction {
                db.inventoryDao().insertIfAbsent(Inventory())
                val claimed = db.xpDao().getByType(XP_TYPE_REWARD).mapNotNull { it.ref }.toSet()
                val now = System.currentTimeMillis()
                var shards = 0
                for (r in earned) {
                    if (r.id in claimed) continue
                    db.xpDao().insert(XpEvent(epochMs = now, type = XP_TYPE_REWARD, amount = 0, ref = r.id))
                    if (baselined || RewardRules.PAY_BACKLOG) {
                        shards += r.shards
                        paid.add(r)
                    }
                }
                if (shards > 0) {
                    val inv = db.inventoryDao().get() ?: Inventory()
                    val stash = MenderRules.addShards(MenderStash(inv.shards, inv.menders), shards)
                    db.inventoryDao().set(stash.shards, stash.menders)
                }
            }
            if (!baselined) uiPrefs.setRewardsBaselined(true)

            // Put every great feat on record the first time it is earned, so nothing that happens to the ledger can take it away.
            val seenFeats = uiPrefs.seenFeats()
            val kept = keptFeats(db.badgeDao().getAll())
            val lost = if (uiPrefs.featsRecovered()) emptyMap() else FeatEngine.recover(ledgerNow, seenFeats.orEmpty(), kept.keys)
            val featNow = FeatEngine.evaluate(ledgerNow, lost + kept)
            val stamp = System.currentTimeMillis()
            val unkept = featNow.records.filter { it.def.id !in kept }
            if (unkept.isNotEmpty()) {
                db.badgeDao().insertAll(unkept.map { BadgeUnlock(it.def.id, BadgeVariant.STANDARD.name, stamp, it.firstDate.toString()) })
            }
            if (!uiPrefs.featsRecovered()) uiPrefs.setFeatsRecovered()

            // A new great feat gets its own moment. The first run records the feats you already have, silently.
            val ids = featNow.records.map { it.def.id }.toSet()
            if (seenFeats == null) {
                uiPrefs.setSeenFeats(ids)
            } else if (!seenFeats.containsAll(ids)) {
                val fresh = featNow.records.filter { it.def.id !in seenFeats }
                uiPrefs.setSeenFeats(seenFeats + ids)
                // More than a day can bring: a long import, or new ladders after an update.
                _celebrations.value = _celebrations.value + if (fresh.size > MOST_FEATS_AT_ONCE) listOf(Celebration.FeatsFound(fresh)) else fresh.map { Celebration.FeatEarned(it) }
            }
            if (paid.isNotEmpty()) _celebrations.value = _celebrations.value + paid.map { Celebration.ShardsEarned(it) }
        }
    }

    /** The great feats on record: feat id to the date it was earned. */
    private fun keptFeats(rows: List<BadgeUnlock>): Map<String, LocalDate> =
        rows.filter { FeatEngine.isFeat(it.badgeId) }.associate { r ->
            r.badgeId to (r.awardedForDate?.let(LocalDate::parse) ?: Instant.ofEpochMilli(r.unlockedAtEpochMs).atZone(ZoneId.systemDefault()).toLocalDate())
        }

    /** Trades [HonorRules.SHARD_COST] honor for one Mender Shard at the shrine. Re-checks everything inside one transaction. */
    suspend fun redeemHonor(): Boolean = withContext(Dispatchers.IO) {
        db.withTransaction {
            db.inventoryDao().insertIfAbsent(Inventory())
            val earned = FeatEngine.evaluate(db.dayDao().getAll().toLedger(), keptFeats(db.badgeDao().getAll())).honorEarned + book.honorBrought()
            val events = db.xpDao().getByType(XP_TYPE_HONOR)
            val spent = events.sumOf { it.ref?.toIntOrNull() ?: 0 }
            val weekStartMs = ChallengeGenerator.weekStartFor(LocalDate.now()).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
            val usedThisWeek = events.count { it.epochMs >= weekStartMs }
            if (!HonorRules.canRedeem(HonorRules.balance(earned, spent), usedThisWeek)) {
                false
            } else {
                db.xpDao().insert(XpEvent(epochMs = System.currentTimeMillis(), type = XP_TYPE_HONOR, amount = 0, ref = HonorRules.SHARD_COST.toString()))
                val inv = db.inventoryDao().get() ?: Inventory()
                val stash = MenderRules.addShards(MenderStash(inv.shards, inv.menders), 1)
                db.inventoryDao().set(stash.shards, stash.menders)
                true
            }
        }
    }

    // ---- Profile actions -----------------------------------------------------------------------

    suspend fun setProfileName(name: String) = uiPrefs.setName(name.trim().ifEmpty { UiPrefs.DEFAULT_NAME }.take(20))
    suspend fun setProfileTitle(id: String) = uiPrefs.setTitle(id)
    suspend fun setEquipped(key: String?) = uiPrefs.setEquipped(key)
    suspend fun setShowcase(keys: List<String>) = uiPrefs.setShowcase(keys)

    // ---- Celebration detection -----------------------------------------------------------------

    /**
     * Compares the current state with what was last shown. The first run records the current state silently,
     * so installing this build over an old one does not replay your whole history.
     */
    private suspend fun checkCelebrations(s: ProgressSnapshot, rows: List<ChallengeWeek>, j: JourneyPosition) {
        val seen = uiPrefs.seen()
        val out = ArrayList<Celebration>()

        val level = s.level.level
        val seenLevel = seen.level
        if (seenLevel == null) {
            uiPrefs.setSeenLevel(level)
        } else if (level > seenLevel) {
            out.add(Celebration.LevelUp(s.level, Tier.forLevel(seenLevel) != s.level.tier))
            uiPrefs.setSeenLevel(level)
        }

        // "Stage" here is the newest star unlocked (0..13). Older installs stored streak/5, which is never below it, so the
        // first run after the star cycle arrives only lowers the mark, silently.
        val stage = s.flame.star
        val seenStage = seen.stage
        if (seenStage == null) {
            uiPrefs.setSeenStage(stage)
        } else if (stage != seenStage) {
            if (stage > seenStage) out.add(Celebration.FlameStage(s.flame, s.streak.total))
            uiPrefs.setSeenStage(stage)
        }

        val days = ledger.value
        val lit = LitMonths.of(days)
        val seenMonths = uiPrefs.seenMonths()
        if (seenMonths == null || !seenMonths.containsAll(lit)) {
            LitMonths.fresh(lit, seenMonths, _today.value)?.let { out.add(monthLit(it, days)) }
            uiPrefs.setSeenMonths(seenMonths.orEmpty() + lit)
        }

        val reached = j.reached.size
        val seenWaypoints = seen.waypoints
        if (seenWaypoints == null) {
            uiPrefs.setSeenWaypoints(reached)
        } else if (reached > seenWaypoints) {
            val wp = j.reached.last()
            val chapter = story.chapters.firstOrNull { it.id == wp.chapterId }
            out.add(Celebration.WaypointReached(wp, chapter?.title ?: "", reached - 1, j.reached.getOrNull(reached - 2)?.km ?: 0.0))
            uiPrefs.setSeenWaypoints(reached)
        }

        val seenResolved = seen.resolvedAt
        if (seenResolved == null) {
            uiPrefs.setSeenResolved(System.currentTimeMillis())
        } else {
            val fresh = rows
                .filter { it.status == WeekStatus.WON && (it.resolvedAtEpochMs ?: 0L) > seenResolved }
                .sortedBy { it.resolvedAtEpochMs ?: 0L }
            for (r in fresh) {
                val c = ChallengeCodec.decode(r.offersJson).firstOrNull { it.id == r.picked }
                if (c != null) out.add(Celebration.ChallengeWon(c))
            }
            if (fresh.isNotEmpty()) uiPrefs.setSeenResolved(fresh.maxOf { it.resolvedAtEpochMs ?: 0L })
        }

        if (out.isNotEmpty()) _celebrations.value = _celebrations.value + out
    }

    /** What the film of a fully lit month tells. */
    fun monthLit(month: YearMonth, days: List<LedgerDay> = ledger.value): Celebration.MonthLit =
        Celebration.MonthLit(month, days.filter { it.mended && YearMonth.from(it.date) == month }.mapTo(HashSet()) { it.date.dayOfMonth })

    companion object {
        const val XP_TYPE_CHALLENGE = "CHALLENGE"

        /** Zero-XP bookkeeping rows in xp_event: one per shard reward paid (ref = reward id) and one per honor spend (ref = cost). */
        const val XP_TYPE_REWARD = "SHARD_REWARD_V2"
        const val XP_TYPE_HONOR = "HONOR_REDEEM"
    }
}
