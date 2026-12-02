package com.ashstride.app.ui.components

import android.provider.Settings
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.ashstride.app.ui.theme.Sky
import com.ashstride.app.ui.theme.Ui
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
    List(40) {
        Speck(rnd.nextFloat(), rnd.nextFloat(), 0.5f + rnd.nextFloat() * 0.8f, 0.10f + rnd.nextFloat() * 0.25f, rnd.nextFloat())
    }
}

/**
 * The page behind every screen: a midnight gradient with a faint, sparse starfield (about 40 stars, never brighter than 35%) that twinkles very slowly. With animations
 * switched off in the system the stars stay still.
 */
@Composable
fun StarfieldBackground(modifier: Modifier = Modifier) {
    val reduce = rememberReduceMotion()
    val transition = rememberInfiniteTransition(label = "twinkle")
    val clock = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Restart),
        label = "twinkleClock",
    )
    Canvas(modifier) {
        drawRect(Brush.verticalGradient(listOf(Ui.BgTop, Ui.BgMid, Ui.BgBottom)))
        val t = if (reduce) 0f else clock.value
        for (s in SPECKS) {
            val wave = 0.7f + 0.3f * sin(2.0 * PI * (t + s.phase)).toFloat()
            drawCircle(Sky.Bright.copy(alpha = s.alpha * wave), s.radiusDp.dp.toPx(), Offset(s.x * size.width, s.y * size.height))
        }
    }
}

