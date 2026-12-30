package com.ashstride.app.phone

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.performTouchInput
import com.ashstride.app.data.NotifyPrefs
import com.ashstride.app.data.SkyBook
import com.ashstride.app.data.WallpaperPlace
import com.ashstride.app.data.db.XpEvent
import com.ashstride.app.domain.Brought
import com.ashstride.app.domain.Comet
import com.ashstride.app.domain.DustGrant
import com.ashstride.app.domain.MeteorLog
import com.ashstride.app.domain.MeteorRules
import com.ashstride.app.domain.NoteChoice
import com.ashstride.app.domain.NoteExtra
import com.ashstride.app.domain.NoteLook
import com.ashstride.app.domain.NoteSize
import com.ashstride.app.domain.WarmEgg
import com.ashstride.app.domain.WorldBook
import com.ashstride.app.domain.WorldRules
import com.ashstride.app.domain.WorldTier
import com.ashstride.app.domain.YearRecapEngine
import com.ashstride.app.sync.HealthPermissions
import com.ashstride.app.ui.AppRoot
import com.ashstride.app.ui.Fmt
import com.ashstride.app.ui.SubScreen
import com.ashstride.app.ui.Tab
import com.ashstride.app.ui.components.FlameShowcase
import com.ashstride.app.ui.guide.GuidePage
import com.ashstride.app.ui.guide.GuideTopic
import com.ashstride.app.ui.settings.HomeWidget
import com.ashstride.app.ui.settings.NotePage
import com.ashstride.app.ui.settings.WallpaperPage
import com.ashstride.app.ui.settings.WidgetDialog
import com.ashstride.app.ui.streak.DayPage
import com.ashstride.app.ui.welcome.WelcomeScreen
import com.ashstride.app.ui.world.BeastDialog
import com.ashstride.app.ui.world.BreakThroughFilm
import com.ashstride.app.ui.world.GiftFilm
import com.ashstride.app.ui.world.HatchFilm
import com.ashstride.app.ui.world.WorldBirthFilm
import com.ashstride.app.ui.year.YearStory
import com.ashstride.app.widget.HeatChoice
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.util.TimeZone
import kotlinx.coroutines.flow.first
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The world, the introduction, a day, a year and everything else that fills the screen. */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = TestApp::class, sdk = [34])
class StoriesFitTest(phone: String, fontScale: Float) : FitTest(phone, fontScale) {
    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0} text {1}")
        fun phones(): List<Array<Any>> = PHONES
    }

    // It is six in the evening wherever this runs: an hour at which a shower can be on, on any day of the week.
    private val home = TimeZone.getDefault()
    init { TimeZone.setDefault(TimeZone.getTimeZone("GMT%+03d:00".format(java.util.Locale.ROOT, 18 - Instant.now().atZone(ZoneOffset.UTC).hour))) }
    @After fun back() = TimeZone.setDefault(home)

    /** What makes the shower of this week's comet fall just now. */
    private fun showerNow(): String {
        val now = ZonedDateTime.now()
        return MeteorLog.started(MeteorRules.start(Comet(MeteorRules.monday(now.toLocalDate()), MeteorRules.gentle(MeteorRules.monday(now.toLocalDate()), now.zone)), now.toInstant().toEpochMilli(), now.zone))
    }

    override fun more() = kotlinx.coroutines.runBlocking {
        fun row(type: String, ref: String, amount: Int = 0) = XpEvent(epochMs = 1L, type = type, amount = amount, ref = ref)
        val today = LocalDate.now()
        for (r in listOf(
            row(MeteorLog.WEEKLY, "${System.currentTimeMillis() - 9 * 86_400_000L}"), row(MeteorLog.STARTED, showerNow()),
            row(SkyBook.BORN, today.minusDays(40).toString()),
            row(WorldBook.DUST, WorldBook.dust(DustGrant("gift", 300, "The road behind you", today.minusDays(40)))),
            row(WorldBook.FED, "1500"), row(WorldBook.BREAK, WorldTier.SMALL.name), row(WorldBook.BREAK, WorldTier.MIDDLE.name),
            row(WorldBook.HATCH, WorldRules.BEASTS[0].beast.key, 300), row(WorldBook.HATCH, WorldRules.BEASTS[1].beast.key, 600),
            row(WorldBook.COMPANION, "wolf|${today.minusDays(9)}"),
            row(WorldBook.EGG, WorldBook.egg(WarmEgg(WorldRules.BEASTS[2].beast.key, today.minusDays(3), 0))),
        )) app.db.xpDao().insert(r)
    }

    @Test fun guide() { page(SubScreen.GUIDE); for (t in GuideTopic.entries) assertTrue(t.title, nodes().any { n -> n.config.getOrNull(SemanticsProperties.Text)?.any { it.text == t.title } == true }) }

    /** A finger on a star of the map must reach that star, and not a neighbour whose name lies over it. */
    @Test fun `every star of the guide can be touched`() {
        show { AppRoot(app, Tab.PROFILE, SubScreen.GUIDE, quiet = true) }
        val dp = rule.activity.resources.displayMetrics.density
        val stars = GuideTopic.entries.associateWith { t -> nodes().first { n -> n.config.contains(SemanticsActions.OnClick) && n.config.getOrNull(SemanticsProperties.StateDescription) != null && n.children.any { c -> c.config.getOrNull(SemanticsProperties.Text)?.any { it.text == t.title } == true } } }
        for ((t, n) in stars) {
            fun box(x: SemanticsNode) = androidx.compose.ui.geometry.Rect(x.positionInRoot, androidx.compose.ui.unit.IntSize(x.size.width, x.size.height).let { androidx.compose.ui.geometry.Size(it.width.toFloat(), it.height.toFloat()) })
            val b = box(n)
            val at = androidx.compose.ui.geometry.Offset(b.center.x, b.top + 23 * dp)
            assertEquals("a touch on ${t.title}", t, stars.entries.last { box(it.value).contains(at) }.key)
        }
    }

    /** Home shows a star whose flawless form is not theirs yet: a tap must show it, say what is missing, and change nothing. */
    @Test fun `a flawless form that is not yours can be looked at`() {
        val s = app.model.snapshot.value!!
        show { FlameShowcase(app.model.flame.value ?: s.flame, {}, bestPure = s.streak.bestPure, onForm = { throw AssertionError("nothing may be worn") }, mended = true) }
        check("The star")
        tap("Flawless")
        assertTrue(words().any { it.text.startsWith("Not yours yet. It takes 365 days in a row without a Mender. Your longest such run is 289 days.") })
        check("The star, flawless")
    }

    @Test fun `how to place each widget`() {
        show { androidx.compose.runtime.key(every.value) { WidgetDialog(HomeWidget.entries[every.value]) {} } }
        for (w in HomeWidget.entries) { rule.runOnUiThread { every.value = w.ordinal }; settle(900); check(w.title) }
    }

    @Test fun `the star of the wallpaper goes where it is dragged, and stays there`() {
        show { WallpaperPage(app) {} }
        val slider = nodes().first { it.config.contains(SemanticsActions.SetProgress) }
        assertEquals(WallpaperPlace.USUAL, slider.config[SemanticsProperties.ProgressBarRangeInfo].current, 0.001f)
        assertTrue(faults().toString(), faults().isEmpty())
        rule.onNode(androidx.compose.ui.test.hasContentDescription("Height of the star")).performTouchInput { down(center); repeat(10) { moveBy(androidx.compose.ui.geometry.Offset(0f, -height * 0.02f)) }; up() }
        settle(900)
        val now = nodes().first { it.config.contains(SemanticsActions.SetProgress) }.config[SemanticsProperties.ProgressBarRangeInfo].current
        assertTrue("$now", now < WallpaperPlace.USUAL - 0.1f)
        waitFor("the place") { kotlinx.coroutines.runBlocking { app.model.uiPrefs.wallpaperPlaceFlow.first() } == now }
        rule.runOnUiThread { slider.config[SemanticsActions.SetProgress].action!!.invoke(5f) }
        waitFor("the lowest place") { kotlinx.coroutines.runBlocking { app.model.uiPrefs.wallpaperPlaceFlow.first() } == WallpaperPlace.RANGE.endInclusive }
        kotlinx.coroutines.runBlocking { app.model.uiPrefs.setWallpaperPlace(WallpaperPlace.USUAL) }
    }

    @Test fun `the notification as it is wanted`() {
        val prefs = NotifyPrefs(app)
        fun kept(what: String, c: NoteChoice, on: Boolean = true) = waitFor(what) { kotlinx.coroutines.runBlocking { prefs.note() == c && prefs.settings().todayEnabled == on } }
        kotlinx.coroutines.runBlocking { prefs.saveNote(true, NoteChoice()) }
        app.health.granted = HealthPermissions.required
        show { NotePage(app) {} }
        check("The notification")
        assertTrue(words().map { it.text }.toString(), words().any { it.text == "Allow in the background" })
        fun choose(text: String) {
            val n = nodes().last { b -> b.config.contains(SemanticsActions.OnClick) && generateSequence(listOf(b)) { l -> l.flatMap { it.children }.ifEmpty { null } }.flatten().any { it.config.getOrNull(SemanticsProperties.Text)?.any { t -> t.text == text } == true } }
            rule.runOnUiThread { n.config[SemanticsActions.OnClick].action!!.invoke() }
            settle(700)
        }
        choose("Always small"); choose("Trail"); choose("Time left")
        kept("the small one", NoteChoice(NoteSize.SMALL, NoteLook.TRAIL, NoteExtra.TIME))
        check("The small one")
        // Two taps right after each other both count.
        val rows = nodes().filter { it.config.contains(SemanticsActions.OnClick) && it.config.getOrNull(SemanticsProperties.Role) == androidx.compose.ui.semantics.Role.Switch }
        assertEquals(2, rows.size)
        rule.runOnUiThread { for (r in rows) r.config[SemanticsActions.OnClick].action!!.invoke() }
        settle(700)
        kept("both switches", NoteChoice(NoteSize.SMALL, NoteLook.TRAIL, NoteExtra.TIME, goal = false, tinted = true))
        choose("None")
        kept("none", NoteChoice(NoteSize.SMALL, NoteLook.TRAIL, NoteExtra.TIME, goal = false, tinted = true), on = false)
        check("No notification")
        choose("Always large")
        kept("the large one", NoteChoice(NoteSize.LARGE, NoteLook.TRAIL, NoteExtra.TIME, goal = false, tinted = true))
    }

    @Test fun `a finger near the star on Home stirs it, and Home rests again afterwards`() {
        show { AppRoot(app, Tab.HOME, quiet = true) }
        val star = rule.onNode(androidx.compose.ui.test.SemanticsMatcher("the star") { n -> n.config.getOrNull(SemanticsProperties.ContentDescription)?.any { it.startsWith("Your star, ") } == true })
        for (at in listOf(0.5f, 0.1f, 0.9f)) {
            star.performTouchInput { down(androidx.compose.ui.geometry.Offset(width * at, height * 0.5f)); up() }
            repeat(12) { rule.mainClock.advanceTimeBy(48); draw() }
        }
        settle(6_000)
        assertTrue("still on Home", words().any { it.text.startsWith("day streak") })
        assertTrue(app.failures.toString(), app.failures.isEmpty())
        val stars = nodes().first { it.config.getOrNull(SemanticsActions.OnClick)?.label == "Open the star gallery" }
        rule.runOnUiThread { stars.config[SemanticsActions.OnClick].action!!.invoke() }
        settle(3_000)
        assertTrue(words().map { it.text }.toString(), words().any { it.text.startsWith("Wearing", ignoreCase = true) })
    }

    @Test fun `every star of the guide`() {
        show { androidx.compose.runtime.key(every.value) { GuidePage(app, GuideTopic.entries[every.value], {}) {} } }
        for (t in GuideTopic.entries) { rule.runOnUiThread { every.value = t.ordinal }; settle(4_500); check("Guide, ${t.title}") }
        waitFor("the whole map") { app.model.guideRead.value?.containsAll(GuideTopic.entries.map { it.key }) == true }
    }

    @Test fun `a beast to walk with`() {
        waitFor("the world") { app.model.world.value?.hatched?.size == 2 }
        page(SubScreen.WORLD)
        tap("Whale"); tap("Walk with it")
        waitFor("the change") { app.model.world.value?.companion(LocalDate.now().plusDays(1))?.beast?.key == "whale" }
        tap("Open the gift it found"); settle(8_000)
        waitFor("the gift") { app.model.world.value?.brought?.any { it.gift } == true }
        assertEquals("one gift only", 1, app.model.world.value!!.brought.count { it.gift })
    }

    @Test fun `what each beast can do`() {
        waitFor("the world") { app.model.world.value?.hatched?.size == 2 }
        val w = app.model.world.value!!
        val all = w.copy(hatched = WorldRules.BEASTS.map { it.beast.key })
        show { androidx.compose.runtime.key(every.value) { BeastDialog(WorldRules.BEASTS[every.value / 2], if (every.value % 2 == 0) w else all, LocalDate.now(), {}) {} } }
        for (i in 0 until 24) { rule.runOnUiThread { every.value = i }; settle(700); check("${WorldRules.BEASTS[i / 2].beast.name} ${i % 2}") }
    }

    @Test fun `one layer at a time`() {
        waitFor("the world") { (app.model.world.value?.layersWithin ?: 0) > 1 }
        page(SubScreen.WORLD)
        val w = app.model.world.value!!
        tap("Grow to layer ${w.layer + 1} · ${Fmt.n(w.toLayer)} dust")
        waitFor("the next layer") { app.model.world.value!!.layer > w.layer }
        val next = app.model.world.value!!
        assertEquals(w.layer + 1, next.layer)
        assertEquals(w.fed + w.toLayer, next.fed)
    }

    /** The small stars beside things: there until they are tapped, and then for good only in the guide. */
    @Test fun `a small star explains once and is gone`() {
        fun tips() = nodes().filter { it.config.getOrNull(SemanticsActions.OnClick)?.label?.startsWith("What is this?") == true }
        waitFor("the guide") { app.model.guideRead.value != null }
        show { AppRoot(app, Tab.STREAK, quiet = true) }
        val before = tips().map { it.config[SemanticsActions.OnClick].label!! }.toSet()
        assertTrue("$before", before == setOf("What is this? Streak", "What is this? Menders"))
        rule.runOnUiThread { tips().first { it.config[SemanticsActions.OnClick].label!!.endsWith("Menders") }.config[SemanticsActions.OnClick].action!!.invoke() }
        settle(3_000)
        assertTrue(nodes().any { n -> n.config.getOrNull(SemanticsProperties.Text)?.any { it.text == GuideTopic.MENDERS.hook } == true })
        waitFor("Menders are read") { app.model.guideRead.value == setOf("menders") }
        rule.runOnUiThread { nodes().last { it.config.getOrNull(SemanticsActions.OnClick)?.label == "Back" }.config[SemanticsActions.OnClick].action!!.invoke() }
        settle(3_000)
        assertEquals(setOf("What is this? Streak"), tips().map { it.config[SemanticsActions.OnClick].label!! }.toSet())
    }

    @Test fun world() {
        waitFor("the world") { app.model.world.value?.hatched?.size == 2 }
        page(SubScreen.WORLD)
    }

    @Test fun introduction() {
        show { WelcomeScreen(app) {} }
        for (i in 0 until 7) { check("Introduction, page ${i + 1}"); if (i < 6) tap("Next") }
        tap("Begin")
    }

    @Test fun `every kind of day`() {
        val today = app.model.today.value
        val days = listOf(today, today.minusDays(1), today.minusDays(200), today.minusDays(490), today.minusDays(700))
        waitFor("the days") { app.model.skyDays.value.isNotEmpty() }
        show { androidx.compose.runtime.key(every.value) { DayPage(app, days[every.value], {}) {} } }
        for (i in days.indices) { rule.runOnUiThread { every.value = i }; settle(3_000); check("Day ${days[i]}") }
    }

    @Test fun `a year as a story`() {
        val recap = YearRecapEngine.of(app.model.today.value.minusDays(120).year, app.model.ledger.value, app.model.story.waypoints.map { it.km }, app.model.today.value)!!
        show(1_500) { YearStory(app, recap) {} }
        for (i in 0 until 7) {
            check("Year, page ${i + 1}")
            if (i < 6) { rule.runOnUiThread { nodes().first { it.config.getOrNull(SemanticsActions.OnClick)?.label == "Next page" }.config[SemanticsActions.OnClick].action!!.invoke() }; settle(1_800) }
        }
    }

    @Test fun `days for the heat map`() { show { HeatChoice(90) {} }; check("Heat map") }

    @Test fun `home while a shower is on`() {
        waitFor("the shower") { app.model.meteor.value != null }
        show { AppRoot(app, Tab.HOME, quiet = true) }
        check("Home in a shower")
        if (phone.startsWith("w364") && fontScale == 1f) assertEquals("Home must fit the screen", 0f, scrollRoom(), 0f)
    }

    @Test fun `every film of the world shows its words whole`() {
        val films = ArrayList<@androidx.compose.runtime.Composable () -> Unit>()
        films += { WorldBirthFilm(284) {} }
        for (t in WorldTier.entries.dropLast(1)) films += { BreakThroughFilm(t, t.next!!) {} }
        for (b in WorldRules.BEASTS) films += { HatchFilm(b) {} }
        for (b in listOf(Brought(LocalDate.now(), "wolf", 1_230, 1_045, 104, true), Brought(LocalDate.now(), "bear", 0, 20, 0, true))) films += { GiftFilm(WorldRules.beast(b.key)!!, b) {} }
        show { androidx.compose.runtime.key(every.value) { films[every.value]() } }
        for (i in films.indices) { rule.runOnUiThread { every.value = i }; settle(9_000); wholeScene("World film $i") }
    }
}
