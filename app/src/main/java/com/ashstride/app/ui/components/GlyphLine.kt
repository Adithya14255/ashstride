package com.ashstride.app.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asComposePath

/** A word as outlines: a path for every letter, where each letter starts, and how wide the word is. The baseline is at y = 0. */
class GlyphLine(val letters: List<Path>, val starts: FloatArray, val width: Float) {
    /** The whole word as one shape. */
    val whole: Path = Path().apply { letters.forEach { addPath(it) } }

    companion object {
        fun of(text: String, face: Typeface?, px: Float): GlyphLine {
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            paint.typeface = face
            paint.textSize = px
            // Measured from the front each time, so that the spacing of every pair of letters is kept.
            val starts = FloatArray(text.length) { paint.measureText(text, 0, it + 1) - paint.measureText(text, it, it + 1) }
            val letters = text.indices.map { i -> android.graphics.Path().also { paint.getTextPath(text, i, i + 1, starts[i], 0f, it) }.asComposePath() }
            return GlyphLine(letters, starts, paint.measureText(text))
        }
    }
}
