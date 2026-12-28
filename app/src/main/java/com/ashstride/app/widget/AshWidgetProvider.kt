package com.ashstride.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import android.widget.RemoteViews
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.ashstride.app.AshstrideApp
import com.ashstride.app.MainActivity
import com.ashstride.app.R
import com.ashstride.app.domain.Progress
import com.ashstride.app.domain.toLedger
import com.ashstride.app.sync.SyncPrefs
import com.ashstride.app.ui.Fmt
import com.ashstride.app.ui.components.RingShaders
import com.ashstride.app.ui.components.ShaderPaint
import com.ashstride.app.ui.components.StarShaders
import com.ashstride.app.ui.components.chipPicture
import com.ashstride.app.ui.theme.AppFonts
import com.ashstride.app.ui.widget.WidgetFacts
import com.ashstride.app.ui.widget.WidgetPlan
import com.ashstride.app.ui.widget.drawWidgetFace
import com.ashstride.app.ui.widget.drawWidgetStar
import com.ashstride.app.ui.widget.drawWidgetStarPlain
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.roundToInt

/**
 * Home-screen widget: the star of your streak with the ring of today's steps round it, as on the Home page, and the figures.
 * Built on plain RemoteViews, which can show neither the star programs nor the fonts of the app, so the whole face is one picture.
 */
class AshWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                update(context, appWidgetManager, appWidgetIds)
            } catch (e: Exception) {
                // Leave the previous picture in place.
            } finally {
                pending.finish()
            }
        }
    }

    /** Resized on the home screen: the picture is made for one size, so it is drawn again. */
    override fun onAppWidgetOptionsChanged(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle) =
        onUpdate(context, appWidgetManager, intArrayOf(appWidgetId))

    companion object {
        /** Redraws every placed widget. Call after steps change. */
        suspend fun refresh(context: Context) {
            val mgr = AppWidgetManager.getInstance(context)
            val ids = mgr.getAppWidgetIds(ComponentName(context, AshWidgetProvider::class.java))
            if (ids.isEmpty()) return
            update(context, mgr, ids)
        }

        private suspend fun update(context: Context, mgr: AppWidgetManager, ids: IntArray) {
            val app = context.applicationContext as AshstrideApp
            val ledger = app.db.dayDao().getAll().toLedger()
            if (ledger.isEmpty()) return
            val today = LocalDate.now()
            val snap = Progress.compute(ledger, today, 0L)
            val row = ledger.firstOrNull { it.date == today }
            val steps = row?.steps ?: 0
            val goal = row?.goal ?: SyncPrefs(app).goal()
            val uiPrefs = com.ashstride.app.data.UiPrefs(app)
            val pick = uiPrefs.indicator()
            val pure = uiPrefs.indicatorPure()
            val shown = com.ashstride.app.domain.FlameEngine.withChoice(
                snap.flame, pick, pure, snap.streak.pure, snap.streak.bestPure, snap.streak.runHasMend,
            )
            val facts = WidgetFacts(steps, goal, snap.streak.total, shown)
            val open = PendingIntent.getActivity(
                context, 0, Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )
            for (id in ids) {
                val rv = RemoteViews(context.packageName, R.layout.widget_ash)
                rv.setImageViewBitmap(R.id.widget_art, renderFace(context, mgr.getAppWidgetOptions(id), facts))
                rv.setContentDescription(R.id.widget_art, "${Fmt.n(steps)} of ${Fmt.n(goal)} steps today, ${Fmt.n(snap.streak.total)} day streak")
                rv.setOnClickPendingIntent(R.id.widget_root, open)
                mgr.updateAppWidget(id, rv)
            }
        }

        /** The longest side of the picture. A widget may not hold much more than the screen does. */
        private const val MAX_PX = 1100f

        /** Draws the widget for the size it has on the home screen when the phone is held upright. */
        private fun renderFace(context: Context, options: Bundle, facts: WidgetFacts): Bitmap {
            val wDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 0).let { if (it <= 0) 160 else it }.toFloat()
            val hDp = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 0).let { if (it <= 0) 160 else it }.toFloat()
            val density = minOf(context.resources.displayMetrics.density, MAX_PX / maxOf(wDp, hDp))
            val w = (wDp * density).roundToInt()
            val h = (hDp * density).roundToInt()
            val plan = WidgetPlan(w.toFloat(), h.toFloat(), density)
            val star = ShaderPaint.compile(StarShaders.star(facts.flame.star))
            val ring = RingShaders.compile()
            val art = if (star == null || ring == null) null else {
                chipPicture(plan.artW.roundToInt(), plan.artH.roundToInt(), density) { drawWidgetStar(star, ring, facts) }
            }
            val image = ImageBitmap(w, h)
            CanvasDrawScope().draw(Density(density), LayoutDirection.Ltr, Canvas(image), Size(w.toFloat(), h.toFloat())) {
                drawWidgetFace(facts, AppFonts.display(context), AppFonts.label(context)) {
                    if (art != null) drawImage(art) else drawWidgetStarPlain(facts)
                }
            }
            return image.asAndroidBitmap()
        }
    }
}
