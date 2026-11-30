package com.ashstride.app.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.ashstride.app.domain.FlameEngine
import com.ashstride.app.domain.FlameInfo
import com.ashstride.app.domain.FlameLook

/** The three colours other screens tint themselves with: crystal body, glow, white-hot heart. */
class FlameColors(val outer: Color, val mid: Color, val core: Color) {
    /** Darker than [outer]. */
    val deep: Color get() = lerp(outer, Color.Black, 0.5f)

    /** Between [mid] and [core]. */
    val inner: Color get() = lerp(mid, core, 0.5f)
}

/**
 * Everything one flame tier is painted with. [deep] is the shadow side of a facet and [light] the lit side,
 * [hot] is the heart of the crystal, [glow] the halo and neon, [rim] the bright edge, [trim] the gold used on
 * the ornaments of the top tiers.
 */
class CrystalPalette(
    val deep: Color,
    val base: Color,
    val light: Color,
    val hot: Color,
    val glow: Color,
    val rim: Color,
    val trim: Color,
)

/**
 * How a streak is drawn. [tier] is 0..9 (the ten tiers of the concept art), [heat] 0..1 rises across the tier
 * (a visible step every 5 days, a little more every day), [layers] is the extra orbit rings and rays from 100
 * days, [prismatic] is the hue-cycling look from 200 days.
 */
class FlameStyle(val tier: Int, val heat: Float, val layers: Int, val prismatic: Boolean)

val FLAME_TIER_NAMES: List<String> = listOf(
    "Dull Spark", "Kindled Ember", "Ignited Flame", "White Heat", "Cobalt Blaze",
    "Wildfire", "Shadowfire", "Dragonfire", "Celestial Flame", "Eternal Singularity",
)

private val ROMAN = listOf("I", "II", "III", "IV", "V", "VI", "VII", "VIII", "IX", "X")

/**
 * Ten tiers, a new one every ten days (two flame stages), the last from day 90 onward. Inside a tier the flame
 * still steps up every 5 days and grows a little every day, so something changes at least that often.
 */
fun flameStyle(info: FlameInfo): FlameStyle {
    val top = info.look == FlameLook.SOLAR || info.look == FlameLook.PRISMATIC
    val tier = if (top) 9 else (info.stage / 2).coerceIn(0, 9)
    val heat = if (top) 1f else (((info.stage % 2) + info.growth) / 2f).coerceIn(0f, 1f)
    return FlameStyle(tier, heat, info.solarLayers, info.look == FlameLook.PRISMATIC)
}

private fun hsv(h: Float, s: Float, v: Float): Color =
    Color(android.graphics.Color.HSVToColor(floatArrayOf(h, s, v)))

private fun cp(deep: Long, base: Long, light: Long, hot: Long, glow: Long, rim: Long, trim: Long = 0xFFE6B84A) =
    CrystalPalette(Color(deep), Color(base), Color(light), Color(hot), Color(glow), Color(rim), Color(trim))

// deep (tips and shadow), base (body), light (lower body), hot (core), glow (aura), rim (edge light).
private val PALETTES: List<CrystalPalette> = listOf(
    cp(0xFF3A2C24, 0xFF7A5A48, 0xFFB07A58, 0xFFFFB878, 0xFFA8643E, 0xFFC89A7C),
    cp(0xFF6A1404, 0xFFD23A0C, 0xFFF4742A, 0xFFFFC883, 0xFFFF5A1F, 0xFFFF9A5C),
    cp(0xFF8A2A02, 0xFFF26A10, 0xFFFFA238, 0xFFFFE6A6, 0xFFFF7A1A, 0xFFFFB866),
    cp(0xFFC2560C, 0xFFFFA92A, 0xFFFFDC72, 0xFFFFFFFF, 0xFFFFC24A, 0xFFFFF0B8),
    cp(0xFF0A2E9A, 0xFF2E6CFF, 0xFF74B4FF, 0xFFEAF6FF, 0xFF3D8BFF, 0xFFAED8FF),
    cp(0xFF0A5A2A, 0xFF24C45C, 0xFF84F27E, 0xFFF2FFDC, 0xFF3DE36A, 0xFFB8FFA6),
    cp(0xFF1C0740, 0xFF5E24CC, 0xFFA676FF, 0xFFF2E6FF, 0xFF8A4DFF, 0xFFD0B0FF),
    cp(0xFF6E0804, 0xFFE4280C, 0xFFFF6E1E, 0xFFFFD670, 0xFFFF3A12, 0xFFFFA060),
    cp(0xFFB09460, 0xFFF4E6BE, 0xFFFFFBEA, 0xFFFFFFFF, 0xFFFFE3A0, 0xFFFFF4D2),
    cp(0xFFB4883A, 0xFFFFE2A0, 0xFFFFF6DC, 0xFFFFFFFF, 0xFFFFD27A, 0xFFFFF2C6),
)

fun crystalPalette(info: FlameInfo): CrystalPalette {
    val st = flameStyle(info)
    if (st.prismatic) {
        val h = info.hueShiftDegrees.toFloat()
        // One clear colour per 20-day stage (see FlameEngine.singularityStageIndex), so the colour tells the stage.
        return CrystalPalette(
            deep = hsv(h, 0.88f, 0.50f),
            base = hsv(h, 0.78f, 0.98f),
            light = hsv(h, 0.45f, 1f),
            hot = hsv(h, 0.08f, 1f),
            glow = hsv(h, 0.80f, 1f),
            rim = hsv(h, 0.32f, 1f),
            trim = Color(0xFFE6B84A),
        )
    }
    return PALETTES[st.tier]
}

fun flameColors(info: FlameInfo): FlameColors {
    val p = crystalPalette(info)
    return FlameColors(outer = p.base, mid = p.glow, core = p.hot)
}

/** Name of the tier, as on the concept art. */
fun flameName(info: FlameInfo): String = FLAME_TIER_NAMES[flameStyle(info).tier]

/** "TIER X" style label. */
fun flameTierLabel(info: FlameInfo): String = "TIER " + ROMAN[flameStyle(info).tier]

/**
 * The streak flame, drawn as living fire. Ten tiers (see [FLAME_TIER_NAMES]); each has its own colour and its own way of
 * burning, and every one of them moves: tongues lick upward, the core pulses, embers rise.
 */
@Composable
fun FlameView(info: FlameInfo, modifier: Modifier = Modifier, halo: Boolean = true) {
    val transition = rememberInfiniteTransition(label = "flame")
    val sway by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2300, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "sway",
    )
    val dance by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1350, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "dance",
    )
    val flicker by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(520, easing = LinearEasing), RepeatMode.Reverse),
        label = "flicker",
    )
    val rise by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(3400, easing = LinearEasing), RepeatMode.Restart),
        label = "rise",
    )
    val spin by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(16000, easing = LinearEasing), RepeatMode.Restart),
        label = "spin",
    )

    Canvas(modifier) {
        drawFlame(info, sway, dance, flicker, rise, spin, halo)
    }
}

/** One short line per tier, in the order of [FLAME_TIER_NAMES]. Colour-neutral on purpose, the flame itself shows the colour. */
val FLAME_TIER_DESCRIPTIONS: List<String> = listOf(
    "A faint spark smouldering in the ash. Small, but it has not gone out.",
    "The first real heat: a young flame takes hold of the coals.",
    "Open fire at last, with tongues that move on their own.",
    "So hot it has lost its colour. The heart burns almost white.",
    "Heat turned steady and blue. A disciplined, quiet burn.",
    "Wild and restless, throwing tongues wherever it is fed.",
    "A dark heart wrapped in violet light. It burns without fear.",
    "Fire with wings. It no longer asks permission.",
    "A flame that belongs to the sky, with a halo that follows it.",
    "The fire at the end of the road. From day 100 it gains orbit rings, and from day 200 it shifts to a new colour every 20 days.",
)

/** Streak days the flame is showing, rebuilt from its stage. */
fun flameTotalDays(info: FlameInfo): Int = info.stage * FlameEngine.DAYS_PER_STAGE + info.dayInStage

fun flameRoman(tier: Int): String = ROMAN[tier.coerceIn(0, 9)]

/** A flame as it looks in the middle of [tier], for the tier map. */
fun flamePreviewInfo(tier: Int): FlameInfo = FlameEngine.info(tier.coerceIn(0, 9) * 10 + 5, false)

fun flameTierRange(tier: Int): String =
    if (tier >= 9) "Day 90 and beyond" else "Days ${tier * 10} to ${tier * 10 + 9}"

/** Days until the flame enters the next tier, or null on the last one. */
fun flameDaysToNextTier(info: FlameInfo): Int? {
    val tier = flameStyle(info).tier
    return if (tier >= 9) null else (tier + 1) * 10 - flameTotalDays(info)
}

/** One colour stage of the last tier. [sampleDay] is a day on which the flame shows exactly this colour. */
class SingularityStage(val name: String, val fromDay: Int, val toDay: Int?, val sampleDay: Int) {
    val range: String get() = if (toDay == null) "$fromDay+" else "$fromDay-$toDay"
}

/** The eight colour stages of Eternal Singularity, in order. The six prismatic colours repeat every 120 days from day 320. */
val SINGULARITY_STAGES: List<SingularityStage> = listOf(
    SingularityStage("Golden White", 90, 99, 90),
    SingularityStage("Solar", 100, 199, 100),
    SingularityStage("Crimson", 200, 219, 200),
    SingularityStage("Amber", 220, 239, 220),
    SingularityStage("Emerald", 240, 259, 240),
    SingularityStage("Azure", 260, 279, 260),
    SingularityStage("Sapphire", 280, 299, 280),
    SingularityStage("Orchid", 300, 319, 300),
)

/** The colour a stage actually shows on the flame. */
fun singularityStageColor(stage: SingularityStage): Color = crystalPalette(FlameEngine.info(stage.sampleDay, false)).glow
