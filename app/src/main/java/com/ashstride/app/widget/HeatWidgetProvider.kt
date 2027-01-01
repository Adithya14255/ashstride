package com.ashstride.app.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.widget.RemoteViews
import com.ashstride.app.R
import com.ashstride.app.ui.theme.AppFonts
import com.ashstride.app.ui.widget.HeatFacts
import com.ashstride.app.ui.widget.drawHeatFace

/** A heat map of your days: how many of them is chosen when the widget is placed, and can be changed later. */
class HeatWidgetProvider : SkyWidget() {
    override fun views(context: Context, mgr: AppWidgetManager, id: Int, now: SkyNow): RemoteViews {
        val f = HeatFacts(now.ledger.associateBy { it.date }, now.today, span(context, id), now.facts.flame.star)
        val at = WidgetSize.of(context, mgr, id)
        return RemoteViews(context.packageName, R.layout.widget_ash).apply {
            setImageViewBitmap(R.id.widget_art, picture(at.w, at.h, at.density) { drawHeatFace(f, AppFonts.label(context)) })
            setContentDescription(R.id.widget_art, "${f.title}: ${f.met} goals met")
        }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        store(context).edit().apply { for (id in appWidgetIds) remove(id.toString()) }.apply()
    }

    companion object {
        private fun store(context: Context) = context.getSharedPreferences("heat_widgets", Context.MODE_PRIVATE)

        fun span(context: Context, id: Int): Int = store(context).getInt(id.toString(), HeatFacts.USUAL)

        fun setSpan(context: Context, id: Int, days: Int) = store(context).edit().putInt(id.toString(), days).apply()
    }
}
