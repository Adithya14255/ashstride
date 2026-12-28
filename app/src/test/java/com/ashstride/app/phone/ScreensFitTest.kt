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
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.core.app.ApplicationProvider
import com.ashstride.app.domain.ChallengeGenerator
import com.ashstride.app.domain.FeatEngine
import com.ashstride.app.domain.FlameEngine
import com.ashstride.app.domain.LevelCurve
import com.ashstride.app.domain.ShardReward
import com.ashstride.app.ui.AppRoot
import com.ashstride.app.ui.SubScreen
import com.ashstride.app.ui.Tab
import com.ashstride.app.ui.celebrate.Celebration
import com.ashstride.app.ui.celebrate.CelebrationOverlay
import com.ashstride.app.ui.journey.OpenPlace
import com.ashstride.app.ui.journey.PlaceScene
import com.ashstride.app.ui.theme.AshstrideTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Opens every page of the app and looks at where each word stands: none may be cut off, run into another, or lie outside the
 * screen, and what is meant to fit one screen must fit it. Run for the common sizes of phone and for larger text.
 */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = TestApp::class, sdk = [34])
class ScreensFitTest(private val phone: String, private val fontScale: Float) {
    companion object {
        /** The first is a OnePlus 12 with its display size set larger; then a small phone, a common one and a large one. */
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0} text {1}")
        fun phones(): List<Array<Any>> = listOf(
            arrayOf("w364dp-h800dp-560dpi", 1f),
            arrayOf("w364dp-h800dp-560dpi", 1.3f),
            arrayOf("w360dp-h640dp-xhdpi", 1f),
            arrayOf("w412dp-h915dp-420dpi", 1.15f),
        )
    }

    // The size has to be set before the activity starts, and rules run before @Before.
    init { RuntimeEnvironment.setQualifiers("+$phone") }

    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val app: TestApp get() = ApplicationProvider.getApplicationContext<Context>() as TestApp

    @Before fun seed() {
        app.seedFarAlong()
        rule.mainClock.autoAdvance = false
        waitFor("the history") { app.model.snapshot.value != null && app.model.journeyReady() }
    }

    private fun waitFor(what: String, done: () -> Boolean) {
        val end = System.currentTimeMillis() + 20_000
        while (!done()) { if (System.currentTimeMillis() > end) fail("$what did not come"); Thread.sleep(20) }
    }

    private fun show(ms: Long = 6_000, content: @androidx.compose.runtime.Composable () -> Unit) {
        val c = androidx.compose.runtime.mutableStateOf(content)
        rule.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, fontScale)) { AshstrideTheme { Box { c.value() } } }
        }
        systemBars()
        settle(ms)
    }

    /** The clock at the top and the three buttons at the bottom, which a simulated phone leaves out, take their room as on a real one. */
    private fun systemBars() = rule.runOnUiThread {
        val dp = rule.activity.resources.displayMetrics.density
        val bars = WindowInsetsCompat.Builder()
            .setInsets(WindowInsetsCompat.Type.statusBars(), Insets.of(0, (38 * dp).toInt(), 0, 0))
            .setInsets(WindowInsetsCompat.Type.navigationBars(), Insets.of(0, 0, 0, (48 * dp).toInt()))
            .build()
        ViewCompat.dispatchApplyWindowInsets(rule.activity.findViewById<ViewGroup>(android.R.id.content).getChildAt(0), bars)
    }

    /** Lets what is loaded elsewhere arrive and what moves come to rest. */
    private fun settle(ms: Long) {
        for (i in 0 until 6) { Thread.sleep(25); rule.mainClock.advanceTimeBy(ms / 6) }
    }

    private class Word(val text: String, val node: SemanticsNode, val layout: TextLayoutResult?)

    private fun words(): List<Word> {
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

    private fun SemanticsNode.under(test: (SemanticsNode) -> Boolean): SemanticsNode? = generateSequence(this) { it.parent }.firstOrNull(test)
    private fun SemanticsNode.inBar() = under { it.config.getOrNull(SemanticsProperties.Role) == Role.Tab && it.boundsInRoot.top > rule.activity.window.decorView.height * 0.8f } != null

    /** Everything wrong with the words on the screen now, one line each. */
    private fun faults(): List<String> {
        val all = words().filter { it.node.boundsInRoot.height > 0f && it.node.boundsInRoot.width > 0f }
        val out = ArrayList<String>()
        for (w in all) {
            val l = w.layout
            val whole = w.node.size
            if (l != null && ((0 until l.lineCount).any { l.getLineRight(it) - l.getLineLeft(it) > whole.width + 2f } || l.multiParagraph.height > whole.height + 2f)) out += "does not fit its place: \"${w.text}\""
            if (l != null && (0 until l.lineCount).any { l.isLineEllipsized(it) }) out += "ends in dots: \"${w.text}\""
            if (w.node.boundsInRoot.width < whole.width - 1.5f) out += "cut off at the side: \"${w.text}\""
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
    private fun check(name: String) {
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

    private fun nodes(): List<SemanticsNode> = rule.onAllNodes(isRoot(), useUnmergedTree = true).fetchSemanticsNodes()
        .flatMap { r -> generateSequence(listOf(r)) { l -> l.flatMap { it.children }.ifEmpty { null } }.flatten().toList() }

    private fun scrollRoom(): Float = nodes()
        .mapNotNull { it.config.getOrNull(SemanticsProperties.VerticalScrollAxisRange)?.maxValue?.invoke() }.maxOrNull() ?: 0f

    @Test fun home() {
        show { AppRoot(app, Tab.HOME, quiet = true) }
        val dp = rule.activity.resources.displayMetrics.density
        assertTrue("The clock bar takes no room", words().first { it.node.boundsInRoot.height > 0f }.node.boundsInRoot.top >= 38 * dp)
        check("Home")
        if (phone.startsWith("w364") && fontScale == 1f) assertEquals("Home must fit the screen", 0f, scrollRoom(), 0f)
    }
    @Test fun streak() { show { AppRoot(app, Tab.STREAK, quiet = true) }; check("Streak") }
    @Test fun observatory() { show { AppRoot(app, Tab.SHRINE, quiet = true) }; check("Observatory") }
    @Test fun journey() { show { AppRoot(app, Tab.JOURNEY, quiet = true) }; check("Journey") }
    @Test fun profile() { show { AppRoot(app, Tab.PROFILE, quiet = true) }; check("Profile") }

    private fun page(sub: SubScreen) { show { AppRoot(app, Tab.PROFILE, sub, quiet = true) }; check(sub.name) }
    @Test fun stats() = page(SubScreen.STATS)
    @Test fun badges() = page(SubScreen.BADGES)
    @Test fun settings() = page(SubScreen.SETTINGS)
    @Test fun stars() = page(SubScreen.TIERS)
    @Test fun cards() = page(SubScreen.CARDS)
    @Test fun menders() = page(SubScreen.MENDERS)
    @Test fun honor() = page(SubScreen.HONOR)
    @Test fun vigils() = page(SubScreen.VIGILS)

    /** Full-screen pages: the words stand whole above the button, with nothing to scroll. */
    private fun wholeScene(name: String) {
        check(name)
        assertEquals("$name must not need scrolling", 0f, scrollRoom(), 0f)
        val w = words()
        val button = w.last().node.boundsInRoot
        for (x in w.dropLast(1)) assertTrue("$name: \"${x.text}\" runs into the button", x.node.boundsInRoot.bottom <= button.top + 1f)
        for (x in w) assertTrue("$name: \"${x.text}\" is cut", x.node.boundsInRoot.height >= x.node.size.height - 1.5f)
    }

    private val every = androidx.compose.runtime.mutableStateOf(0)

    @Test fun `every place opens whole`() {
        val story = app.model.story
        show {
            androidx.compose.runtime.key(every.value) {
                val w = story.waypoints[every.value]
                PlaceScene(OpenPlace(every.value, w, story.chapters.first { it.id == w.chapterId }.title, "You are here · 345 km past", true, true, androidx.compose.ui.geometry.Rect(60f, 700f, 1000f, 1400f))) {}
            }
        }
        for (i in story.waypoints.indices) {
            rule.runOnUiThread { every.value = i }
            settle(4_000)
            wholeScene(story.waypoints[i].name)
        }
    }

    @Test fun `every celebration shows its words whole`() {
        val story = app.model.story
        val s = app.model.snapshot.value!!
        val all = ArrayList<Celebration>()
        for (lv in listOf(7, 10, 30, 55, 80, 100)) all += Celebration.LevelUp(LevelCurve.infoFor(LevelCurve.xpToReach(lv)), lv != 7)
        for (star in 0 until FlameEngine.STAR_COUNT) all += Celebration.FlameStage(FlameEngine.info(400, false, star, false, 400, 400), 400)
        story.waypoints.forEachIndexed { i, w -> if (i > 0) all += Celebration.WaypointReached(w, story.chapters.first { it.id == w.chapterId }.title, i, story.waypoints[i - 1].km) }
        FeatEngine.evaluate(app.model.ledger.value).records.forEach { all += Celebration.FeatEarned(it) }
        ChallengeGenerator.offersFor(ChallengeGenerator.weekStartFor(app.model.today.value), app.model.ledger.value, 10_000).forEach { all += Celebration.ChallengeWon(it) }
        all += Celebration.ShardsEarned(ShardReward("x", 2, "365-day streak", "A whole year without a break."))
        show { androidx.compose.runtime.key(every.value) { CelebrationOverlay(all[every.value]) {} } }
        for (i in all.indices) {
            rule.runOnUiThread { every.value = i }
            settle(9_000)
            wholeScene(all[i].toString().take(90))
        }
        assertTrue(s.streak.runHasMend)
    }
}

private fun com.ashstride.app.ui.AppModel.journeyReady(): Boolean = ledger.value.isNotEmpty()
