package com.ashstride.app.notify

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.ashstride.app.AshstrideApp
import com.ashstride.app.MainActivity
import com.ashstride.app.R
import com.ashstride.app.data.NotifyPrefs
import com.ashstride.app.domain.NotificationRules
import com.ashstride.app.domain.StepSample
import com.ashstride.app.domain.WalkPace
import com.ashstride.app.ui.Fmt
import com.ashstride.app.widget.SkyNow
import com.ashstride.app.widget.facePicture
import com.ashstride.app.widget.starPicture

/**
 * Today's steps in the notifications, for good: silent, not to be cleared with the others, and back at once when it is swiped away.
 * [TodayService] keeps it fresh; where the phone does not let that run, the quarter-hourly job does.
 */
object TodayNote {
    const val CHANNEL = "today_steps"
    const val ID = 1005

    @Volatile private var last: Notification? = null

    /** True while the notification is wanted and allowed. */
    suspend fun wanted(context: Context): Boolean = NotifyPrefs(context).settings().todayEnabled && NotificationEngine.canPost(context)

    /** Puts it up and keeps it fresh from now on. [fromAfar]: the phone has just started or the app was updated, so none of its pages is open. */
    suspend fun begin(app: AshstrideApp, fromAfar: Boolean = false) {
        if (!wanted(app)) return
        SkyNow.read(app)?.let { show(app, it) }
        val service = Intent(app, TodayService::class.java)
        try {
            if (fromAfar) ContextCompat.startForegroundService(app, service) else app.startService(service)
        } catch (e: RuntimeException) {
            // Not allowed just now. The notification is up, and the quarter-hourly job looks after it until the app is opened.
        }
    }

    fun end(context: Context) {
        last = null
        context.stopService(Intent(context, TodayService::class.java))
        NotificationManagerCompat.from(context).cancel(ID)
    }

    /** Draws it anew with [now], if it is wanted. */
    suspend fun show(app: AshstrideApp, now: SkyNow) {
        if (!wanted(app)) return
        val pace = WalkPace.perMinute(app.db.bucketDao().getAll().map { StepSample(it.startMs, it.steps) })
        val f = now.facts
        val line = NotificationRules.todayLine(f.steps, f.goal, WalkPace.minutes(f.goal - f.steps, pace), f.streak)
        val note = build(app, "${Fmt.n(f.steps)} steps", line, starPicture(app, 66, 47, f), facePicture(app, 330, 132, f))
        last = note
        // It may have been switched off while the pictures were drawn.
        if (!wanted(app)) return
        try {
            NotificationManagerCompat.from(app).notify(ID, note)
        } catch (e: SecurityException) {
            // The permission was taken away this very moment.
        }
    }

    /** What the service begins with: the notification as it was, or a plain one until the steps are read. */
    fun first(context: Context): Notification = last ?: build(context, context.getString(R.string.app_name), "Your steps of today", null, null)

    private fun build(context: Context, title: String, line: String, star: Bitmap?, face: Bitmap?): Notification {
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
        if (star != null) b.setStyle(NotificationCompat.DecoratedCustomViewStyle()).setCustomContentView(
            RemoteViews(context.packageName, R.layout.note_today).apply {
                setTextViewText(R.id.note_title, title)
                setTextViewText(R.id.note_line, line)
                setImageViewBitmap(R.id.note_star, star)
            },
        )
        if (face != null) b.setCustomBigContentView(
            RemoteViews(context.packageName, R.layout.note_today_big).apply {
                setTextViewText(R.id.note_line, line)
                setImageViewBitmap(R.id.note_face, face)
                setContentDescription(R.id.note_face, title)
            },
        )
        return b.build()
    }
}
