package com.ashstride.app.phone

import kotlinx.coroutines.flow.first
import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.HealthConnectFeatures
import androidx.health.connect.client.feature.ExperimentalFeatureAvailabilityApi
import androidx.health.connect.client.PermissionController
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.work.Configuration
import com.ashstride.app.AshstrideApp
import com.ashstride.app.data.db.DayEntry
import com.ashstride.app.data.db.Inventory
import com.ashstride.app.data.db.MendLog
import com.ashstride.app.data.db.StepBucket
import com.ashstride.app.data.db.XpEvent
import com.ashstride.app.sync.HealthDoor
import com.ashstride.app.sync.HealthPermissions
import com.ashstride.app.sync.HealthSync
import com.ashstride.app.sync.StepRecorder
import com.ashstride.app.sync.SyncPlanner
import java.lang.reflect.Proxy
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import kotlinx.coroutines.runBlocking

/** The real app on a simulated phone. Only what a computer does not have is stood in for: Health Connect and the step recorder. */
class TestApp : AshstrideApp(), Configuration.Provider {
    val health = FakeHealth()
    val counter = FakeRecorder()
    override val healthSync: HealthSync by lazy { HealthSync(this, db, health, counter) }
    /** In a test, what goes wrong has to come out. */
    override fun watch() = Unit
    val failures = java.util.Collections.synchronizedList(ArrayList<Throwable>())
    override fun failed(e: Throwable) { failures += e }
    override val workManagerConfiguration: Configuration get() = Configuration.Builder().setExecutor { }.build()
}

/** Marks the introduction as seen or not, and waits until the app knows it. */
suspend fun TestApp.introduced(seen: Boolean) { model.uiPrefs.setWelcomed(seen); model.welcomed.first { it == seen } }

/** Wears the newest star, whatever an earlier test has chosen: the settings outlive a test. */
suspend fun TestApp.newestStar() { model.uiPrefs.setIndicator(-1); model.indicator.first { it == -1 }; model.indicatorPure.first { !it } }

/** Steps some app wrote to Health Connect. */
data class Walk(val by: String, val from: Instant, val steps: Long)

/** A Health Connect that adds up what it is given, for the sources it is asked for, as the real one does. */
@OptIn(ExperimentalFeatureAvailabilityApi::class)
class FakeHealth : HealthDoor {
    var status = HealthConnectClient.SDK_AVAILABLE
    var granted: Set<String> = HealthPermissions.all

    /** As some phones do without the leave to read in the background: no refusal, but nothing to see either. */
    var blind = false

    /** Every question for data there was. */
    val asked = java.util.Collections.synchronizedList(ArrayList<String>())
    val walks = ArrayList<Walk>()
    val zone: ZoneId = ZoneId.systemDefault()

    /** [steps] on [day], a quarter of an hour's worth at a time from eight in the morning (or from midnight today, so as not to be in the future). */
    fun walk(by: String, day: LocalDate, steps: Long) {
        val hour = if (day == LocalDate.now(zone)) 0 else 8
        for (i in 0 until 4) walks += Walk(by, day.atTime(hour, 0).atZone(zone).toInstant().plusSeconds(i * 60L), steps / 4 + if (i == 0) steps % 4 else 0)
    }

    override fun status(context: Context): Int = status

    override fun open(context: Context): HealthConnectClient = proxy { name, args ->
        asked += name
        when (name) {
            "getFeatures" -> proxy<HealthConnectFeatures> { _, _ -> HealthConnectFeatures.FEATURE_STATUS_AVAILABLE }
            "getPermissionController" -> proxy<PermissionController> { _, _ -> granted }
            "getChangesToken" -> "token"
            "getChanges" -> new("response.ChangesResponse", emptyList<Any>(), "token", false, false)
            "readRecords" -> {
                @Suppress("UNCHECKED_CAST") val r = args[0] as ReadRecordsRequest<*>
                val found = if (r.recordType != StepsRecord::class) emptyList() else within(r.timeRangeFilter.startTime!!, r.timeRangeFilter.endTime!!, r.dataOriginFilter.map { it.packageName })
                new("response.ReadRecordsResponse", found.map { StepsRecord(it.from, null, it.from.plusSeconds(60), null, it.steps, meta(it.by)) }, null)
            }
            "aggregateGroupByPeriod" -> {
                val (start, end, origins) = window(args[0]!!)
                if (metric(args[0]!!) == DistanceRecord.DISTANCE_TOTAL.metricKey()) emptyList<Any>()
                else days(start, end).mapNotNull { d ->
                    val sum = within(d.atStartOfDay(zone).toInstant(), d.plusDays(1).atStartOfDay(zone).toInstant(), origins).sumOf { it.steps }
                    if (sum == 0L) null else new("aggregate.AggregationResultGroupedByPeriod", total(sum), d.atStartOfDay(), d.plusDays(1).atStartOfDay())
                }
            }
            "aggregateGroupByDuration" -> {
                val (start, end, origins) = window(args[0]!!)
                val slice = args[0]!!.get("getTimeRangeSlicer") as Duration
                within(start, end, origins).groupBy { (it.from.toEpochMilli() - start.toEpochMilli()) / slice.toMillis() }.toSortedMap().map { (i, w) ->
                    val at = start.plus(slice.multipliedBy(i))
                    new("aggregate.AggregationResultGroupedByDuration", total(w.sumOf { it.steps }), at, at.plus(slice), ZoneOffset.UTC)
                }
            }
            else -> error("Health Connect was asked for $name")
        }
    }

    private fun within(from: Instant, to: Instant, by: Collection<String>) = if (blind) emptyList() else walks.filter { it.from >= from && it.from < to && (by.isEmpty() || it.by in by) }
    private fun days(a: Instant, b: Instant): List<LocalDate> = generateSequence(a.atZone(zone).toLocalDate()) { it.plusDays(1) }.takeWhile { it.atStartOfDay(zone).toInstant() < b }.toList()
    private fun total(steps: Long) = new("aggregate.AggregationResult", mapOf(StepsRecord.COUNT_TOTAL.metricKey() to steps), emptyMap<String, Double>(), emptySet<Any>())

    private fun window(request: Any): Triple<Instant, Instant, List<String>> {
        val t = request.get("getTimeRangeFilter") as androidx.health.connect.client.time.TimeRangeFilter
        fun at(i: Instant?, l: LocalDateTime?) = i ?: l!!.atZone(zone).toInstant()
        val origins = (request.get("getDataOriginFilter") as Set<*>).map { (it as androidx.health.connect.client.records.metadata.DataOrigin).packageName }
        return Triple(at(t.startTime, t.localStartTime), at(t.endTime, t.localEndTime), origins)
    }

    private fun metric(request: Any): String = (request.get("getMetrics") as Set<*>).first()!!.metricKey()

    private fun meta(by: String) = new(
        "records.metadata.Metadata", "", androidx.health.connect.client.records.metadata.DataOrigin(by), Instant.EPOCH, null, 0L, null, 0,
    ) as androidx.health.connect.client.records.metadata.Metadata

    // The library builds its answers itself, so a test has to go in through the back door.
    private fun Any.metricKey(): String = get("getMetricKey") as String
    private fun Any.get(name: String): Any? = javaClass.methods.first { it.name == name || it.name.startsWith("$name$") }.invoke(this)
    private fun new(type: String, vararg args: Any?): Any =
        Class.forName("androidx.health.connect.client.$type").constructors.first { it.parameterCount == args.size }.newInstance(*args)

    private inline fun <reified T> proxy(crossinline answer: (String, Array<Any?>) -> Any?): T =
        Proxy.newProxyInstance(T::class.java.classLoader, arrayOf(T::class.java)) { _, m, args -> answer(m.name, args ?: emptyArray()) } as T
}

class FakeRecorder : StepRecorder {
    var there = false
    var may = true
    var started = 0
    var buckets: List<StepBucket> = emptyList()
    override fun supported(): Boolean = there
    override fun allowed(): Boolean = may
    override suspend fun start() { started++ }
    override suspend fun read(fromMs: Long, toMs: Long): List<StepBucket> = buckets.filter { it.startMs in fromMs until toMs }
}

/** A player far along: a long mended streak, vigils, Menders and thousands of kilometres. */
fun AshstrideApp.seedFarAlong(today: LocalDate = LocalDate.now(), days: Int = 490) = runBlocking {
    val rows = (0 until days).map { back ->
        val steps = 10_400 + (back * 7_919) % 9_000
        DayEntry(
            date = today.minusDays(back.toLong()).toString(), steps = if (back == 0) 5_719 else if (back == 200) 3_000 else steps,
            distanceKm = steps * SyncPlanner.KM_PER_STEP, source = SyncPlanner.SOURCE_IMPORTED, goal = 10_000,
            mended = back == 200, mendedAtEpochMs = if (back == 200) 1L else null,
        )
    }
    db.dayDao().upsertAll(rows)
    db.mendDao().insert(MendLog(today.minusDays(200).toString(), 1L))
    db.inventoryDao().insertIfAbsent(Inventory())
    db.inventoryDao().set(shards = 3, menders = 4)
    db.xpDao().insert(XpEvent(epochMs = 1L, type = "TEST", amount = 60_000))
}
