package com.ashstride.app.ui.theme

import androidx.compose.ui.graphics.toArgb
import com.ashstride.app.domain.FlameEngine
import com.ashstride.app.ui.components.starPalette
import java.io.File
import org.junit.Assert.assertTrue
import org.junit.Test

/** The system draws the eclipse from a file before the app runs; it must have the very colours the opening goes on with. */
class EclipseColoursTest {
    private val res = listOf(File("src/main/res"), File("app/src/main/res")).first { it.exists() }

    @Test
    fun everyStarHasItsOwnEclipse() {
        val themes = File(res, "values-v31/themes.xml").readText()
        for (star in 0 until FlameEngine.STAR_COUNT) {
            val file = File(res, "drawable-v31/eclipse_$star.xml").readText()
            val tones = Accent.tones(starPalette(star).base)
            fun hex(c: androidx.compose.ui.graphics.Color) = "%06X".format(c.toArgb() and 0xFFFFFF)
            assertTrue("star $star", file.contains("#8C" + hex(tones.mid)) && file.contains("#FF" + hex(tones.hot)) && file.contains("#40" + hex(tones.deep)))
            assertTrue(themes.contains("Theme.Ashstride.Star$star\"") && themes.contains("@drawable/eclipse_$star<"))
        }
    }
}
