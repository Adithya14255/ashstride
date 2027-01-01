package com.ashstride.app.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.ashstride.app.domain.Beast
import com.ashstride.app.domain.Constellations
import com.ashstride.app.domain.SkyPoint
import com.ashstride.app.ui.theme.Accent
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/*
 * The light of a month that is fully lit. The animal's picture stays exactly as it is; what is added is the glow round its shape, a piece
 * of living sky inside its body, and the light that runs along its outline from the first day to the last.
 */

private fun lot(i: Int, salt: Int): Float { val v = sin(i * 127.1f + salt * 311.7f) * 43758.547f; return v - floor(v) }

/** A beast that can be lit. [halo] is its own shape, softened, with a margin of [Halo.MARGIN] round it. */
class LitBeast(val art: ImageBitmap, val halo: ImageBitmap, val program: ShaderPaint?)

object Halo {
    private const val INNER = 100
    /** How far the glow reaches past the picture, as a share of its side. */
    const val MARGIN = 0.20f
    private const val SIDE = 140

    private val made = HashMap<String, ImageBitmap>()

    /** The glow of the beast [key], from any picture of it. It is made once and kept: twelve of them are smaller than one photo. */
    fun of(key: String, art: ImageBitmap): ImageBitmap = synchronized(made) { made[key] } ?: soften(art).also { synchronized(made) { made[key] = it } }

    private fun soften(art: ImageBitmap): ImageBitmap {
        val small = ImageBitmap(SIDE, SIDE)
        val edge = (SIDE - INNER) / 2
        Canvas(small).drawImageRect(
            art, IntOffset.Zero, IntSize(art.width, art.height), IntOffset(edge, edge), IntSize(INNER, INNER), Paint().apply { filterQuality = FilterQuality.Medium },
        )
        val px = IntArray(SIDE * SIDE)
        small.readPixels(px)
        val near = FloatArray(px.size) { (px[it] ushr 24) / 255f }
        blur(near, 1); blur(near, 1)
        val far = near.copyOf()
        repeat(3) { blur(far, 5) }
        val image = ImageBitmap(SIDE, SIDE)
        val canvas = Canvas(image)
        val paint = Paint()
        for (i in px.indices) {
            val a = (far[i] * 1.15f + near[i] * 0.45f).coerceIn(0f, 1f)
            if (a < 0.004f) continue
            paint.color = Color.White.copy(alpha = a)
            val x = (i % SIDE).toFloat()
            val y = (i / SIDE).toFloat()
            canvas.drawRect(x, y, x + 1f, y + 1f, paint)
        }
        return image
    }

    /** The mean of 2[r]+1 neighbours, along the rows and then along the columns. */
    private fun blur(v: FloatArray, r: Int) {
        val line = FloatArray(SIDE)
        for (pass in 0..1) for (k in 0 until SIDE) {
            val step = if (pass == 0) 1 else SIDE
            val from = if (pass == 0) k * SIDE else k
            for (i in 0 until SIDE) line[i] = v[from + i * step]
            var sum = 0f
            for (i in 0..r) sum += line[i]
            for (i in 0 until SIDE) {
                v[from + i * step] = sum / (2 * r + 1)
                if (i + r + 1 < SIDE) sum += line[i + r + 1]
                if (i - r >= 0) sum -= line[i - r]
            }
        }
    }
}

/** The beast [key] about [width] pixels wide with all it needs to be lit, or null while that is being read. */
@Composable
fun rememberLitBeast(key: String, width: Int, program: ShaderPaint?): LitBeast? {
    val art = rememberArt(NewArt.beast(key), width)
    return key(key, art, program) {
        val lit by produceState<LitBeast?>(null) {
            if (art != null) value = withContext(Dispatchers.Default) { LitBeast(art, Halo.of(key, art), program) }
        }
        lit
    }
}

@Composable
fun rememberBeastProgram(): ShaderPaint? = remember { ShaderPaint.compile(BEAST) }

/** The program that lights beasts, where the phone can run it. */
fun beastProgram(): ShaderPaint? = ShaderPaint.compile(BEAST)

private const val BEAST = """
uniform shader uBeast;
uniform float2 uSize;
uniform float2 uArt;
uniform float uTime;
uniform float uFlood;    // 0: only a ghost of it, 1: full of light
uniform float2 uFrom;    // where the light comes in
uniform float uGhost;
uniform float uSheen;    // where a band of light crosses it, along the diagonal
uniform float uAll;
uniform float3 uHot; uniform float3 uMid; uniform float3 uDeep;

float hash(float2 p) { p = fract(p * float2(123.34, 456.21)); p += dot(p, p + 45.32); return fract(p.x * p.y); }
float noise(float2 p) {
  float2 i = floor(p); float2 f = fract(p); f = f * f * (3. - 2. * f);
  return mix(mix(hash(i), hash(i + float2(1., 0.)), f.x), mix(hash(i + float2(0., 1.)), hash(i + float2(1., 1.)), f.x), f.y);
}
float cloud(float2 p) {
  float v = 0.; float a = .52;
  for (int i = 0; i < 4; i++) { v += a * noise(p); p = float2(.8 * p.x - .6 * p.y, .6 * p.x + .8 * p.y) * 2.03 + 11.7; a *= .5; }
  return v;
}
float sq(float x) { return x * x; }

float4 main(float2 xy) {
  float2 p = xy / uSize;
  float a = uBeast.eval(p * uArt).a;
  if (a < .004) return float4(0.);
  float body = smoothstep(.02, .075, a);
  float line = smoothstep(.14, .62, a);

  // The light comes in at one point and eats its way through, with an uneven bright edge.
  float rough = (cloud(p * 7. + 3.) - .5) * .30;
  float far = distance(p, uFrom) + rough;
  float front = uFlood * 1.62 - .16;
  float lit = smoothstep(front + .015, front - .05, far);
  float edge = exp(-sq((far - front) / .035)) * step(uFlood, .999);

  // Gas that folds slowly into itself: deep in the hollows, hot where it gathers.
  float t = uTime * .07;
  float2 q = p * 3.4;
  float2 bend = float2(cloud(q + float2(t, -t * .6)), cloud(q + float2(-t * .8, t) + 7.3));
  float gas = smoothstep(.28, .82, cloud(q * 1.25 + 2.4 * bend + float2(0., -t * 1.3)));
  float3 sky = mix(uDeep * .55, uMid, gas);
  sky = mix(sky, uHot, sq(gas) * gas * .75);
  float thick = (.34 + .46 * gas);

  // Little stars in it, each with its own beat.
  float2 cell = p * 46.; float2 id = floor(cell); float h = hash(id + 3.7);
  float2 off = float2(hash(id + 1.3), hash(id + 8.1)) - .5;
  float dot_ = exp(-dot(fract(cell) - .5 - off * .6, fract(cell) - .5 - off * .6) * 60.);
  float twinkle = step(.90, h) * dot_ * (.45 + .55 * sin(uTime * (1. + 3. * hash(id + 5.)) + h * 40.));

  float sheen = exp(-sq((p.x * .82 + p.y * .57 - uSheen) / .085));

  float inner = body * lit * (1. - line);
  float3 white = mix(float3(1.), uHot, .05);
  float3 c = sky * thick * inner;
  float k = inner * .90;
  // The seam of light just inside the outline.
  float rim = smoothstep(.09, .30, a) * (1. - line) * lit;
  c += mix(uMid, uHot, .75) * rim * .26; k = max(k, rim * .24);
  c += white * twinkle * inner * .95; k = max(k, twinkle * inner * .8);
  c += mix(uHot, float3(1.), .35) * sheen * (inner * .26 + rim * .4);
  // Full of light its lines are white through and through; a ghost keeps them as fine as they are drawn.
  float drawn = mix(a * uGhost, 1. - sq(1. - a), lit);
  c = c * (1. - drawn * line) + mix(white, mix(uHot, float3(1.), .55), (1. - line) * lit) * drawn;
  k = max(k, drawn);
  c += (uHot * .75 + .25) * edge * body * .9; k = max(k, edge * body * .8);
  k = clamp(k, 0., 1.);
  return float4(min(c, float3(1.)) * uAll, k * uAll);
}
"""

/**
 * [beast] in the square of [side] round [at]. [flood] 0 is only a ghost of it and 1 is full of light, which comes in at [from], a point of the
 * picture. [sheen] is where a band of light crosses it, from 0 at one corner to 1.4 at the other. [glow] is the strength of the light round it.
 */
fun DrawScope.drawLitBeast(
    beast: LitBeast, at: Offset, side: Float, tones: Accent.Tones, seconds: Float, flood: Float = 1f, from: SkyPoint = SkyPoint(0.5f, 0.5f),
    ghost: Float = 0.16f, sheen: Float = -1f, glow: Float = 1f, strength: Float = 1f,
) {
    if (side < 1f || strength <= 0f) return
    val shine = glow * flood * strength
    if (shine > 0f) {
        val wide = side * (1f + 2f * Halo.MARGIN)
        val box = IntSize(wide.toInt(), wide.toInt())
        val corner = IntOffset((at.x - wide / 2f).toInt(), (at.y - wide / 2f).toInt())
        drawImage(beast.halo, dstOffset = corner, dstSize = box, alpha = (0.62f * shine).coerceIn(0f, 1f), colorFilter = ColorFilter.tint(tones.mid), filterQuality = FilterQuality.High)
        drawImage(beast.halo, dstOffset = corner, dstSize = box, alpha = (0.22f * shine).coerceIn(0f, 1f), colorFilter = ColorFilter.tint(tones.hot), filterQuality = FilterQuality.High)
    }
    val program = beast.program
    if (program == null) { drawPlain(beast.art, at, side, tones, flood, from, ghost, strength); return }
    program.set("uSize", side, side)
    program.set("uArt", beast.art.width.toFloat(), beast.art.height.toFloat())
    program.picture("uBeast", beast.art)
    program.set("uTime", seconds)
    program.set("uFlood", flood)
    program.set("uFrom", from.x, from.y)
    program.set("uGhost", ghost)
    program.set("uSheen", sheen)
    program.set("uAll", strength)
    program.set("uHot", tones.hot.red, tones.hot.green, tones.hot.blue)
    program.set("uMid", tones.mid.red, tones.mid.green, tones.mid.blue)
    program.set("uDeep", tones.deep.red, tones.deep.green, tones.deep.blue)
    translate(at.x - side / 2f, at.y - side / 2f) { drawRect(program.brush(), Offset.Zero, Size(side, side)) }
}

/** The same without the program: the body in the star's colour under the picture. The light comes in as a circle that grows. */
private fun DrawScope.drawPlain(art: ImageBitmap, at: Offset, side: Float, tones: Accent.Tones, flood: Float, from: SkyPoint, ghost: Float, strength: Float) {
    val corner = IntOffset((at.x - side / 2f).toInt(), (at.y - side / 2f).toInt())
    val box = IntSize(side.toInt(), side.toInt())
    if (flood < 1f && ghost > 0f) drawImage(art, dstOffset = corner, dstSize = box, alpha = ghost * strength, filterQuality = FilterQuality.High)
    if (flood <= 0f) return
    val whole = androidx.compose.ui.geometry.Rect(corner.x.toFloat(), corner.y.toFloat(), corner.x + side, corner.y + side)
    drawIntoCanvas { it.saveLayer(whole, Paint()) }
    val c = lerp(tones.mid, tones.hot, 0.25f)
    val fill = ColorMatrix(floatArrayOf(0f, 0f, 0f, 0f, c.red * 255f, 0f, 0f, 0f, 0f, c.green * 255f, 0f, 0f, 0f, 0f, c.blue * 255f, 0f, 0f, 0f, 6f, 0f))
    drawImage(art, dstOffset = corner, dstSize = box, alpha = 0.40f * strength, colorFilter = ColorFilter.colorMatrix(fill), filterQuality = FilterQuality.High)
    drawImage(art, dstOffset = corner, dstSize = box, alpha = strength, filterQuality = FilterQuality.High)
    if (flood < 1f) {
        val o = Offset(corner.x + from.x * side, corner.y + from.y * side)
        val reach = side * 1.5f * flood
        drawRect(Glow.radial(0f to Color.White, 0.88f to Color.White, 1f to Color.Transparent, center = o, radius = reach), whole.topLeft, whole.size, blendMode = BlendMode.DstIn)
    }
    drawIntoCanvas { it.restore() }
}

/** Where a beast stands when its own shape, not its picture, fills a square of [room] round [at]: the middle and the side of the picture. */
class BeastPlace(beast: Beast, at: Offset, room: Float) {
    val side: Float
    val middle: Offset

    init {
        val f = beast.frame
        side = room / maxOf(f.width, f.height)
        middle = at - Offset(((f.x0 + f.x1) / 2f - 0.5f) * side, ((f.y0 + f.y1) / 2f - 0.5f) * side)
    }

    fun of(p: SkyPoint) = Offset(middle.x + (p.x - 0.5f) * side, middle.y + (p.y - 0.5f) * side)
}

/** The outline of a beast with one star for each day of a month, ready to be run along. */
class LightRun(val beast: Beast, val days: Int) {
    val stars: List<SkyPoint> = Constellations.starsFor(beast, days)
    /** Every corner of the outline and every star on it, in order, and how far along the way each lies, 0 to 1. */
    private val points: List<SkyPoint>
    private val way: FloatArray

    init {
        val all = ArrayList<SkyPoint>()
        Constellations.outline(beast, days).forEachIndexed { i, part -> all += if (i == 0) part else part.drop(1) }
        points = all
        val d = FloatArray(all.size)
        for (i in 1 until all.size) d[i] = d[i - 1] + hypot(all[i].x - all[i - 1].x, all[i].y - all[i - 1].y)
        val far = d.last().coerceAtLeast(0.0001f)
        for (i in d.indices) d[i] /= far
        way = d
    }

    fun at(u: Float): SkyPoint {
        val x = u.coerceIn(0f, 1f)
        var i = 1
        while (i < way.size - 1 && way[i] < x) i++
        val span = way[i] - way[i - 1]
        val k = if (span <= 0f) 0f else ((x - way[i - 1]) / span).coerceIn(0f, 1f)
        return SkyPoint(points[i - 1].x + (points[i].x - points[i - 1].x) * k, points[i - 1].y + (points[i].y - points[i - 1].y) * k)
    }

    /** The outline between two moments of the run, through [place]. */
    fun path(from: Float, to: Float, place: (SkyPoint) -> Offset): Path {
        val p = Path()
        val a = place(at(from))
        p.moveTo(a.x, a.y)
        for (i in points.indices) if (way[i] > from && way[i] < to) place(points[i]).let { p.lineTo(it.x, it.y) }
        place(at(to)).let { p.lineTo(it.x, it.y) }
        return p
    }
}

/**
 * The light on its way along the outline: [x] 0 stands on the first day and 1 on the last. Behind it the line glows, each day it passes flashes
 * up, and fine dust falls from it. [gold] are the days a Mender has saved. [unit] is one design pixel. [fade] takes all of it away.
 */
fun DrawScope.drawLightRun(run: LightRun, x: Float, tones: Accent.Tones, unit: Float, gold: Set<Int> = emptySet(), fade: Float = 1f, seconds: Float = 0f, dust: Int = 90, place: (SkyPoint) -> Offset) {
    if (x <= 0f || fade <= 0f) return
    val going = x < 1f
    val round = StrokeJoin.Round
    val whole = run.path(0f, x, place)
    drawPath(whole, tones.mid.copy(alpha = 0.16f * fade), style = Stroke(9f * unit, cap = StrokeCap.Round, join = round))
    drawPath(whole, tones.hot.copy(alpha = 0.42f * fade), style = Stroke(3.2f * unit, cap = StrokeCap.Round, join = round))
    drawPath(whole, Color.White.copy(alpha = 0.90f * fade), style = Stroke(1.2f * unit, cap = StrokeCap.Round, join = round))
    // The last stretch is still white hot.
    if (going) for (k in 1..5) {
        val from = (x - 0.022f * k).coerceAtLeast(0f)
        drawPath(run.path(from, x, place), Color.White.copy(alpha = 0.17f * fade), style = Stroke((1.4f + 1.0f * (6 - k)) * unit, cap = StrokeCap.Round, join = round))
    }

    // What the light sheds hangs in the air for a moment and sinks.
    for (i in 0 until dust) {
        val born = lot(i, 1)
        val age = (x - born) / (0.10f + 0.16f * lot(i, 2))
        if (age <= 0f || age >= 1f) continue
        val o = place(run.at(born))
        val a = 2f * PI.toFloat() * lot(i, 3)
        val far = (4f + 20f * lot(i, 4)) * unit * age
        val p = Offset(o.x + far * cos(a), o.y + far * sin(a) + 20f * unit * age * age)
        drawCircle((if (i % 3 == 0) Color.White else tones.hot).copy(alpha = (1f - age) * 0.9f * fade), (0.5f + 0.9f * lot(i, 5)) * unit, p)
    }

    run.stars.forEachIndexed { i, s ->
        val u = if (run.days == 1) 0f else i / (run.days - 1f)
        if (u > x + 0.0005f) return@forEachIndexed
        val o = place(s)
        val hue = if (i + 1 in gold) GOLD else tones.hot
        val flash = 1f - ((x - u) / 0.07f).coerceIn(0f, 1f)
        val beat = 0.80f + 0.20f * sin(seconds * 2.1f + i * 1.9f)
        val r = unit * (2.0f + 3.4f * flash)
        val g = unit * (8f + 14f * flash) * beat
        drawCircle(Glow.radial(listOf(hue.copy(alpha = (0.50f + 0.35f * flash) * fade), Color.Transparent), o, g), g, o)
        drawCircle(lerp(Color.White, hue, if (i + 1 in gold) 0.55f else 0f).copy(alpha = fade), r, o)
        if (going && flash > 0f) drawCircle(Color.White.copy(alpha = 0.55f * flash * fade), unit * (4f + 16f * (1f - flash)), o, style = Stroke(1f * unit))
    }

    if (going) {
        val o = place(run.at(x))
        val g = 30f * unit
        drawCircle(Glow.radial(0f to Color.White.copy(alpha = fade), 0.14f to Color.White.copy(alpha = 0.85f * fade), 0.34f to tones.hot.copy(alpha = 0.38f * fade), 1f to Color.Transparent, center = o, radius = g), g, o)
        val s = unit * (17f + 3f * sin(seconds * 23f))
        drawPath(sparklePath(o.x, o.y, s, s * 0.11f), Color.White.copy(alpha = 0.95f * fade))
    }
}

/** The gold a Mender leaves. */
private val GOLD = Color(0xFFFFD27A)

/** Stardust thrown off the whole outline at the moment it closes, away from the middle of the animal. [x] runs 0 to 1. */
fun DrawScope.drawShed(run: LightRun, x: Float, tones: Accent.Tones, unit: Float, count: Int, place: (SkyPoint) -> Offset) {
    if (x <= 0f || x >= 1f) return
    val f = run.beast.frame
    val mid = place(SkyPoint((f.x0 + f.x1) / 2f, (f.y0 + f.y1) / 2f))
    for (i in 0 until count) {
        val late = 0.22f * lot(i, 11)
        val t = ((x - late) / (1f - late)).coerceIn(0f, 1f)
        if (t <= 0f || t >= 1f) continue
        val o = place(run.at((i + lot(i, 12)) / count))
        val d = o - mid
        val far = d.getDistance().coerceAtLeast(1f)
        val a = kotlin.math.atan2(d.y, d.x) + (lot(i, 13) - 0.5f) * 1.1f
        val u = 1f - t
        val go = (18f + 95f * lot(i, 14)) * unit * (1f - u * u * u) * (0.6f + 0.4f * far / (far + 60f * unit))
        val p = Offset(o.x + go * cos(a), o.y + go * sin(a) + 26f * unit * t * t)
        val shine = u * u * (0.7f + 0.3f * sin(t * 30f + i))
        val c = if (i % 3 == 0) Color.White else tones.hot
        if (i % 9 == 0) drawPath(sparklePath(p.x, p.y, (4f + 5f * lot(i, 15)) * unit * u, (1.0f + lot(i, 15)) * unit * u), c.copy(alpha = shine.coerceIn(0f, 1f)))
        else drawCircle(c.copy(alpha = shine.coerceIn(0f, 1f)), (0.6f + 1.3f * lot(i, 15)) * unit, p)
    }
}

/**
 * A lit month waking up in little: [t] seconds after its turn came the light runs round it, closes the outline and floods it, and it stays lit.
 * [room] is what its shape may fill round [at]. [pulse] 0 to 1 is a passing light that makes it swell once more,
 * and [grow] how far the blow of the light pushes it out. [strength] fades all of it, and without [wave] no
 * circle runs out from it.
 */
fun DrawScope.drawWaking(beast: LitBeast, run: LightRun, at: Offset, room: Float, tones: Accent.Tones, t: Float, seconds: Float, ghost: Float, pulse: Float = 0f, sheen: Float = -1f, grow: Float = 0.11f, strength: Float = 1f, wave: Boolean = true) {
    val closes = 0.85f
    val x = (t / closes).coerceIn(0f, 1f).pow(1.2f)
    val open = ((t - closes + 0.03f) / 0.75f).coerceIn(0f, 1f)
    val flood = open * open * (3f - 2f * open)
    val blow = ((t - closes) / 0.6f).coerceIn(0f, 1f)
    val stand = BeastPlace(run.beast, at, room * (1f + grow * sin(blow * PI.toFloat()) * (1f - 0.4f * blow) + 0.05f * pulse))
    val unit = room / 300f
    val breath = 0.88f + 0.12f * sin(seconds * 1.3f + run.beast.month * 0.9f)
    drawLitBeast(beast, stand.middle, stand.side, tones, seconds + run.beast.month * 7f, flood, run.stars.last(), ghost, sheen, glow = breath * (1f + 0.55f * pulse), strength = strength)
    if (t <= 0f || t > closes + 1.5f) return
    drawLightRun(run, x, tones, unit * 1.5f, fade = strength * (1f - ((t - closes) / 0.55f).coerceIn(0f, 1f)), seconds = seconds, dust = 26, place = stand::of)
    val gone = (t - closes) / 1.4f
    if (strength > 0.5f) drawShed(run, gone, tones, unit * 1.7f, 44, stand::of)
    if (wave && gone > 0f && gone < 1f) {
        val o = 1f - gone
        val r = room * (0.28f + 0.50f * (1f - o * o * o))
        drawCircle(tones.hot.copy(alpha = 0.20f * o * o * strength), r, at, style = Stroke(9f * unit * 1.5f * o))
        drawCircle(Color.White.copy(alpha = 0.55f * o * o * strength), r, at, style = Stroke(1.6f * unit * 1.5f))
        val f = (1f - gone * 2.4f).coerceAtLeast(0f) * strength
        if (f > 0f) drawCircle(Glow.radial(listOf(Color.White.copy(alpha = 0.75f * f), tones.hot.copy(alpha = 0.35f * f), Color.Transparent), stand.of(run.stars.last()), room * 0.55f), room * 0.55f, stand.of(run.stars.last()))
    }
}
