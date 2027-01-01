package com.ashstride.app.phone

import android.app.Service
import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.core.app.ApplicationProvider
import com.ashstride.app.Again
import com.ashstride.app.AgainActivity
import com.ashstride.app.MainActivity
import com.ashstride.app.domain.FlameEngine
import com.ashstride.app.ui.widget.Ripple
import com.ashstride.app.ui.widget.WallpaperLife
import com.ashstride.app.ui.widget.WidgetFacts
import com.ashstride.app.ui.widget.drawWallpaper
import com.ashstride.app.wallpaper.StarWallpaper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The live wallpaper is alive, and the app that something went wrong in opens again. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = TestApp::class, sdk = [34])
class WallpaperTest {
    private val app: TestApp = ApplicationProvider.getApplicationContext()
    private fun facts(star: Int, steps: Int = 7_400) = WidgetFacts(steps, 10_000, 252, FlameEngine.info(400, false, star, false, 400, 400))

    private fun picture(star: Int, seconds: Float, w: Int = 182, h: Int = 400, filled: Float = 0.74f, shift: Float = 0f, ripples: List<Ripple> = emptyList(), shower: Boolean = false): Bitmap =
        ImageBitmap(w, h).also { CanvasDrawScope().draw(Density(0.5f), LayoutDirection.Ltr, Canvas(it), Size(w.toFloat(), h.toFloat())) { drawWallpaper(facts(star), null, null, seconds, filled, 0.57f, shift, ripples, shower) } }.asAndroidBitmap()

    /** The share of the screen that looks different. */
    private fun changed(a: Bitmap, b: Bitmap): Int {
        var n = 0
        for (x in 0 until a.width) for (y in 0 until a.height) {
            val p = a.getPixel(x, y); val q = b.getPixel(x, y)
            if (kotlin.math.abs((p shr 8 and 255) - (q shr 8 and 255)) > 8) n++
        }
        return n
    }

    @Test fun `it moves without being touched`() {
        val life = WallpaperLife()
        life.wake(true)
        repeat(600) { life.step(1f / 60f, 0.74f) }
        assertFalse("after ten seconds the hurry is over", life.busy)
        assertEquals(0.74f, life.filled, 0f)
        val a = life.seconds
        repeat(60) { life.step(1f / 30f, 0.74f) }
        assertEquals("two seconds go on being two seconds", a + 2f, life.seconds, 0.05f)
        for (star in listOf(3, 13)) assertTrue("star $star stands still", changed(picture(star, a), picture(star, life.seconds)) > 60)
    }

    @Test fun `a touch, the screen coming on and the next home screen show at once`() {
        val life = WallpaperLife()
        repeat(200) { life.step(0.05f, 0.5f) }
        life.touch(50f, 90f)
        assertTrue(life.busy)
        life.step(0.016f, 0.5f)
        assertEquals(1, life.ripples.size)
        repeat(300) { life.step(0.016f, 0.5f, aside = 1f) }
        assertTrue(life.ripples.isEmpty())
        assertEquals(1f, life.shift, 0f)
        life.wake(afresh = true)
        assertEquals("the ring fills from the start", 0f, life.filled, 0f)
        repeat(20) { life.touch(1f, 1f) }
        assertEquals(3, life.ripples.size)
        assertTrue(changed(picture(13, 9f), picture(13, 9f, ripples = listOf(Ripple(90f, 200f, 0.3f)))) > 300)
        assertTrue(changed(picture(13, 9f), picture(13, 9f, shift = 1f)) > 60)
    }

    @Test fun `no moment of it can take the phone's home screen down`() {
        val life = WallpaperLife()
        for (dt in listOf(0f, -3f, Float.NaN, Float.POSITIVE_INFINITY, 900f)) { life.step(dt, 0.3f, Float.MAX_VALUE); assertTrue(life.seconds.isFinite() && life.filled.isFinite() && life.shift in -1f..1f) }
        for (star in 0 until FlameEngine.STAR_COUNT) for (t in listOf(0f, 7f, 2_000.3f)) for (filled in listOf(0f, 0.5f, 1f, 3.2f))
            picture(star, t, 90, 200, filled, if (star % 2 == 0) -1f else 1f, listOf(Ripple(0f, 0f, 0f), Ripple(500f, -3f, 1.3f)), shower = star % 3 == 0)
        // Also turned on its side, and on a screen that has not got its size yet.
        picture(13, 5f, 400, 182); picture(13, 5f, 1, 1)
    }

    @Test fun `the phone finds it and can start it`() {
        val found = app.packageManager.queryIntentServices(Intent("android.service.wallpaper.WallpaperService").setPackage(app.packageName), 0)
        assertEquals(StarWallpaper::class.java.name, found.single().serviceInfo.name)
        val service: Service = Robolectric.buildService(StarWallpaper::class.java).create().get()
        assertNotNull((service as StarWallpaper).onCreateEngine())
    }

    @Test fun `when something went wrong the app opens again, but does not go round in circles`() {
        val now = 1_800_000_000_000L
        assertTrue(Again.open(app, now))
        assertEquals(AgainActivity::class.java.name, shadowOf(app).nextStartedActivity.component!!.className)
        assertFalse("again within a minute", Again.open(app, now + 30_000))
        assertTrue(Again.open(app, now + 61_000))
        val door = Robolectric.buildActivity(AgainActivity::class.java).create().get()
        val next = shadowOf(door).nextStartedActivity
        assertEquals(MainActivity::class.java.name, next.component!!.className)
        assertTrue(next.flags and Intent.FLAG_ACTIVITY_CLEAR_TASK != 0 && door.isFinishing)
        assertEquals("${app.packageName}:again", app.packageManager.getActivityInfo(android.content.ComponentName(app, AgainActivity::class.java), 0).processName)
    }
}
