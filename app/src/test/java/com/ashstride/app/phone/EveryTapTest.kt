package com.ashstride.app.phone

import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.AnnotatedString
import com.ashstride.app.data.SkyBook
import com.ashstride.app.data.db.XpEvent
import com.ashstride.app.data.db.DayEntry
import com.ashstride.app.domain.DustGrant
import com.ashstride.app.domain.WarmEgg
import com.ashstride.app.domain.WorldBook
import com.ashstride.app.domain.WorldRules
import com.ashstride.app.domain.WorldTier
import com.ashstride.app.ui.AppRoot
import com.ashstride.app.ui.SubScreen
import com.ashstride.app.ui.Tab
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.LocalDate

/**
 * Taps everything there is on a page, then everything on what that opens, three taps deep, and draws every frame of it, as on a phone in the hands of somebody curious. Whatever would close the app fails here, along with the taps that lead to it.
 */
abstract class EveryTap(private val start: String, private val deep: Int = 3) : FitTest("w364dp-h800dp-hdpi", 1f) {
    /** A world with beasts, a companion, an egg being warmed and dust to spend, so that there is something to tap in it. */
    override fun more() = runBlocking {
        val today = LocalDate.now()
        for ((type, ref, n) in listOf(
            Triple(SkyBook.BORN, today.minusDays(40).toString(), 0),
            Triple(WorldBook.DUST, WorldBook.dust(DustGrant("gift", 300, "The road behind you", today.minusDays(40))), 0),
            Triple(WorldBook.FED, "1500", 0), Triple(WorldBook.BREAK, WorldTier.SMALL.name, 0), Triple(WorldBook.BREAK, WorldTier.MIDDLE.name, 0),
            Triple(WorldBook.HATCH, WorldRules.BEASTS[0].beast.key, 300), Triple(WorldBook.HATCH, WorldRules.BEASTS[1].beast.key, 600),
            Triple(WorldBook.COMPANION, "wolf|${today.minusDays(9)}", 0),
            Triple(WorldBook.EGG, WorldBook.egg(WarmEgg(WorldRules.BEASTS[2].beast.key, today.minusDays(3), 0)), 0),
        )) app.db.xpDao().insert(XpEvent(epochMs = 1L, type = type, amount = n, ref = ref))
    }

    private val round = mutableStateOf(0)
    private val done = HashMap<String, Int>()
    private var taps = 0

    private fun SemanticsNode.says(): String {
        val inside = generateSequence(listOf(this)) { l -> l.flatMap { it.children }.ifEmpty { null } }.flatten()
        return inside.flatMap { n -> n.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } + n.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty() }.joinToString(" ")
            .ifEmpty { config.getOrNull(SemanticsActions.OnClick)?.label ?: "nameless" }
    }

    private class Thing(val name: String, val node: SemanticsNode)

    /** What can be tapped now, each with a name that is found again. */
    private fun things(): List<Thing> {
        val count = HashMap<String, Int>()
        // A window with a field to write in never comes to rest on a simulated phone, not even an otherwise empty one, so that one is left out.
        return nodes().filter { it.layoutInfo.isPlaced && it.config.contains(SemanticsActions.OnClick) && it.config[SemanticsActions.OnClick].label != "Change your name" }.map { n ->
            val s = n.says().replace(Regex("\\s+"), " ").take(80)
            val k = count.merge(s, 1, Int::plus)!!
            Thing("$s#$k", n)
        }
    }

    private fun frames() {
        repeat(6) { rule.mainClock.advanceTimeByFrame(); draw() }
        for (i in 0 until 8) { if (i % 3 == 0) Thread.sleep(10); rule.mainClock.advanceTimeBy(430); draw() }
        // What the app went on without is a fault all the same.
        synchronized(app.failures) { app.failures.firstOrNull()?.also { app.failures.clear() } }?.let { throw it }
    }

    private fun anew(way: List<String>): Boolean {
        rule.runOnUiThread { round.value += 1 }
        frames()
        for (step in way) {
            val t = things().firstOrNull { it.name == step } ?: return false
            rule.runOnUiThread { t.node.config[SemanticsActions.OnClick].action!!.invoke() }
            frames()
        }
        return true
    }

    /** Everything else a finger can do: sliders to both ends, letters into fields, rows pushed aside. */
    private fun handle() {
        for (n in nodes().filter { it.layoutInfo.isPlaced }) {
            n.config.getOrNull(SemanticsProperties.ProgressBarRangeInfo)?.range?.let { r -> n.config.getOrNull(SemanticsActions.SetProgress)?.action?.let { a -> for (v in listOf(r.start, r.endInclusive)) { rule.runOnUiThread { a(v) }; rule.mainClock.advanceTimeByFrame(); draw() } } }
            n.config.getOrNull(SemanticsActions.SetText)?.action?.let { a -> for (v in listOf("", "Wanderer of the far road")) { rule.runOnUiThread { a(AnnotatedString(v)) }; rule.mainClock.advanceTimeByFrame(); draw() } }
            n.config.getOrNull(SemanticsActions.OnLongClick)?.action?.let { a -> rule.runOnUiThread { a() }; frames() }
            n.config.getOrNull(SemanticsActions.ScrollBy)?.action?.let { a -> for (d in listOf(4_000f, -4_000f)) { rule.runOnUiThread { a(d, d) }; repeat(3) { rule.mainClock.advanceTimeByFrame(); draw() } } }
        }
    }

    private fun names() = things().map { it.name }.toSet()

    /** Goes back to where [way] leads: by the phone's own back, as a person would, or else from the start. */
    private fun returnTo(way: List<String>, there: Set<String>) {
        for (i in 0 until 2) {
            if (names() == there) return
            if (rule.activity.onBackPressedDispatcher.hasEnabledCallbacks()) { rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }; frames() }
        }
        if (names() != there) anew(way)
    }

    private fun explore(way: List<String>) {
        val before = names()
        for (name in before) {
            val kind = way.lastOrNull().orEmpty().replace(Regex("\\d+"), "9") + " > " + name.substringBeforeLast('#').replace(Regex("\\d+"), "9")
            if (done.merge(kind, 1, Int::plus)!! > if (way.isEmpty()) ALIKE else 1) continue
            // The bar at the bottom leads to the other pages, which have their own turn.
            if (name.substringBeforeLast('#') in Tab.entries.map { it.label }) continue
            val next = way + name
            taps++
            attempt(next) {
                returnTo(way, before)
                things().firstOrNull { it.name == name }?.let { t -> rule.runOnUiThread { t.node.config[SemanticsActions.OnClick].action!!.invoke() }; frames() }
                // A page that never comes to rest is a fault as well.
                names()
            }
            if (next.size < deep && (names() - before).isNotEmpty()) explore(next)
        }
        attempt(way) { returnTo(way, before); handle() }
    }

    private fun attempt(way: List<String>, what: () -> Unit) = try { what() } catch (e: Throwable) {
        println("FAULT $start, after $way\n" + e.stackTraceToString().lines().take(60).joinToString("\n"))
        throw AssertionError("$start, after ${way.joinToString(" > ").ifEmpty { "opening it" }}: $e", e)
    }

    @Test fun `everything can be tapped`() {
        val tab = Tab.entries.firstOrNull { it.name == start } ?: Tab.PROFILE
        val sub = SubScreen.entries.firstOrNull { it.name == start } ?: SubScreen.NONE
        show(900) { key(round.value) { AppRoot(app, tab, sub, quiet = true) } }
        // Opened out of the blue, a page first has to read what it shows.
        for (i in 0 until 20) { frames(); if (things().size > Tab.entries.size + 1) break }
        explore(emptyList())
        println("TAPS $start $taps")
        assertTrue("$start: only $taps things to tap, ${things().map { it.name }}", taps >= 2)
    }

    protected companion object {
        /** So many of a kind (days of a calendar, places of a road) are tapped on the page itself, and one of each further in. */
        const val ALIKE = 2
        fun of(vararg pages: Any): List<Array<Any>> = pages.map { arrayOf(it.toString()) }
    }
}

@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = TestApp::class, sdk = [34])
class EveryTapHomeTest(start: String) : EveryTap(start) {
    companion object { @JvmStatic @ParameterizedRobolectricTestRunner.Parameters(name = "{0}") fun pages(): List<Array<Any>> = of(Tab.HOME, Tab.STREAK, SubScreen.SETTINGS, SubScreen.HONOR) }
}

@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = TestApp::class, sdk = [34])
class EveryTapWorldTest(start: String) : EveryTap(start) {
    companion object { @JvmStatic @ParameterizedRobolectricTestRunner.Parameters(name = "{0}") fun pages(): List<Array<Any>> = of(SubScreen.WORLD, Tab.PROFILE, Tab.SHRINE) }
}

@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = TestApp::class, sdk = [34])
class EveryTapRoadTest(start: String) : EveryTap(start) {
    companion object { @JvmStatic @ParameterizedRobolectricTestRunner.Parameters(name = "{0}") fun pages(): List<Array<Any>> = of(Tab.JOURNEY, SubScreen.STATS, SubScreen.MENDERS) }
}

@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = TestApp::class, sdk = [34])
class EveryTapPagesTest(start: String) : EveryTap(start) {
    companion object { @JvmStatic @ParameterizedRobolectricTestRunner.Parameters(name = "{0}") fun pages(): List<Array<Any>> = of(SubScreen.CARDS, SubScreen.HONOR, SubScreen.GOALS, SubScreen.VIGILS, SubScreen.GUIDE, SubScreen.TIERS, SubScreen.BADGES) }
}

/** The same for somebody who began yesterday, on the oldest Android that Astride runs on: nothing earned, nothing hatched, no record to show. */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = TestApp::class, sdk = [29])
class EveryTapNewTest(start: String) : EveryTap(start, deep = 2) {
    override fun more() = Unit
    override fun history() = runBlocking {
        val today = LocalDate.now()
        app.db.dayDao().upsertAll(listOf(today.minusDays(1) to 312, today to 0).map { (d, n) -> DayEntry(d.toString(), n, n * 0.00075, "HEALTH_CONNECT", 10_000) })
    }

    companion object { @JvmStatic @ParameterizedRobolectricTestRunner.Parameters(name = "{0}") fun pages(): List<Array<Any>> = of(*(Tab.entries + (SubScreen.entries - SubScreen.NONE)).toTypedArray()) }
}
