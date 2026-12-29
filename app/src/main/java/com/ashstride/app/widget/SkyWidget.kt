package com.ashstride.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.widget.RemoteViews
import com.ashstride.app.AshstrideApp
import com.ashstride.app.MainActivity
import com.ashstride.app.R
import com.ashstride.app.data.UiPrefs
import com.ashstride.app.domain.FlameEngine
import com.ashstride.app.domain.LedgerDay
import com.ashstride.app.domain.Progress
import com.ashstride.app.domain.toLedger
import com.ashstride.app.sync.SyncPrefs
import com.ashstride.app.ui.widget.WidgetFacts
import com.ashstride.app.notify.TodayNote
import com.ashstride.app.wallpaper.StarWallpaper
import java.time.LocalDate
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** What everything outside the app shows: the star you chose, today's steps and all the days. */
class SkyNow(val facts: WidgetFacts, val ledger: List<LedgerDay>, val today: LocalDate) {
    companion object {
        /** Reads it from the phone, or null while no day is stored yet. */
        suspend fun read(context: Context): SkyNow? {
            val app = context.applicationContext as AshstrideApp
            val ledger = app.db.dayDao().getAll().toLedger()
            if (ledger.isEmpty()) return null
            val today = LocalDate.now()
            val snap = Progress.compute(ledger, today, 0L)
            val row = ledger.firstOrNull { it.date == today }
            val prefs = UiPrefs(app)
            val shown = FlameEngine.withChoice(snap.flame, prefs.indicator(), prefs.indicatorPure(), snap.streak.pure, snap.streak.bestPure, snap.streak.runHasMend)
            return SkyNow(WidgetFacts(row?.steps ?: 0, row?.goal ?: SyncPrefs(app).goal(), snap.streak.total, shown), ledger, today)
        }

        /** True when the person has switched animations off in the system settings. */
        fun still(context: Context): Boolean = try {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        } catch (e: Exception) {
            false
        }
    }
}

/** How large a widget is on the home screen while the phone is held upright, in pixels. */
class WidgetSize(val w: Int, val h: Int, val density: Float) {
    companion object {
        /** The longest side of a picture. A widget may not hold much more than the screen does. */
        private const val MAX_PX = 1100f

        fun of(context: Context, mgr: AppWidgetManager, id: Int, most: Float = MAX_PX): WidgetSize {
            val options = mgr.getAppWidgetOptions(id) ?: Bundle()
            val w = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0).let { if (it <= 0) 160 else it }.toFloat()
            val h = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0).let { if (it <= 0) 160 else it }.toFloat()
            val density = minOf(context.resources.displayMetrics.density, most / maxOf(w, h))
            return WidgetSize((w * density).roundToInt().coerceAtLeast(1), (h * density).roundToInt().coerceAtLeast(1), density)
        }
    }
}

/** What the widgets of Astride have in common: they are drawn from the same facts, open the app when tapped, and never take the process down. */
abstract class SkyWidget : AppWidgetProvider() {
    abstract fun views(context: Context, mgr: AppWidgetManager, id: Int, now: SkyNow): RemoteViews

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                SkyNow.read(context)?.let { draw(context, appWidgetManager, appWidgetIds, it) }
            } catch (e: Exception) {
                // Leave the previous picture in place.
            } finally {
                pending?.finish()
            }
        }
    }

    /** Resized on the home screen: the picture is made for one size, so it is drawn again. */
    override fun onAppWidgetOptionsChanged(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle) =
        onUpdate(context, appWidgetManager, intArrayOf(appWidgetId))

    fun draw(context: Context, mgr: AppWidgetManager, ids: IntArray, now: SkyNow) {
        val open = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        for (id in ids) mgr.updateAppWidget(id, views(context, mgr, id, now).apply { setOnClickPendingIntent(R.id.widget_root, open) })
    }
}

object Widgets {
    /** Redraws every placed widget, the notification of today and the live wallpaper, each if it is on. Call after steps change. */
    suspend fun refresh(context: Context) {
        val mgr = AppWidgetManager.getInstance(context)
        val placed = listOf(AshWidgetProvider(), StarWidgetProvider(), HeatWidgetProvider())
            .map { it to mgr.getAppWidgetIds(ComponentName(context, it::class.java)) }.filter { it.second.isNotEmpty() }
        val noted = TodayNote.wanted(context)
        if (placed.isEmpty() && !StarWallpaper.on && !noted) return
        val now = SkyNow.read(context) ?: return
        StarWallpaper.show(now.facts)
        if (noted) TodayNote.show(context.applicationContext as AshstrideApp, now)
        for ((widget, ids) in placed) widget.draw(context, mgr, ids, now)
    }
}
