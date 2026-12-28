package com.ashstride.app.phone

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import com.ashstride.app.data.SkyBook
import com.ashstride.app.data.db.XpEvent
import com.ashstride.app.domain.DustGrant
import com.ashstride.app.domain.MeteorRules
import com.ashstride.app.domain.WarmEgg
import com.ashstride.app.domain.WorldBook
import com.ashstride.app.domain.WorldRules
import com.ashstride.app.domain.WorldTier
import com.ashstride.app.domain.YearRecapEngine
import com.ashstride.app.ui.AppRoot
import com.ashstride.app.ui.SubScreen
import com.ashstride.app.ui.Tab
import com.ashstride.app.ui.streak.DayPage
import com.ashstride.app.ui.welcome.WelcomeScreen
import com.ashstride.app.ui.world.BreakThroughFilm
import com.ashstride.app.ui.world.HatchFilm
import com.ashstride.app.ui.world.WorldBirthFilm
import com.ashstride.app.ui.year.YearStory
import com.ashstride.app.widget.HeatChoice
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.util.TimeZone
import org.junit.After
import org.junit.Assert.assertEquals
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

    /** A row of the book that makes a shower fall just now. */
    private fun showerNow(): String {
        val now = ZonedDateTime.now()
        val from = now.toLocalDate().minusDays(200)
        val seed = (1L..20_000L).first { s -> MeteorRules.showers(s, from, now.toLocalDate(), now.zone).any { it.isOn(System.currentTimeMillis() + 60_000) && it.isOn(System.currentTimeMillis()) } }
        return "$seed|$from"
    }

    override fun more() = kotlinx.coroutines.runBlocking {
        fun row(type: String, ref: String, amount: Int = 0) = XpEvent(epochMs = 1L, type = type, amount = amount, ref = ref)
        val today = LocalDate.now()
        for (r in listOf(
            row(SkyBook.SEED, showerNow()),
            row(SkyBook.BORN, today.minusDays(40).toString()),
            row(WorldBook.DUST, WorldBook.dust(DustGrant("gift", 3_000, "The road behind you", today.minusDays(40)))),
            row(WorldBook.FED, "1500"), row(WorldBook.BREAK, WorldTier.SMALL.name), row(WorldBook.BREAK, WorldTier.MIDDLE.name),
            row(WorldBook.HATCH, WorldRules.BEASTS[0].beast.key, 300), row(WorldBook.HATCH, WorldRules.BEASTS[1].beast.key, 600),
            row(WorldBook.EGG, WorldBook.egg(WarmEgg(WorldRules.BEASTS[2].beast.key, today.minusDays(3), 0))),
        )) app.db.xpDao().insert(r)
    }

    @Test fun guide() = page(SubScreen.GUIDE)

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
        show { androidx.compose.runtime.key(every.value) { films[every.value]() } }
        for (i in films.indices) { rule.runOnUiThread { every.value = i }; settle(9_000); wholeScene("World film $i") }
    }
}
