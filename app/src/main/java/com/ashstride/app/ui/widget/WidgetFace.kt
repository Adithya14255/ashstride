package com.ashstride.app.ui.widget

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import com.ashstride.app.domain.FlameEngine
import com.ashstride.app.domain.FlameInfo
import com.ashstride.app.ui.Fmt
import com.ashstride.app.ui.components.RingShaders
import com.ashstride.app.ui.components.ShaderPaint
import com.ashstride.app.ui.components.drawNight
import com.ashstride.app.ui.components.drawShaderRing
import com.ashstride.app.ui.components.drawShaderStar
import com.ashstride.app.ui.components.drawStar
import com.ashstride.app.ui.components.starPalette
import com.ashstride.app.ui.theme.Sky
import com.ashstride.app.ui.theme.weigh

/** What the home-screen widget shows. */
class WidgetFacts(val steps: Int, val goal: Int, val streak: Int, val flame: FlameInfo) {
    val fraction: Float get() = if (goal <= 0) 0f else (steps.toFloat() / goal).coerceIn(0f, 10f)
}

/** Where the parts of a widget of [w] by [h] pixels go. [dp] is the number of pixels in one dp. */
class WidgetPlan(w: Float, h: Float, dp: Float) {
    /** Wide widgets have the star on the left and the figures beside it; others have the figures below the star. */
    val wide = w > h * 1.6f
    val artW: Float
    val artH: Float
    val number: Float

    init {
        if (wide) {
            artW = minOf(h * 1.42f, w * 0.56f)
            artH = h
            number = minOf(h * 0.34f, (w - artW) * 0.30f, 52f * dp)
        } else {
            number = minOf(h * 0.17f, w * 0.20f, 46f * dp)
            artW = w
            artH = h - number * 1.95f
        }
    }
}

/** Today's star with the steps ring round it, exactly as on the Home page, as it looks after [seconds]; [filled] is how far the ring has come. */
fun DrawScope.drawWidgetStar(shader: ShaderPaint, ring: RingShaders, f: WidgetFacts, seconds: Float = 7f, filled: Float = f.fraction) {
    val u = minOf(size.width / 330f, size.height / 236f)
    val star = f.flame.star
    val side = u * (if (star == FlameEngine.STAR_COUNT - 1) 300f else 244f)
    val rx = 146f * u
    drawShaderRing(ring, star, filled, 1f, front = false, seconds = seconds, rx = rx)
    inset((size.width - side) / 2f, (size.height - side) / 2f) { drawShaderStar(shader, f.flame, seconds) }
    drawShaderRing(ring, star, filled, 1f, front = true, seconds = seconds, rx = rx)
}

/** The same for phones that cannot run the star programs: the drawn star inside a plain ring. */
fun DrawScope.drawWidgetStarPlain(f: WidgetFacts, filled: Float = f.fraction) {
    val side = size.minDimension * 0.92f
    val w = side * 0.028f
    inset((size.width - side) / 2f, (size.height - side) / 2f) {
        drawArc(Color.White.copy(alpha = 0.16f), 0f, 360f, false, style = Stroke(w * 0.6f))
        drawArc(starPalette(f.flame.star).light, -90f, 360f * filled.coerceAtMost(1f), false, style = Stroke(w, cap = StrokeCap.Round))
        inset(side * 0.14f) { drawStar(f.flame, 0.5f, 0.4f, 0.8f, 0.3f, 0.2f, false) }
    }
}

/** The star and the ring of today's steps on the whole screen, in the upper middle, where apps leave the most room. */
fun DrawScope.drawWallpaper(facts: WidgetFacts, star: ShaderPaint?, ring: RingShaders?, seconds: Float, filled: Float) {
    drawNight((seconds / 9f) % 1f)
    val w = minOf(size.width, size.height * 0.62f)
    val h = w * 236f / 330f
    val top = size.height * 0.40f - h / 2f
    val middle = Offset(size.width / 2f, top + h / 2f)
    drawCircle(Brush.radialGradient(listOf(starPalette(facts.flame.star).base.copy(alpha = 0.16f), Color.Transparent), middle, w * 0.75f), w * 0.75f, middle)
    inset((size.width - w) / 2f, top, (size.width - w) / 2f, size.height - top - h) {
        if (star != null && ring != null) drawWidgetStar(star, ring, facts, seconds, filled) else drawWidgetStarPlain(facts, filled)
    }
}

/** The whole widget. [star] draws the star into an area of the size [WidgetPlan] gives it. */
fun DrawScope.drawWidgetFace(f: WidgetFacts, display: Typeface?, label: Typeface?, star: DrawScope.() -> Unit) {
    val plan = WidgetPlan(size.width, size.height, density)
    val glow = starPalette(f.flame.star).base
    val c = if (plan.wide) Offset(plan.artW / 2f, size.height / 2f) else Offset(size.width / 2f, plan.artH / 2f)
    val r = plan.artW * 0.62f
    drawCircle(Brush.radialGradient(listOf(glow.copy(alpha = 0.16f), Color.Transparent), c, r), r, c)
    translate(c.x - plan.artW / 2f, c.y - plan.artH / 2f) {
        val all = drawContext.size
        drawContext.size = Size(plan.artW, plan.artH)
        star()
        drawContext.size = all
    }
    val met = f.steps >= f.goal && f.goal > 0
    val goal = if (met) "Goal met" else "of " + Fmt.n(f.goal)
    val days = Fmt.n(f.streak) + (if (f.streak == 1) " day" else " days")
    if (plan.wide) {
        val x = plan.artW + size.height * 0.04f
        val room = size.width - x - size.height * 0.12f
        val mid = size.height * 0.50f
        text(Fmt.n(f.steps), x, mid, plan.number, Sky.Bright, display, 0, Paint.Align.LEFT, room)
        text("$goal steps".takeIf { !met } ?: goal, x, mid + plan.number * 0.52f, plan.number * 0.33f, Sky.Silver, label, 400, Paint.Align.LEFT, room)
        text("$days in a row", x, mid + plan.number * 1.02f, plan.number * 0.33f, starPalette(f.flame.star).light, label, 500, Paint.Align.LEFT, room)
    } else {
        val x = size.width / 2f
        val y = plan.artH + plan.number * 0.62f
        text(Fmt.n(f.steps), x, y, plan.number, Sky.Bright, display, 0, Paint.Align.CENTER, size.width * 0.86f)
        text("$goal  \u00B7  $days", x, y + plan.number * 0.66f, (plan.number * 0.42f).coerceIn(10.dp.toPx(), 15.dp.toPx()), Sky.Silver, label, 400, Paint.Align.CENTER, size.width * 0.86f)
    }
}

internal fun DrawScope.text(s: String, x: Float, y: Float, px: Float, color: Color, face: Typeface?, weight: Int, align: Paint.Align, room: Float) = drawIntoCanvas { c ->
    val p = Paint(Paint.ANTI_ALIAS_FLAG)
    p.typeface = face
    if (weight > 0) p.weigh(weight)
    p.color = color.toArgb()
    p.textAlign = align
    p.textSize = px
    val w = p.measureText(s)
    if (w > room) p.textSize = px * room / w
    c.nativeCanvas.drawText(s, x, y, p)
}
