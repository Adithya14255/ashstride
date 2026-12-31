package com.ashstride.app.phone

import android.os.Build
import android.provider.MediaStore
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.ashstride.app.domain.LedgerDay
import com.ashstride.app.ui.AppRoot
import com.ashstride.app.ui.Tab
import com.ashstride.app.ui.components.starPreviewInfo
import com.ashstride.app.ui.share.MonthCard
import com.ashstride.app.ui.share.MonthFilm
import com.ashstride.app.ui.share.MonthInk
import com.ashstride.app.ui.share.MonthMaker
import com.ashstride.app.ui.share.Photos
import com.ashstride.app.ui.share.SharePage
import java.time.LocalDate
import java.time.YearMonth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

private fun days(month: YearMonth, upTo: Int = month.lengthOfMonth(), missed: Set<Int> = emptySet(), mended: Set<Int> = emptySet()): Map<LocalDate, LedgerDay> =
    (1..upTo).associate { d -> month.atDay(d) to LedgerDay(month.atDay(d), if (d in missed || d in mended) 3_000 else 12_000, 9.0, 10_000, mended = d in mended) }

/** The month as it is shared: the page, the picture and what the film shows. */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = TestApp::class, sdk = [29, 34])
class SharePageTest(phone: String, fontScale: Float) : FitTest(phone, fontScale) {
    companion object {
        @JvmStatic @ParameterizedRobolectricTestRunner.Parameters(name = "{0} x{1}") fun phones() = PHONES
    }

    @Test fun `the page stands whole and a video that cannot be made is said so`() {
        val today = app.model.today.value
        val card = MonthCard(YearMonth.from(today), app.model.ledger.value.associateBy { it.date }, today, starPreviewInfo(11))
        show { SharePage(card) {} }
        assertTrue("${words().map { it.text }}", words().any { it.text == "Share your month" })
        check("Share, picture")
        tap("Cinematic video")
        settle(3_000)
        check("Share, video")
        // No encoder on a simulated phone: the page has to come back to itself.
        tap("Save to photos")
        waitFor("the end of it") { settle(300); words().any { it.text == "Share" } }
        assertTrue(app.failures.toString(), app.failures.isEmpty())
        check("Share, after it failed")
    }

    @Test fun `it opens from the month and goes back to it`() {
        show { AppRoot(app, Tab.STREAK, quiet = true) }
        tap("Share this month")
        assertTrue(words().any { it.text == "Share your month" })
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        settle(1_000)
        assertTrue(words().none { it.text == "Share your month" } && words().any { it.text == "Share this month" })
        assertTrue(app.failures.toString(), app.failures.isEmpty())
    }
}

@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = TestApp::class, sdk = [29])
class MonthCardTest(private val month: Int) {
    companion object {
        @JvmStatic @ParameterizedRobolectricTestRunner.Parameters(name = "month {0}") fun months(): List<Array<Any>> = (1..12).map { arrayOf<Any>(it) }
    }

    private val app get() = androidx.test.core.app.ApplicationProvider.getApplicationContext<TestApp>()
    private val m = YearMonth.of(2026, month)
    private fun card(byDate: Map<LocalDate, LedgerDay>, today: LocalDate = m.plusMonths(1).atDay(3)) = MonthCard(m, byDate, today, starPreviewInfo(11))

    private fun paint(card: MonthCard, t: Float): IntArray {
        val film = MonthFilm(card)
        val at = ImageBitmap(108, 192)
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(at), Size(108f, 192f)) { with(film) { drawMonth(MonthInk(null, null, null, null), t) } }
        return IntArray(108 * 192).also { at.readPixels(it) }
    }

    @Test fun `the numbers are those of the ledger`() {
        val n = m.lengthOfMonth()
        val full = card(days(m))
        assertTrue(full.full)
        assertEquals(12_000L * n, full.steps)
        assertEquals(9.0 * n, full.km, 0.001)
        assertEquals(n, full.last)
        val c = card(days(m, missed = setOf(4, 9), mended = setOf(11)))
        assertFalse(c.full)
        assertEquals(n - 2, c.kept)
        assertEquals(setOf(11), c.gold)
        assertFalse(c.keptOn(4) || c.keptOn(0) || c.keptOn(n + 1))
        assertTrue(c.keptOn(11) && c.keptOn(5))
        assertEquals(12_000L * (n - 3) + 9_000L, c.steps)
        // The first day stands under its weekday and all have room.
        assertEquals(m.atDay(1).dayOfWeek.value - 1, c.lead)
        assertTrue(c.rows * 7 >= c.lead + n && (c.rows - 1) * 7 < c.lead + n)
    }

    @Test fun `every moment of the film can be drawn, for months of every kind`() {
        val cards = listOf(
            card(days(m)), card(days(m, missed = setOf(4, 9), mended = setOf(11))), card(days(m, upTo = 1), m.atDay(1)), card(days(m, upTo = 16), m.atDay(17)), card(emptyMap(), m.atDay(1)),
        )
        for (c in cards) {
            val film = MonthFilm(c)
            assertTrue("${film.seconds} s", film.seconds in 8f..15f) // A story holds up to 60 seconds, but few watch so long.
            var before: IntArray? = null
            for (i in 0..14) {
                val now = paint(c, film.seconds * i / 14f)
                assertTrue("Empty at $i", now.toSet().size > 8)
                before?.let { b -> if (i < 11) assertTrue("Nothing moved before $i", now.indices.any { now[it] != b[it] }) }
                before = now
            }
        }
    }

    @Test fun `the picture is whole and lands in the photos`() {
        val c = card(days(m, mended = setOf(2)))
        val small = MonthMaker.picture(app, c, 540)
        assertEquals(540 to 960, small.width to small.height)
        val px = IntArray(540 * 960).also { small.readPixels(it) }
        assertTrue("See-through", px.all { it ushr 24 == 255 })
        if (month != 12) return
        val uri = MonthMaker.savePicture(app, c)
        assertTrue(uri != null && uri.toString().startsWith(MediaStore.Images.Media.EXTERNAL_CONTENT_URI.toString()))
        assertNull("There is no encoder here", MonthMaker.saveFilm(app, c) { })
        assertFalse(java.io.File(app.cacheDir, "film").exists())
        assertNull(Photos.picture(app, "x") { error("no") })
    }
}
