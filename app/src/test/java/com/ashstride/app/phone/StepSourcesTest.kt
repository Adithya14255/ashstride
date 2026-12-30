package com.ashstride.app.phone

import androidx.health.connect.client.HealthConnectClient
import androidx.test.core.app.ApplicationProvider
import com.ashstride.app.data.db.StepBucket
import com.ashstride.app.sync.HealthPermissions
import com.ashstride.app.sync.SourceRules
import com.ashstride.app.sync.SyncPrefs
import com.ashstride.app.sync.SyncResult
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The whole way of the steps, from what a phone writes to what the ledger holds, on the kinds of phone people have. */
@RunWith(RobolectricTestRunner::class)
@Config(application = TestApp::class, sdk = [34])
class StepSourcesTest {
    private val app: TestApp = ApplicationProvider.getApplicationContext()
    private val prefs = SyncPrefs(app)
    private val today = LocalDate.now()
    private val spn = "com.android.healthconnect.phone.jd5bdd37e1a8d3667a05d0abebfc4a89e"
    private val onePlus = "com.oneplus.health.international"

    @Before fun startAnew() = runBlocking {
        prefs.setPrimarySource(null)
        prefs.clearReplaceDays()
        prefs.setJogReread(SyncPrefs.JOG_REREAD_DONE)
    }

    private fun sync(): SyncResult = runBlocking { app.healthSync.sync() }
    private fun steps(day: LocalDate): Int = runBlocking { app.db.dayDao().getAll().firstOrNull { it.date == day.toString() }?.steps ?: 0 }

    /** As if a day had passed: Auto looks at its source anew. */
    private fun nextDay() = runBlocking { prefs.setAutoSource(prefs.autoSource()!!, today.minusDays(1).toString(), null) }

    @Test fun `a phone whose maker writes nothing is counted through the phone's own steps`() {
        for (d in 0L..5L) app.health.walk(spn, today.minusDays(d), 6_000 + d)
        val r = sync()
        assertTrue(r is SyncResult.Synced && !r.noSource)
        for (d in 0L..5L) assertEquals((6_000 + d).toInt(), steps(today.minusDays(d)))
        assertEquals(SourceRules.PHONE, runBlocking { prefs.autoSource() })
    }

    @Test fun `steps go on when Health Connect files the phone under a new name`() {
        for (d in 1L..6L) app.health.walk("android", today.minusDays(d), 9_000)
        sync()
        app.health.walk(spn, today, 7_000)
        sync()
        assertEquals(7_000, steps(today))
        assertEquals(9_000, steps(today.minusDays(3)))
    }

    @Test fun `the maker's own app stays the source although the phone counts too`() {
        for (d in 0L..9L) { app.health.walk(onePlus, today.minusDays(d), 11_000); app.health.walk(spn, today.minusDays(d), 9_000) }
        sync(); nextDay(); sync()
        assertEquals(onePlus, runBlocking { prefs.autoSource() })
        for (d in 0L..9L) assertEquals(11_000, steps(today.minusDays(d)))
    }

    @Test fun `when the source falls silent the next one takes over and old days stay as they were`() {
        for (d in 3L..9L) { app.health.walk(onePlus, today.minusDays(d), 11_000); app.health.walk(spn, today.minusDays(d), 15_000) }
        runBlocking { prefs.setAutoSource(onePlus, today.toString(), null) }
        sync()
        for (d in 0L..2L) app.health.walk(spn, today.minusDays(d), 8_000)
        nextDay()
        assertTrue(sync() is SyncResult.Synced)
        sync()
        for (d in 0L..2L) assertEquals("day $d", 8_000, steps(today.minusDays(d)))
        for (d in 3L..9L) assertEquals("day $d", 11_000, steps(today.minusDays(d)))
        // Even when everything is read again.
        runBlocking { prefs.clearToken() }
        sync()
        for (d in 3L..9L) assertEquals("day $d", 11_000, steps(today.minusDays(d)))
    }

    @Test fun `nothing Health Connect loses takes a step away`() {
        for (d in 0L..9L) app.health.walk(onePlus, today.minusDays(d), 12_000)
        sync()
        app.health.walks.clear()
        runBlocking { prefs.clearToken() }
        nextDay(); sync()
        for (d in 0L..9L) assertEquals(12_000, steps(today.minusDays(d)))
    }

    @Test fun `a phone where nothing writes steps says so`() {
        val r = sync()
        assertTrue(r is SyncResult.Synced && r.noSource)
    }

    @Test fun `without access or without Health Connect the reason comes back`() {
        app.health.granted = setOf(HealthPermissions.READ_DISTANCE)
        assertEquals(SyncResult.NeedsPermission, sync())
        app.health.status = HealthConnectClient.SDK_UNAVAILABLE
        assertEquals(SyncResult.Unavailable(false), sync())
        app.health.status = HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED
        assertEquals(SyncResult.Unavailable(true), sync())
    }

    // ---- the phone's own recorder ----

    private fun quarter(day: LocalDate, hour: Int, steps: Int) = StepBucket(day.atTime(hour, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli(), steps)
    private val yesterday = today.minusDays(1)

    @Test fun `without Health Connect the phone's own recorder counts, in the background too`() = runBlocking {
        app.health.status = HealthConnectClient.SDK_UNAVAILABLE
        app.counter.there = true
        app.counter.buckets = listOf(quarter(yesterday, 9, 1_500), quarter(yesterday, 10, 1_200), quarter(today, 0, 900))
        assertTrue(app.healthSync.useRecorder() is SyncResult.Synced)
        assertEquals(1, app.counter.started)
        assertEquals(2_700, steps(yesterday))
        assertEquals(900, steps(today))
        // It was stopped by an update and has started again: the morning is not lost.
        app.counter.buckets = listOf(quarter(yesterday, 15, 2_000), quarter(today, 0, 950))
        assertTrue(app.healthSync.sync(background = true) is SyncResult.Synced)
        assertEquals(4_700, steps(yesterday))
        assertEquals(950, steps(today))
        assertTrue(app.db.dayDao().getAll().first { it.date == yesterday.toString() }.distanceKm > 3.0)
    }

    @Test fun `choosing the recorder leaves the days before it alone`() = runBlocking {
        for (d in 0L..9L) app.health.walk(onePlus, today.minusDays(d), 12_000)
        sync()
        app.counter.there = true
        app.counter.buckets = listOf(quarter(today, 0, 100))
        app.healthSync.useRecorder()
        for (d in 0L..9L) assertEquals(12_000, steps(today.minusDays(d)))
    }

    @Test fun `a recorder that has gone quiet is started again`() = runBlocking {
        app.counter.there = true
        app.healthSync.useRecorder()
        val before = app.counter.started
        app.healthSync.sync()
        assertEquals(before + 1, app.counter.started)
        app.counter.buckets = listOf(quarter(today, 0, 100))
        app.healthSync.sync()
        assertEquals(before + 1, app.counter.started)
    }

    @Test fun `the recorder without leave to count says what to allow`() = runBlocking {
        app.counter.there = true
        app.healthSync.useRecorder()
        app.counter.may = false
        assertEquals(SyncResult.NeedsStepPermission, app.healthSync.sync())
        assertFalse(app.healthSync.recorder.allowed())
    }

    private fun closed(onlyNews: Boolean = false): SyncResult = runBlocking { app.healthSync.sync(background = true, onlyNews = onlyNews) }

    @Test fun `without leave to read in the background nothing that is stored is touched when nothing can be seen`() {
        for (d in 0L..5L) app.health.walk(onePlus, today.minusDays(d), 6_000 + d)
        sync()
        app.health.granted = HealthPermissions.required
        app.health.blind = true
        val source = runBlocking { prefs.autoSource() }
        nextDay()
        assertEquals(SyncResult.Skipped, closed())
        assertEquals(source, runBlocking { prefs.autoSource() })
        for (d in 0L..5L) assertEquals((6_000 + d).toInt(), steps(today.minusDays(d)))
    }

    @Test fun `without that leave the steps are read all the same where the phone shows them`() {
        for (d in 0L..5L) app.health.walk(onePlus, today.minusDays(d), 6_000)
        sync()
        app.health.granted = HealthPermissions.required
        app.health.walk(onePlus, today, 500)
        assertTrue(closed() is SyncResult.Synced)
        assertEquals(6_500, steps(today))
    }

    @Test fun `the look of every minute reads no more than one sum while nobody walks`() {
        for (d in 0L..5L) app.health.walk(onePlus, today.minusDays(d), 6_000)
        sync()
        assertTrue(closed(onlyNews = true) is SyncResult.Synced)
        app.health.asked.clear()
        for (i in 0 until 5) assertEquals(SyncResult.Skipped, closed(onlyNews = true))
        assertEquals(5, app.health.asked.count { it == "aggregateGroupByPeriod" })
        assertFalse(app.health.asked.toString(), app.health.asked.any { it == "getChanges" || it == "readRecords" || it == "aggregateGroupByDuration" })
        app.health.walk(onePlus, today, 40)
        assertTrue(closed(onlyNews = true) is SyncResult.Synced)
        assertEquals(6_040, steps(today))
    }

    @Test fun `it is known whether the steps may be read while the app is closed`() = runBlocking {
        assertEquals(true, app.healthSync.readsWhenClosed())
        app.health.granted = HealthPermissions.required
        assertEquals(false, app.healthSync.readsWhenClosed())
        // Nothing may be read at all: that comes first.
        app.health.granted = emptySet()
        assertEquals(null, app.healthSync.readsWhenClosed())
        app.health.granted = HealthPermissions.required
        app.health.status = HealthConnectClient.SDK_UNAVAILABLE
        assertEquals(null, app.healthSync.readsWhenClosed())
        app.health.status = HealthConnectClient.SDK_AVAILABLE
        prefs.setPrimarySource(SourceRules.RECORDER)
        assertEquals(null, app.healthSync.readsWhenClosed())
    }
}
