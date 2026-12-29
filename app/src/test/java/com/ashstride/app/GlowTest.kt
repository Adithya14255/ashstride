package com.ashstride.app

import com.ashstride.app.ui.components.Glow
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/** Android closes the app when it is asked for a glow of no size. [Glow] sees to that, so every glow has to be asked for there. */
class GlowTest {
    @Test fun `nothing asks Android for a glow by itself`() {
        val main = listOf(File("src/main/java"), File("app/src/main/java")).first { it.isDirectory }
        val by = main.walkTopDown().filter { it.extension == "kt" && it.name != "Glow.kt" }.filter { f ->
            f.readText().let { "radialGradient(" in it || "RadialGradient(" in it || "RadialGradientShader(" in it }
        }.map { it.name }.toList()
        assertEquals("these must use Glow.radial", emptyList<String>(), by)
        assertEquals(true, main.walkTopDown().any { it.name == "${Glow::class.simpleName}.kt" })
    }
}
