package com.ashstride.app.ui.tiers

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StarGalleryTest {
    /** The gold dust says something about the streak, not about a star, so the list shows it on every star or on none. */
    @Test fun `every star in the list is drawn in the same form`() {
        for (total in listOf(0, 1, 7, 59, 100, 250, 489, 1_000, 2_000, 5_000)) for (mended in listOf(true, false)) for (pure in listOf(0, 400)) {
            val forms = flameGalleryEntries(total, mended, pure).map { it.info.hasMendSeam to it.info.pure }.toSet()
            assertEquals("day $total, mended $mended", setOf(mended to false), forms)
        }
    }

    @Test fun `the list opens the stars reached and no other`() {
        val list = flameGalleryEntries(250, true)
        assertTrue(list.any { it.reached } && list.any { !it.reached })
        assertEquals(list.map { it.reached }.sortedDescending(), list.map { it.reached })
    }
}
