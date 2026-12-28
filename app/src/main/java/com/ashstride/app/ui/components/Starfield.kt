package com.ashstride.app.ui.components

import kotlinx.coroutines.delay
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Box
import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.ashstride.app.ui.theme.Sky
import kotlin.math.PI
import kotlin.math.sin

/** True when the person has switched animations off in the system settings (animator duration scale 0). */
@Composable
fun rememberReduceMotion(): Boolean {
    val context = LocalContext.current
    return remember {
        try {
            Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        } catch (e: Exception) {
            false
        }
    }
}

/** A four-pointed star with concave sides, centred on ([cx], [cy]). Used for lit stars and glints. */
fun sparklePath(cx: Float, cy: Float, outer: Float, inner: Float): Path {
    val p = Path()
    for (i in 0 until 8) {
        val r = if (i % 2 == 0) outer else inner
        val a = Math.toRadians(-90.0 + i * 45.0)
        val x = cx + (r * Math.cos(a)).toFloat()
        val y = cy + (r * Math.sin(a)).toFloat()
        if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
    }
    p.close()
    return p
}

private class Speck(val x: Float, val y: Float, val radiusDp: Float, val alpha: Float, val phase: Float)

private val SPECKS: List<Speck> = run {
    val rnd = java.util.Random(11L)
    List(64) {
        Speck(rnd.nextFloat(), rnd.nextFloat(), 0.5f + rnd.nextFloat() * 0.9f, 0.18f + rnd.nextFloat() * 0.40f, rnd.nextFloat())
    }
}

/**
 * The page behind every screen: a dark sky, a little lighter behind its middle, with a faint starfield that twinkles very slowly. The sky is
 * painted once, and the stars only a few times a second: more could not be seen, and a page that scrolls over them needs the time itself.
 * With animations switched off in the system the stars stay still.
 */
@Composable
fun StarfieldBackground(modifier: Modifier = Modifier) {
    val still = rememberReduceMotion()
    val clock = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(still) {
        while (!still) {
            delay(TWINKLE_MS)
            clock.floatValue = (clock.floatValue + TWINKLE_MS / 9000f) % 1f
        }
    }
    Box(modifier) {
        Canvas(Modifier.fillMaxSize().graphicsLayer()) { drawSky() }
        Canvas(Modifier.fillMaxSize().graphicsLayer()) { drawStars(clock.floatValue) }
    }
}

private const val TWINKLE_MS = 150L

/** The night behind everything; [t] runs from 0 to 1 while the stars twinkle once. */
fun DrawScope.drawNight(t: Float) {
    drawSky()
    drawStars(t)
}

private fun DrawScope.drawSky() {
    // A soft glow behind the middle of the page, wider than the screen and fading into the dark above and below.
    val middle = Offset(size.width / 2f, size.height * 0.42f)
    val reach = size.height * 0.60f
    drawRect(Sky.Zenith)
    scale(size.width * 1.2f / reach, 1f, middle) {
        drawRect(
            Brush.radialGradient(0f to Sky.Horizon, 0.48f to Sky.Mid, 1f to Sky.Zenith, center = middle, radius = reach),
            topLeft = Offset(middle.x - reach, middle.y - reach), size = Size(2f * reach, 2f * reach),
        )
    }
}

private fun DrawScope.drawStars(t: Float) {
    for (s in SPECKS) {
        val wave = 0.7f + 0.3f * sin(2.0 * PI * (t + s.phase)).toFloat()
        drawCircle(Sky.Bright.copy(alpha = s.alpha * wave), s.radiusDp.dp.toPx(), Offset(s.x * size.width, s.y * size.height))
    }
}
