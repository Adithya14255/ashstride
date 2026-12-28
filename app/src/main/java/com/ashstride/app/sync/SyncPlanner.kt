package com.ashstride.app.sync

import com.ashstride.app.data.db.DayEntry
import com.ashstride.app.data.db.StepBucket
import java.time.LocalDate
import java.util.SortedSet

/**
 * Pure sync rules (no Android types), unit-tested.
 *
 * Policy: imported history is the source of truth for the days it covers. Health Connect only
 * writes days after the newest imported day, never overwrites an IMPORTED row, and never touches
 * a row's goal or mended flag. A sync the app runs by itself never lowers a day that is already
 * stored (see [buildRow]).
 */
object SyncPlanner {
    const val SOURCE_IMPORTED = "IMPORTED"
    const val SOURCE_HC = "HEALTH_CONNECT"

    /** Health Connect only serves data from 30 days before permission was first granted unless the history permission is held. */
    const val NO_HISTORY_LOOKBACK_DAYS = 29L

    /** Deletions carry no date, so after one we re-read this many trailing days. */
    const val DELETION_RESYNC_DAYS = 30L

    /** First day Health Connect is allowed to write. */
    fun windowStart(today: LocalDate, newestImported: LocalDate?, historyGranted: Boolean): LocalDate {
        val afterImport = newestImported?.plusDays(1)
        val noHistoryFloor = today.minusDays(NO_HISTORY_LOOKBACK_DAYS)
        val start = afterImport ?: noHistoryFloor
        // Without the history permission nothing older than the floor is readable anyway.
        return if (historyGranted) start else maxOf(start, noHistoryFloor)
    }

    /**
     * Days to (re)read from Health Connect.
     * @param fullResync true on first run or when the change token expired: read the whole window.
     * @param lastSyncDate last day a sync completed; days from there to today are refilled so quiet days still get a row.
     * @param changedDates days touched by upserted records since the last token.
     * @param deletionSeen a record was deleted somewhere: re-read the trailing [DELETION_RESYNC_DAYS] days.
     */
    fun daysToSync(
        today: LocalDate,
        windowStart: LocalDate,
        fullResync: Boolean,
        lastSyncDate: LocalDate?,
        changedDates: Set<LocalDate>,
        deletionSeen: Boolean,
    ): SortedSet<LocalDate> {
        val out = sortedSetOf<LocalDate>()
        if (windowStart.isAfter(today)) return out
        fun addRange(from: LocalDate, to: LocalDate) {
            var d = maxOf(from, windowStart)
            while (!d.isAfter(to)) { out += d; d = d.plusDays(1) }
        }
        if (fullResync) {
            addRange(windowStart, today)
        } else {
            out.add(today)
            if (lastSyncDate != null) addRange(lastSyncDate, today)
            if (deletionSeen) addRange(today.minusDays(DELETION_RESYNC_DAYS), today)
            changedDates.filter { !it.isBefore(windowStart) && !it.isAfter(today) }.forEach { out += it }
        }
        return out
    }

    /** Length of one captured step bucket, in minutes. A 60-minute Continuous Run window spans four of them. */
    const val BUCKET_MINUTES = 15L

    /** Buckets older than the previous challenge week plus this many days are dropped. */
    const val BUCKET_KEEP_DAYS = 14L

    /** Start (epoch ms) of the bucket that contains [atMs], for buckets laid out from [fromMs]. */
    fun bucketStart(fromMs: Long, atMs: Long, sliceMs: Long): Long {
        if (sliceMs <= 0L) return fromMs
        val offset = if (atMs < fromMs) 0L else atMs - fromMs
        return fromMs + (offset / sliceMs) * sliceMs
    }

    /**
     * The step app's own stride, measured over the 500 imported days (total km / total steps = 0.000770, every day between
     * 0.00070 and 0.00087). The imported history and the step app's screen use this model.
     */
    const val KM_PER_STEP = 0.00077

    /**
     * Distance for a day: whichever is larger, the source's own distance records or the steps times the step app's stride.
     * Step apps often write less distance to Health Connect than they show (partial GPS sessions, overlapping records), and a
     * day's distance should not read lower than the step app shows, so Health Connect's figure can raise it but never undercut it.
     */
    fun kmOrEstimate(steps: Int, km: Double, bucketSteps: List<Int> = emptyList()): Double =
        if (steps <= 0) km else maxOf(km, modelKm(steps, bucketSteps))

    /**
     * Jogging stride, fitted to two days of the step app's own figures (walking stride fixed at [KM_PER_STEP]):
     * 51,764 steps with a 5 km jog = 42.05 km, and 52,651 steps with a 10 km jog = 44.4 km. The two days give 1.25 m and
     * 1.37 m; 1.3 m reproduces both within 0.3 km.
     */
    const val JOG_KM_PER_STEP = 0.0013

    /** A 15-minute bucket with at least this many steps (130 a minute) is treated as jogging; brisk walking rarely goes above that. */
    const val JOG_BUCKET_STEPS = 1_950

    /**
     * The step app's model of a day's distance: steps in jogging buckets at a jogging stride, every other step at the
     * walking stride. [bucketSteps] are the day's 15-minute step buckets (only the current and previous week are kept, so
     * older days come out as plain walking). The jog steps can never exceed the day's total.
     */
    fun modelKm(daySteps: Int, bucketSteps: List<Int>): Double {
        if (daySteps <= 0) return 0.0
        var jog = 0
        for (b in bucketSteps) if (b >= JOG_BUCKET_STEPS) jog += b
        val jogSteps = minOf(jog, daySteps)
        return jogSteps * JOG_KM_PER_STEP + (daySteps - jogSteps) * KM_PER_STEP
    }

    /** Aggregate minus manual entries. The aggregate API de-duplicates sources but cannot exclude manual records itself. */
    fun netSteps(aggregate: Long, manual: Long): Int = (aggregate - manual).coerceIn(0L, Int.MAX_VALUE.toLong()).toInt()
    fun netKm(aggregateKm: Double, manualKm: Double): Double = (aggregateKm - manualKm).coerceAtLeast(0.0)

    /** More than this per step is not walking or running (a ride, say). Such a distance may not raise a day that is over. */
    const val MAX_KM_PER_STEP = 0.0016

    /**
     * The row to write for [date], or null to leave the ledger alone.
     * Existing HC rows keep their stored goal and mended flag; new rows get [currentGoal].
     *
     * A stored day only ever goes up. After an Android update Health Connect may hand back less than it did before, or
     * nothing, and an old day's distance can no longer be worked out as well as on the day itself. That must never
     * shrink a day, break a streak or take a badge away.
     *
     * [replace] is true only right after the person chose another step source: then the new source's figures stand, higher
     * or lower, except that a source with nothing for a day leaves that day alone.
     */
    fun buildRow(
        date: LocalDate,
        existing: DayEntry?,
        steps: Int,
        km: Double,
        currentGoal: Int,
        replace: Boolean = false,
        today: LocalDate = date,
    ): DayEntry? {
        if (existing == null) {
            return DayEntry(date = date.toString(), steps = steps, distanceKm = km, source = SOURCE_HC, goal = currentGoal)
        }
        if (existing.source == SOURCE_IMPORTED) return null
        val newSteps: Int
        val newKm: Double
        if (replace && steps > 0 && steps != existing.steps) {
            newSteps = steps
            newKm = km
        } else {
            newSteps = maxOf(existing.steps, steps)
            val over = date.isBefore(today.minusDays(1))
            val believable = !over || km <= newSteps * MAX_KM_PER_STEP
            newKm = if (believable) maxOf(existing.distanceKm, km) else existing.distanceKm
        }
        return if (existing.steps == newSteps && existing.distanceKm == newKm) null
        else existing.copy(steps = newSteps, distanceKm = newKm)
    }

    /**
     * What the phone's recorder counted, joined with the buckets already stored, day by day. The recorder's own reading stands,
     * since a later reading of the same day may move steps from one quarter of an hour to the next. But it may also have been
     * started again in the middle of the day: what is stored from before its first steps stays, and where it now has less than is
     * stored, each quarter keeps the fuller of the two.
     */
    fun joinBuckets(stored: List<StepBucket>, fresh: List<StepBucket>, dayOf: (Long) -> LocalDate): List<StepBucket> {
        val old = stored.groupBy { dayOf(it.startMs) }
        val new = fresh.filter { it.steps > 0 }.groupBy { dayOf(it.startMs) }
        return (old.keys + new.keys).sorted().flatMap { d ->
            val n = new[d].orEmpty().sortedBy { it.startMs }
            if (n.isEmpty()) return@flatMap old[d].orEmpty().sortedBy { it.startMs }
            val (before, during) = old[d].orEmpty().sortedBy { it.startMs }.partition { it.startMs < n.first().startMs }
            if (during.sumOf { it.steps.toLong() } <= n.sumOf { it.steps.toLong() }) return@flatMap before + n
            val fuller = java.util.TreeMap<Long, Int>()
            for (x in during + n) fuller[x.startMs] = maxOf(fuller[x.startMs] ?: 0, x.steps)
            before + fuller.map { (at, steps) -> StepBucket(at, steps) }
        }
    }

    /** Of two readings of the same day's 15-minute buckets, the one that holds more of the day. */
    fun fullerDay(a: List<Int>, b: List<Int>): List<Int> = if (b.sumOf { it.toLong() } > a.sumOf { it.toLong() }) b else a

    /**
     * Freshly read buckets joined with the [stored] ones, day by day: a day that comes back with less than is stored keeps
     * what is stored. With [replace] (the person chose another source) the fresh reading wins on every day it has.
     */
    fun mergeBuckets(stored: List<StepBucket>, fresh: List<StepBucket>, replace: Boolean, dayOf: (Long) -> LocalDate): List<StepBucket> {
        val old = stored.groupBy { dayOf(it.startMs) }
        val new = fresh.groupBy { dayOf(it.startMs) }
        return (old.keys + new.keys).sorted().flatMap { d ->
            val o = old[d].orEmpty()
            val n = new[d].orEmpty()
            when {
                n.isEmpty() -> o
                replace -> n
                o.sumOf { it.steps.toLong() } > n.sumOf { it.steps.toLong() } -> o
                else -> n
            }
        }
    }
}
