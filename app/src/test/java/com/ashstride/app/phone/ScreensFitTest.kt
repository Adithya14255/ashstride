package com.ashstride.app.phone

import com.ashstride.app.domain.ChallengeGenerator
import com.ashstride.app.domain.FeatEngine
import com.ashstride.app.domain.FlameEngine
import com.ashstride.app.domain.LevelCurve
import com.ashstride.app.domain.MeteorShower
import com.ashstride.app.domain.ShardReward
import com.ashstride.app.ui.AppRoot
import com.ashstride.app.ui.SubScreen
import com.ashstride.app.ui.Tab
import com.ashstride.app.ui.celebrate.Celebration
import com.ashstride.app.ui.celebrate.CelebrationOverlay
import com.ashstride.app.ui.journey.OpenPlace
import com.ashstride.app.ui.journey.PlaceScene
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.ParameterizedRobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The pages behind the tabs, the places and the celebrations. */
@RunWith(ParameterizedRobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = TestApp::class, sdk = [34])
class ScreensFitTest(phone: String, fontScale: Float) : FitTest(phone, fontScale) {
    companion object {
        @JvmStatic
        @ParameterizedRobolectricTestRunner.Parameters(name = "{0} text {1}")
        fun phones(): List<Array<Any>> = PHONES
    }

    @Test fun home() {
        show { AppRoot(app, Tab.HOME, quiet = true) }
        val dp = rule.activity.resources.displayMetrics.density
        assertTrue("The clock bar takes no room", words().first { it.node.boundsInRoot.height > 0f }.node.boundsInRoot.top >= 38 * dp)
        check("Home")
        if (phone.startsWith("w364") && fontScale == 1f) assertEquals("Home must fit the screen", 0f, scrollRoom(), 0f)
    }
    @Test fun streak() {
        show { AppRoot(app, Tab.STREAK, quiet = true) }
        check("Streak")
        for (mode in listOf("Calendar", "Year")) { tap(mode); check(mode) }
    }
    @Test fun observatory() { show { AppRoot(app, Tab.SHRINE, quiet = true) }; check("Observatory") }
    @Test fun journey() { show { AppRoot(app, Tab.JOURNEY, quiet = true) }; check("Journey") }
    @Test fun profile() { show { AppRoot(app, Tab.PROFILE, quiet = true) }; check("Profile") }

    @Test fun stats() = page(SubScreen.STATS)
    @Test fun badges() = page(SubScreen.BADGES)
    @Test fun `a badge says what it is for`() {
        show { AppRoot(app, Tab.PROFILE, SubScreen.BADGES, quiet = true) }
        val seen = words().map { it.text }
        val one = app.model.badgeEntries.value.first { it.title in seen }
        assertTrue("${one.title} does not say it: $seen", one.why in seen)
        tap(one.title)
        assertTrue(words().count { it.text == one.why } == 2 && words().any { "earned on" in it.text })
    }
    @Test fun settings() = page(SubScreen.SETTINGS)
    @Test fun stars() = page(SubScreen.TIERS)
    @Test fun cards() = page(SubScreen.CARDS)
    @Test fun menders() = page(SubScreen.MENDERS)
    @Test fun honor() = page(SubScreen.HONOR)
    @Test fun goals() {
        page(SubScreen.GOALS)
        for (span in listOf("Day", "Month", "Year")) { tap(span); check("Goals, $span") }
    }
    @Test fun vigils() = page(SubScreen.VIGILS)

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
        FeatEngine.evaluate(app.model.ledger.value).records.let { r -> r.forEach { all += Celebration.FeatEarned(it) }; all += Celebration.FeatsFound(r) }
        ChallengeGenerator.offersFor(ChallengeGenerator.weekStartFor(app.model.today.value), app.model.ledger.value, 10_000).forEach { all += Celebration.ChallengeWon(it) }
        val shower = MeteorShower(0L, 7_200_000L, java.time.LocalDate.now())
        all += Celebration.MeteorBegins(shower)
        all += Celebration.MeteorBegins(com.ashstride.app.domain.MeteorRules.gentle(java.time.LocalDate.of(2027, 1, 4), java.time.ZoneId.systemDefault()))
        all += Celebration.MeteorBrought(shower, 11_840, 11_721, 148)
        all += Celebration.MeteorBrought(shower, 0, 0, 30)
        for (m in 1..12) all += Celebration.MonthLit(java.time.YearMonth.of(2026, m), if (m % 2 == 0) setOf(3, 28) else emptySet())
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

