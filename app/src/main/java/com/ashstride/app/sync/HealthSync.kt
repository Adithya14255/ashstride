package com.ashstride.app.sync

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.Period
import java.time.ZoneId
import java.time.ZoneOffset

/** An app that has written steps to Health Connect, with how many in the lookback window. */
data class StepSource(val packageName: String, val steps: Long)

private const val SOURCE_LOOKBACK_DAYS = 14L

/**
 * Reads steps and distance from Health Connect into the ledger (day_entry, source HEALTH_CONNECT).
 *
 * - Only the primary source is read (see resolveOrigins): steps from other apps are ignored, never added.
 * - Aggregate API per day, so repeats inside that one source are de-duplicated by Health Connect.
 * - Manual-entry records are read separately and subtracted (SPEC: manual entries excluded).
 * - A changes token is taken BEFORE reading, so nothing written during a sync is missed next time.
 * - Imported history is never overwritten (see [SyncPlanner]).
 */
class HealthSync(private val context: Context, private val db: AshDatabase) {
    private val prefs = SyncPrefs(context)

    private val syncLock = kotlinx.coroutines.sync.Mutex()

    /** Only one sync runs at a time (app, 15-minute job and 30-minute job may all ask). */
    suspend fun sync(background: Boolean = false): SyncResult =
        syncLock.withLock {
            val result = syncInner(background)
            // Keep the outcome so Settings can show why the app is not updating, instead of failing silently.
            try { prefs.saveResult(result.describe(background), System.currentTimeMillis()) } catch (e: Exception) { /* best effort */ }
            result
        }

    private suspend fun syncInner(background: Boolean): SyncResult = withContext(Dispatchers.IO) {
        try {
            val status = HealthConnectClient.getSdkStatus(context)
            if (status != HealthConnectClient.SDK_AVAILABLE) {
                return@withContext SyncResult.Unavailable(
                    updateRequired = status == HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED,
                )
            }
            val client = HealthConnectClient.getOrCreate(context)
            val granted = client.permissionController.getGrantedPermissions()
            if (!granted.containsAll(HealthPermissions.required)) return@withContext SyncResult.NeedsPermission
            if (background && HealthPermissions.READ_BACKGROUND !in granted) return@withContext SyncResult.Skipped

            val zone = ZoneId.systemDefault()
            val today = LocalDate.now(zone)
            // Only the primary source counts: other apps writing the same walk are ignored, not added.
            val origins = resolveOrigins(client)
            // Distance has its own source: a watch or GPS app often writes distance while the phone sensor writes the steps.
            val prevDistance = prefs.distanceChoice()?.split("|")?.getOrNull(2)
            val distOrigins = resolveDistanceOrigins(client, origins)
            // A new distance source (or the first run of this logic) re-reads every Health Connect day once.
            val distanceSourceChanged = prevDistance != prefs.distanceChoice()?.split("|")?.getOrNull(2)
            val newestImported = db.dayDao().newestDateBySource(SyncPlanner.SOURCE_IMPORTED)?.let(LocalDate::parse)
            val historyGranted = HealthPermissions.READ_HISTORY in granted
            val windowStart = SyncPlanner.windowStart(today, newestImported, historyGranted)

            // Token first, data second.
            val oldToken = prefs.token()
            val newToken = client.getChangesToken(
                ChangesTokenRequest(setOf(StepsRecord::class, DistanceRecord::class)),
            )

            var fullResync = oldToken == null || distanceSourceChanged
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
                syncBuckets(client, zone, today, origins)
            } catch (e: Exception) {
                // Buckets are best effort; the next sync tries again.
            }

            var written = 0
            if (days.isNotEmpty()) {
                written = syncDays(client, days.first(), days.last(), days, zone, origins, distOrigins)
            }

            val now = System.currentTimeMillis()
            prefs.saveSync(newToken, today.toString(), now)
            SyncResult.Synced(daysChecked = days.size, daysWritten = written, atEpochMs = now)
        } catch (e: Exception) {
            SyncResult.Failed(e.message ?: e.javaClass.simpleName)
        }
    }

    private suspend fun syncDays(
        client: HealthConnectClient,
        first: LocalDate,
        last: LocalDate,
        wanted: Set<LocalDate>,
        zone: ZoneId,
        origins: Set<DataOrigin>,
        distOrigins: Set<DataOrigin>,
    ): Int {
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
        val existing = db.dayDao().getRange(first.toString(), last.toString()).associateBy { it.date }
        val goal = prefs.goal()
        val rows = wanted.mapNotNull { d ->
            SyncPlanner.buildRow(
                date = d,
                existing = existing[d.toString()],
                steps = SyncPlanner.netSteps(aggSteps[d] ?: 0L, manualSteps[d] ?: 0L),
                km = SyncPlanner.kmOrEstimate(
                    SyncPlanner.netSteps(aggSteps[d] ?: 0L, manualSteps[d] ?: 0L),
                    SyncPlanner.netKm(aggKm[d] ?: 0.0, manualKm[d] ?: 0.0),
                    bucketsByDay[d] ?: emptyList(),
                ),
                currentGoal = goal,
            )
        }
        if (rows.isNotEmpty()) db.dayDao().upsertAll(rows)
        return rows.size
    }

    /**
     * Captures 15-minute step buckets for the previous and current challenge weeks (Saturday to now),
     * replacing whatever was stored for that range. Manual-entry steps are subtracted from the bucket
     * they start in. Older buckets are pruned.
     */
    private suspend fun syncBuckets(client: HealthConnectClient, zone: ZoneId, today: LocalDate, origins: Set<DataOrigin>) {
        val from = ChallengeGenerator.weekStartFor(today).minusWeeks(1).atStartOfDay(zone).toInstant()
        val to = Instant.now()
        if (!to.isAfter(from)) return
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

        db.withTransaction {
            db.bucketDao().deleteFrom(fromMs)
            if (rows.isNotEmpty()) db.bucketDao().upsertAll(rows)
            db.bucketDao().deleteBefore(fromMs - SyncPlanner.BUCKET_KEEP_DAYS * 24L * 3_600_000L)
        }
    }

    /**
     * The one source steps come from: the person's choice, else the source Auto picked earlier, else the source with the
     * most steps over the last two weeks (kept from then on so it cannot flip around). Empty means no source was found yet,
     * which falls back to Health Connect's own de-duplicated total.
     */
    private suspend fun resolveOrigins(client: HealthConnectClient): Set<DataOrigin> {
        prefs.primarySource()?.let { return setOf(DataOrigin(it)) }
        prefs.autoSource()?.let { return setOf(DataOrigin(it)) }
        val best = readSources(client, SOURCE_LOOKBACK_DAYS).firstOrNull()?.packageName ?: return emptySet()
        prefs.setAutoSource(best)
        return setOf(DataOrigin(best))
    }

    /**
     * The one source distance comes from. The primary step source when it writes a fair share of the distance, otherwise
     * the source that wrote the most distance in the last two weeks (never several added together). With no distance
     * records anywhere the filter is empty and the day falls back to an estimate from its steps. Worked out once a day.
     */
    private suspend fun resolveDistanceOrigins(client: HealthConnectClient, stepOrigins: Set<DataOrigin>): Set<DataOrigin> {
        val primary = stepOrigins.firstOrNull()?.packageName
        val today = LocalDate.now().toString()
        prefs.distanceChoice()?.split("|")?.let { p ->
            if (p.size == 3 && p[0] == (primary ?: "-") && p[1] == today) {
                return if (p[2] == "-") emptySet() else setOf(DataOrigin(p[2]))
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
        return if (chosen == null) emptySet() else setOf(DataOrigin(chosen))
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
                val pkg = rec.metadata.dataOrigin.packageName
                totals[pkg] = (totals[pkg] ?: 0.0) + rec.distance.inKilometers
            }
            page = r.pageToken
        } while (page != null)
        return totals.entries.map { it.key to it.value }.sortedByDescending { it.second }
    }

    /** Apps that wrote steps in the last [days] days, most steps first. Manual entries are not counted. */
    suspend fun listSources(days: Long = SOURCE_LOOKBACK_DAYS): List<StepSource> = withContext(Dispatchers.IO) {
        try {
            if (HealthConnectClient.getSdkStatus(context) != HealthConnectClient.SDK_AVAILABLE) return@withContext emptyList()
            readSources(HealthConnectClient.getOrCreate(context), days)
        } catch (e: Exception) {
            emptyList()
        }
    }

    private suspend fun readSources(client: HealthConnectClient, days: Long): List<StepSource> {
        val to = Instant.now()
        val range = TimeRangeFilter.between(to.minus(Duration.ofDays(days)), to)
        val totals = HashMap<String, Long>()
        var page: String? = null
        do {
            val r = client.readRecords(ReadRecordsRequest(StepsRecord::class, range, pageSize = 1000, pageToken = page))
            for (rec in r.records) {
                if (rec.metadata.recordingMethod == Metadata.RECORDING_METHOD_MANUAL_ENTRY) continue
                val pkg = rec.metadata.dataOrigin.packageName
                totals[pkg] = (totals[pkg] ?: 0L) + rec.count
            }
            page = r.pageToken
        } while (page != null)
        return totals.entries.map { StepSource(it.key, it.value) }.sortedByDescending { it.steps }
    }

    private fun dateOf(t: Instant, offset: ZoneOffset?, zone: ZoneId): LocalDate =
        if (offset != null) t.atOffset(offset).toLocalDate() else t.atZone(zone).toLocalDate()

    private fun datesOf(s: Instant, so: ZoneOffset?, e: Instant, eo: ZoneOffset?, zone: ZoneId): List<LocalDate> {
        val a = dateOf(s, so, zone)
        val b = dateOf(e, eo, zone)
        return if (a == b) listOf(a) else listOf(a, b)
    }
}
