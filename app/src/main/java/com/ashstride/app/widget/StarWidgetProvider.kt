package com.ashstride.app.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.graphics.Bitmap
import android.widget.RemoteViews
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.ashstride.app.R
import com.ashstride.app.domain.FlameInfo
import com.ashstride.app.ui.components.Glow
import com.ashstride.app.ui.components.STAR_NAMES
import com.ashstride.app.ui.components.ShaderPaint
import com.ashstride.app.ui.components.StarShaders
import com.ashstride.app.ui.components.chipPicture
import com.ashstride.app.ui.components.drawComet
import com.ashstride.app.ui.components.drawShaderStar
import com.ashstride.app.ui.components.drawStar
import com.ashstride.app.ui.components.starPalette
import kotlin.random.Random

/**
 * Only your star, on nothing but the wallpaper. Every few seconds something happens to it: it stirs, a wave of light leaves it, or a comet
 * passes. The home screen itself moves the pictures, so nothing of the app runs for it, and nothing moves while the screen is off.
 */
class StarWidgetProvider : SkyWidget() {
    override fun views(context: Context, mgr: AppWidgetManager, id: Int, now: SkyNow): RemoteViews {
        val f = now.facts.flame
        val at = WidgetSize.of(context, mgr, id)
        // The star is as large as fits; more pixels than this cannot be told apart, and the comet and the wave need no more either.
        val px = minOf(at.w, at.h, 460)
        val still = SkyNow.still(context)
        val stars = (if (still) listOf(7f) else List(POSES) { 3f + 2.7f * it + Random.nextFloat() * 2f }).map { star(f, px, it) }
        val name = "Your star, ${STAR_NAMES[f.star]}"
        if (still) return RemoteViews(context.packageName, R.layout.widget_star_still).apply {
            setImageViewBitmap(R.id.star_part, stars[0])
            setContentDescription(R.id.widget_root, name)
        }
        val light = starPalette(f.star).light
        val wave = picture(px, px, 1f) { drawWave(light) }
        val left = picture(px, px, 1f) { drawComet(Offset(size.width * 0.26f, size.height * 0.36f), Offset(size.width * 0.74f, size.height * 0.66f), 1f, 0.9f, 0.5f) }
        val right = picture(px, px, 1f) { drawComet(Offset(size.width * 0.74f, size.height * 0.36f), Offset(size.width * 0.26f, size.height * 0.66f), 1f, 0.9f, 0.5f) }
        return RemoteViews(context.packageName, R.layout.widget_star).apply {
            setContentDescription(R.id.widget_root, name)
            fill(context, R.id.star_body, stars)
            fill(context, R.id.star_pulse, moments(wave, 3, 7))
            fill(context, R.id.star_comet_left, moments(left, 2, 6))
            fill(context, R.id.star_comet_right, moments(right, 2, 7))
        }
    }

    /** [times] moments with [what] scattered over [all] beats, the first of which is always empty. */
    private fun moments(what: Bitmap, times: Int, all: Int): List<Bitmap?> = listOf<Bitmap?>(null) + List(all - 1) { if (it < times) what else null }.shuffled()

    private fun RemoteViews.fill(context: Context, flipper: Int, pictures: List<Bitmap?>) {
        removeAllViews(flipper)
        for (p in pictures) addView(flipper, RemoteViews(context.packageName, R.layout.widget_star_part).apply { if (p != null) setImageViewBitmap(R.id.star_part, p) })
    }

    private fun star(f: FlameInfo, px: Int, seconds: Float): Bitmap =
        ShaderPaint.compile(StarShaders.star(f.star))?.let { s -> chipPicture(px, px) { drawShaderStar(s, f, seconds) } }?.asAndroidBitmap()
            ?: picture(px, px, px / 200f) { drawStar(f, 0.5f, seconds % 1f, 0.8f, 0.3f, 0.2f, true) }

    private fun DrawScope.drawWave(light: Color) {
        val r = size.minDimension * 0.44f
        drawCircle(Glow.radial(0f to Color.Transparent, 0.72f to light.copy(alpha = 0.04f), 0.96f to light.copy(alpha = 0.34f), 1f to Color.Transparent, center = center, radius = r), r)
        drawCircle(light.copy(alpha = 0.55f), r * 0.955f, style = Stroke(size.minDimension * 0.006f))
    }

    private companion object {
        const val POSES = 5
    }
}
