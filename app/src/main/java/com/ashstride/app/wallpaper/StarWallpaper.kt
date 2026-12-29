package com.ashstride.app.wallpaper

import android.app.WallpaperColors
import android.os.Build
import android.os.SystemClock
import android.service.wallpaper.WallpaperService
import android.view.Choreographer
import android.view.MotionEvent
import android.view.SurfaceHolder
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.ashstride.app.data.UiPrefs
import com.ashstride.app.data.WallpaperPlace
import com.ashstride.app.ui.components.RingShaders
import com.ashstride.app.ui.components.ShaderPaint
import com.ashstride.app.ui.components.StarShaders
import com.ashstride.app.ui.components.starPalette
import com.ashstride.app.ui.theme.Sky
import com.ashstride.app.ui.widget.WidgetFacts
import com.ashstride.app.ui.widget.drawWallpaper
import com.ashstride.app.widget.SkyNow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The live wallpaper: your star behind your apps, with a ring that fills as you walk. It moves for a moment when the screen comes on or is
 * tapped and then stands still, so it costs next to nothing.
 */
class StarWallpaper : WallpaperService() {
    override fun onCreateEngine(): Engine = StarEngine()

    private inner class StarEngine : Engine(), Choreographer.FrameCallback {
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
        private var facts: WidgetFacts? = null
        private var star: ShaderPaint? = null
        private var ring: RingShaders? = null
        private var ready = false
        private var visible = false
        private var place = WallpaperPlace.USUAL

        /** When the present movement began, and the point in the life of the star where it did. */
        private var since = 0L
        private var from = 7f
        private var shown = 7f
        private var fillFrom = 0f
        private var filled = 0f

        override fun onCreate(holder: SurfaceHolder) {
            super.onCreate(holder)
            setTouchEventsEnabled(true)
            open++
            scope.launch { news.collect { if (it != null) take(it) } }
            scope.launch { UiPrefs(applicationContext).wallpaperPlaceFlow.catch { }.collect { place = it; draw() } }
            scope.launch { read() }
        }

        override fun onDestroy() {
            open--
            Choreographer.getInstance().removeFrameCallback(this)
            scope.cancel()
            super.onDestroy()
        }

        private suspend fun read() {
            try {
                withContext(Dispatchers.IO) { SkyNow.read(applicationContext) }?.let { take(it.facts) }
            } catch (e: Exception) {
                // What is on the screen stays there.
            }
        }

        private fun take(f: WidgetFacts) {
            val before = facts
            facts = f
            if (before?.flame?.star != f.flame.star) {
                star = ShaderPaint.compile(StarShaders.star(f.flame.star))
                if (ring == null) ring = RingShaders.compile()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) notifyColorsChanged()
            }
            if (before == null || before.fraction != f.fraction || before.flame != f.flame) if (visible) stir() else draw()
        }

        override fun onVisibilityChanged(visible: Boolean) {
            this.visible = visible
            if (!visible) { Choreographer.getInstance().removeFrameCallback(this); return }
            stir()
            scope.launch { read() }
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder, format, width, height)
            ready = true
            draw()
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            ready = false
            Choreographer.getInstance().removeFrameCallback(this)
            super.onSurfaceDestroyed(holder)
        }

        override fun onSurfaceRedrawNeeded(holder: SurfaceHolder) = draw()

        override fun onTouchEvent(event: MotionEvent) {
            if (event.action == MotionEvent.ACTION_DOWN) stir()
        }

        /** Sets the star in motion for a moment. */
        private fun stir() {
            from = shown
            fillFrom = filled
            since = SystemClock.uptimeMillis()
            if (SkyNow.still(applicationContext)) { filled = facts?.fraction ?: 0f; draw(); return }
            Choreographer.getInstance().run { removeFrameCallback(this@StarEngine); postFrameCallback(this@StarEngine) }
        }

        override fun doFrame(frameTimeNanos: Long) {
            if (!visible || !ready) return
            val x = ((SystemClock.uptimeMillis() - since) / MOVE_MS.toFloat()).coerceIn(0f, 1f)
            // It sets off at once and comes to rest softly: the way covered is that of something that slows down evenly.
            val way = 1f - (1f - x) * (1f - x)
            shown = from + way * MOVE_MS / 2000f
            val goal = facts?.fraction ?: 0f
            val f = (x / 0.45f).coerceAtMost(1f).let { 1f - (1f - it) * (1f - it) * (1f - it) }
            filled = fillFrom + (goal - fillFrom) * f
            draw()
            if (x < 1f) Choreographer.getInstance().postFrameCallback(this) else if (shown > 600f) shown = 7f
        }

        private fun draw() {
            val f = facts ?: return
            if (!ready) return
            // Only the graphics chip can run the star programs.
            val canvas = try { surfaceHolder.lockHardwareCanvas() } catch (e: RuntimeException) { null } ?: return
            try {
                if (!visible) filled = f.fraction
                CanvasDrawScope().draw(Density(resources.displayMetrics.density), LayoutDirection.Ltr, Canvas(canvas), Size(canvas.width.toFloat(), canvas.height.toFloat())) {
                    drawWallpaper(f, star, ring, shown, filled, place)
                }
            } finally {
                try { surfaceHolder.unlockCanvasAndPost(canvas) } catch (e: RuntimeException) { ready = false }
            }
        }

        override fun onComputeColors(): WallpaperColors {
            val p = starPalette(facts?.flame?.star ?: 0)
            return WallpaperColors(android.graphics.Color.valueOf(Sky.Mid.toArgb()), android.graphics.Color.valueOf(p.base.toArgb()), android.graphics.Color.valueOf(p.light.toArgb()))
        }
    }

    companion object {
        private const val MOVE_MS = 3200L
        private var open = 0
        private val news = MutableStateFlow<WidgetFacts?>(null)

        /** The wallpaper is on the screen, or being looked at before it is chosen. */
        val on: Boolean get() = open > 0

        /** New steps or another star. */
        fun show(facts: WidgetFacts) { if (on) news.value = facts }
    }
}
