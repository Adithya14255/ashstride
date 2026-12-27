package com.ashstride.app.ui.profile

import com.ashstride.app.domain.Words
import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.ashstride.app.ui.theme.Sky
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.ashstride.app.ui.components.NewArt
import com.ashstride.app.ui.components.drawMendSeam
import com.ashstride.app.ui.components.inkOf
import com.ashstride.app.ui.components.medalName
import com.ashstride.app.ui.components.drawShaderStar
import com.ashstride.app.ui.components.rememberArt
import com.ashstride.app.ui.components.rememberShaderTime
import com.ashstride.app.ui.components.rememberStarShader
import com.ashstride.app.ui.journey.PlaceFrame
import com.ashstride.app.domain.BadgeKind
import com.ashstride.app.domain.BadgeRim
import com.ashstride.app.domain.FlameInfo
import com.ashstride.app.domain.Tier
import com.ashstride.app.ui.Fmt
import com.ashstride.app.ui.components.FlameShapes
import com.ashstride.app.ui.components.CrystalPalette
import com.ashstride.app.ui.components.crystalPalette
import com.ashstride.app.ui.components.drawStar
import com.ashstride.app.ui.components.flameTierLabel
import com.ashstride.app.ui.components.rimColor
import com.ashstride.app.ui.theme.Gilt
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/** One showcase badge on the card. */
data class CardBadge(val glyph: String, val kind: BadgeKind, val rim: BadgeRim, val stitched: Boolean) {
    /** The file of its picture. */
    val art: String get() = NewArt.badge(medalName(kind, rim, locked = false))
}

/** Everything printed on the card and the stat sheet. Built in ProfileScreen from the same state the rest of the app uses. */
data class CardData(
    val name: String,
    val title: String,
    val rankTitle: String,
    val tier: Tier,
    val level: Int,
    val xpInto: Long,
    val xpFor: Long,
    val totalXp: Long,
    val flame: FlameInfo,
    val flameName: String,
    val streakTotal: Int,
    val streakPure: Int,
    val streakBest: Int,
    val totalSteps: Long,
    val totalKm: Double,
    val bestDay: Int,
    val journeyPct: Int,
    val chapter: String,
    val trialsWon: Int,
    val legendaryWon: Int,
    val mendersUsed: Int,
    val badgesEarned: Int,
    val showcase: List<CardBadge>,
    val goal: Int,
    val daysWalked: Int,
    /** The place you stand at, or passed last: its picture is behind the card. */
    val placeIndex: Int,
    val placeName: String,
)

/** What the card shows in its window: the [picture] of the place [index], and the star over it. Without a picture it is night. */
class CardScene(val picture: ImageBitmap?, val index: Int, val star: (DrawScope.() -> Unit)?)

/** The picture of a place over the area [l], [t], [w], [h], held so that its lantern is near the middle. */
private fun DrawScope.drawPlace(scene: CardScene, l: Float, t: Float, w: Float, h: Float) {
    val picture = scene.picture ?: return
    val f = PlaceFrame(Size(w, h), scene.index)
    clipRect(l, t, l + w, t + h) {
        drawImage(
            picture, srcSize = IntSize(picture.width, picture.height),
            dstOffset = IntOffset((l + f.left).toInt(), (t + f.top).toInt()), dstSize = IntSize(f.width.toInt() + 1, f.height.toInt() + 1),
            filterQuality = FilterQuality.High,
        )
    }
}

/** A star that was painted beforehand, with its mending thread. */
internal fun DrawScope.drawCardStar(star: ImageBitmap, info: FlameInfo) {
    drawImage(star, srcSize = IntSize(star.width, star.height), dstSize = IntSize(size.width.toInt(), size.height.toInt()), filterQuality = FilterQuality.High)
    if (info.hasMendSeam) drawMendSeam()
}

/** Design size of the card face; every coordinate below is in these units and scales with the canvas. */
private const val FACE_W = 1000f
private const val FACE_H = 1400f

/** Design size of the stat panel. */
private const val PANEL_W = 1000f
private const val PANEL_H = 1060f

private const val TAU = 6.2831855f

/** Even, unordered places from 0 to 1 for the glint [i]. */
private fun scatter(i: Int, step: Float): Float = (0.37f + (i + 1) * step) % 1f

private fun flavor(t: Tier): String = when (t) {
    Tier.WANDERER -> "Every road starts under a single star."
    Tier.PATHFINDER -> "The trail remembers those who keep walking."
    Tier.RANGER -> "Wind, rain, weather: all of it is just distance."
    Tier.TRAILBLAZER -> "Where you walked, others will follow."
    Tier.VANGUARD -> "The stars do not ask if you are ready."
    Tier.WARDEN -> "Keeper of the long watch and the longer road."
    Tier.PARAGON -> "The sky follows wherever you lead."
    Tier.IMMORTAL -> "Even the ashes walk beside you now."
}

/** Next round lifetime-step milestone above [total], the same ladder the badges use. */
private fun nextStepGoal(total: Long): Long {
    val ladder = longArrayOf(100_000L, 250_000L, 500_000L, 1_000_000L, 2_500_000L, 5_000_000L, 10_000_000L)
    for (m in ladder) if (total < m) return m
    return (total / 5_000_000L + 1L) * 5_000_000L
}

private fun compact(v: Long): String = when {
    v >= 1_000_000L -> String.format(java.util.Locale.US, "%.1fM", v / 1_000_000.0)
    v >= 10_000L -> String.format(java.util.Locale.US, "%.0fk", v / 1_000.0)
    else -> Fmt.n(v)
}

// ---------------------------------------------------------------------------------------------------------
// Small drawing helpers
// ---------------------------------------------------------------------------------------------------------

/** Writes one line, smaller if it is wider than [maxW], and gives back how wide it came out. */
private fun DrawScope.txt(
    s: String,
    x: Float,
    y: Float,
    size: Float,
    color: Color,
    bold: Boolean = false,
    serif: Boolean = true,
    italic: Boolean = false,
    align: Paint.Align = Paint.Align.LEFT,
    maxW: Float = 0f,
    spacing: Float = 0f,
    displayTf: Typeface? = null,
    labelTf: Typeface? = null,
): Float {
    var drawn = 0f
    drawIntoCanvas { c ->
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val style = if (bold && italic) Typeface.BOLD_ITALIC else if (bold) Typeface.BOLD else if (italic) Typeface.ITALIC else Typeface.NORMAL
        val base = when {
            serif && displayTf != null -> Typeface.create(displayTf, style)
            !serif && labelTf != null -> Typeface.create(labelTf, style)
            else -> Typeface.create(if (serif) Typeface.SERIF else Typeface.SANS_SERIF, style)
        }
        p.typeface = base
        p.fontFeatureSettings = "lnum"
        p.textSize = size
        p.letterSpacing = spacing
        p.color = color.toArgb()
        p.textAlign = align
        drawn = p.measureText(s)
        if (maxW > 0f && drawn > maxW) {
            p.textSize = size * maxW / drawn
            drawn = maxW
        }
        c.nativeCanvas.drawText(s, x, y, p)
    }
    return drawn
}

private fun chamfer(l: Float, t: Float, r: Float, b: Float, c: Float): Path {
    val p = Path()
    p.moveTo(l + c, t)
    p.lineTo(r - c, t)
    p.lineTo(r, t + c)
    p.lineTo(r, b - c)
    p.lineTo(r - c, b)
    p.lineTo(l + c, b)
    p.lineTo(l, b - c)
    p.lineTo(l, t + c)
    p.close()
    return p
}

/** A banner: a long hexagon with pointed ends. */
private fun plate(l: Float, t: Float, r: Float, b: Float, point: Float): Path {
    val mid = (t + b) / 2f
    val p = Path()
    p.moveTo(l, mid)
    p.lineTo(l + point, t)
    p.lineTo(r - point, t)
    p.lineTo(r, mid)
    p.lineTo(r - point, b)
    p.lineTo(l + point, b)
    p.close()
    return p
}

private fun diamondPath(cx: Float, cy: Float, r: Float): Path {
    val p = Path()
    p.moveTo(cx, cy - r * 1.25f)
    p.lineTo(cx + r, cy)
    p.lineTo(cx, cy + r * 1.25f)
    p.lineTo(cx - r, cy)
    p.close()
    return p
}

private fun DrawScope.metal(shift: Float, l: Float, t: Float, r: Float, b: Float): Brush =
    Brush.linearGradient(
        Gilt.Metal,
        start = Offset(l + (r - l) * (shift - 0.7f), t),
        end = Offset(l + (r - l) * (shift + 0.7f), b),
        tileMode = TileMode.Mirror,
    )

private fun DrawScope.diamond(cx: Float, cy: Float, r: Float, fill: Brush, u: Float) {
    val p = diamondPath(cx, cy, r)
    drawPath(p, fill)
    drawPath(p, Color.Black.copy(alpha = 0.45f), style = Stroke(1.5f * u, join = StrokeJoin.Round))
}

private fun DrawScope.sparkle(x: Float, y: Float, s: Float, a: Float, c: Color, lw: Float) {
    if (a <= 0.02f) return
    val col = c.copy(alpha = a.coerceIn(0f, 1f))
    drawLine(col, Offset(x - s, y), Offset(x + s, y), strokeWidth = lw, cap = StrokeCap.Round)
    drawLine(col, Offset(x, y - s * 1.3f), Offset(x, y + s * 1.3f), strokeWidth = lw, cap = StrokeCap.Round)
    drawCircle(col, radius = lw * 1.2f, center = Offset(x, y))
}

private fun DrawScope.starShape(cx: Float, cy: Float, r: Float, color: Color) {
    val p = Path()
    for (i in 0 until 10) {
        val rr = if (i % 2 == 0) r else r * 0.45f
        val a = -PI / 2.0 + i * PI / 5.0
        val x = cx + rr * cos(a).toFloat()
        val y = cy + rr * sin(a).toFloat()
        if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
    }
    p.close()
    drawPath(p, color)
}

/** A plain horizontal rule with a diamond in the middle. */
private fun DrawScope.divider(l: Float, r: Float, y: Float, u: Float, shift: Float) {
    val mid = (l + r) / 2f
    drawLine(Gilt.Line.copy(alpha = 0.85f), Offset(l, y), Offset(mid - 32f * u, y), strokeWidth = 2f * u)
    drawLine(Gilt.Line.copy(alpha = 0.85f), Offset(mid + 32f * u, y), Offset(r, y), strokeWidth = 2f * u)
    diamond(mid, y, 11f * u, metal(shift, mid - 24f * u, y - 12f * u, mid + 24f * u, y + 12f * u), u)
    sparkle(mid, y, 14f * u, 0.55f, Gilt.GoldBright, 1.2f * u)
}

/** L-shaped gold brackets at the four inner corners of the card face. */
private fun DrawScope.cornerBrackets(l: Float, t: Float, r: Float, b: Float, u: Float, len: Float = 52f) {
    val col = Gilt.GoldMid.copy(alpha = 0.75f)
    val stroke = 2.5f * u
    val il = l + 22f * u
    val it = t + 22f * u
    val ir = r - 22f * u
    val ib = b - 22f * u
    val L = len * u
    drawLine(col, Offset(il, it), Offset(il + L, it), stroke)
    drawLine(col, Offset(il, it), Offset(il, it + L), stroke)
    drawLine(col, Offset(ir, it), Offset(ir - L, it), stroke)
    drawLine(col, Offset(ir, it), Offset(ir, it + L), stroke)
    drawLine(col, Offset(il, ib), Offset(il + L, ib), stroke)
    drawLine(col, Offset(il, ib), Offset(il, ib - L), stroke)
    drawLine(col, Offset(ir, ib), Offset(ir - L, ib), stroke)
    drawLine(col, Offset(ir, ib), Offset(ir, ib - L), stroke)
}

/** A tiny regal crown above the arch keystone. */
private fun DrawScope.archCrown(cx: Float, cy: Float, u: Float, shift: Float) {
    val gem = metal(shift, cx - 30f * u, cy - 20f * u, cx + 30f * u, cy + 20f * u)
    val spikes = floatArrayOf(0f, -18f, -10f, -14f, 10f, -14f, 18f, -10f)
    val p = Path()
    p.moveTo(cx + spikes[0] * u, cy + spikes[1] * u)
    for (i in 2 until spikes.size step 2) p.lineTo(cx + spikes[i] * u, cy + spikes[i + 1] * u)
    p.close()
    drawPath(p, Brush.verticalGradient(listOf(Gilt.GoldBright, Gilt.GoldDeep), startY = cy - 20f * u, endY = cy + 6f * u))
    drawPath(p, gem, style = Stroke(2f * u, join = StrokeJoin.Round))
    diamond(cx, cy - 16f * u, 5f * u, gem, u)
}

/** Faint cosmic orbit ellipses behind the flame, echoing the Home screen. */
private fun DrawScope.cosmicOrbits(cx: Float, cy: Float, rx: Float, ry: Float, u: Float, pal: CrystalPalette, t: Float) {
    val tilt = -0.22f
    val ct = cos(tilt)
    val st = sin(tilt)
    fun point(th: Float, scale: Float): Offset {
        val x = rx * scale * cos(th)
        val y = ry * scale * sin(th)
        return Offset(cx + x * ct - y * st, cy + x * st + y * ct)
    }
    val path = Path()
    for (i in 0..72) {
        val th = TAU * i / 72f
        val o = point(th, 1f)
        if (i == 0) path.moveTo(o.x, o.y) else path.lineTo(o.x, o.y)
    }
    path.close()
    drawPath(path, Sky.Dust.copy(alpha = 0.22f), style = Stroke(1.4f * u))
    drawPath(path, Sky.Fire.copy(alpha = 0.14f + 0.06f * sin(TAU * t)), style = Stroke(0.8f * u))
    val inner = Path()
    for (i in 0..48) {
        val th = TAU * i / 48f + 0.4f
        val o = point(th, 0.72f)
        if (i == 0) inner.moveTo(o.x, o.y) else inner.lineTo(o.x, o.y)
    }
    drawPath(inner, pal.glow.copy(alpha = 0.12f), style = Stroke(1f * u, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f * u, 10f * u))))
}

/** Bundled editorial fonts for card text (screen and export). */
object CardFonts {
    fun display(context: Context): Typeface? = com.ashstride.app.ui.theme.AppFonts.display(context)
    fun label(context: Context): Typeface? = com.ashstride.app.ui.theme.AppFonts.label(context)
}

/** Vertical lantern pilaster beside the arch window. */
private fun DrawScope.lanternPilaster(x: Float, yTop: Float, yBot: Float, u: Float, shift: Float, facingLeft: Boolean) {
    val w = 28f * u
    val col = Gilt.GoldMid.copy(alpha = 0.65f)
    val x0 = if (facingLeft) x else x - w
    drawRoundRect(Gilt.NightLift.copy(alpha = 0.9f), Offset(x0, yTop), Size(w, yBot - yTop), CornerRadius(4f * u))
    drawRoundRect(metal(shift, x0, yTop, x0 + w, yBot), Offset(x0, yTop), Size(w, yBot - yTop), CornerRadius(4f * u), style = Stroke(2f * u))
    val cy = (yTop + yBot) / 2f
    val lx = x0 + w / 2f
    drawPath(FlameShapes.silhouetteIn(lx - 7f * u, cy - 22f * u, 14f * u, 28f * u), Sky.Fire.copy(alpha = 0.75f))
    for (k in 0 until 4) {
        val yy = yTop + 36f * u + k * (yBot - yTop - 72f * u) / 3f
        drawLine(col, Offset(x0 + 4f * u, yy), Offset(x0 + w - 4f * u, yy), strokeWidth = 1f * u)
    }
}

/** A garland of stars and hairlines along the upper inner edge of the card. */
private fun DrawScope.constellationGarland(w: Float, u: Float, y: Float, t: Float) {
    val l = 120f * u
    val r = w - 120f * u
    drawLine(Sky.DustLine.copy(alpha = 0.35f), Offset(l, y), Offset(r, y), strokeWidth = 1f * u, pathEffect = PathEffect.dashPathEffect(floatArrayOf(4f * u, 8f * u)))
    val n = 7
    for (i in 0 until n) {
        val fx = l + (r - l) * i / (n - 1).toFloat()
        val pulse = 0.45f + 0.55f * sin(TAU * (t + i * 0.13f))
        sparkle(fx, y, (5f + (i % 2)) * u, pulse, if (i == 3) Gilt.GoldBright else Sky.Bright, 1.2f * u)
    }
}

/** Small tier vignette in a card margin (emblem silhouette). */
private fun DrawScope.tierVignette(tier: Tier, cx: Float, cy: Float, u: Float) {
    val col = when (tier) {
        Tier.WANDERER, Tier.PATHFINDER -> Sky.Muted
        Tier.RANGER, Tier.TRAILBLAZER -> Sky.Silver
        Tier.VANGUARD, Tier.WARDEN -> Sky.Dust
        Tier.PARAGON -> Gilt.GoldBright
        Tier.IMMORTAL -> Sky.Fire
    }
    when (tier.ordinal % 4) {
        0 -> {
            drawLine(col.copy(alpha = 0.5f), Offset(cx - 18f * u, cy + 10f * u), Offset(cx, cy - 16f * u), 2f * u)
            drawLine(col.copy(alpha = 0.5f), Offset(cx + 18f * u, cy + 10f * u), Offset(cx, cy - 16f * u), 2f * u)
            drawCircle(col.copy(alpha = 0.35f), 4f * u, Offset(cx, cy - 18f * u))
        }
        1 -> {
            val p = Path()
            p.moveTo(cx - 20f * u, cy + 12f * u)
            p.quadraticTo(cx, cy - 18f * u, cx + 20f * u, cy + 12f * u)
            drawPath(p, col.copy(alpha = 0.45f), style = Stroke(2f * u))
        }
        2 -> starShape(cx, cy, 14f * u, col.copy(alpha = 0.5f))
        else -> {
            drawPath(FlameShapes.silhouetteIn(cx - 10f * u, cy - 18f * u, 20f * u, 36f * u), col.copy(alpha = 0.55f))
        }
    }
}

/** Winding road with waypoints for the stat panel, filled to [journeyPct]. */
private fun DrawScope.roadIllustration(l: Float, r: Float, y: Float, u: Float, journeyPct: Int, t: Float) {
    fun roadPoints(steps: Int): List<Offset> {
        val out = ArrayList<Offset>(steps + 1)
        for (i in 0..steps) {
            val p = i / steps.toFloat()
            val x = l + (r - l) * p
            val bump = when {
                p < 0.5f -> sin(p * PI.toFloat()) * 14f * u
                else -> sin((1f - p) * PI.toFloat()) * 10f * u
            }
            out.add(Offset(x, y + bump))
        }
        return out
    }
    val pts = roadPoints(32)
    val road = Path()
    road.moveTo(pts[0].x, pts[0].y)
    for (i in 1 until pts.size) road.lineTo(pts[i].x, pts[i].y)
    drawPath(road, Sky.Muted.copy(alpha = 0.28f), style = Stroke(3f * u, cap = StrokeCap.Round))
    val frac = (journeyPct / 100f).coerceIn(0f, 1f)
    if (frac > 0.02f) {
        val end = (pts.size * frac).toInt().coerceIn(2, pts.size - 1)
        val done = Path()
        done.moveTo(pts[0].x, pts[0].y)
        for (i in 1..end) done.lineTo(pts[i].x, pts[i].y)
        drawPath(done, Sky.Dust.copy(alpha = 0.88f), style = Stroke(4f * u, cap = StrokeCap.Round))
    }
    for (i in 0 until 5) {
        val tx = l + (r - l) * (i / 4f)
        val ty = y + sin(i * 1.2f + t * 0.5f) * 6f * u
        val lit = i / 4f <= frac
        drawCircle(if (lit) Sky.Dust else Sky.Muted.copy(alpha = 0.5f), if (lit) 4f * u else 2.5f * u, Offset(tx, ty))
    }
    drawPath(FlameShapes.silhouetteIn(l + (r - l) * frac - 6f * u, y - 20f * u, 12f * u, 16f * u), Sky.Fire.copy(alpha = 0.9f))
}

/** Star chart + export backdrop behind the card and panel on the saved PNG. */
private fun DrawScope.exportBackdrop(w: Float, h: Float, u: Float) {
    drawRect(Brush.radialGradient(listOf(Sky.Mid, Sky.Zenith, Color.Black), center = Offset(w * 0.38f, h * 0.45f), radius = w * 0.85f), Offset.Zero, Size(w, h))
    for (i in 0 until 90) {
        val x = ((i * 7919) % 1000) / 1000f * w
        val y = ((i * 104729) % 1000) / 1000f * h
        drawCircle(Sky.Bright.copy(alpha = 0.06f + 0.14f * ((i % 7) / 7f)), 0.8f * u + (i % 3) * 0.5f * u, Offset(x, y))
    }
    val band = Path()
    band.moveTo(w * 0.08f, h * 0.72f)
    band.cubicTo(w * 0.35f, h * 0.55f, w * 0.55f, h * 0.78f, w * 0.92f, h * 0.62f)
    drawPath(band, Sky.DustLine.copy(alpha = 0.2f), style = Stroke(1.5f * u, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f * u, 14f * u))))
}

// ---------------------------------------------------------------------------------------------------------
// The card face
// ---------------------------------------------------------------------------------------------------------

/**
 * The card: a gilded frame with chamfered corners, a name plate, a rank ribbon with one star per gem of the
 * tier, an arched window holding the live flame, a plate with the flame's name and the streak, and a line of
 * flavour. Drawn into a box of [w] x [h] at the current origin (use [translate] to place it); [h] should be
 * 1.4 x [w].
 *
 * [tiltX] and [tiltY] (-1..1) are where a finger rests or the idle sway currently points; they slide the gold
 * and the sheen so the card looks like it catches the light. [t] (0..1, a nine second loop) drives the flame,
 * the sparkles and the shimmer.
 */
fun DrawScope.drawCardFace(
    d: CardData,
    tiltX: Float,
    tiltY: Float,
    t: Float,
    w: Float,
    h: Float,
    displayTf: Typeface? = null,
    labelTf: Typeface? = null,
    suite: Boolean = false,
    scene: CardScene? = null,
) {
    val u = w / FACE_W
    val placed = scene?.picture != null
    val pal = crystalPalette(d.flame)
    val shift = (tiltX + 1f) / 2f
    val rarity = d.tier.ordinal / 7f
    val foil = 0.35f + 0.65f * rarity
    val tc = lerp(pal.rim, Color.White, 0.2f)

    // 1. Frame: regal metal shell, velvet night face, constellation corners.
    val outer = chamfer(0f, 0f, w, h, if (suite) 32f * u else 46f * u)
    if (suite) {
        drawPath(
            outer,
            Brush.verticalGradient(
                listOf(Sky.Mid.copy(alpha = 0.35f), Gilt.Night.copy(alpha = 0.92f), Sky.Zenith.copy(alpha = 0.88f)),
                startY = 0f,
                endY = h,
            ),
            alpha = if (placed) 0.35f else 1f,
        )
        drawPath(outer, Gilt.Line.copy(alpha = 0.35f), style = Stroke(2.5f * u, join = StrokeJoin.Round))
    } else {
        drawPath(outer, metal(shift, 0f, 0f, w, h))
        drawPath(outer, Color.Black.copy(alpha = 0.35f), style = Stroke(3f * u))
        drawPath(outer, Gilt.GoldBright.copy(alpha = 0.22f + 0.12f * foil), style = Stroke(5f * u))
        if (d.tier == Tier.IMMORTAL) {
            drawPath(
                outer,
                Brush.linearGradient(
                    Gilt.Prism,
                    start = Offset(w * (shift - 0.5f), 0f),
                    end = Offset(w * (shift + 0.5f), h),
                    tileMode = TileMode.Mirror,
                ),
                style = Stroke(10f * u),
            )
        }
    }
    val inset = if (suite) 8f * u else 14f * u
    val face = chamfer(inset, inset, w - inset, h - inset, if (suite) 28f * u else 36f * u)
    drawPath(
        face,
        Brush.verticalGradient(
            listOf(lerp(Gilt.NightMid, Sky.Mid, 0.18f), Gilt.Night, lerp(Gilt.Night, Sky.Zenith, 0.25f)),
            startY = 0f,
            endY = h,
        ),
        // Dark glass when the place is behind the card.
        alpha = if (suite && placed) 0.62f else 1f,
    )
    if (!suite) {
        drawPath(chamfer(28f * u, 28f * u, w - 28f * u, h - 28f * u, 28f * u), Gilt.Line.copy(alpha = 0.85f), style = Stroke(2.5f * u))
        drawPath(chamfer(22f * u, 22f * u, w - 22f * u, h - 22f * u, 30f * u), Sky.DustLine.copy(alpha = 0.25f), style = Stroke(1f * u))
    }
    cornerBrackets(14f * u, 14f * u, w - 14f * u, h - 14f * u, u)
    constellationGarland(w, u, 198f * u, t)
    tierVignette(d.tier, 72f * u, h * 0.52f, u)
    tierVignette(d.tier, w - 72f * u, h * 0.52f, u)
    val gem = metal(shift, 0f, 0f, 60f * u, 60f * u)
    diamond(w / 2f, 14f * u, 13f * u, gem, u)
    diamond(w / 2f, h - 14f * u, 13f * u, gem, u)
    diamond(14f * u, h * 0.5f, 11f * u, gem, u)
    diamond(w - 14f * u, h * 0.5f, 11f * u, gem, u)

    // 2. Name plate.
    val plateL = 140f * u
    val plateR = w - 140f * u
    val np = plate(plateL, 62f * u, plateR, 176f * u, 56f * u)
    drawPath(np, Brush.verticalGradient(listOf(Gilt.NightLift, Gilt.Night), startY = 62f * u, endY = 176f * u))
    drawPath(np, metal(shift, plateL, 62f * u, plateR, 176f * u), style = Stroke(5f * u, join = StrokeJoin.Round))
    txt(d.name, w / 2f, 140f * u, 78f * u, Gilt.Cream, bold = true, align = Paint.Align.CENTER, maxW = 620f * u, spacing = 0.05f, displayTf = displayTf)
    sparkle(w / 2f, 100f * u, 10f * u, 0.35f + 0.25f * sin(TAU * t), Gilt.GoldBright, 1.4f * u)

    // 3. Rank ribbon over the bottom of the plate: tier, one star per gem, level.
    val rl = 170f * u
    val rr = w - 170f * u
    val rt = 158f * u
    val rb = 212f * u
    val ribbon = plate(rl, rt, rr, rb, 30f * u)
    drawPath(ribbon, Gilt.Night)
    drawPath(ribbon, Brush.horizontalGradient(listOf(Gilt.NightLift, Gilt.Night, Gilt.NightLift), startX = rl, endX = rr))
    drawPath(ribbon, metal(shift, rl, rt, rr, rb), style = Stroke(4f * u, join = StrokeJoin.Round))
    txt(d.rankTitle.uppercase(), rl + 52f * u, 196f * u, 30f * u, Gilt.GoldBright, bold = true, serif = false, maxW = 250f * u, spacing = 0.12f, labelTf = labelTf)
    val gems = ((d.level - d.tier.firstLevel) / 5).coerceIn(0, 4)
    for (i in 0 until 5) {
        val sx = w / 2f + 40f * u + (i - 2) * 36f * u
        starShape(sx, 187f * u, 13f * u, if (i <= gems) Gilt.GoldBright else Gilt.Line.copy(alpha = 0.55f))
    }
    txt("LV. ${d.level}", rr - 48f * u, 197f * u, 32f * u, Gilt.GoldBright, bold = true, serif = false, align = Paint.Align.RIGHT, maxW = 160f * u, spacing = 0.08f, labelTf = labelTf)

    // 4. The arched window.
    val wl = 80f * u
    val wr = w - 80f * u
    val wt = 258f * u
    val wb = 1150f * u
    val arc = 300f * u
    lanternPilaster(wl - 6f * u, wt + 40f * u, wb - 40f * u, u, shift, facingLeft = true)
    lanternPilaster(wr + 6f * u, wt + 40f * u, wb - 40f * u, u, shift, facingLeft = false)
    val arch = Path()
    arch.moveTo(wl, wb)
    arch.lineTo(wl, wt + arc)
    arch.arcTo(Rect(wl, wt, wr, wt + 2f * arc), 180f, 180f, false)
    arch.lineTo(wr, wb)
    arch.close()
    clipPath(arch) {
        drawRect(
            Brush.radialGradient(
                listOf(
                    lerp(Sky.Zenith, pal.glow, 0.22f),
                    lerp(Gilt.NightMid, pal.deep, 0.38f),
                    Gilt.Night,
                    Color.Black,
                ),
                center = Offset(w / 2f, 720f * u),
                radius = 680f * u,
            ),
            Offset(wl, wt),
            Size(wr - wl, wb - wt),
        )
        if (scene != null && placed) {
            drawPlace(scene, wl, wt, wr - wl, wb - wt)
            // Its sky goes dark towards the top, so the star has a night to stand in.
            drawRect(
                Brush.verticalGradient(0f to Sky.Zenith.copy(alpha = 0.88f), 0.42f to Sky.Zenith.copy(alpha = 0.50f), 0.72f to Color.Transparent, startY = wt, endY = wb),
                Offset(wl, wt), Size(wr - wl, wb - wt),
            )
        }
        val starY = if (placed) 590f * u else 760f * u
        cosmicOrbits(w / 2f, starY, 280f * u, 95f * u, u, pal, t)
        for (i in 0 until 72) {
            val fx = ((i * 7919) % 1000) / 1000f
            val fy = ((i * 104729) % 1000) / 1000f
            val x = wl + fx * (wr - wl) + tiltX * (6f + (i % 4) * 4f) * u
            val y = wt + fy * (wb - wt) + tiltY * (4f + (i % 3) * 3f) * u
            val tw = 0.5f + 0.5f * sin(TAU * (t * 0.7f + i * 0.11f))
            val alpha = (0.08f + 0.32f * ((i * 13) % 10) / 10f) * tw
            val rad = (0.6f + (i % 4) * 0.65f) * u
            if (i % 17 == 0) sparkle(x, y, rad * 3.5f, alpha, Sky.Bright, 1.1f * u)
            else drawCircle(lerp(Color.White, Sky.Fire, (i % 5) * 0.12f).copy(alpha = alpha), radius = rad, center = Offset(x, y))
        }
        for (i in 0 until 9) {
            val a = (-PI / 2.0 + (i - 4) * 0.26 + sin(TAU * t) * 0.025).toFloat()
            val beam = lerp(pal.glow, Sky.Fire, 0.35f)
            drawLine(
                beam.copy(alpha = if (i % 2 == 0) 0.09f else 0.05f),
                Offset(w / 2f, starY),
                Offset(w / 2f + 920f * u * cos(a), starY + 920f * u * sin(a)),
                strokeWidth = (if (i == 4) 56f else 38f) * u,
            )
        }
        val sw = 0.5f + 0.5f * sin(TAU * 4f * t)
        val dn = 0.5f + 0.5f * sin(TAU * 7f * t)
        val fl = 0.5f + 0.5f * sin(TAU * 17f * t)
        // The flame area is sized from the card's own box (w x h), not from the scope's size: when the card is drawn into the
        // export sheet the scope is the whole sheet, and insetting from its edges pushed the flame off the card.
        val flameBoxW = if (placed) 600f * u else wr - wl - 40f * u
        val flameBoxH = if (placed) 600f * u else wb - wt - 64f * u
        val flameL = (w - flameBoxW) / 2f
        val flameT = if (placed) starY - flameBoxH / 2f else wt + 70f * u
        inset(flameL, flameT, size.width - flameL - flameBoxW, size.height - flameT - flameBoxH) {
            val star = scene?.star
            if (star != null) star() else drawStar(d.flame, sw, dn, fl, (t * 3f) % 1f, t, true)
        }
        // Soft prismatic foil, stronger with rank.
        drawRect(
            Brush.linearGradient(
                Gilt.Prism,
                start = Offset(w * (shift - 0.45f), wt),
                end = Offset(w * (shift + 0.45f), wb),
                tileMode = TileMode.Mirror,
            ),
            Offset(wl, wt),
            Size(wr - wl, wb - wt),
            alpha = (if (placed) 0.07f else 0.14f) * foil,
            blendMode = BlendMode.Screen,
        )
        for (i in 0 until 22) {
            val fx = scatter(i, 0.7549f)
            val fy = scatter(i, 0.5698f)
            val tw = max(0f, sin(TAU * (t * (2 + i % 3) + i * 0.173f) + tiltX * 3f))
            sparkle(wl + fx * (wr - wl), wt + fy * (wb - wt), (7f + (i % 4) * 3f) * u, tw * tw * tw * (0.45f + 0.5f * foil), Color(0xFFFFF3C4), 1.6f * u)
        }
        txt(flameTierLabel(d.flame), w / 2f, wt + 64f * u, 28f * u, Sky.Silver.copy(alpha = 0.85f), bold = true, serif = false, align = Paint.Align.CENTER, spacing = 0.32f, labelTf = labelTf)
        if (placed) {
            drawRect(Brush.verticalGradient(listOf(Color.Transparent, Sky.Zenith.copy(alpha = 0.82f)), startY = 960f * u, endY = 1110f * u), Offset(wl, 960f * u), Size(wr - wl, wb - 960f * u))
            txt(d.placeName, w / 2f, 1084f * u, 46f * u, Gilt.Cream, align = Paint.Align.CENTER, maxW = 640f * u, displayTf = displayTf)
        }
    }
    drawPath(arch, metal(shift, wl, wt, wr, wb), style = Stroke(11f * u, join = StrokeJoin.Round))
    drawPath(arch, Gilt.GoldBright.copy(alpha = 0.18f), style = Stroke(4f * u, join = StrokeJoin.Round))
    drawPath(arch, Color.Black.copy(alpha = 0.55f), style = Stroke(2f * u))
    val ginner = Path()
    ginner.moveTo(wl + 12f * u, wb - 12f * u)
    ginner.lineTo(wl + 12f * u, wt + arc)
    ginner.arcTo(Rect(wl + 12f * u, wt + 12f * u, wr - 12f * u, wt + 2f * arc - 12f * u), 180f, 180f, false)
    ginner.lineTo(wr - 12f * u, wb - 12f * u)
    drawPath(ginner, Gilt.Line.copy(alpha = 0.55f), style = Stroke(1.5f * u))
    archCrown(w / 2f, wt - 8f * u, u, shift)
    diamond(w / 2f, wt + 4f * u, 16f * u, gem, u)
    diamond(wl, wt + arc, 12f * u, gem, u)
    diamond(wr, wt + arc, 12f * u, gem, u)
    sparkle(w / 2f, wt + 4f * u, 18f * u, 0.7f, Gilt.GoldBright, 1.8f * u)

    // 5. Star plate: its name and the streak, hung over the foot of the window.
    val pl = 150f * u
    val pr = w - 150f * u
    val pt = 1112f * u
    val pb = 1196f * u
    val fp = plate(pl, pt, pr, pb, 44f * u)
    drawPath(fp, Brush.verticalGradient(listOf(Gilt.NightLift, Gilt.Night), startY = pt, endY = pb))
    drawPath(fp, metal(shift, pl, pt, pr, pb), style = Stroke(5f * u, join = StrokeJoin.Round))
    txt(
        d.flameName.uppercase() + " · " + Fmt.n(d.streakTotal) + " DAYS",
        w / 2f, 1168f * u, 36f * u, Gilt.GoldBright, bold = true, serif = false, align = Paint.Align.CENTER, maxW = 660f * u, spacing = 0.1f, labelTf = labelTf,
    )

    // 6. Foot: divider, flavour, worn title.
    divider(190f * u, w - 190f * u, 1244f * u, u, shift)
    txt(flavor(d.tier), w / 2f, 1298f * u, 33f * u, Gilt.Muted, italic = true, align = Paint.Align.CENTER, maxW = 820f * u, displayTf = displayTf)
    txt(d.title.uppercase(), w / 2f, 1352f * u, 26f * u, tc, bold = true, serif = false, align = Paint.Align.CENTER, maxW = 700f * u, spacing = 0.26f, labelTf = labelTf)

    // 7. Light over everything: a sheen band that follows the tilt, plus glints on the metal.
    clipPath(outer) {
        val c = shift
        drawRect(
            Brush.linearGradient(
                listOf(Color.Transparent, Color.White.copy(alpha = (0.10f + 0.14f * foil) * (if (placed) 0.45f else 1f)), Color.Transparent),
                start = Offset(w * (c - 0.45f), h * (0.5f - tiltY * 0.35f - 0.5f)),
                end = Offset(w * (c + 0.25f), h * (0.5f - tiltY * 0.35f + 0.6f)),
            ),
            Offset.Zero,
            Size(w, h),
            blendMode = BlendMode.Screen,
        )
        for (i in 0 until 7) {
            val fx = scatter(i, 0.7549f)
            val fy = scatter(i, 0.5698f)
            val edge = i % 2 == 0
            val x = if (edge) (if (fx < 0.5f) 14f * u else w - 14f * u) else fx * w
            val y = if (edge) fy * h else (if (fy < 0.5f) 14f * u else h - 14f * u)
            val tw = max(0f, sin(TAU * (t * (1 + i % 3) + i * 0.29f) + tiltX * 4f))
            sparkle(x, y, (6f + (i % 3) * 3f) * u, tw * tw * tw * 0.9f, Color.White, 1.5f * u)
        }
    }
}

// ---------------------------------------------------------------------------------------------------------
// The stat panel
// ---------------------------------------------------------------------------------------------------------

private fun DrawScope.iconCompass(cx: Float, cy: Float, r: Float, c: Color, u: Float) {
    drawCircle(c, r, Offset(cx, cy), style = Stroke(3f * u))
    val p = Path()
    p.moveTo(cx + r * 0.55f, cy - r * 0.55f)
    p.lineTo(cx + r * 0.16f, cy + r * 0.16f)
    p.lineTo(cx - r * 0.55f, cy + r * 0.55f)
    p.lineTo(cx - r * 0.16f, cy - r * 0.16f)
    p.close()
    drawPath(p, c)
}

private fun DrawScope.iconSteps(cx: Float, cy: Float, r: Float, c: Color) {
    for (k in 0..1) {
        val x = cx + (if (k == 0) -0.36f else 0.36f) * r
        val y = cy + (if (k == 0) 0.22f else -0.22f) * r
        drawOval(c, Offset(x - r * 0.24f, y - r * 0.05f), Size(r * 0.48f, r * 0.74f))
        for (j in 0..2) {
            drawCircle(c, r * 0.085f, Offset(x - r * 0.15f + j * r * 0.15f, y - r * 0.22f - (if (j == 1) r * 0.05f else 0f)))
        }
    }
}

private fun DrawScope.iconSwords(cx: Float, cy: Float, r: Float, c: Color, u: Float) {
    drawLine(c, Offset(cx - r * 0.8f, cy - r * 0.8f), Offset(cx + r * 0.8f, cy + r * 0.8f), strokeWidth = 5f * u, cap = StrokeCap.Round)
    drawLine(c, Offset(cx + r * 0.8f, cy - r * 0.8f), Offset(cx - r * 0.8f, cy + r * 0.8f), strokeWidth = 5f * u, cap = StrokeCap.Round)
    drawLine(c, Offset(cx - r * 0.55f, cy + r * 0.25f), Offset(cx - r * 0.1f, cy + r * 0.7f), strokeWidth = 4f * u, cap = StrokeCap.Round)
    drawLine(c, Offset(cx + r * 0.55f, cy + r * 0.25f), Offset(cx + r * 0.1f, cy + r * 0.7f), strokeWidth = 4f * u, cap = StrokeCap.Round)
}

private fun DrawScope.progressBar(l: Float, r: Float, y: Float, hgt: Float, frac: Float, u: Float) {
    drawRoundRect(Color(0x66000000), Offset(l, y), Size(r - l, hgt), CornerRadius(hgt / 2f))
    drawRoundRect(Gilt.Line.copy(alpha = 0.6f), Offset(l, y), Size(r - l, hgt), CornerRadius(hgt / 2f), style = Stroke(1.5f * u))
    val f = frac.coerceIn(0f, 1f)
    if (f > 0f) {
        val fw = max(hgt, (r - l) * f)
        drawRoundRect(
            Brush.horizontalGradient(listOf(Color(0xFFFF8A3D), Gilt.GoldBright), startX = l, endX = l + fw),
            Offset(l, y), Size(fw, hgt), CornerRadius(hgt / 2f),
        )
    }
}

/**
 * The stat sheet that goes with the card: a banner with the flame name and streak, then one row each for
 * streak, road, steps, trials and XP, the three showcase badges, and a footer line. Drawn into a box of
 * [w] x [h] at the current origin; [h] should be [PANEL_H] / [PANEL_W] x [w].
 */
fun DrawScope.drawStatPanel(
    d: CardData,
    t: Float,
    w: Float,
    h: Float,
    labelTf: Typeface? = null,
    displayTf: Typeface? = null,
    suite: Boolean = false,
    placed: Boolean = false,
    medals: List<ImageBitmap?> = emptyList(),
) {
    val u = w / PANEL_W
    val pal = crystalPalette(d.flame)
    val shift = 0.5f
    val tau = TAU

    val panel = chamfer(0f, 0f, w, h, 34f * u)
    drawPath(
        panel,
        Brush.verticalGradient(
            listOf(lerp(Gilt.NightMid, Sky.Mid, if (suite) 0.22f else 0.12f), Gilt.Night.copy(alpha = if (suite) 0.88f else 1f)),
            startY = 0f,
            endY = h,
        ),
        alpha = if (placed) 0.62f else 1f,
    )
    val frameStroke = Stroke((if (suite) 3.5f else 5f) * u, join = StrokeJoin.Round)
    if (suite) {
        drawPath(panel, Gilt.Line.copy(alpha = 0.45f), style = frameStroke)
    } else {
        drawPath(panel, metal(shift, 0f, 0f, w, h), style = frameStroke)
    }
    if (!suite) {
        drawPath(chamfer(12f * u, 12f * u, w - 12f * u, h - 12f * u, 26f * u), Gilt.Line.copy(alpha = 0.5f), style = Stroke(1.5f * u))
    }

    // Banner.
    val bl = 36f * u
    val br = w - 36f * u
    val bt = 34f * u
    val bb = 142f * u
    val banner = plate(bl, bt, br, bb, 60f * u)
    drawPath(banner, Brush.verticalGradient(listOf(Gilt.NightLift, Gilt.Night), startY = bt, endY = bb))
    clipPath(banner) {
        val gx = bl + (br - bl) * ((t * 1.6f) % 1.6f - 0.3f)
        drawRect(
            Brush.horizontalGradient(listOf(Color.Transparent, Gilt.GoldBright.copy(alpha = 0.16f), Color.Transparent), startX = gx - 90f * u, endX = gx + 90f * u),
            Offset(bl, bt), Size(br - bl, bb - bt),
        )
    }
    drawPath(banner, metal(shift, bl, bt, br, bb), style = Stroke(5f * u, join = StrokeJoin.Round))
    clipPath(banner) {
        for (i in 0 until 12) {
            val sx = bl + (br - bl) * ((i * 0.37f + t * 0.2f) % 1f)
            drawCircle(Sky.Bright.copy(alpha = 0.12f), 1.2f * u, Offset(sx, bt + 22f * u))
        }
    }
    txt(
        d.flameName.uppercase() + "  •  " + Fmt.n(d.streakTotal) + " DAYS",
        w / 2f, 105f * u, 48f * u, Gilt.GoldBright, bold = true, serif = false, align = Paint.Align.CENTER, maxW = 780f * u, spacing = 0.07f, labelTf = labelTf,
    )
    roadIllustration(bl + 20f * u, br - 20f * u, 148f * u, u, d.journeyPct, t)

    // Rows.
    val rl = 36f * u
    val rr = w - 36f * u
    val rowH = 118f * u
    val rowStep = 132f * u
    val top0 = 170f * u
    val nextGoal = nextStepGoal(d.totalSteps)
    val stepFrac = d.totalSteps.toFloat() / nextGoal.toFloat()
    val xpFrac = if (d.xpFor <= 0L) 0f else d.xpInto.toFloat() / d.xpFor.toFloat()
    val labels = listOf(
        "STREAK · ${Fmt.n(d.streakTotal)}",
        "ROAD · ${Fmt.n(Math.round(d.totalKm))} KM (${d.journeyPct}%)",
        "STEPS · ${Fmt.n(d.totalSteps)}",
        "VIGILS · ${d.trialsWon} WON",
        "XP · ${Fmt.n(d.totalXp)}",
    )
    val details = listOf(
        "${Words.FLAWLESS.uppercase()} ${Fmt.n(d.streakPure)} · BEST ${Fmt.n(d.streakBest)}",
        (if (placed) d.placeName else d.chapter).uppercase(),
        "GOAL ${Fmt.n(d.goal)}",
        "LEGENDARY ${d.legendaryWon} · MENDERS ${d.mendersUsed}",
        "(${Fmt.n(d.xpInto)} / ${Fmt.n(d.xpFor)})",
    )
    for (i in 0 until 5) {
        val ry = top0 + i * rowStep
        val rowPath = chamfer(rl, ry, rr, ry + rowH, 18f * u)
        drawPath(rowPath, Brush.horizontalGradient(listOf(Gilt.NightLift, Gilt.NightMid), startX = rl, endX = rr), alpha = if (placed) 0.72f else 1f)
        drawPath(rowPath, Gilt.Line.copy(alpha = 0.9f), style = Stroke(2f * u, join = StrokeJoin.Round))
        drawLine(Gilt.GoldMid.copy(alpha = 0.9f), Offset(rl + 2f * u, ry + 24f * u), Offset(rl + 2f * u, ry + rowH - 24f * u), strokeWidth = 4f * u)
        val ic = Offset(rl + 62f * u, ry + rowH / 2f)
        val gold = Gilt.GoldBright
        when (i) {
            0 -> {
                val fhh = 66f * u
                drawPath(FlameShapes.silhouetteIn(ic.x - 20f * u, ic.y - fhh / 2f, 40f * u, fhh), pal.light)
                drawPath(FlameShapes.silhouetteIn(ic.x - 20f * u, ic.y - fhh / 2f, 40f * u, fhh), pal.rim, style = Stroke(1.5f * u, join = StrokeJoin.Round))
            }
            1 -> {
                iconCompass(ic.x, ic.y, 27f * u, gold, u)
                drawLine(Sky.Fire.copy(alpha = 0.4f), Offset(ic.x - 20f * u, ic.y + 8f * u), Offset(ic.x + 22f * u, ic.y - 6f * u), 1.5f * u, pathEffect = PathEffect.dashPathEffect(floatArrayOf(3f * u, 5f * u)))
            }
            2 -> iconSteps(ic.x, ic.y, 32f * u, gold)
            3 -> iconSwords(ic.x, ic.y, 27f * u, gold, u)
            else -> starShape(ic.x, ic.y + 2f * u, 30f * u, gold)
        }
        val hasBar = i == 2 || i == 4
        val textX = rl + 118f * u
        val base = if (hasBar) ry + 56f * u else ry + 72f * u
        val taken = txt(details[i], rr - 26f * u, base, 28f * u, Gilt.Muted, bold = true, serif = false, align = Paint.Align.RIGHT, maxW = 340f * u, spacing = 0.06f, labelTf = labelTf)
        // The line on the left has the room that the one on the right leaves.
        txt(labels[i], textX, base, 42f * u, Gilt.Ink, bold = true, serif = false, maxW = rr - 26f * u - taken - 26f * u - textX, spacing = 0.04f, labelTf = labelTf)
        if (hasBar) progressBar(textX, rr - 26f * u, ry + 80f * u, 16f * u, if (i == 2) stepFrac else xpFrac, u)
    }

    // Showcase medallions.
    val my = top0 + 5 * rowStep + 56f * u
    val mr = 46f * u
    for (side in 0..1) {
        val x0 = if (side == 0) 60f * u else w - 60f * u
        val x1 = if (side == 0) 270f * u else w - 270f * u
        drawLine(Gilt.Line.copy(alpha = 0.8f), Offset(x0, my), Offset(x1, my), strokeWidth = 2f * u)
        diamond(x0, my, 7f * u, metal(shift, x0 - 10f * u, my - 10f * u, x0 + 10f * u, my + 10f * u), u)
    }
    for (i in 0 until 3) {
        val cx = w / 2f + (i - 1) * 140f * u
        val b = d.showcase.getOrNull(i)
        val medal = medals.getOrNull(i)
        if (b != null && medal != null) {
            val side = 138f * u
            drawImage(
                medal, srcSize = IntSize(medal.width, medal.height),
                dstOffset = IntOffset((cx - side / 2f).toInt(), (my - side / 2f).toInt()), dstSize = IntSize(side.toInt(), side.toInt()),
                filterQuality = FilterQuality.High,
            )
            if (b.kind != BadgeKind.CHALLENGE) {
                txt(b.glyph, cx, my + side * 0.246f, side * minOf(0.118f, 0.9f / b.glyph.length), inkOf(b.rim), bold = true, serif = false, align = Paint.Align.CENTER, maxW = side * 0.56f, labelTf = labelTf)
            }
        } else if (b == null) {
            drawCircle(Gilt.GoldMid.copy(alpha = 0.55f), mr, Offset(cx, my), style = Stroke(2.5f * u, pathEffect = PathEffect.dashPathEffect(floatArrayOf(9f * u, 8f * u))))
        } else {
            val rc = rimColor(b.rim)
            drawCircle(Brush.radialGradient(listOf(Color(0xFF2B2A36), Gilt.Night), center = Offset(cx, my), radius = mr), mr, Offset(cx, my))
            drawCircle(metal(shift, cx - mr, my - mr, cx + mr, my + mr), mr, Offset(cx, my), style = Stroke(6f * u))
            drawCircle(rc, mr - 9f * u, Offset(cx, my), style = Stroke(2.5f * u))
            if (b.stitched) drawCircle(Color.White.copy(alpha = 0.6f), mr - 16f * u, Offset(cx, my), style = Stroke(1.5f * u, pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f * u, 5f * u))))
            if (b.kind == BadgeKind.CHALLENGE) {
                starShape(cx, my + 2f * u, 24f * u, rc)
            } else {
                txt(b.glyph, cx, my + 12f * u, 32f * u, rc, bold = true, align = Paint.Align.CENTER, maxW = 58f * u)
            }
        }
    }
    txt("${d.badgesEarned} BADGES EARNED", w / 2f, my + mr + 52f * u, 22f * u, Gilt.Muted, bold = true, serif = false, align = Paint.Align.CENTER, spacing = 0.18f, labelTf = labelTf)

    for (i in listOf(0, 4)) {
        val sx = 80f * u + i * (w - 160f * u) / 4f
        sparkle(sx, h - 42f * u, 6f * u, 0.35f + 0.2f * i, Sky.Bright, u)
    }
    val foot = "ASTRIDE  •  " + d.chapter.uppercase()
    txt(foot, w / 2f, h - 34f * u, 22f * u, Gilt.Muted, serif = false, align = Paint.Align.CENTER, maxW = 900f * u, spacing = 0.12f, labelTf = labelTf)
}

// ---------------------------------------------------------------------------------------------------------
// Composables and export
// ---------------------------------------------------------------------------------------------------------

/** Card + stat panel as one blended suite (on screen). */
@Composable
fun AshProfileSuite(d: CardData, modifier: Modifier = Modifier) {
    val inf = rememberInfiniteTransition(label = "suite")
    val tw by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(11_000, easing = LinearEasing)), label = "tw")
    val picture = rememberArt(NewArt.place(d.placeIndex), 1600)
    val shader = rememberStarShader(d.flame.star)
    val seconds = rememberShaderTime()
    val star: (DrawScope.() -> Unit)? = if (shader == null) null else ({
        drawShaderStar(shader, d.flame, seconds.value)
        if (d.flame.hasMendSeam) drawMendSeam()
    })
    val scene = CardScene(picture, d.placeIndex, star)
    Box(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .drawBehind {
                val r = 26.dp.toPx()
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        listOf(
                            Sky.Mid.copy(alpha = 0.55f),
                            Gilt.Night.copy(alpha = 0.95f),
                            Sky.Zenith.copy(alpha = 0.9f),
                        ),
                    ),
                    cornerRadius = CornerRadius(r, r),
                )
                if (picture != null) {
                    // The place fills the top behind the card and sinks into the night under the stat sheet.
                    val tall = size.width * 1.25f
                    drawPlace(scene, 0f, 0f, size.width, tall)
                    drawRect(Sky.Zenith.copy(alpha = 0.35f), size = Size(size.width, tall))
                    drawRect(Brush.verticalGradient(0.45f to Color.Transparent, 1f to Sky.Zenith, startY = 0f, endY = tall), size = Size(size.width, tall + 1f))
                }
                for (i in 0 until 48) {
                    val fx = ((i * 7919) % 1000) / 1000f
                    val fy = ((i * 104729) % 1000) / 1000f
                    val twinkle = 0.5f + 0.5f * sin(TAU * (tw + i * 0.07f))
                    drawCircle(
                        Sky.Bright.copy(alpha = 0.05f + 0.14f * twinkle),
                        radius = (0.8f + (i % 3) * 0.4f).dp.toPx(),
                        center = Offset(fx * size.width, fy * size.height),
                    )
                }
                drawRoundRect(
                    brush = Brush.radialGradient(
                        listOf(Sky.Fire.copy(alpha = 0.12f), Color.Transparent),
                        center = Offset(size.width * 0.38f, size.height * 0.4f),
                        radius = size.width * 0.7f,
                    ),
                    cornerRadius = CornerRadius(r, r),
                )
            },
    ) {
        Column(Modifier.fillMaxWidth()) {
            AshCardView(d, Modifier.padding(horizontal = 4.dp, vertical = 8.dp), suite = true, scene = scene)
            AshStatPanelView(d, Modifier.padding(horizontal = 8.dp, vertical = 4.dp).offset(y = (-12).dp), suite = true, placed = picture != null, medals = d.showcase.map { rememberArt(it.art, 384) })
        }
    }
}

/** The card on screen. A finger resting on it tilts the light; left alone it sways gently on its own. */
@Composable
fun AshCardView(d: CardData, modifier: Modifier = Modifier, suite: Boolean = false, scene: CardScene? = null) {
    val context = LocalContext.current
    val displayTf = remember { CardFonts.display(context) }
    val labelTf = remember { CardFonts.label(context) }
    val inf = rememberInfiniteTransition(label = "card")
    val t by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(9000, easing = LinearEasing)), label = "t")
    val idle by inf.animateFloat(-1f, 1f, infiniteRepeatable(tween(5200, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "idle")
    var touching by remember { mutableStateOf(false) }
    var touch by remember { mutableStateOf(Offset.Zero) }
    val tx by animateFloatAsState(if (touching) touch.x else 0f, spring(dampingRatio = 0.7f, stiffness = 180f), label = "tx")
    val ty by animateFloatAsState(if (touching) touch.y else 0f, spring(dampingRatio = 0.7f, stiffness = 180f), label = "ty")
    val density = LocalDensity.current.density

    val breathe by inf.animateFloat(0.98f, 1f, infiniteRepeatable(tween(6400, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "breathe")
    Canvas(
        modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp)
            .drawBehind {
                val pad = 8.dp.toPx()
                drawRoundRect(
                    brush = Brush.radialGradient(
                        listOf(Sky.Fire.copy(alpha = 0.22f), Sky.Dust.copy(alpha = 0.08f), Color.Transparent),
                        center = Offset(size.width / 2f, size.height * 0.42f),
                        radius = size.width * 0.62f,
                    ),
                    topLeft = Offset(-pad, pad),
                    size = Size(size.width + pad * 2f, size.height),
                    cornerRadius = CornerRadius(28.dp.toPx()),
                )
            }
            .aspectRatio(FACE_W / FACE_H)
            .pointerInput(Unit) {
                // Watches the finger without consuming it, so the page still scrolls normally.
                awaitPointerEventScope {
                    while (true) {
                        val e = awaitPointerEvent(PointerEventPass.Initial)
                        val p = e.changes.firstOrNull()
                        if (p != null && p.pressed) {
                            touching = true
                            touch = Offset(
                                ((p.position.x / size.width) * 2f - 1f).coerceIn(-1f, 1f),
                                ((p.position.y / size.height) * 2f - 1f).coerceIn(-1f, 1f),
                            )
                        } else {
                            touching = false
                        }
                    }
                }
            }
            .graphicsLayer {
                val x = if (touching) tx else tx + idle * 0.45f
                val y = if (touching) ty else ty + idle * 0.2f
                rotationY = x * 12f
                rotationX = -y * 10f
                cameraDistance = 14f * density
                scaleX = breathe
                scaleY = breathe
            },
    ) {
        val x = if (touching) tx else tx + idle * 0.45f
        val y = if (touching) ty else ty + idle * 0.2f
        drawCardFace(d, x, y, t, size.width, size.height, displayTf, labelTf, suite = suite, scene = scene)
    }
}

/** The stat sheet on screen, under the card. */
@Composable
fun AshStatPanelView(d: CardData, modifier: Modifier = Modifier, suite: Boolean = false, placed: Boolean = false, medals: List<ImageBitmap?> = emptyList()) {
    val context = LocalContext.current
    val displayTf = remember { CardFonts.display(context) }
    val labelTf = remember { CardFonts.label(context) }
    val inf = rememberInfiniteTransition(label = "panel")
    val t by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(9000, easing = LinearEasing)), label = "pt")
    Canvas(modifier.fillMaxWidth().aspectRatio(PANEL_W / PANEL_H)) {
        drawStatPanel(d, t, size.width, size.height, labelTf, displayTf, suite = suite, placed = placed, medals = medals)
    }
}

/** The saved picture: the place you are at, with the card and the stat sheet side by side on glass in front of it. */
internal fun DrawScope.drawSheet(
    d: CardData,
    displayTf: Typeface?,
    labelTf: Typeface?,
    cardTiltX: Float,
    cardTiltY: Float,
    cardAnimT: Float,
    panelT: Float,
    scene: CardScene? = null,
    medals: List<ImageBitmap?> = emptyList(),
) {
    val w = size.width
    val h = size.height
    val u = w / 2048f
    val placed = scene?.picture != null
    exportBackdrop(w, h, u)
    if (scene != null && placed) {
        drawPlace(scene, 0f, 0f, w, h)
        drawRect(Sky.Zenith.copy(alpha = 0.22f))
        drawRect(Brush.radialGradient(0.45f to Color.Transparent, 1f to Sky.Zenith.copy(alpha = 0.75f), center = Offset(w / 2f, h / 2f), radius = w * 0.62f))
    }
    val plateL = 48f * u
    val plateT = 32f * u
    val plateR = w - 48f * u
    val plateB = h - 32f * u
    val plate = chamfer(plateL, plateT, plateR, plateB, 52f * u)
    drawPath(
        plate,
        Brush.verticalGradient(
            listOf(Sky.Mid.copy(alpha = 0.42f), Gilt.Night.copy(alpha = 0.96f), Sky.Zenith.copy(alpha = 0.94f)),
            startY = plateT,
            endY = plateB,
        ),
        alpha = if (placed) 0.18f else 1f,
    )
    drawPath(plate, Gilt.Line.copy(alpha = 0.55f), style = Stroke(2.5f * u, join = StrokeJoin.Round))
    for (i in 0 until 64) {
        val fx = plateL + (plateR - plateL) * (((i * 7919) % 1000) / 1000f)
        val fy = plateT + (plateB - plateT) * (((i * 104729) % 1000) / 1000f)
        drawCircle(Sky.Bright.copy(alpha = 0.04f + 0.12f * ((i % 7) / 7f)), (0.8f + (i % 2)) * u, Offset(fx, fy))
    }
    val bridgeX = plateL + (plateR - plateL) * 0.505f
    if (!placed) drawRect(
        Brush.horizontalGradient(
            listOf(Color.Transparent, Sky.Fire.copy(alpha = 0.14f), Color.Transparent),
            startX = bridgeX - 90f * u,
            endX = bridgeX + 90f * u,
        ),
        Offset(bridgeX - 90f * u, plateT + 40f * u),
        Size(180f * u, plateB - plateT - 80f * u),
    )
    val innerH = (plateB - plateT) * 0.9f
    val cardH = innerH
    val cardW = cardH / 1.4f
    val panelW = plateR - bridgeX - 56f * u
    val panelH = panelW * PANEL_H / PANEL_W
    val cardLeft = plateL + 40f * u
    val topCard = plateT + (plateB - plateT - cardH) / 2f
    val panelLeft = bridgeX + 28f * u
    val topPanel = plateT + (plateB - plateT - panelH) / 2f
    translate(cardLeft, topCard) {
        drawCardFace(d, cardTiltX, cardTiltY, cardAnimT, cardW, cardH, displayTf, labelTf, suite = true, scene = scene)
    }
    translate(panelLeft, topPanel) {
        drawStatPanel(d, panelT, panelW, panelH, labelTf, displayTf, suite = true, placed = placed, medals = medals)
    }
}
