package com.ashstride.app.wallpaper

import android.app.WallpaperColors
import android.os.PowerManager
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
import com.ashstride.app.AshstrideApp
import com.ashstride.app.data.SkyBook
import com.ashstride.app.data.UiPrefs
import com.ashstride.app.data.WallpaperPlace
import com.ashstride.app.data.toMeteorLog
import com.ashstride.app.domain.MeteorLog
import com.ashstride.app.ui.components.RingShaders
import com.ashstride.app.ui.components.ShaderPaint
import com.ashstride.app.ui.components.StarShaders
import com.ashstride.app.ui.components.starPalette
import com.ashstride.app.ui.theme.Sky
import com.ashstride.app.ui.widget.WallpaperLife
import com.ashstride.app.ui.widget.WidgetFacts
import com.ashstride.app.ui.widget.drawWallpaper
import com.ashstride.app.widget.SkyNow
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The live wallpaper: your star behind your apps, always in motion for as long as it can be seen, with a ring that fills as you walk (see
 * [WallpaperLife]). Behind another app or with the screen off nothing is drawn at all. While the phone saves power it moves only when it
 * is touched or the screen comes on.
 */
class StarWallpaper : WallpaperService() {
    override fun onCreateEngine(): Engine = StarEngine()

    internal inner class StarEngine : Engine(), Choreographer.FrameCallback {
        private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main + (application as AshstrideApp).calm)
        private val life = WallpaperLife()
        private var facts: WidgetFacts? = null
        private var star: ShaderPaint? = null
        private var ring: RingShaders? = null
        private var shower = false
        private var ready = false
        private var visible = false
        private var place = WallpaperPlace.USUAL
        private var aside = 0f

        private var hiddenAt = 0L
        private var last = 0L
        private var restful = false
        private var askedAt = 0L

        /** How long drawing takes, in milliseconds, evened out over some frames. */
        private var cost = 0f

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
            pause()
            scope.cancel()
            super.onDestroy()
        }

        private suspend fun read() {
            try {
                withContext(Dispatchers.IO) { SkyNow.read(applicationContext) }?.let { take(it.facts) }
                shower = withContext(Dispatchers.IO) {
                    (applicationContext as AshstrideApp).db.xpDao().getByTypes(MeteorLog.TYPES).toMeteorLog()
                        .showers(LocalDate.now(), ZoneId.systemDefault()).any { it.isOn(System.currentTimeMillis()) }
                }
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
                notifyColorsChanged()
            }
            if (visible) go() else draw()
        }

        override fun onVisibilityChanged(visible: Boolean) {
            this.visible = visible
            if (!visible) { hiddenAt = SystemClock.elapsedRealtime(); pause(); return }
            life.wake(afresh = SystemClock.elapsedRealtime() - hiddenAt > 4_000L)
            askedAt = 0L
            go()
            scope.launch { read() }
        }

        override fun onSurfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
            super.onSurfaceChanged(holder, format, width, height)
            ready = true
            if (visible) go() else draw()
        }

        override fun onSurfaceDestroyed(holder: SurfaceHolder) {
            ready = false
            pause()
            super.onSurfaceDestroyed(holder)
        }

        override fun onSurfaceRedrawNeeded(holder: SurfaceHolder) = draw()

        override fun onOffsetsChanged(xOffset: Float, yOffset: Float, xOffsetStep: Float, yOffsetStep: Float, xPixelOffset: Int, yPixelOffset: Int) {
            // Home screens that do not tell where they stand always say the same, and then nothing moves aside.
            aside = if (xOffsetStep > 0f && xOffsetStep < 1f && xOffset.isFinite()) (xOffset - 0.5f) * 2f else 0f
            if (visible) go()
        }

        override fun onTouchEvent(event: MotionEvent) {
            if (event.action == MotionEvent.ACTION_DOWN) { life.touch(event.x, event.y); if (visible) go() }
        }

        private fun pause() {
            Choreographer.getInstance().removeFrameCallback(this)
            last = 0L
        }

        private fun go() {
            if (SkyNow.still(applicationContext)) { life.settle(facts?.fraction ?: 0f); draw(); return }
            Choreographer.getInstance().run { removeFrameCallback(this@StarEngine); postFrameCallback(this@StarEngine) }
        }

        override fun doFrame(frameTimeNanos: Long) {
            if (!visible || !ready) { last = 0L; return }
            life.step(if (last == 0L) 0f else (frameTimeNanos - last) / 1e9f, facts?.fraction ?: 0f, aside)
            last = frameTimeNanos
            val from = System.nanoTime()
            draw()
            cost += ((System.nanoTime() - from) / 1e6f - cost) * 0.1f
            val now = SystemClock.elapsedRealtime()
            if (now - askedAt > 5_000L) { askedAt = now; restful = getSystemService(PowerManager::class.java)?.isPowerSaveMode == true }
            val next = Choreographer.getInstance()
            when {
                life.busy -> next.postFrameCallback(this)
                restful -> last = 0L
                // Slow things look the same at thirty pictures a second, and cost half as much. A slower phone gets fewer.
                else -> next.postFrameCallbackDelayed(this, if (cost > 22f) 60L else 26L)
            }
        }

        private fun draw() {
            val f = facts ?: return
            if (!ready) return
            // Only the graphics chip can run the star programs.
            val canvas = try { surfaceHolder.lockHardwareCanvas() } catch (e: RuntimeException) { null } ?: return
            try {
                if (!visible) life.settle(f.fraction)
                CanvasDrawScope().draw(Density(resources.displayMetrics.density), LayoutDirection.Ltr, Canvas(canvas), Size(canvas.width.toFloat(), canvas.height.toFloat())) {
                    drawWallpaper(f, star, ring, life.seconds, life.filled, place, life.shift, life.ripples, shower)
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
        private var open = 0
        private val news = MutableStateFlow<WidgetFacts?>(null)

        /** The wallpaper is on the screen, or being looked at before it is chosen. */
        val on: Boolean get() = open > 0

        /** New steps or another star. */
        fun show(facts: WidgetFacts) { if (on) news.value = facts }
    }
}
