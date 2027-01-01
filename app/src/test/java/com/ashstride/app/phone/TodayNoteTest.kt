package com.ashstride.app.phone

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.content.Intent
import android.graphics.drawable.BitmapDrawable
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import androidx.test.core.app.ApplicationProvider
import com.ashstride.app.R
import com.ashstride.app.data.NotifyPrefs
import com.ashstride.app.domain.NoteChoice
import com.ashstride.app.domain.NoteExtra
import com.ashstride.app.domain.NoteLook
import com.ashstride.app.domain.NoteSize
import com.ashstride.app.notify.TodayNote
import com.ashstride.app.notify.TodayReceiver
import com.ashstride.app.notify.TodayService
import com.ashstride.app.sync.SyncPlanner
import com.ashstride.app.widget.SkyNow
import com.ashstride.app.widget.Widgets
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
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

    private fun waitFor(what: String, most: Long = 20_000, done: () -> Boolean) {
        val end = System.currentTimeMillis() + most
        while (!done()) { shadowOf(android.os.Looper.getMainLooper()).idle(); assertTrue("$what did not come", System.currentTimeMillis() < end); Thread.sleep(20) }
    }

    @Before fun start() = runBlocking {
        app.seedFarAlong()
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        NotifyPrefs(app).saveNote(true, NoteChoice())
    }

    @Test fun `it says what was walked and what is left, and cannot be cleared with the others`() {
        runBlocking { TodayNote.begin(app) }
        val n = note()!!
        assertEquals("5,719 steps | of 10,000", text(n))
        assertTrue(n.flags and Notification.FLAG_ONGOING_EVENT != 0)
        assertTrue(n.flags and Notification.FLAG_ONLY_ALERT_ONCE != 0)
        assertEquals(NotificationManager.IMPORTANCE_LOW, manager.getNotificationChannel(TodayNote.CHANNEL).importance)
        assertEquals(TodayService::class.java.name, shadowOf(app).nextStartedService.component!!.className)
    }

    private fun View.laid(wide: Int): View = apply { measure(View.MeasureSpec.makeMeasureSpec(wide, View.MeasureSpec.EXACTLY), View.MeasureSpec.UNSPECIFIED); layout(0, 0, measuredWidth, measuredHeight) }
    private fun pick(c: NoteChoice): Notification = runBlocking { NotifyPrefs(app).saveNote(true, c); TodayNote.begin(app); note()!! }

    /** The light one has seen in a picture: how many of its points are not empty. */
    private fun drawn(v: ImageView): Int = (v.drawable as BitmapDrawable).bitmap.let { b -> (0 until b.width step 3).sumOf { x -> (0 until b.height step 3).count { y -> b.getPixel(x, y) ushr 24 > 40 } } }

    private fun everyLook() {
        val dp = app.resources.displayMetrics.density
        for (look in NoteLook.entries) for (size in NoteSize.entries) for (extra in NoteExtra.entries) {
            if (extra != NoteExtra.NONE && size != NoteSize.OPENS) continue
            val what = "$look $size $extra"
            val n = pick(NoteChoice(size, look, extra, goal = extra != NoteExtra.TIME, tinted = extra == NoteExtra.STREAK))
            assertEquals(what, size != NoteSize.SMALL, n.bigContentView != null)
            assertEquals(what, size == NoteSize.LARGE, n.extras.getBoolean(Notification.EXTRA_COLORIZED))
            var weight = 0
            // Narrow and wide phones, and one that is turned on its side.
            for (wide in listOf(250, 296, 340, 620)) for (v in listOfNotNull(n.contentView, n.bigContentView)) {
                val laid = v.apply(app, FrameLayout(app)).laid((wide * dp).toInt())
                val art = laid.findViewById<ImageView>(R.id.note_art)
                val ink = laid.findViewById<ImageView>(R.id.note_ink)
                // Closed the phone gives it 48 dp; open 256, of which its own header takes some 50.
                assertTrue("$what at $wide: ${laid.height / dp}", laid.height / dp <= if (v === n.contentView) 48f else 200f)
                assertTrue(what, drawn(ink) > 60)
                assertEquals(what, look != NoteLook.NUMBER, art.visibility == View.VISIBLE)
                assertTrue(what, ink.contentDescription.startsWith("5,719 steps"))
                if (art.visibility == View.VISIBLE) {
                    assertTrue(what, drawn(art) > 20)
                    // Both layers lie exactly on each other.
                    fun shape(i: ImageView) = FloatArray(9).also { i.imageMatrix.getValues(it) }[0] * i.drawable.intrinsicWidth
                    assertEquals("$what at $wide", shape(ink), shape(art), 2.5f)
                }
                if (wide == 296) weight += listOf(art, ink).mapNotNull { it.drawable as? BitmapDrawable }.sumOf { it.bitmap.byteCount }
            }
            assertTrue("$what weighs $weight", weight < 4_500_000)
        }
    }

    @Test fun `every design in every size fits, is drawn and is light enough`() = everyLook()
    @Test @Config(sdk = [29], qualifiers = "w411dp-h900dp-notnight-xxhdpi") fun `also on Android 10 with a sharp screen`() = everyLook()

    @Test fun `it says what was chosen`() {
        assertEquals("5,719 steps | of 10,000 · 489 days in a row", text(pick(NoteChoice(extra = NoteExtra.STREAK))))
        assertEquals("5,719 steps | 489 days in a row", text(pick(NoteChoice(extra = NoteExtra.STREAK, goal = false))))
        assertEquals("5,719 steps | ", text(pick(NoteChoice(goal = false))))
        assertTrue(text(pick(NoteChoice(extra = NoteExtra.TIME))).endsWith(" min to go"))
        assertTrue(text(pick(NoteChoice(extra = NoteExtra.DISTANCE))).endsWith(" km"))
    }

    @Test fun `what is chosen is kept`() = runBlocking {
        val c = NoteChoice(NoteSize.LARGE, NoteLook.TRAIL, NoteExtra.TIME, goal = false, tinted = true)
        NotifyPrefs(app).saveNote(false, c)
        assertEquals(c, NotifyPrefs(app).note())
        assertEquals(false, NotifyPrefs(app).settings().todayEnabled)
    }

    @Test fun `nothing is drawn again while nothing has changed`() {
        runBlocking { TodayNote.begin(app) }
        val n = note()
        runBlocking { TodayNote.show(app, SkyNow.read(app)!!) }
        assertSame(n, note())
        pick(NoteChoice(look = NoteLook.WEEK))
        assertNotSame(n, note())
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
        assertEquals("12,345 steps | goal met", text(note()!!))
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
        // And a minute later again, without the screen going off.
        app.health.walk("com.google.android.apps.fitness", java.time.LocalDate.now(), 321)
        waitFor("the steps of the next minute", 80_000) { note()?.let { text(it).startsWith("7,321 steps") } == true }
        app.sendBroadcast(Intent(Intent.ACTION_SCREEN_OFF))
        app.sendBroadcast(Intent(Intent.ACTION_DATE_CHANGED))
        shadowOf(android.os.Looper.getMainLooper()).idle()
        c.destroy()
    }

    @Test fun `when the screen comes on it reads the steps`() = service()
    @Test @Config(sdk = [29]) fun `also on Android 10`() = service()
}
