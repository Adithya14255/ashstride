package com.ashstride.app.ui.components

import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.ashstride.app.domain.FlameInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Stars that stand still, as pictures. A page with many small stars on it (a month of days, a row to choose from) shows these: they are
 * drawn once, off the screen, and cost nothing while the page scrolls.
 */
object StarStills {
    private val cache = object : LruCache<String, ImageBitmap>(24 * 1024) {
        override fun sizeOf(key: String, value: ImageBitmap): Int = (value.width * value.height / 256).coerceAtLeast(1)
    }

    private fun name(f: FlameInfo, px: Int) = "${f.star}${if (f.pure) "p" else if (f.hasMendSeam) "m" else ""}@$px"

    fun cached(f: FlameInfo, px: Int): ImageBitmap? = cache.get(name(f, px))

    /** The star of [f] in a picture of [px] by [px] pixels. Takes a moment the first time: not for the thread that draws. */
    fun load(f: FlameInfo, px: Int): ImageBitmap = cached(f, px) ?: draw(f, px).also { cache.put(name(f, px), it) }

    private fun draw(f: FlameInfo, px: Int): ImageBitmap {
        ShaderPaint.compile(StarShaders.star(f.star))?.let { shader -> chipPicture(px, px) { drawShaderStar(shader, f, 7f) }?.let { return it } }
        return ImageBitmap(px, px).also {
            CanvasDrawScope().draw(Density(px / 100f), LayoutDirection.Ltr, Canvas(it), Size(px.toFloat(), px.toFloat())) { drawStar(f, 0.5f, 0.4f, 0.8f, 0.3f, 0.2f, true) }
        }
    }
}

/** The picture of the star of [f], or null while it is being drawn. */
@Composable
fun rememberStarStill(f: FlameInfo, px: Int): ImageBitmap? = key(f.star, f.pure, f.hasMendSeam, px) {
    val picture by produceState(StarStills.cached(f, px)) {
        if (value == null) value = withContext(Dispatchers.Default) { StarStills.load(f, px) }
    }
    picture
}
