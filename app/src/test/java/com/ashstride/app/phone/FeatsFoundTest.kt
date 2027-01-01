package com.ashstride.app.phone

import com.ashstride.app.domain.FeatEngine
import com.ashstride.app.domain.FeatLadder
import com.ashstride.app.ui.celebrate.Celebration
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Somebody with a long history gets ladders that did not exist before: their badges come at once, in one moment, and only one time. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = TestApp::class, sdk = [34])
class FeatsFoundTest : FitTest("w364dp-h800dp-560dpi", 1f) {
    private fun walk(steps: Int) {
        runBlocking { app.db.dayDao().upsertAll(app.db.dayDao().getAll().filter { it.date == app.model.today.value.toString() }.map { it.copy(steps = steps) }) }
        waitFor("the steps") { app.model.ledger.value.last().steps == steps }
    }
    private fun feats() = app.model.celebrations.value.filter { it is Celebration.FeatEarned || it is Celebration.FeatsFound }

    @Test fun `the badges of the past share one moment`() {
        val old = setOf(FeatLadder.DAY_STEPS, FeatLadder.DAY_DISTANCE, FeatLadder.WEEK_STEPS)
        waitFor("the first look") { runBlocking { app.model.uiPrefs.seenFeats() } != null }
        while (app.model.celebrations.value.isNotEmpty()) app.model.dismissCelebration()
        // As 0.22 left it: only the feats of the old ladders are known.
        runBlocking { app.model.uiPrefs.setSeenFeats(FeatEngine.DEFS.filter { it.ladder in old }.map { it.id }.toSet()) }
        walk(6_100)
        waitFor("the badges") { feats().isNotEmpty() }
        val found = feats().single() as Celebration.FeatsFound
        assertTrue("${found.records.map { it.def.id }}", found.records.size > 3 && found.records.none { it.def.ladder in old })
        assertEquals(found.records.maxOf { it.def.honor }, found.finest.def.honor)
        while (app.model.celebrations.value.isNotEmpty()) app.model.dismissCelebration()
        walk(6_200)
        Thread.sleep(600)
        assertEquals(emptyList<Celebration>(), feats())
        // They are on record from now on, and in the list of badges.
        val kept = runBlocking { app.db.badgeDao().getAll() }.map { it.badgeId }
        assertTrue(kept.containsAll(found.records.map { it.def.id }))
        assertTrue(app.model.badgeEntries.value.map { it.badgeId }.containsAll(found.records.map { it.def.id }))
        assertTrue(app.failures.toString(), app.failures.isEmpty())
    }
}
