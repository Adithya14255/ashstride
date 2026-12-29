package com.ashstride.app.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.graphics.Bitmap
import android.widget.RemoteViews
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.ashstride.app.R
import com.ashstride.app.ui.Fmt
import com.ashstride.app.ui.components.RingShaders
import com.ashstride.app.ui.components.ShaderPaint
import com.ashstride.app.ui.components.StarShaders
import com.ashstride.app.ui.components.chipPicture
import com.ashstride.app.ui.theme.AppFonts
import com.ashstride.app.ui.theme.Sky
import com.ashstride.app.ui.widget.WidgetFacts
import com.ashstride.app.ui.widget.WidgetPlan
import com.ashstride.app.ui.widget.drawWidgetFace
import com.ashstride.app.ui.widget.drawWidgetStar
import com.ashstride.app.ui.widget.drawWidgetStarPlain
import kotlin.math.roundToInt

/**
 * Home-screen widget: the star of your streak with the ring of today's steps round it, as on the Home page, and the figures.
 * Built on plain RemoteViews, which can show neither the star programs nor the fonts of the app, so the whole face is one picture.
 */
class AshWidgetProvider : SkyWidget() {
    override fun views(context: Context, mgr: AppWidgetManager, id: Int, now: SkyNow): RemoteViews = RemoteViews(context.packageName, R.layout.widget_ash).apply {
        val f = now.facts
        setImageViewBitmap(R.id.widget_art, renderFace(context, WidgetSize.of(context, mgr, id), f))
        setContentDescription(R.id.widget_art, "${Fmt.n(f.steps)} of ${Fmt.n(f.goal)} steps today, ${Fmt.n(f.streak)} day streak")
    }
}

private fun renderFace(context: Context, at: WidgetSize, facts: WidgetFacts, night: Boolean = false): Bitmap {
    val plan = WidgetPlan(at.w.toFloat(), at.h.toFloat(), at.density)
    val art = starOnChip(plan.artW.roundToInt(), plan.artH.roundToInt(), at.density, facts)
    return picture(at.w, at.h, at.density) {
        // Notifications are light on some phones, so there the face brings its own night.
        if (night) drawRoundRect(Brush.verticalGradient(listOf(Sky.Mid, Sky.Zenith)), cornerRadius = CornerRadius(18.dp.toPx()))
        drawWidgetFace(facts, AppFonts.display(context), AppFonts.label(context)) {
            if (art != null) drawImage(art) else drawWidgetStarPlain(facts)
        }
    }
}

private fun starOnChip(w: Int, h: Int, density: Float, facts: WidgetFacts): ImageBitmap? {
    val star = ShaderPaint.compile(StarShaders.star(facts.flame.star)) ?: return null
    val ring = RingShaders.compile() ?: return null
    return chipPicture(w, h, density) { drawWidgetStar(star, ring, facts) }
}

private fun size(context: Context, wDp: Int, hDp: Int) = context.resources.displayMetrics.density.coerceAtMost(3f).let { WidgetSize((wDp * it).roundToInt(), (hDp * it).roundToInt(), it) }

/** The face of the wide widget on a night of its own, [wDp] by [hDp] large. */
internal fun facePicture(context: Context, wDp: Int, hDp: Int, facts: WidgetFacts): Bitmap = renderFace(context, size(context, wDp, hDp), facts, night = true)

/** Only the star with its ring, on a night of its own: on a light notification its glow would be lost. */
internal fun starPicture(context: Context, wDp: Int, hDp: Int, facts: WidgetFacts): Bitmap {
    val at = size(context, wDp, hDp)
    val art = starOnChip(at.w, at.h, at.density, facts)
    return picture(at.w, at.h, at.density) {
        drawRoundRect(Brush.verticalGradient(listOf(Sky.Mid, Sky.Zenith)), cornerRadius = CornerRadius(12.dp.toPx()))
        if (art != null) drawImage(art) else drawWidgetStarPlain(facts)
    }
}

/** A picture of [w] by [h] pixels, drawn without the graphics chip. */
internal fun picture(w: Int, h: Int, density: Float, draw: DrawScope.() -> Unit): Bitmap =
    ImageBitmap(w, h).also { CanvasDrawScope().draw(Density(density), LayoutDirection.Ltr, Canvas(it), Size(w.toFloat(), h.toFloat()), draw) }.asAndroidBitmap()
