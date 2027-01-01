package com.ashstride.app.phone

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import com.ashstride.app.ui.AppRoot
import com.ashstride.app.ui.SubScreen
import com.ashstride.app.ui.Tab
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Moves every page as a finger would and looks at how long the phone needs to lay out and draw one frame of it. */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = TestApp::class, sdk = [34])
class SmoothScrollTest(private val name: String) : FitTest("w364dp-h800dp-560dpi", 1f) {
    companion object {
        @JvmStatic @ParameterizedRobolectricTestRunner.Parameters(name = "{0}")
        fun pages(): List<Array<Any>> = listOf("HOME", "STREAK", "SHRINE", "JOURNEY", "PROFILE", "STATS", "BADGES", "SETTINGS", "TIERS", "CARDS", "HONOR", "GOALS", "VIGILS", "WORLD", "GUIDE", "Calendar", "Year").map { arrayOf<Any>(it) }
    }
    override fun more() = kotlinx.coroutines.runBlocking {
        app.db.xpDao().insert(com.ashstride.app.data.db.XpEvent(epochMs = 1L, type = "WORLD_BORN", amount = 0, ref = java.time.LocalDate.now().minusDays(40).toString()))
        app.db.xpDao().insert(com.ashstride.app.data.db.XpEvent(epochMs = 1L, type = "WORLD_DUST", amount = 0, ref = "gift|3000|${java.time.LocalDate.now()}|The road"))
    }
    @Test fun `every frame is quick`() {
        waitFor("world") { app.model.world.value != null }
        val sub = SubScreen.entries.firstOrNull { it.name == name } ?: SubScreen.NONE
        val tab = Tab.entries.firstOrNull { it.name == name } ?: if (name in listOf("Calendar", "Year")) Tab.STREAK else Tab.PROFILE
        show { AppRoot(app, tab, sub, quiet = true) }
        if (name in listOf("Calendar", "Year")) tap(name)
        val view = android.view.inspector.WindowInspector.getGlobalWindowViews().maxByOrNull { it.width * it.height }!!
        val node = android.graphics.RenderNode("cost").apply { setPosition(0, 0, view.width, view.height) }
        fun paint() = rule.runOnUiThread { val c = node.beginRecording(view.width, view.height); view.draw(c); node.endRecording() }
        repeat(5) { paint(); rule.mainClock.advanceTimeByFrame() }
        fun page() = nodes().filter { (it.config.getOrNull(SemanticsProperties.VerticalScrollAxisRange)?.maxValue?.invoke() ?: 0f) > 0f }.maxByOrNull { it.size.height }
        fun frame(move: Float): Double {
            val from = System.nanoTime()
            if (move != 0f) rule.runOnUiThread { page()?.let { it.config[SemanticsActions.ScrollBy].action!!(0f, move) } }
            val moved = System.nanoTime()
            rule.mainClock.advanceTimeByFrame()
            paint()
            return (System.nanoTime() - (if (move != 0f) moved else from)) / 1e6
        }
        repeat(60) { frame(70f) }
        repeat(60) { frame(-70f) }
        val moving = List(100) { frame(if (it < 50) 70f else -70f) }.sorted()[50]
        val still = List(60) { frame(0f) }.sorted()[30]
        // A fast screen shows a frame every 8 ms, and the graphics chip needs its part of that. The pages take about one.
        assertTrue("$name takes $moving ms for a frame while it moves", moving < 5)
        assertTrue("$name takes $still ms for a frame while it stands still", still < 5)
    }
}
