package com.ashstride.app.phone

import android.graphics.Bitmap
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.ashstride.app.domain.FlameEngine
import com.ashstride.app.ui.components.starPreviewInfo
import com.ashstride.app.ui.widget.WidgetFacts
import com.ashstride.app.ui.widget.drawWidgetStarPlain
import java.util.Collections
import kotlin.concurrent.thread
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Widgets and notifications are painted in the background while a page draws the same star. The stars once shared their paths between
 * threads, which could close the app or spoil the picture.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = TestApp::class, sdk = [29])
class StarThreadsTest {
    private fun paint(star: Int): Bitmap = ImageBitmap(90, 90).also {
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(it), Size(90f, 90f)) { drawWidgetStarPlain(WidgetFacts(1, 1, 400, starPreviewInfo(star))) }
    }.asAndroidBitmap()

    @Test fun `stars can be drawn on several threads at once`() {
        val alone = (0 until FlameEngine.STAR_COUNT).map { paint(it) }
        val wrong = Collections.synchronizedSet(HashSet<Int>())
        val failed = Collections.synchronizedList(ArrayList<Throwable>())
        List(4) { n ->
            thread {
                try {
                    for (round in 0 until 40) for (star in alone.indices) if (!paint(star).sameAs(alone[star])) wrong += star
                } catch (e: Throwable) { failed += e }
            }.apply { name = "painter $n" }
        }.forEach { it.join() }
        assertTrue(failed.toString(), failed.isEmpty())
        assertEquals(emptySet<Int>(), wrong)
    }
}
