package com.ashstride.app.phone

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import com.ashstride.app.domain.YearRecapEngine
import com.ashstride.app.ui.AppRoot
import com.ashstride.app.ui.Tab
import com.ashstride.app.ui.celebrate.Celebration
import com.ashstride.app.ui.components.starPreviewInfo
import com.ashstride.app.ui.profile.CardExport
import com.ashstride.app.ui.widget.WidgetFacts
import com.ashstride.app.ui.year.YearCard
import java.time.YearMonth
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** A month of which every day was kept: its film, the way to see it again, and the picture of the year. */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = TestApp::class, sdk = [29, 34])
class MonthLitTest(phone: String, fontScale: Float) : FitTest(phone, fontScale) {
    companion object {
        @JvmStatic @ParameterizedRobolectricTestRunner.Parameters(name = "{0} x{1}") fun phones() = PHONES.take(2)
    }

    private val last: YearMonth get() = YearMonth.from(app.model.today.value).minusMonths(1)
    private fun texts() = nodes().flatMap { n -> n.config.getOrNull(SemanticsProperties.Text).orEmpty().map { it.text } }
    private fun press(what: String) {
        val n = nodes().last { n ->
            n.config.contains(SemanticsActions.OnClick) && (n.config.getOrNull(SemanticsActions.OnClick)?.label == what || (listOf(n) + n.children).any { c -> c.config.getOrNull(SemanticsProperties.Text).orEmpty().any { it.text == what } })
        }
        rule.runOnUiThread { n.config[SemanticsActions.OnClick].action!!.invoke() }
        settle(1_200)
    }

    @Test fun `a month that has just been completed is celebrated once`() {
        val goal = app.model.snapshot.value
        runBlocking { app.model.uiPrefs.setSeenMonths(app.model.uiPrefs.seenMonths()!! - last) }
        // Any change of the days makes the app look again.
        fun walk(steps: Int) = runBlocking { app.db.dayDao().upsertAll(app.db.dayDao().getAll().filter { it.date == app.model.today.value.toString() }.map { it.copy(steps = steps) }) }
        walk(6_100)
        waitFor("its film") { app.model.celebrations.value.any { it is Celebration.MonthLit && it.month == last } }
        assertTrue(goal != null && last in runBlocking { app.model.uiPrefs.seenMonths()!! })
        assertEquals(1, app.model.celebrations.value.count { it is Celebration.MonthLit })
        while (app.model.celebrations.value.isNotEmpty()) app.model.dismissCelebration()
        walk(6_200)
        waitFor("the steps") { app.model.snapshot.value !== goal && app.model.ledger.value.last().steps == 6_200 }
        Thread.sleep(400)
        assertEquals(emptyList<Celebration>(), app.model.celebrations.value.filterIsInstance<Celebration.MonthLit>())
        assertTrue(app.failures.toString(), app.failures.isEmpty())
    }

    @Test fun `it can be watched again from the sky of the month`() {
        show { AppRoot(app, Tab.STREAK, quiet = true) }
        assertTrue(texts().none { it == "Watch it light up" })
        press("Earlier")
        settle(3_000)
        assertTrue("${texts()}", texts().any { it == "Fully lit: all ${last.lengthOfMonth()} stars" })
        check("Sky of a full month")
        press("Watch it light up")
        settle(7_200)
        assertTrue("${texts()}", "Fully lit" in texts())
        press("Continue")
        assertTrue("Watch it light up" in texts())
        press("Year")
        settle(8_000)
        check("Year with full months")
    }

    @Test fun `the picture of the year is drawn at every size`() {
        val today = app.model.today.value
        val recap = YearRecapEngine.of(last.year, app.model.ledger.value, app.model.story.waypoints.map { it.km }, today)!!
        assertTrue(last.monthValue in recap.full)
        val card = YearCard(recap, "Wanderer", "The Drowned Stairs", WidgetFacts(1, 1, recap.endStreak, starPreviewInfo(recap.star)))
        val whole = CardExport.renderYear(app, card, 540)
        assertEquals(960, whole.height)
        // The wheel is on it: without its months the picture is another one.
        val sky = CardExport.renderYearSky(app, card, 540, star = true)
        val a = IntArray(540 * 960).also { whole.readPixels(it) }
        val b = IntArray(540 * 960).also { sky.readPixels(it) }
        assertTrue(a.indices.count { a[it] != b[it] } > 5_000)
        // At full size a computer needs minutes for what the graphics chip of a phone does at once.
        if (android.os.Build.VERSION.SDK_INT < 33) assertTrue(CardExport.saveYear(app, card))
    }
}
