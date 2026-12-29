package com.ashstride.app.phone

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.content.Intent
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.test.core.app.ApplicationProvider
import com.ashstride.app.R
import com.ashstride.app.data.NotifyPrefs
import com.ashstride.app.notify.TodayNote
import com.ashstride.app.notify.TodayReceiver
import com.ashstride.app.notify.TodayService
import com.ashstride.app.sync.SyncPlanner
import com.ashstride.app.widget.SkyNow
import com.ashstride.app.widget.Widgets
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The notification of today's steps: it is there, it comes back, and it is gone only when it is switched off. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = TestApp::class, sdk = [34], qualifiers = "w364dp-h800dp-hdpi")
class TodayNoteTest {
    private val app: TestApp = ApplicationProvider.getApplicationContext()
    private val manager = app.getSystemService(NotificationManager::class.java)
    private fun note(): Notification? = manager.activeNotifications.firstOrNull { it.id == TodayNote.ID }?.notification
    private fun text(n: Notification) = "${n.extras.getCharSequence(Notification.EXTRA_TITLE)} | ${n.extras.getCharSequence(Notification.EXTRA_TEXT)}"

    private fun waitFor(what: String, done: () -> Boolean) {
        val end = System.currentTimeMillis() + 20_000
        while (!done()) { shadowOf(android.os.Looper.getMainLooper()).idle(); assertTrue("$what did not come", System.currentTimeMillis() < end); Thread.sleep(20) }
    }

    @Before fun start() = runBlocking {
        app.seedFarAlong()
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        NotifyPrefs(app).run { save(settings().copy(todayEnabled = true)) }
    }

    @Test fun `it says what was walked and what is left, and cannot be cleared with the others`() {
        runBlocking { TodayNote.begin(app) }
        val n = note()!!
        assertTrue(text(n), text(n).startsWith("5,719 steps | 4,281 to go, ") && text(n).endsWith(" · day 489"))
        assertTrue(n.flags and Notification.FLAG_ONGOING_EVENT != 0)
        assertTrue(n.flags and Notification.FLAG_ONLY_ALERT_ONCE != 0)
        assertEquals(NotificationManager.IMPORTANCE_LOW, manager.getNotificationChannel(TodayNote.CHANNEL).importance)
        assertEquals(TodayService::class.java.name, shadowOf(app).nextStartedService.component!!.className)
    }

    @Test fun `both of its sizes show the star, the words and the face`() {
        runBlocking { TodayNote.begin(app) }
        val n = note()!!
        fun View.laid(): View = apply { measure(View.MeasureSpec.makeMeasureSpec(480, View.MeasureSpec.EXACTLY), View.MeasureSpec.UNSPECIFIED); layout(0, 0, measuredWidth, measuredHeight) }
        val small = n.contentView.apply(app, FrameLayout(app)).laid()
        assertTrue(small.findViewById<ImageView>(R.id.note_star).drawable.intrinsicWidth > 0)
        assertEquals("5,719 steps", small.findViewById<TextView>(R.id.note_title).text.toString())
        assertTrue(small.findViewById<TextView>(R.id.note_line).run { layout.getEllipsisCount(0) == 0 })
        val large = n.bigContentView.apply(app, FrameLayout(app)).laid()
        val face = large.findViewById<ImageView>(R.id.note_face)
        assertTrue("${face.width} x ${face.height}", face.height in face.width / 4..face.width / 2)
        // The phone cuts a notification off at 256 dp, of which its own header takes some 50.
        assertTrue("${large.height}", large.height / app.resources.displayMetrics.density < 200)
    }

    @Test fun `swiped away it comes back, and new steps change it`() {
        runBlocking { TodayNote.begin(app) }
        assertNotNull(note()!!.deleteIntent)
        manager.cancel(TodayNote.ID)
        TodayReceiver().onReceive(app, Intent(TodayReceiver.SWIPED))
        waitFor("the notification") { note() != null }
        runBlocking {
            app.db.dayDao().upsertAll(app.db.dayDao().getAll().maxByOrNull { it.date }!!.let { listOf(it.copy(steps = 12_345)) })
            Widgets.refresh(app)
        }
        assertEquals("12,345 steps | Goal met · day 490", text(note()!!))
    }

    @Test fun `it is there again after the phone was started and after an update`() {
        for (why in listOf(Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED)) {
            assertTrue(why, app.packageManager.queryBroadcastReceivers(Intent(why).setPackage(app.packageName), 0).any { it.activityInfo.name == TodayReceiver::class.java.name })
            TodayNote.end(app)
            assertNull(note())
            TodayReceiver().onReceive(app, Intent(why))
            waitFor("the notification after $why") { note() != null }
        }
    }

    @Test fun `switched off it is gone and stays gone`() {
        runBlocking {
            TodayNote.begin(app)
            NotifyPrefs(app).run { save(settings().copy(todayEnabled = false)) }
            TodayNote.end(app)
            assertNull(note())
            Widgets.refresh(app)
            TodayNote.begin(app)
            TodayNote.show(app, SkyNow.read(app)!!)
        }
        assertNull(note())
    }

    @Test fun `without permission nothing is tried`() {
        shadowOf(app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        runBlocking { TodayNote.begin(app) }
        assertNull(note())
        assertNull(shadowOf(app).nextStartedService)
    }

    private fun service() {
        // Read by the app itself, unlike the days of the imported history, which are never changed.
        runBlocking { app.db.dayDao().upsertAll(listOf(app.db.dayDao().getAll().maxByOrNull { it.date }!!.copy(source = SyncPlanner.SOURCE_HC))) }
        app.health.walk("com.google.android.apps.fitness", java.time.LocalDate.now(), 7_000)
        val c = Robolectric.buildService(TodayService::class.java).create().startCommand(0, 1)
        assertEquals(TodayNote.ID, shadowOf(c.get()).lastForegroundNotificationId)
        app.sendBroadcast(Intent(Intent.ACTION_SCREEN_ON))
        waitFor("the new steps") { note()?.let { text(it).startsWith("7,000 steps") } == true }
        app.sendBroadcast(Intent(Intent.ACTION_SCREEN_OFF))
        app.sendBroadcast(Intent(Intent.ACTION_DATE_CHANGED))
        shadowOf(android.os.Looper.getMainLooper()).idle()
        c.destroy()
    }

    @Test fun `when the screen comes on it reads the steps`() = service()
    @Test @Config(sdk = [29]) fun `also on Android 10`() = service()
}
