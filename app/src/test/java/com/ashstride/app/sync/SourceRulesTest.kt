package com.ashstride.app.sync

import com.ashstride.app.data.db.StepBucket
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SourceRulesTest {
    private val spn = "com.android.healthconnect.phone.jd5bdd37e1a8d3667a05d0abebfc4a89e"

    @Test fun `the phone's own steps are one source under both of their names`() {
        assertTrue(SourceRules.isPhone("android"))
        assertTrue(SourceRules.isPhone(spn))
        assertFalse(SourceRules.isPhone("com.android.healthconnect.controller"))
        assertFalse(SourceRules.isPhone("com.oneplus.health.international"))
        val g = SourceRules.group(listOf(StepSource("android", 4_000, 0), StepSource(spn, 3_000, 3_000), StepSource("com.strava", 6_000, 100)))
        assertEquals(listOf(StepSource("android", 7_000, 3_000), StepSource("com.strava", 6_000, 100)), g)
    }

    @Test fun `both names are read, another source only by its own`() {
        assertEquals(setOf("android", spn), SourceRules.names("android", setOf(spn)))
        assertEquals(setOf("android", spn), SourceRules.names(spn, setOf(spn)))
        assertEquals(setOf("com.oneplus.health"), SourceRules.names("com.oneplus.health", setOf(spn)))
    }

    @Test fun `auto takes the busiest source first and then stays with it`() {
        val a = StepSource("a", 50_000, 9_000)
        val b = StepSource("b", 60_000, 12_000)
        assertEquals("b", SourceRules.auto(null, listOf(b, a)))
        assertEquals("a", SourceRules.auto("a", listOf(b, a)))
        assertNull(SourceRules.auto(null, emptyList()))
    }

    @Test fun `auto leaves a source that has gone silent, but not for a handful of steps`() {
        val gone = StepSource("a", 50_000, 0)
        assertEquals("b", SourceRules.auto("a", listOf(gone, StepSource("b", 9_000, 9_000))))
        assertEquals("a", SourceRules.auto("a", listOf(gone, StepSource("b", 300, 300))))
        assertEquals("a", SourceRules.auto("a", emptyList()))
    }

    @Test fun `a phone source kept under its old name is not silent when it writes under the new one`() {
        val g = SourceRules.group(listOf(StepSource(spn, 40_000, 9_000), StepSource("com.fitbit.FitbitMobile", 41_000, 9_500)))
        assertEquals("android", SourceRules.auto("android", g))
        assertEquals("android", SourceRules.auto(spn, g))
    }

    // ---- the phone's own recorder ----

    private val day = LocalDate.of(2026, 12, 1)
    private val q = 900_000L
    private fun b(slot: Long, steps: Int) = StepBucket(slot * q, steps)
    private fun join(old: List<StepBucket>, new: List<StepBucket>) = SyncPlanner.joinBuckets(old, new) { day.plusDays(it / (96 * q)) }

    @Test fun `a later reading that moved steps to the next quarter is not counted on top`() {
        assertEquals(listOf(b(10, 300), b(11, 200)), join(listOf(b(10, 500)), listOf(b(10, 300), b(11, 200))))
    }

    @Test fun `a recorder started again in the middle of the day takes nothing away`() {
        val joined = join(listOf(b(30, 1_500), b(31, 1_500)), listOf(b(60, 2_000), b(61, 2_500)))
        assertEquals(7_500, joined.sumOf { it.steps })
    }

    @Test fun `a recorder that forgot part of the day keeps the fuller of every quarter`() {
        val joined = join(listOf(b(30, 100), b(31, 1_500), b(32, 900)), listOf(b(30, 100), b(32, 1_000)))
        assertEquals(listOf(b(30, 100), b(31, 1_500), b(32, 1_000)), joined)
    }

    @Test fun `days the recorder says nothing about stay as they are`() {
        val old = listOf(b(5, 700), b(96 + 5, 800))
        assertEquals(old, join(old, emptyList()))
        assertEquals(listOf(b(5, 700), b(96 + 5, 900)), join(old, listOf(b(96 + 5, 900))))
    }

    // ---- advice for each make of phone ----

    @Test fun `every make gets its own advice and always the Health Connect line`() {
        val makers = listOf("OnePlus" to "OnePlus", "OPPO" to "OPPO", "Nothing" to "Nothing", "Nothing" to "CMF", "samsung" to "samsung", "Xiaomi" to "Redmi", "Google" to "google", "" to "")
        for ((m, name) in makers) {
            val care = PhoneCare.forPhone(m, name)
            assertTrue(care.steps.size >= 2)
            assertTrue(care.steps.last().contains("Health Connect"))
        }
        assertTrue(PhoneCare.forPhone("OnePlus", "OnePlus").intro.startsWith("OxygenOS"))
        assertTrue(PhoneCare.forPhone("Nothing", "Nothing").intro.startsWith("Nothing OS"))
        assertTrue(PhoneCare.forPhone("Google", "google").intro.startsWith("Android"))
    }
}
