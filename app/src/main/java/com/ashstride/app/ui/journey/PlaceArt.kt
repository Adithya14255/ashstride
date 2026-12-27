package com.ashstride.app.ui.journey

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.ashstride.app.ui.components.NewArt
import com.ashstride.app.ui.components.rememberArt
import com.ashstride.app.ui.components.sparklePath
import com.ashstride.app.ui.theme.Sky

/** Every picture of a place is this wide for its height. */
private const val PICTURE_ASPECT = 1.6f

/** Where the traveller's lantern is in each picture, as a fraction of its width and height: the "you are here" point. */
private val LANTERNS = floatArrayOf(
    0.342f, 0.567f, 0.536f, 0.740f, 0.390f, 0.579f, 0.545f, 0.674f, 0.489f, 0.636f, 0.546f, 0.662f,
    0.297f, 0.581f, 0.538f, 0.671f, 0.486f, 0.545f, 0.533f, 0.564f, 0.539f, 0.771f, 0.526f, 0.678f,
    0.343f, 0.550f, 0.527f, 0.616f, 0.537f, 0.610f, 0.472f, 0.742f, 0.538f, 0.624f, 0.577f, 0.638f,
    0.528f, 0.706f, 0.360f, 0.715f, 0.521f, 0.772f, 0.540f, 0.803f, 0.502f, 0.746f, 0.518f, 0.803f,
)

private fun lantern(index: Int): Offset {
    val i = index.coerceIn(0, LANTERNS.size / 2 - 1)
    return Offset(LANTERNS[i * 2], LANTERNS[i * 2 + 1])
}

/** How a picture lies in a box: it fills it, keeps its shape, and holds the lantern as near the middle as the edges allow. */
class PlaceFrame(box: Size, index: Int, zoom: Float = 1f) {
    val width: Float
    val height: Float
    val left: Float
    val top: Float
    /** The lantern, in the pixels of the box. */
    val you: Offset

    init {
        val fill = maxOf(box.width, box.height * PICTURE_ASPECT) * zoom
        width = fill
        height = fill / PICTURE_ASPECT
        val l = lantern(index)
        left = (box.width / 2f - l.x * width).coerceIn(box.width - width, 0f)
        top = (box.height * 0.62f - l.y * height).coerceIn(box.height - height, 0f)
        you = Offset(left + l.x * width, top + l.y * height)
    }
}

/** Dark and nearly grey: a place nobody has reached yet. */
private val UNSEEN_FILTER = ColorFilter.colorMatrix(
    ColorMatrix().apply { setToSaturation(0.25f); timesAssign(ColorMatrix().apply { setToScale(0.42f, 0.46f, 0.62f, 1f) }) },
)

/** The picture of place [index]. Until the pictures are in the app it shows the drawn view of the chapter instead. */
@Composable
fun PlacePicture(index: Int, chapterId: String, modifier: Modifier = Modifier, large: Boolean = false, unseen: Boolean = false, zoom: () -> Float = { 1f }) {
    val small = rememberArt(NewArt.place(index), 400)
    // The small picture stands in while the big one is read.
    val picture = (if (large) rememberArt(NewArt.place(index), 1600) else null) ?: small
    Canvas(modifier.clipToBounds()) {
        if (picture == null) {
            drawChapterPanorama(chapterId, fogged = unseen)
        } else {
            val f = PlaceFrame(size, index, zoom())
            drawImage(
                picture,
                srcSize = IntSize(picture.width, picture.height),
                dstOffset = IntOffset(f.left.toInt(), f.top.toInt()),
                dstSize = IntSize(f.width.toInt() + 1, f.height.toInt() + 1),
                colorFilter = if (unseen) UNSEEN_FILTER else null,
                filterQuality = FilterQuality.High,
            )
        }
    }
}

/** The mark that means "you": a small bright star with rings spreading from it. [pulse] runs 0 to 1 and round again. */
fun DrawScope.drawYou(at: Offset, pulse: Float, strength: Float = 1f) {
    for (k in 0..1) {
        val p = (pulse + 0.5f * k) % 1f
        drawCircle(Sky.Dust.copy(alpha = 0.75f * (1f - p) * strength), (7f + 25f * p).dp.toPx(), at, style = Stroke((1.8f - p).dp.toPx()))
    }
    val r = 22.dp.toPx()
    drawCircle(Brush.radialGradient(listOf(Sky.Dust.copy(alpha = 0.55f * strength), Color.Transparent), at, r), r, at)
    drawPath(sparklePath(at.x, at.y, 9.dp.toPx() * strength, 2.8.dp.toPx() * strength), Color.White.copy(alpha = strength))
}
