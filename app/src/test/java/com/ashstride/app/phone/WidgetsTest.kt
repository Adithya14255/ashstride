package com.ashstride.app.phone

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.os.Bundle
import android.provider.Settings
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.ViewFlipper
import androidx.test.core.app.ApplicationProvider
import com.ashstride.app.R
import com.ashstride.app.widget.AshWidgetProvider
import com.ashstride.app.widget.HeatWidgetProvider
import com.ashstride.app.widget.SkyNow
import com.ashstride.app.widget.SkyWidget
import com.ashstride.app.widget.StarWidgetProvider
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Puts every widget on a home screen, as the launcher would, in the sizes people give them. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = TestApp::class, sdk = [34], qualifiers = "w364dp-h800dp-560dpi")
class WidgetsTest {
    private val app: TestApp = ApplicationProvider.getApplicationContext()
    private val mgr = AppWidgetManager.getInstance(app)
    private val sizes = listOf(57 to 100, 130 to 110, 276 to 110, 276 to 220, 364 to 500)

    @Before fun history() = app.seedFarAlong()

    /** The widget as the home screen builds it from what the app sends. */
    private fun placed(widget: SkyWidget, w: Int, h: Int, id: Int = 7): ViewGroup {
        mgr.updateAppWidgetOptions(id, Bundle().apply {
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, w)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, h)
        })
        val now = runBlocking { SkyNow.read(app) }!!
        val host = FrameLayout(app)
        host.addView(widget.views(app, mgr, id, now).apply(app, host))
        return host
    }

    private fun pixels(v: android.view.View): Long = when (v) {
        is ImageView -> (v.drawable as? android.graphics.drawable.BitmapDrawable)?.bitmap?.let { it.width.toLong() * it.height } ?: 0L
        is ViewGroup -> (0 until v.childCount).sumOf { pixels(v.getChildAt(it)) }
        else -> 0L
    }

    // On Android 10, which draws the stars without the graphics chip. A computer takes minutes for the other way.
    @Test @Config(sdk = [29]) fun `every widget can be built in every size and stays within what a home screen takes`() {
        val screen = 364L * 800 * 35 * 35 / 100 // the pixels of the screen at 560 dpi
        for (widget in listOf<SkyWidget>(AshWidgetProvider(), StarWidgetProvider(), HeatWidgetProvider())) for ((w, h) in sizes) {
            val p = pixels(placed(widget, w, h))
            assertTrue("$widget $w x $h is empty", p > 0)
            assertTrue("$widget $w x $h holds $p pixels", p * 4 < screen * 6)
        }
    }

    @Test fun `the star widget moves by itself, and stands still with animations off`() {
        val body = placed(StarWidgetProvider(), 57, 57).findViewById<ViewFlipper>(R.id.star_body)
        assertTrue(body.childCount > 1 && body.isAutoStart)
        Settings.Global.putFloat(app.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 0f)
        val still = placed(StarWidgetProvider(), 57, 57)
        assertEquals(null, still.findViewById<ViewFlipper>(R.id.star_body))
        assertTrue(pixels(still) > 0)
    }

    @Test fun `each heat map keeps its own number of days until it is removed`() {
        assertEquals(90, HeatWidgetProvider.span(app, 3))
        HeatWidgetProvider.setSpan(app, 3, 365)
        HeatWidgetProvider.setSpan(app, 4, 14)
        assertEquals(365, HeatWidgetProvider.span(app, 3))
        HeatWidgetProvider().onDeleted(app, intArrayOf(3))
        assertEquals(90, HeatWidgetProvider.span(app, 3))
        assertEquals(14, HeatWidgetProvider.span(app, 4))
    }

    @Test fun `all three are offered by the phone`() {
        for (c in listOf<Class<out AppWidgetProvider>>(AshWidgetProvider::class.java, StarWidgetProvider::class.java, HeatWidgetProvider::class.java)) {
            val info = app.packageManager.getReceiverInfo(ComponentName(app, c), android.content.pm.PackageManager.GET_META_DATA)
            val xml = info.metaData.getInt(AppWidgetManager.META_DATA_APPWIDGET_PROVIDER)
            app.resources.getXml(xml).close()
            assertTrue(info.loadLabel(app.packageManager).isNotBlank())
        }
    }
}
