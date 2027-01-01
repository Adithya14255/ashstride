package com.ashstride.app.sync

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.HealthConnectFeatures
import androidx.health.connect.client.feature.ExperimentalFeatureAvailabilityApi
import androidx.health.connect.client.changes.DeletionChange
import androidx.health.connect.client.changes.UpsertionChange
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.metadata.DataOrigin
import androidx.health.connect.client.records.metadata.Metadata
import androidx.health.connect.client.request.AggregateGroupByDurationRequest
import androidx.health.connect.client.request.AggregateGroupByPeriodRequest
import androidx.health.connect.client.request.ChangesTokenRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import androidx.room.withTransaction
import com.ashstride.app.data.db.AshDatabase
import com.ashstride.app.data.db.StepBucket
import com.ashstride.app.domain.ChallengeGenerator
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.Period
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

private const val SOURCE_LOOKBACK_DAYS = 14L

/** The way to Health Connect: whether it is there, and the client that reads it. */
interface HealthDoor {
    fun status(context: Context): Int
    fun open(context: Context): HealthConnectClient

    /** The phone's own Health Connect. */
    object Phone : HealthDoor {
        override fun status(context: Context): Int = HealthConnectClient.getSdkStatus(context)
        override fun open(context: Context): HealthConnectClient = HealthConnectClient.getOrCreate(context)
    }
}

/** Health Connect answers with at most 5,000 slices at once; 30 days of 15 minutes are 2,880. */
private const val BUCKET_READ_DAYS = 30L

/**
 * Reads steps and distance from Health Connect into the ledger (day_entry, source HEALTH_CONNECT).
 *
 * - Only the primary source is read (see resolveOrigins): steps from other apps are ignored, never added.
 * - Aggregate API per day, so repeats inside that one source are de-duplicated by Health Connect.
 * - Manual-entry records are read separately and subtracted (SPEC: manual entries excluded).
 * - A changes token is taken BEFORE reading, so nothing written during a sync is missed next time.
 * - Imported history is never overwritten, and a stored day is never lowered (see [SyncPlanner.buildRow]).
 */
class HealthSync(
    private val context: Context,
    private val db: AshDatabase,
    private val health: HealthDoor = HealthDoor.Phone,
    val recorder: StepRecorder = PhoneRecorder(context),
) {
    private val prefs = SyncPrefs(context)

    private val syncLock = kotlinx.coroutines.sync.Mutex()

    /** Today's steps as they stood in Health Connect before the last whole reading. */
    private var lastSeen: Pair<LocalDate, Long>? = null

    /**
     * Only one sync runs at a time (the app, the service and the two jobs may all ask). With [onlyNews] it first looks at today's sum
     * alone, and goes no further when that is what it was: this is asked every minute.
     */
    suspend fun sync(background: Boolean = false, onlyNews: Boolean = false): SyncResult =
        syncLock.withLock { syncInner(background, onlyNews) }

    private suspend fun syncInner(background: Boolean, onlyNews: Boolean): SyncResult = withContext(Dispatchers.IO) {
        try {
            db.withTransaction { ConfirmedDays.apply(db.dayDao()) }
            if (prefs.primarySource() == SourceRules.RECORDER) return@withContext syncRecorder()
            val status = health.status(context)
            if (status != HealthConnectClient.SDK_AVAILABLE) {
                return@withContext SyncResult.Unavailable(
                    updateRequired = status == HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED,
                )
            }
            val client = health.open(context)
            val granted = client.permissionController.getGrantedPermissions()
            if (!granted.containsAll(HealthPermissions.required)) return@withContext SyncResult.NeedsPermission
            val zone = ZoneId.systemDefault()
            val today = LocalDate.now(zone)
            val seen = if (background) today to stepsInSight(client, today) else null
            // Without leave to read in the background, some phones still let the app read while its notification is up, and others answer
            // as if nobody had walked. Only what can be seen may be taken for the truth.
            if (seen != null && HealthPermissions.READ_BACKGROUND !in granted && seen.second <= 0L) return@withContext SyncResult.Skipped
            if (onlyNews && seen != null && seen.second > 0L && seen == lastSeen) return@withContext SyncResult.Skipped
            // Read before the source itself: a source picked while this sync runs is then left for the next one.
            val replace = prefs.replaceDays()
            // Only the primary source counts: other apps writing the same walk are ignored, not added.
            val origins = resolveOrigins(client, today)
            // Distance has its own source: a watch or GPS app often writes distance while the phone sensor writes the steps.
            val prevDistance = prefs.distanceChoice()?.split("|")?.getOrNull(2)
            val distOrigins = resolveDistanceOrigins(client, origins)
            // A new distance source (or the first run of this logic) re-reads every Health Connect day once.
            val distanceSourceChanged = prevDistance != prefs.distanceChoice()?.split("|")?.getOrNull(2)
            val newestImported = db.dayDao().newestDateBySource(SyncPlanner.SOURCE_IMPORTED)?.let(LocalDate::parse)
            val historyGranted = HealthPermissions.READ_HISTORY in granted
            // When Auto has gone over to another source, the days before that belong to the one it had.
            val since = if (prefs.primarySource() == null) prefs.autoSince()?.let(LocalDate::parse) else null
            val windowStart = SyncPlanner.windowStart(today, newestImported, historyGranted).let { if (since != null && since.isAfter(it)) since else it }

            // Token first, data second.
            val oldToken = prefs.token()
            val newToken = client.getChangesToken(
                ChangesTokenRequest(setOf(StepsRecord::class, DistanceRecord::class)),
            )

            val jogReread = prefs.jogReread()
            val rereadJogs = jogReread != SyncPrefs.JOG_REREAD_DONE && jogReread != today.toString()
            if (rereadJogs) prefs.setJogReread(today.toString())
            var fullResync = oldToken == null || distanceSourceChanged || replace || rereadJogs
            val changed = mutableSetOf<LocalDate>()
            var deletionSeen = false
            if (oldToken != null) try {
                var token: String = oldToken
                loop@ while (true) {
                    val resp = client.getChanges(token)
                    if (resp.changesTokenExpired) { fullResync = true; break@loop }
                    for (c in resp.changes) when (c) {
                        is UpsertionChange -> when (val r = c.record) {
                            is StepsRecord -> changed += datesOf(r.startTime, r.startZoneOffset, r.endTime, r.endZoneOffset, zone)
                            is DistanceRecord -> changed += datesOf(r.startTime, r.startZoneOffset, r.endTime, r.endZoneOffset, zone)
                            else -> Unit
                        }
                        is DeletionChange -> deletionSeen = true
                    }
                    token = resp.nextChangesToken
                    if (!resp.hasMore) break@loop
                }
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
                // A token Health Connect no longer accepts (after an OS or Health Connect update, say) must not wedge sync for
                // good: forget what the changes said and re-read the whole window once, which also takes a fresh token.
                fullResync = true
                changed.clear()
                deletionSeen = false
            }

            val lastSyncDate = prefs.lastSyncDate()?.let(LocalDate::parse)
            val days = SyncPlanner.daysToSync(today, windowStart, fullResync, lastSyncDate, changed, deletionSeen)
            // Hourly-ish data for Continuous Run (and for telling a jog from a walk when estimating distance). Read before the days so they can use it. Optional: a failure here must never fail the daily sync.
            try {
                syncBuckets(client, zone, today, since, origins, replace)
            } catch (e: Exception) {
                // Buckets are best effort; the next sync tries again.
            }

            var written = 0
            var jogsRead = true
            if (days.isNotEmpty()) {
                val r = syncDays(client, days.first(), days.last(), days, zone, origins, distOrigins, today, replace)
                written = r.written
                jogsRead = r.jogsRead
            }
            if (replace) prefs.clearReplaceDays()
            if (rereadJogs && jogsRead && historyGranted) prefs.setJogReread(SyncPrefs.JOG_REREAD_DONE)

            val now = System.currentTimeMillis()
            prefs.saveSync(newToken, today.toString(), now)
            lastSeen = seen
            SyncResult.Synced(daysChecked = days.size, daysWritten = written, atEpochMs = now, noSource = origins.isEmpty())
        } catch (e: Exception) {
            SyncResult.Failed(e.message ?: e.javaClass.simpleName)
        }
    }

    /** [jogsRead] is false when the 15-minute steps of older days could not be read, so their jogs are not known. */
    private class DaysResult(val written: Int, val jogsRead: Boolean)

    private suspend fun syncDays(
        client: HealthConnectClient,
        first: LocalDate,
        last: LocalDate,
        wanted: Set<LocalDate>,
        zone: ZoneId,
        origins: Set<DataOrigin>,
        distOrigins: Set<DataOrigin>,
        today: LocalDate,
        replace: Boolean,
    ): DaysResult {
        val startLdt = first.atStartOfDay()
        val endLdt = last.plusDays(1).atStartOfDay()

        // 1. De-duplicated daily totals.
        val aggSteps = HashMap<LocalDate, Long>()
        val aggKm = HashMap<LocalDate, Double>()
        val groupedSteps = client.aggregateGroupByPeriod(
            AggregateGroupByPeriodRequest(
                metrics = setOf(StepsRecord.COUNT_TOTAL),
                timeRangeFilter = TimeRangeFilter.between(startLdt, endLdt),
                timeRangeSlicer = Period.ofDays(1),
                dataOriginFilter = origins,
            ),
        )
        for (g in groupedSteps) aggSteps[g.startTime.toLocalDate()] = g.result[StepsRecord.COUNT_TOTAL] ?: 0L
        val groupedKm = client.aggregateGroupByPeriod(
            AggregateGroupByPeriodRequest(
                metrics = setOf(DistanceRecord.DISTANCE_TOTAL),
                timeRangeFilter = TimeRangeFilter.between(startLdt, endLdt),
                timeRangeSlicer = Period.ofDays(1),
                dataOriginFilter = distOrigins,
            ),
        )
        for (g in groupedKm) aggKm[g.startTime.toLocalDate()] = (g.result[DistanceRecord.DISTANCE_TOTAL]?.inMeters ?: 0.0) / 1000.0

        // 2. Manual-entry records, to subtract.
        val manualSteps = HashMap<LocalDate, Long>()
        val manualKm = HashMap<LocalDate, Double>()
        val range = TimeRangeFilter.between(startLdt.atZone(zone).toInstant(), endLdt.atZone(zone).toInstant())
        var page: String? = null
        do {
            val r = client.readRecords(ReadRecordsRequest(StepsRecord::class, range, dataOriginFilter = origins, pageSize = 1000, pageToken = page))
            for (rec in r.records) if (rec.metadata.recordingMethod == Metadata.RECORDING_METHOD_MANUAL_ENTRY) {
                val d = dateOf(rec.startTime, rec.startZoneOffset, zone)
                manualSteps[d] = (manualSteps[d] ?: 0L) + rec.count
            }
            page = r.pageToken
        } while (page != null)
        do {
            val r = client.readRecords(ReadRecordsRequest(DistanceRecord::class, range, dataOriginFilter = distOrigins, pageSize = 1000, pageToken = page))
            for (rec in r.records) if (rec.metadata.recordingMethod == Metadata.RECORDING_METHOD_MANUAL_ENTRY) {
                val d = dateOf(rec.startTime, rec.startZoneOffset, zone)
                manualKm[d] = (manualKm[d] ?: 0.0) + rec.distance.inKilometers
            }
            page = r.pageToken
        } while (page != null)

        // 3. Merge into the ledger. The 15-minute buckets tell a jog from a walk when distance is estimated.
        val bucketsByDay = HashMap<LocalDate, MutableList<Int>>()
        for (b in db.bucketDao().getAll()) {
            bucketsByDay.getOrPut(Instant.ofEpochMilli(b.startMs).atZone(zone).toLocalDate()) { ArrayList() }.add(b.steps)
        }
        // The stored buckets only go back a few weeks. Older days get theirs straight from Health Connect, or a jog would be
        // counted as a walk and the day would come out short.
        var jogsRead = true
        val oldEnd = bucketsFrom(today)
        if (first.isBefore(oldEnd)) {
            try {
                val to = minOf(last.plusDays(1), oldEnd).atStartOfDay(zone).toInstant()
                val live = HashMap<LocalDate, MutableList<Int>>()
                for (b in readBuckets(client, first.atStartOfDay(zone).toInstant(), to, origins)) {
                    live.getOrPut(Instant.ofEpochMilli(b.startMs).atZone(zone).toLocalDate()) { ArrayList() }.add(b.steps)
                }
                for ((d, steps) in live) {
                    bucketsByDay[d] = SyncPlanner.fullerDay(if (replace) emptyList() else bucketsByDay[d].orEmpty(), steps).toMutableList()
                }
            } catch (e: Exception) {
                // By itself the app can go on: no day is lowered without this. A change of source may lower days, so it waits.
                if (e is kotlinx.coroutines.CancellationException || replace) throw e
                jogsRead = false
            }
        }
        val goal = prefs.goal()
        // Read and written in one transaction, so a mend made meanwhile is not lost.
        val written = db.withTransaction {
            val existing = db.dayDao().getRange(first.toString(), last.toString()).associateBy { it.date }
            val rows = wanted.mapNotNull { d ->
                val steps = SyncPlanner.netSteps(aggSteps[d] ?: 0L, manualSteps[d] ?: 0L)
                SyncPlanner.buildRow(
                    date = d,
                    existing = existing[d.toString()],
                    steps = steps,
                    km = SyncPlanner.kmOrEstimate(steps, SyncPlanner.netKm(aggKm[d] ?: 0.0, manualKm[d] ?: 0.0), bucketsByDay[d] ?: emptyList()),
                    currentGoal = goal,
                    replace = replace,
                    today = today,
                )
            }
            if (rows.isNotEmpty()) db.dayDao().upsertAll(rows)
            ConfirmedDays.apply(db.dayDao())
            rows.size
        }
        return DaysResult(written, jogsRead)
    }

    /** First day whose 15-minute buckets every sync keeps up to date: the start of the previous challenge week. */
    private fun bucketsFrom(today: LocalDate): LocalDate = ChallengeGenerator.weekStartFor(today).minusWeeks(1)

    /**
     * Captures 15-minute step buckets for the previous and current challenge weeks. A day that comes back with less than is
     * stored keeps what is stored. Older buckets are pruned.
     */
    private suspend fun syncBuckets(client: HealthConnectClient, zone: ZoneId, today: LocalDate, since: LocalDate?, origins: Set<DataOrigin>, replace: Boolean) {
        val first = bucketsFrom(today)
        val from = (if (since != null && since.isAfter(first)) since else first).atStartOfDay(zone).toInstant()
        val to = Instant.now()
        if (!to.isAfter(from)) return
        val fromMs = from.toEpochMilli()
        val fresh = readBuckets(client, from, to, origins)
        db.withTransaction {
            val stored = db.bucketDao().getAll().filter { it.startMs >= fromMs }
            val rows = SyncPlanner.mergeBuckets(stored, fresh, replace) { Instant.ofEpochMilli(it).atZone(zone).toLocalDate() }
            db.bucketDao().deleteFrom(fromMs)
            if (rows.isNotEmpty()) db.bucketDao().upsertAll(rows)
            db.bucketDao().deleteBefore(first.atStartOfDay(zone).toInstant().toEpochMilli() - SyncPlanner.BUCKET_KEEP_DAYS * 24L * 3_600_000L)
        }
    }

    /** Steps per 15 minutes from [from] to [to], manual entries taken off the bucket they start in. Read a month at a time. */
    private suspend fun readBuckets(client: HealthConnectClient, from: Instant, to: Instant, origins: Set<DataOrigin>): List<StepBucket> {
        val out = ArrayList<StepBucket>()
        var start = from
        while (start.isBefore(to)) {
            val end = minOf(start.plus(Duration.ofDays(BUCKET_READ_DAYS)), to)
            out += readBucketChunk(client, start, end, origins)
            start = end
        }
        return out
    }

    private suspend fun readBucketChunk(client: HealthConnectClient, from: Instant, to: Instant, origins: Set<DataOrigin>): List<StepBucket> {
        val slice = Duration.ofMinutes(SyncPlanner.BUCKET_MINUTES)
        val sliceMs = slice.toMillis()
        val fromMs = from.toEpochMilli()

        val grouped = client.aggregateGroupByDuration(
            AggregateGroupByDurationRequest(
                metrics = setOf(StepsRecord.COUNT_TOTAL),
                timeRangeFilter = TimeRangeFilter.between(from, to),
                timeRangeSlicer = slice,
                dataOriginFilter = origins,
            ),
        )

        val manual = HashMap<Long, Long>()
        val range = TimeRangeFilter.between(from, to)
        var page: String? = null
        do {
            val r = client.readRecords(ReadRecordsRequest(StepsRecord::class, range, dataOriginFilter = origins, pageSize = 1000, pageToken = page))
            for (rec in r.records) if (rec.metadata.recordingMethod == Metadata.RECORDING_METHOD_MANUAL_ENTRY) {
                val key = SyncPlanner.bucketStart(fromMs, rec.startTime.toEpochMilli(), sliceMs)
                manual[key] = (manual[key] ?: 0L) + rec.count
            }
            page = r.pageToken
        } while (page != null)

        val rows = ArrayList<StepBucket>()
        for (g in grouped) {
            val start = g.startTime.toEpochMilli()
            val net = SyncPlanner.netSteps(g.result[StepsRecord.COUNT_TOTAL] ?: 0L, manual[start] ?: 0L)
            if (net > 0) rows.add(StepBucket(start, net))
        }
        return rows
    }

    /** Today's sum of the source that counts, or 0 when it cannot be seen just now. */
    private suspend fun stepsInSight(client: HealthConnectClient, today: LocalDate): Long = try {
        val source = prefs.primarySource() ?: prefs.autoSource()?.let(SourceRules::family)
        if (source == null) 0L
        else client.aggregateGroupByPeriod(
            AggregateGroupByPeriodRequest(
                metrics = setOf(StepsRecord.COUNT_TOTAL),
                timeRangeFilter = TimeRangeFilter.between(today.atStartOfDay(), today.plusDays(1).atStartOfDay()),
                timeRangeSlicer = Period.ofDays(1),
                dataOriginFilter = originsOf(source),
            ),
        ).sumOf { it.result[StepsRecord.COUNT_TOTAL] ?: 0L }
    } catch (e: Exception) {
        if (e is kotlinx.coroutines.CancellationException) throw e
        0L
    }

    /**
     * Whether the steps may be read while the app is closed. Null when there is nothing to allow: the phone counts by itself, has no such
     * question, or the steps may not be read at all yet.
     */
    @OptIn(ExperimentalFeatureAvailabilityApi::class)
    suspend fun readsWhenClosed(): Boolean? = withContext(Dispatchers.IO) {
        try {
            if (prefs.primarySource() == SourceRules.RECORDER || health.status(context) != HealthConnectClient.SDK_AVAILABLE) return@withContext null
            val client = health.open(context)
            val granted = client.permissionController.getGrantedPermissions()
            when {
                HealthPermissions.READ_BACKGROUND in granted -> true
                !granted.containsAll(HealthPermissions.required) -> null
                client.features.getFeatureStatus(HealthConnectFeatures.FEATURE_READ_HEALTH_DATA_IN_BACKGROUND) != HealthConnectFeatures.FEATURE_STATUS_AVAILABLE -> null
                else -> false
            }
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            null
        }
    }

    /**
     * The one source steps come from: the person's choice, else what Auto reads (see [SourceRules.auto]), looked at once a day.
     * Empty means no source was found yet, which falls back to Health Connect's own de-duplicated total. The phone's own steps
     * are asked for under every name they have had, so nothing is missed when Health Connect renames them.
     */
    private suspend fun resolveOrigins(client: HealthConnectClient, today: LocalDate): Set<DataOrigin> {
        val chosen = prefs.primarySource()
        if (chosen != null) {
            if (SourceRules.isPhone(chosen)) learnPhoneNames(client)
            return originsOf(chosen)
        }
        val had = prefs.autoSource()?.let(SourceRules::family)
        if (had == null || prefs.autoChecked() != today.toString()) {
            val now = SourceRules.auto(had, readSources(client, SOURCE_LOOKBACK_DAYS)) ?: return emptySet()
            val moved = had != null && now != had
            prefs.setAutoSource(now, today.toString(), if (moved) today.minusDays(SourceRules.QUIET_DAYS - 1).toString() else null)
            return originsOf(now)
        }
        if (SourceRules.isPhone(had)) learnPhoneNames(client)
        return originsOf(had)
    }

    private suspend fun originsOf(source: String): Set<DataOrigin> =
        SourceRules.names(source, prefs.phoneNames()).mapTo(HashSet()) { DataOrigin(it) }

    /** Looks at the last day's records for a name of this phone that is not known yet. */
    private suspend fun learnPhoneNames(client: HealthConnectClient) {
        readSources(client, 1L)
    }

    /**
     * Reads the phone's own step recorder instead of Health Connect. Its quarters of an hour are joined with the stored ones, and a
     * day is their sum, so a recorder that had to be started again in the middle of a day takes nothing away.
     */
    private suspend fun syncRecorder(): SyncResult {
        if (!recorder.supported()) return SyncResult.Failed("this phone's step counter needs an up-to-date Google Play services.")
        if (!recorder.allowed()) return SyncResult.NeedsStepPermission
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val first = today.minusDays(PhoneRecorder.KEEPS_DAYS)
        val fromMs = first.atStartOfDay(zone).toInstant().toEpochMilli()
        val now = System.currentTimeMillis()
        val fresh = recorder.read(fromMs, now)
        // Nothing for a whole day: the recorder may have been stopped (an update, a restart). Starting it again loses nothing then.
        if (fresh.none { it.startMs > now - 86_400_000L }) recorder.start()
        val goal = prefs.goal()
        val written = db.withTransaction {
            val dayOf = { ms: Long -> Instant.ofEpochMilli(ms).atZone(zone).toLocalDate() }
            val joined = SyncPlanner.joinBuckets(db.bucketDao().getAll().filter { it.startMs >= fromMs }, fresh, dayOf)
            db.bucketDao().deleteFrom(fromMs)
            if (joined.isNotEmpty()) db.bucketDao().upsertAll(joined)
            db.bucketDao().deleteBefore(bucketsFrom(today).atStartOfDay(zone).toInstant().toEpochMilli() - SyncPlanner.BUCKET_KEEP_DAYS * 86_400_000L)
            val byDay = joined.groupBy { dayOf(it.startMs) }
            val counted = fresh.mapTo(HashSet<LocalDate>()) { dayOf(it.startMs) } + today
            val existing = db.dayDao().getRange(first.toString(), today.toString()).associateBy { it.date }
            val rows = counted.sorted().mapNotNull { d ->
                val parts = byDay[d].orEmpty().map { it.steps }
                val steps = parts.sum()
                SyncPlanner.buildRow(d, existing[d.toString()], steps, SyncPlanner.kmOrEstimate(steps, 0.0, parts), goal, today = today)
            }
            if (rows.isNotEmpty()) db.dayDao().upsertAll(rows)
            rows.size
        }
        prefs.saveRecorderSync(today.toString(), now)
        return SyncResult.Synced(daysChecked = (PhoneRecorder.KEEPS_DAYS + 1).toInt(), daysWritten = written, atEpochMs = now)
    }

    /** Makes the phone's own recorder the source and starts it. Call it once Astride may count steps. */
    suspend fun useRecorder(): SyncResult {
        try {
            withContext(Dispatchers.IO) { recorder.start() }
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            return SyncResult.Failed(e.message ?: e.javaClass.simpleName)
        }
        syncLock.withLock { prefs.useRecorder() }
        return sync()
    }

    /**
     * The one source distance comes from. The primary step source when it writes a fair share of the distance, otherwise
     * the source that wrote the most distance in the last two weeks (never several added together). With no distance
     * records anywhere the filter is empty and the day falls back to an estimate from its steps. Worked out once a day.
     */
    private suspend fun resolveDistanceOrigins(client: HealthConnectClient, stepOrigins: Set<DataOrigin>): Set<DataOrigin> {
        val primary = stepOrigins.firstOrNull()?.packageName?.let(SourceRules::family)
        val today = LocalDate.now().toString()
        prefs.distanceChoice()?.split("|")?.let { p ->
            if (p.size == 3 && p[0] == (primary ?: "-") && p[1] == today) {
                return if (p[2] == "-") emptySet() else originsOf(p[2])
            }
        }
        val sources = readDistanceSources(client, SOURCE_LOOKBACK_DAYS)
        val top = sources.firstOrNull()
        val chosen = when {
            top == null -> null
            primary != null -> sources.firstOrNull { it.first == primary && it.second >= top.second * 0.6 }?.first ?: top.first
            else -> top.first
        }
        prefs.setDistanceChoice((primary ?: "-") + "|" + today + "|" + (chosen ?: "-"))
        return if (chosen == null) emptySet() else originsOf(chosen)
    }

    /** (package, km) for every app that wrote distance in the last [days] days, most first. Manual entries are not counted. */
    private suspend fun readDistanceSources(client: HealthConnectClient, days: Long): List<Pair<String, Double>> {
        val to = Instant.now()
        val range = TimeRangeFilter.between(to.minus(Duration.ofDays(days)), to)
        val totals = HashMap<String, Double>()
        var page: String? = null
        do {
            val r = client.readRecords(ReadRecordsRequest(DistanceRecord::class, range, pageSize = 1000, pageToken = page))
            for (rec in r.records) {
                if (rec.metadata.recordingMethod == Metadata.RECORDING_METHOD_MANUAL_ENTRY) continue
                val pkg = SourceRules.family(rec.metadata.dataOrigin.packageName)
                totals[pkg] = (totals[pkg] ?: 0.0) + rec.distance.inKilometers
            }
            page = r.pageToken
        } while (page != null)
        return totals.entries.map { it.key to it.value }.sortedByDescending { it.second }
    }

    /** Apps that wrote steps in the last [days] days, most steps first. Manual entries are not counted. */
    suspend fun listSources(days: Long = SOURCE_LOOKBACK_DAYS): List<StepSource> = withContext(Dispatchers.IO) {
        try {
            if (health.status(context) != HealthConnectClient.SDK_AVAILABLE) return@withContext emptyList()
            readSources(health.open(context), days)
        } catch (e: Exception) {
            emptyList()
        }
    }

    private suspend fun readSources(client: HealthConnectClient, days: Long): List<StepSource> {
        val to = Instant.now()
        val range = TimeRangeFilter.between(to.minus(Duration.ofDays(days)), to)
        val quiet = LocalDate.now().minusDays(SourceRules.QUIET_DAYS - 1).atStartOfDay(ZoneId.systemDefault()).toInstant()
        val totals = HashMap<String, StepSource>()
        var page: String? = null
        do {
            val r = client.readRecords(ReadRecordsRequest(StepsRecord::class, range, pageSize = 1000, pageToken = page))
            for (rec in r.records) {
                if (rec.metadata.recordingMethod == Metadata.RECORDING_METHOD_MANUAL_ENTRY) continue
                val pkg = rec.metadata.dataOrigin.packageName
                val t = totals[pkg] ?: StepSource(pkg, 0L, 0L)
                totals[pkg] = StepSource(pkg, t.steps + rec.count, t.recent + if (rec.endTime.isAfter(quiet)) rec.count else 0L)
            }
            page = r.pageToken
        } while (page != null)
        prefs.addPhoneNames(totals.keys.filterTo(HashSet(), SourceRules::isPhone))
        return SourceRules.group(totals.values.toList())
    }

    private fun dateOf(t: Instant, offset: ZoneOffset?, zone: ZoneId): LocalDate =
        if (offset != null) t.atOffset(offset).toLocalDate() else t.atZone(zone).toLocalDate()

    private fun datesOf(s: Instant, so: ZoneOffset?, e: Instant, eo: ZoneOffset?, zone: ZoneId): List<LocalDate> {
        val a = dateOf(s, so, zone)
        val b = dateOf(e, eo, zone)
        return if (a == b) listOf(a) else listOf(a, b)
    }
}
