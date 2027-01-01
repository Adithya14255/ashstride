package com.ashstride.app.notify

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.view.View
import android.widget.RemoteViews
import androidx.compose.ui.graphics.toArgb
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.ashstride.app.AshstrideApp
import com.ashstride.app.MainActivity
import com.ashstride.app.R
import com.ashstride.app.data.NotifyPrefs
import com.ashstride.app.domain.NoteChoice
import com.ashstride.app.domain.NoteSize
import com.ashstride.app.domain.StepSample
import com.ashstride.app.domain.WalkPace
import com.ashstride.app.ui.Fmt
import com.ashstride.app.widget.NotePictures
import com.ashstride.app.widget.SkyNow
import com.ashstride.app.widget.noteFacts
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Today's steps in the notifications, for good: silent, not to be cleared with the others, and back at once when it is swiped away.
 * [TodayService] keeps it fresh; where the phone does not let that run, the quarter-hourly job does.
 */
object TodayNote {
    const val CHANNEL = "today_steps"
    const val ID = 1005

    @Volatile private var last: Notification? = null

    /** What [last] says and how it looks. */
    @Volatile private var said: Any? = null

    /** True while the notification is wanted and allowed. */
    suspend fun wanted(context: Context): Boolean = NotifyPrefs(context).settings().todayEnabled && NotificationEngine.canPost(context)

    /** Puts it up and keeps it fresh from now on. [fromAfar]: none of the pages of the app is open. */
    suspend fun begin(app: AshstrideApp, fromAfar: Boolean = false) {
        if (!wanted(app)) return
        SkyNow.read(app)?.let { show(app, it) }
        // Already looking after it.
        if (fromAfar && TodayService.running) return
        val service = Intent(app, TodayService::class.java)
        try {
            if (fromAfar) ContextCompat.startForegroundService(app, service) else app.startService(service)
        } catch (e: RuntimeException) {
            // Not allowed just now. The notification is up, and the quarter-hourly job looks after it until the app is opened.
        }
    }

    fun end(context: Context) {
        last = null
        said = null
        context.stopService(Intent(context, TodayService::class.java))
        NotificationManagerCompat.from(context).cancel(ID)
    }

    /** Shows [now], if it is wanted. Nothing is drawn when that is what it already says. */
    suspend fun show(app: AshstrideApp, now: SkyNow) = drawing.withLock {
        if (!wanted(app)) return@withLock
        val c = NotifyPrefs(app).note()
        val facts = noteFacts(now, c, WalkPace.perMinute(app.db.bucketDao().getAll().map { StepSample(it.startMs, it.steps) }))
        val day = NotePictures.day(app)
        val f = now.facts
        val says = listOf(f.steps, f.goal, f.flame, facts.extra, facts.week.map { it.letter to it.fraction }, c, day)
        if (says == said && NotificationManagerCompat.from(app).activeNotifications.any { it.id == ID }) return@withLock
        val goal = when {
            !c.goal -> null
            f.goal > 0 && f.steps >= f.goal -> "goal met"
            else -> "of ${Fmt.n(f.goal)}"
        }
        val note = build(
            app, "${Fmt.n(f.steps)} steps", listOfNotNull(goal, facts.extra).joinToString(" · "), c, f.flame.star, day,
            small = NotePictures.of(app, large = false, facts, c, day),
            large = if (c.size == NoteSize.SMALL) null else NotePictures.of(app, large = true, facts, c, day),
        )
        // It may have been switched off while the pictures were drawn.
        if (!wanted(app)) return@withLock
        last = note
        said = says
        try {
            NotificationManagerCompat.from(app).notify(ID, note)
        } catch (e: SecurityException) {
            // The permission was taken away this very moment.
        }
    }

    /** What the service begins with: the notification as it was, or a plain one until the steps are read. */
    fun first(context: Context): Notification = last ?: build(context, context.getString(R.string.app_name), "Your steps of today", NoteChoice(), 0, false, null, null)

    private fun build(context: Context, title: String, line: String, c: NoteChoice, star: Int, day: Boolean, small: NotePictures?, large: NotePictures?): Notification {
        context.getSystemService(NotificationManager::class.java)?.createNotificationChannel(
            NotificationChannel(CHANNEL, "Today's steps", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Always there, without a sound: your steps, your goal and your star."
                setShowBadge(false)
            },
        )
        val open = PendingIntent.getActivity(
            context, ID, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val swiped = PendingIntent.getBroadcast(context, ID, Intent(context, TodayReceiver::class.java).setAction(TodayReceiver.SWIPED), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val b = NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_astride)
            .setContentTitle(title)
            .setContentText(line)
            .setContentIntent(open)
            .setDeleteIntent(swiped)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .setColor(0xFFC79BFF.toInt())
        fun face(layout: Int, p: NotePictures) = RemoteViews(context.packageName, layout).apply {
            if (p.art == null) setViewVisibility(R.id.note_art, View.GONE) else setImageViewBitmap(R.id.note_art, p.art)
            setImageViewBitmap(R.id.note_ink, p.ink)
            setContentDescription(R.id.note_ink, if (line.isEmpty()) title else "$title, $line")
            // The phone changes the words along with its own when it goes from light to dark; older ones wait for the next steps.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) setColorInt(R.id.note_ink, "setColorFilter", NotePictures.ink(c, star, day = true).toArgb(), NotePictures.ink(c, star, day = false).toArgb())
            else setInt(R.id.note_ink, "setColorFilter", NotePictures.ink(c, star, day).toArgb())
        }
        if (small != null) b.setStyle(NotificationCompat.DecoratedCustomViewStyle()).setCustomContentView(face(R.layout.note_face, small))
        if (large != null) b.setCustomBigContentView(face(R.layout.note_face_large, large))
        // No app can force a notification open. A coloured one of a running service stands at the very top, and the phone opens that one.
        if (large != null && c.size == NoteSize.LARGE) b.setColorized(true).setColor(if (day) 0xFFEDE9F7.toInt() else 0xFF17112A.toInt())
        return b.build()
    }

    /** One picture at a time: the job, the service and the app may all have news at once. */
    private val drawing = Mutex()
}
