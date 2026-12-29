package com.ashstride.app.notify

import java.time.ZoneId
import java.time.LocalDate
import com.ashstride.app.domain.WalkPace
import com.ashstride.app.domain.StepSample
import com.ashstride.app.domain.MeteorRules
import com.ashstride.app.data.SkyBook
import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.ashstride.app.AshstrideApp
import com.ashstride.app.MainActivity
import com.ashstride.app.R
import com.ashstride.app.data.NotifyPrefs
import com.ashstride.app.data.db.BadgeUnlock
import com.ashstride.app.domain.BadgeCatalog
import com.ashstride.app.domain.BadgeEvaluator
import com.ashstride.app.domain.BadgeKey
import com.ashstride.app.domain.BadgeVariant
import com.ashstride.app.domain.ChallengeGenerator
import com.ashstride.app.domain.FeatEngine
import com.ashstride.app.domain.NotificationRules
import com.ashstride.app.domain.Progress
import com.ashstride.app.domain.toLedger
import com.ashstride.app.sync.SyncPrefs
import com.ashstride.app.ui.Fmt
import java.time.LocalDateTime

/**
 * Decides which alerts are due and posts them. Safe to call as often as you like: every alert has an
 * "already sent" marker, and the rules themselves live in the tested [NotificationRules].
 */
object NotificationEngine {
    const val CH_RISK = "streak_risk"
    const val CH_SHRINE = "shrine_open"
    const val CH_MILESTONE = "milestones"
    const val CH_METEOR = "meteor_shower"
    private const val ID_RISK = 1001
    private const val ID_SHRINE = 1002
    private const val ID_MILESTONE = 1003
    private const val ID_METEOR = 1004

    fun ensureChannels(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(
            NotificationChannel(CH_RISK, "Streak at risk", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "An evening nudge when today is still below your goal."
            },
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_SHRINE, "The observatory opens", NotificationManager.IMPORTANCE_DEFAULT).apply {
                description = "Monday: this week's three vigil cards are ready."
            },
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_MILESTONE, "Milestones", NotificationManager.IMPORTANCE_LOW).apply {
                description = "New badges for streaks and lifetime steps."
            },
        )
        nm.createNotificationChannel(
            NotificationChannel(CH_METEOR, "Meteor showers", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Each week: a comet has arrived, and when it falls by itself."
            },
        )
    }

    /** Says once that this week's comet has arrived, and once that a shower came by itself, with the time until which it lasts. */
    suspend fun meteor(app: AshstrideApp) {
        val prefs = NotifyPrefs(app)
        val s = prefs.settings()
        if (!s.meteorsEnabled) return
        val now = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        val log = SkyBook(app.db).meteors()
        val shower = MeteorRules.current(log.showers(LocalDate.now(zone), zone), now)
        ensureChannels(app)
        if (shower == null) {
            val comet = log.comet(now, zone)
            val t = LocalDateTime.now(zone)
            if (comet != null && NotificationRules.shouldAlertComet(s, t.hour * 60 + t.minute, comet, prefs.sentMeteor()) &&
                post(app, CH_METEOR, ID_METEOR, "A comet has arrived", "Start its meteor shower when you have two hours to walk. Until Sunday.")
            ) prefs.setSentMeteor(comet.alert)
            return
        }
        // Whoever started it knows.
        if (shower.ref.startsWith("own:") || prefs.sentMeteor() == shower.ref) return
        val until = android.text.format.DateFormat.getTimeFormat(app).format(java.util.Date(shower.endMs))
        if (post(app, CH_METEOR, ID_METEOR, "Meteor shower!", "Until $until every step is worth ${shower.times} times its XP. Go for a walk.", until = shower.endMs)) prefs.setSentMeteor(shower.ref)
    }

    fun canPost(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return false
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    @SuppressLint("MissingPermission")
    private fun post(context: Context, channel: String, id: Int, title: String, text: String, until: Long? = null): Boolean {
        if (!canPost(context)) return false
        val open = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pending = PendingIntent.getActivity(context, id, open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val n = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_stat_astride)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(pending)
            .setAutoCancel(true)
            .setColor(0xFFC79BFF.toInt())
            .apply { if (until != null) setTimeoutAfter((until - System.currentTimeMillis()).coerceAtLeast(1_000)).setWhen(until).setUsesChronometer(true).setChronometerCountDown(true).setShowWhen(true) }
            .build()
        NotificationManagerCompat.from(context).notify(id, n)
        return true
    }

    suspend fun run(app: AshstrideApp) {
        val db = app.db
        val prefs = NotifyPrefs(app)
        val s = prefs.settings()
        val ledger = db.dayDao().getAll().toLedger()
        if (ledger.isEmpty()) return
        ensureChannels(app)
        meteor(app)
        MeteorAlarm.set(app)

        val now = LocalDateTime.now()
        val today = now.toLocalDate()
        val minute = now.hour * 60 + now.minute
        val goalNow = SyncPrefs(app).goal()
        val snap = Progress.compute(ledger, today, 0L)

        // Milestones. The first run records the existing history silently so it never floods you.
        val awards = BadgeEvaluator.evaluate(ledger)
        val known = db.badgeDao().getAll().filter { !FeatEngine.isFeat(it.badgeId) }.map { BadgeKey(it.badgeId, BadgeVariant.valueOf(it.variant)) }.toSet()
        val stamp = System.currentTimeMillis()
        if (known.isEmpty()) {
            db.badgeDao().insertAll(awards.map { BadgeUnlock(it.badgeId, it.variant.name, stamp, it.date.toString()) })
        } else {
            val fresh = awards.filter { it.key !in known }
            if (fresh.isNotEmpty() && (!s.milestonesEnabled || !NotificationRules.inQuietHours(s, minute))) {
                if (s.milestonesEnabled) {
                    val titles = fresh.map {
                        BadgeCatalog.titleForId(it.badgeId) + if (it.variant == BadgeVariant.MENDED) " (Mended)" else ""
                    }
                    post(app, CH_MILESTONE, ID_MILESTONE, "New badge", NotificationRules.milestoneText(titles))
                }
                db.badgeDao().insertAll(fresh.map { BadgeUnlock(it.badgeId, it.variant.name, stamp, it.date.toString()) })
            }
        }

        // Streak at risk.
        val row = ledger.firstOrNull { it.date == today }
        val steps = row?.steps ?: 0
        val goal = row?.goal ?: goalNow
        val left = (goal - steps).coerceAtLeast(0)
        val walk = WalkPace.minutes(left, WalkPace.perMinute(db.bucketDao().getAll().map { StepSample(it.startMs, it.steps) }))
        if (NotificationRules.shouldAlertAtRisk(s, minute, steps, goal, snap.streak.total, prefs.sentRiskDate(), today, walk)) {
            val text = "${Fmt.n(left)} steps, about ${WalkPace.words(walk)} of walking, and your ${Fmt.n(snap.streak.total)}-day streak goes on."
            if (post(app, CH_RISK, ID_RISK, "Still time for a walk", text)) prefs.setSentRiskDate(today.toString())
        }

        // The shrine opens on Monday, the first day of the week.
        val weekStart = ChallengeGenerator.weekStartFor(today)
        val week = db.challengeDao().get(weekStart.toString())
        if (NotificationRules.shouldAlertShrine(s, minute, today, week?.status, prefs.sentShrineWeek())) {
            if (post(app, CH_SHRINE, ID_SHRINE, "The observatory is open", "Three sealed cards wait. Choose this week's vigil.")) {
                prefs.setSentShrineWeek(weekStart.toString())
            }
        }
    }
}
