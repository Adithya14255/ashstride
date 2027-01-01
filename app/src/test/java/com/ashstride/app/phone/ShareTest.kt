package com.ashstride.app.phone

import android.os.Build
import android.provider.MediaStore
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.ashstride.app.domain.LedgerDay
import com.ashstride.app.domain.YearRecap
import com.ashstride.app.domain.YearRecapEngine
import com.ashstride.app.ui.AppRoot
import com.ashstride.app.ui.Tab
import com.ashstride.app.ui.components.starPreviewInfo
import com.ashstride.app.ui.share.MonthCard
import com.ashstride.app.ui.share.MonthFilm
import com.ashstride.app.ui.share.MonthInk
import com.ashstride.app.ui.share.MonthReel
import com.ashstride.app.ui.share.Photos
import com.ashstride.app.ui.share.Reel
import com.ashstride.app.ui.share.ReelMaker
import com.ashstride.app.ui.share.SharePage
import com.ashstride.app.ui.share.YearFilm
import com.ashstride.app.ui.share.YearInk
import com.ashstride.app.ui.share.YearReel
import com.ashstride.app.ui.year.yearCard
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

/** A year of days, from [from] to [upTo]. */
private fun days(year: Int, from: LocalDate = LocalDate.of(year, 1, 1), upTo: LocalDate = LocalDate.of(year, 12, 31), missed: Set<Int> = emptySet(), mended: Set<Int> = emptySet()): Map<LocalDate, LedgerDay> =
    generateSequence(from) { it.plusDays(1) }.takeWhile { !it.isAfter(upTo) }.associateWith { d ->
        LedgerDay(d, if (d.dayOfYear in missed || d.dayOfYear in mended) 3_000 else 12_000 + d.dayOfYear, 9.0, 10_000, mended = d.dayOfYear in mended)
    }

private fun recap(days: Map<LocalDate, LedgerDay>, today: LocalDate): YearRecap = YearRecapEngine.of(days.keys.first().year, days.values.toList(), listOf(0.0, 500.0, 2_000.0), today)!!

/** The month as it is shared: the page, the picture and what the film shows. */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = TestApp::class, sdk = [29, 34])
class SharePageTest(phone: String, fontScale: Float) : FitTest(phone, fontScale) {
    companion object {
        @JvmStatic @ParameterizedRobolectricTestRunner.Parameters(name = "{0} x{1}") fun phones() = PHONES
    }

    private fun whole(title: String, reel: Reel) {
        show { SharePage(reel) {} }
        assertTrue("${words().map { it.text }}", words().any { it.text == title })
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

    @Test fun `the page stands whole and a video that cannot be made is said so`() {
        val today = app.model.today.value
        whole("Share your month", MonthReel(MonthCard(YearMonth.from(today), app.model.ledger.value.associateBy { it.date }, today, starPreviewInfo(11))))
    }

    @Test fun `so does the page of a year`() {
        val today = LocalDate.of(2027, 1, 1)
        val days = days(2026)
        whole("Share your year", YearReel(yearCard(recap(days, today), "Adi", app.model.story), days, today))
    }

    @Test fun `it opens from the year and goes back to it`() {
        show { AppRoot(app, Tab.STREAK, quiet = true) }
        tap("Year")
        // In the first week of January it is the last year that can be shared, and it says so.
        val button = words().first { it.text == "Share this year" || it.text.startsWith("Share your 20") }.text
        val play = words().first { it.text.startsWith("Play your") }.text
        if (button != "Share this year") assertEquals(play.takeLast(4), button.takeLast(4))
        tap(button)
        assertTrue(words().any { it.text == "Share your year" })
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        settle(1_000)
        assertTrue(words().none { it.text == "Share your year" } && words().any { it.text == button })
        assertTrue(app.failures.toString(), app.failures.isEmpty())
    }

    @Test fun `it opens from the month and goes back to it`() {
        show { AppRoot(app, Tab.STREAK, quiet = true) }
        // On the first of a month nothing of it is kept yet: then it is the month before that can be shared.
        if (words().none { it.text == "Share this month" }) {
            assertEquals(1, LocalDate.now().dayOfMonth)
            val back = nodes().first { it.config.getOrNull(SemanticsActions.OnClick)?.label == "Earlier" }
            rule.runOnUiThread { back.config[SemanticsActions.OnClick].action!!.invoke() }
            settle(3_000)
        }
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
        val reel = MonthReel(c)
        val small = reel.picture(app, 540)
        assertEquals(540 to 960, small.width to small.height)
        val px = IntArray(540 * 960).also { small.readPixels(it) }
        assertTrue("See-through", px.all { it ushr 24 == 255 })
        if (month != 12) return
        val uri = ReelMaker.savePicture(app, reel)
        assertTrue(uri != null && uri.toString().startsWith(MediaStore.Images.Media.EXTERNAL_CONTENT_URI.toString()))
        assertNull("There is no encoder here", ReelMaker.saveFilm(app, reel) { })
        assertFalse(java.io.File(app.cacheDir, "film").exists())
        assertNull(Photos.picture(app, "x") { error("no") })
    }
}

/** The film of a year, for years of every kind. */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = TestApp::class, sdk = [29])
class YearFilmTest(private val kind: String) {
    companion object {
        private fun day(y: Int, m: Int, d: Int) = LocalDate.of(y, m, d)
        private val KINDS: Map<String, Pair<Map<LocalDate, LedgerDay>, LocalDate>> = mapOf(
            "whole" to (days(2026) to day(2027, 1, 1)),
            "leap" to (days(2028) to day(2028, 12, 31)),
            "gaps" to (days(2026, missed = (40..120 step 7).toSet(), mended = setOf(200, 201, 300)) to day(2027, 1, 20)),
            "begun in June" to (days(2026, from = day(2026, 6, 20)) to day(2027, 1, 20)),
            "running" to (days(2026, upTo = day(2026, 9, 11)) to day(2026, 9, 11)),
            "first week" to (days(2026, upTo = day(2026, 1, 7)) to day(2026, 1, 7)),
            "only December" to (days(2026, from = day(2026, 12, 25)) to day(2027, 1, 1)),
            "a month without a day" to (days(2026).filterKeys { it.monthValue != 5 && it.monthValue != 6 } to day(2027, 1, 1)),
            "nothing kept" to (days(2026, missed = (1..366).toSet()) to day(2027, 1, 1)),
        )

        @JvmStatic @ParameterizedRobolectricTestRunner.Parameters(name = "{0}") fun kinds(): List<Array<Any>> = KINDS.keys.map { arrayOf<Any>(it) }
    }

    private val app get() = androidx.test.core.app.ApplicationProvider.getApplicationContext<TestApp>()
    private val days = KINDS.getValue(kind).first
    private val today = KINDS.getValue(kind).second
    private val recap = recap(days, today)

    private fun paint(film: YearFilm, ink: YearInk, t: Float, still: Boolean = false): IntArray {
        val at = ImageBitmap(108, 192)
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(at), Size(108f, 192f)) { with(film) { drawYear(ink, t, still) } }
        return IntArray(108 * 192).also { at.readPixels(it) }
    }

    @Test fun `every moment can be drawn and something always moves`() {
        for (star in listOf(recap.star, 0, 11, 13)) {
            val film = YearFilm(yearCard(recap.copy(star = star), if (star == 0) "" else "Adi", app.model.story), days, today)
            assertTrue("${film.seconds} s", film.seconds in 12f..45f)
            val ink = YearInk(List(12) { null }, null, null, null, null, null, YearFilm.figures(recap.year, null))
            var before: IntArray? = null
            val n = (film.seconds / 0.35f).toInt()
            for (i in 0..n) {
                val now = paint(film, ink, film.seconds * i / n)
                assertTrue("See-through at $i", now.all { it ushr 24 == 255 })
                before?.let { b -> assertTrue("Nothing moved before $i of $n", now.indices.any { now[it] != b[it] }) }
                before = now
            }
            paint(film, ink, 0f, still = true)
        }
    }

    @Test fun `every day is a light, none twice, none that has not come yet`() {
        val film = YearFilm(yearCard(recap, "", app.model.story), days, today)
        val dates = film.days.map { it.date }
        assertEquals(dates.sorted().distinct(), dates)
        assertTrue(dates.containsAll(days.keys) && dates.none { it.isAfter(today) || it.year != recap.year })
        assertEquals(recap.steps, film.days.sumOf { it.steps.toLong() })
        assertEquals(recap.months.sumOf { it.daysCounted }, film.days.count { it.lit })
        assertTrue(YearFilm.figures(recap.year, null).size >= 60)
        // The steps only ever go up, from nothing to all of them.
        val seen = (0..60).map { film.stepsAt(film.seconds * it / 60f) }
        assertEquals(seen.sorted(), seen)
        assertEquals(0L, seen.first())
        assertEquals(recap.steps, seen.last())
    }

    @Test fun `the painter of the phone and the saved picture work too`() {
        if (kind != "gaps") return
        val reel = YearReel(yearCard(recap, "Adi", app.model.story), days, today)
        val paint = reel.painter(app, 216, chip = false, grain = true)
        val at = ImageBitmap(216, 384)
        for (t in listOf(0f, 3f, 9f, 20f, reel.seconds)) CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(at), Size(216f, 384f)) { paint(t, false) }
        val small = reel.picture(app, 540)
        assertEquals(540 to 960, small.width to small.height)
        assertTrue(ReelMaker.savePicture(app, reel).toString().startsWith(MediaStore.Images.Media.EXTERNAL_CONTENT_URI.toString()))
        assertNull("There is no encoder here", ReelMaker.saveFilm(app, reel) { })
    }
}
