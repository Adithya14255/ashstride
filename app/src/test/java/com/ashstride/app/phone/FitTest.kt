package com.ashstride.app.phone

import android.content.Context
import android.view.ViewGroup
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.core.app.ApplicationProvider
import com.ashstride.app.ui.AppRoot
import com.ashstride.app.ui.SubScreen
import com.ashstride.app.ui.Tab
import com.ashstride.app.ui.theme.AshstrideTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Rule
import org.robolectric.RuntimeEnvironment

/** Every page is laid out on these: a OnePlus 12 with its display size set larger, a small phone, a common one and a large one. */
val PHONES: List<Array<Any>> = listOf(
    arrayOf("w364dp-h800dp-560dpi", 1f),
    arrayOf("w364dp-h800dp-560dpi", 1.3f),
    arrayOf("w360dp-h640dp-xhdpi", 1f),
    arrayOf("w412dp-h915dp-420dpi", 1.15f),
)

/**
 * Opens a page of the app and looks at where each word stands: none may be cut off, run into another, or lie outside the
 * screen, and what is meant to fit one screen must fit it.
 */
abstract class FitTest(protected val phone: String, protected val fontScale: Float) {
    // The size has to be set before the activity starts, and rules run before @Before.
    init { RuntimeEnvironment.setQualifiers("+$phone") }

    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    protected val app: TestApp get() = ApplicationProvider.getApplicationContext<Context>() as TestApp

    /** What a test wants stored besides the long history. */
    protected open fun more() = Unit

    /** What has been walked so far. */
    protected open fun history() = app.seedFarAlong()

    @Before fun seed() {
        // The full months of the history are old news, whatever day of the month this runs on.
        kotlinx.coroutines.runBlocking { app.model.uiPrefs.setSeenMonths((0L..60L).mapTo(HashSet()) { java.time.YearMonth.now().minusMonths(it) }) }
        history()
        more()
        kotlinx.coroutines.runBlocking { app.introduced(true); app.newestStar(); app.model.uiPrefs.setWorldMet(); app.model.uiPrefs.setWallpaperPlace(com.ashstride.app.data.WallpaperPlace.USUAL) }
        rule.mainClock.autoAdvance = false
        waitFor("the history") { app.model.snapshot.value != null && app.model.journeyReady() }
    }

    protected fun waitFor(what: String, done: () -> Boolean) {
        val end = System.currentTimeMillis() + 20_000
        while (!done()) { if (System.currentTimeMillis() > end) fail("$what did not come: snapshot ${app.model.snapshot.value != null}, ledger ${app.model.ledger.value.size}, failures ${app.failures.map { it.stackTraceToString().take(1500) }}, waiting: ${Thread.getAllStackTraces().filter { (_, s) -> s.any { "ashstride" in it.className || "room" in it.className } }.map { (t, s) -> t.name + " " + s.take(14) }}"); Thread.sleep(20) }
    }

    protected fun show(ms: Long = 6_000, content: @androidx.compose.runtime.Composable () -> Unit) {
        val c = androidx.compose.runtime.mutableStateOf(content)
        rule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) {
                val layers = androidx.compose.runtime.remember { com.ashstride.app.ui.components.FullScreenLayers() }
                AshstrideTheme { Box {
                    CompositionLocalProvider(com.ashstride.app.ui.components.LocalFullScreenLayers provides layers) { c.value() }
                    com.ashstride.app.ui.components.FullScreenHost(layers)
                } }
            }
        }
        systemBars()
        settle(ms)
    }

    /** The clock at the top and the three buttons at the bottom, which a simulated phone leaves out, take their room as on a real one. */
    protected fun systemBars() = rule.runOnUiThread {
        val dp = rule.activity.resources.displayMetrics.density
        val bars = WindowInsetsCompat.Builder()
            .setInsets(WindowInsetsCompat.Type.statusBars(), Insets.of(0, (38 * dp).toInt(), 0, 0))
            .setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.of(0, 0, 0, (48 * dp).toInt()))
            .build()
        ViewCompat.dispatchApplyWindowInsets(rule.activity.findViewById<ViewGroup>(android.R.id.content).getChildAt(0), bars)
    }

    /** Lets what is loaded elsewhere arrive and what moves come to rest. What moves is drawn from its very first moment on, as a phone would. */
    protected fun settle(ms: Long) {
        draw()
        repeat(4) { rule.mainClock.advanceTimeByFrame(); draw() }
        for (i in 0 until 6) { Thread.sleep(25); rule.mainClock.advanceTimeBy(ms / 6); draw() }
    }

    private val sheet = android.graphics.RenderNode("page")

    /**
     * Draws everything on the screen. A simulated phone only lays pages out by itself, so without this a page that cannot be drawn, and
     * takes the app down with it, would go unnoticed here.
     */
    protected fun draw() = rule.runOnUiThread {
        for (view in android.view.inspector.WindowInspector.getGlobalWindowViews()) if (view.width > 0 && view.height > 0) {
            sheet.setPosition(0, 0, view.width, view.height)
            val c = sheet.beginRecording(view.width, view.height)
            try { view.draw(c) } finally { sheet.endRecording() }
        }
    }

    protected class Word(val text: String, val node: SemanticsNode, val layout: TextLayoutResult?)

    protected fun words(): List<Word> {
        val out = ArrayList<Word>()
        fun walk(n: SemanticsNode) {
            // Rows a list keeps to use again are not on the screen.
            if (!n.layoutInfo.isPlaced) return
            val t = n.config.getOrNull(SemanticsProperties.Text)?.joinToString(" ")
            if (!t.isNullOrBlank()) {
                val got = ArrayList<TextLayoutResult>()
                n.config.getOrNull(SemanticsActions.GetTextLayoutResult)?.action?.invoke(got)
                out += Word(t, n, got.firstOrNull())
            }
            n.children.forEach(::walk)
        }
        rule.onAllNodes(isRoot(), useUnmergedTree = true).fetchSemanticsNodes().forEach(::walk)
        return out
    }

    protected fun SemanticsNode.under(test: (SemanticsNode) -> Boolean): SemanticsNode? = generateSequence(this) { it.parent }.firstOrNull(test)
    protected fun SemanticsNode.inBar() = under { it.config.getOrNull(SemanticsProperties.Role) == Role.Tab && it.boundsInRoot.top > rule.activity.window.decorView.height * 0.8f } != null

    /** Everything wrong with the words on the screen now, one line each. */
    protected fun faults(): List<String> {
        val all = words().filter { it.node.boundsInRoot.height > 0f && it.node.boundsInRoot.width > 0f }
        val out = ArrayList<String>()
        for (w in all) {
            val l = w.layout
            val whole = w.node.size
            if (l != null && ((0 until l.lineCount).any { l.getLineRight(it) - l.getLineLeft(it) > whole.width + 2f } || l.multiParagraph.height > whole.height + 2f)) out += "does not fit its place: \"${w.text}\""
            if (l != null && (0 until l.lineCount).any { l.isLineEllipsized(it) }) out += "ends in dots: \"${w.text}\""
            // What stands in a row that is moved sideways may run off its edge.
            val sideways = w.node.under { (it.config.getOrNull(SemanticsProperties.HorizontalScrollAxisRange)?.maxValue?.invoke() ?: 0f) > 0f } != null
            if (!sideways && w.node.boundsInRoot.width < whole.width - 1.5f) out += "cut off at the side: \"${w.text}\""
        }
        // The bar at the bottom lies over the page, and the number on a rank medal changes while the old one breaks.
        val free = all.filter { !it.node.inBar() && it.text.any { c -> !c.isDigit() } }
        for (i in free.indices) for (j in i + 1 until free.size) {
            val a = free[i].node.boundsInRoot
            val b = free[j].node.boundsInRoot
            val both = a.intersect(b)
            if (both.width > 3f && both.height > 6f) out += "over each other: \"${free[i].text}\" and \"${free[j].text}\""
        }
        return out
    }

    /** Looks at the page from top to bottom, one screenful after another. */
    protected fun check(name: String) {
        val f = LinkedHashSet(faults())
        val seen = words().filter { it.node.boundsInRoot.height > 0f }.mapTo(HashSet()) { it.text }
        assertTrue("$name shows too few words: $seen", seen.size >= 3)
        for (step in 0 until 60) {
            val list = nodes().filter { it.config.contains(SemanticsProperties.VerticalScrollAxisRange) }.maxByOrNull { it.size.height } ?: break
            val at = list.config[SemanticsProperties.VerticalScrollAxisRange]
            if (at.value() >= at.maxValue() - 1f) break
            rule.runOnUiThread { list.config[SemanticsActions.ScrollBy].action!!.invoke(0f, list.size.height * 0.6f) }
            settle(900)
            f += faults()
        }
        if (f.isNotEmpty()) fail("$name on $phone, text $fontScale:\n" + f.joinToString("\n"))
    }

    protected fun nodes(): List<SemanticsNode> = rule.onAllNodes(isRoot(), useUnmergedTree = true).fetchSemanticsNodes()
        .flatMap { r -> generateSequence(listOf(r)) { l -> l.flatMap { it.children }.ifEmpty { null } }.flatten().toList() }

    protected fun scrollRoom(): Float = nodes()
        .mapNotNull { it.config.getOrNull(SemanticsProperties.VerticalScrollAxisRange)?.maxValue?.invoke() }.maxOrNull() ?: 0f

    /** Full-screen pages: the words stand whole above the button, with nothing to scroll. */
    protected fun wholeScene(name: String) {
        check(name)
        assertEquals("$name must not need scrolling", 0f, scrollRoom(), 0f)
        val w = words()
        val button = w.last().node.boundsInRoot
        for (x in w.dropLast(1)) assertTrue("$name: \"${x.text}\" runs into the button", x.node.boundsInRoot.bottom <= button.top + 1f)
        for (x in w) assertTrue("$name: \"${x.text}\" is cut", x.node.boundsInRoot.height >= x.node.size.height - 1.5f)
    }

    protected val every = androidx.compose.runtime.mutableStateOf(0)

    protected fun page(sub: SubScreen) { show { AppRoot(app, Tab.PROFILE, sub, quiet = true) }; check(sub.name) }

    /** Taps the innermost thing that says [text]. */
    protected fun tap(text: String) {
        val n = nodes().filter { it.config.contains(SemanticsActions.OnClick) }.lastOrNull { b -> generateSequence(listOf(b)) { l -> l.flatMap { it.children }.ifEmpty { null } }.flatten().any { it.config.getOrNull(SemanticsProperties.Text)?.any { t -> t.text == text } == true } }
        assertTrue("\"$text\" cannot be tapped", n != null)
        rule.runOnUiThread { n!!.config[SemanticsActions.OnClick].action!!.invoke() }
        settle(3_000)
    }
}

private fun com.ashstride.app.ui.AppModel.journeyReady(): Boolean = ledger.value.isNotEmpty()
