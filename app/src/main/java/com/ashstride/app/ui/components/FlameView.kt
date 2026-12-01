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

/** The three colours other screens tint themselves with: body, glow, white-hot heart. */
class FlameColors(val outer: Color, val mid: Color, val core: Color) {
    /** Darker than [outer]. */
    val deep: Color get() = lerp(outer, Color.Black, 0.5f)

    /** Between [mid] and [core]. */
    val inner: Color get() = lerp(mid, core, 0.5f)
}

/**
 * Everything one star is painted with. [deep] is the shadow side, [light] the lit side, [hot] the heart, [glow] the halo,
 * [rim] the bright edge, [trim] the gold of the ornaments.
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

/** [star] is the index drawn (see [FlameEngine]); [heat] 0..1 is how grown it looks; [tier] 0..9 is its tier. */
class FlameStyle(val star: Int, val heat: Float) {
    val tier: Int get() = if (star >= FlameEngine.FIRST_FORM) FlameEngine.BLACK_HOLE_TIER else star
    val isBlackHole: Boolean get() = star >= FlameEngine.FIRST_FORM
}

fun flameStyle(info: FlameInfo): FlameStyle =
    FlameStyle(info.star.coerceIn(0, FlameEngine.STAR_COUNT - 1), FlameEngine.heatFor(info.total, info.star))

/** The ten tiers of the cycle, in order. The last one is the black hole, in seven forms. */
val FLAME_TIER_NAMES: List<String> = listOf(
    "Protostar", "Brown Dwarf", "Red Dwarf", "Yellow Dwarf", "Blue Giant",
    "Red Supergiant", "Supernova", "White Dwarf", "Pulsar", "Black Hole",
)

/** The seven forms of the black hole, in the order they unlock. */
val BLACK_HOLE_FORMS: List<String> = listOf(
    "Collapse", "Singularity", "Accretion Disk", "Quasar Jet", "Supermassive", "Hawking Decay", "Micro / Reset",
)

/** All sixteen stars by index: nine tiers, then the seven black hole forms. */
val STAR_NAMES: List<String> = FLAME_TIER_NAMES.take(FlameEngine.FIRST_FORM) + BLACK_HOLE_FORMS

private fun cp(deep: Long, base: Long, light: Long, hot: Long, glow: Long, rim: Long, trim: Long = 0xFFE6B84A) =
    CrystalPalette(Color(deep), Color(base), Color(light), Color(hot), Color(glow), Color(rim), Color(trim))

// deep (shadow), base (body), light (lit side), hot (heart), glow (halo), rim (edge light).
private val PALETTES: List<CrystalPalette> = listOf(
    cp(0xFF3A2218, 0xFF9A5A32, 0xFFE0A060, 0xFFFFE2B0, 0xFFE08A48, 0xFFF0C08A), // Protostar
    cp(0xFF2E1612, 0xFF8A3E34, 0xFFC26A52, 0xFFE8A080, 0xFFB4503E, 0xFFD88A70), // Brown Dwarf
    cp(0xFF5A0A06, 0xFFE0381C, 0xFFFF6A3C, 0xFFFFC09A, 0xFFFF4A24, 0xFFFF8A68), // Red Dwarf
    cp(0xFFB05A0C, 0xFFFFB724, 0xFFFFE066, 0xFFFFFAD0, 0xFFFFC83A, 0xFFFFEA9A), // Yellow Dwarf
    cp(0xFF0A2A8A, 0xFF2A7CFF, 0xFF7CC4FF, 0xFFEAF8FF, 0xFF3A9CFF, 0xFFB4E0FF), // Blue Giant
    cp(0xFF6A1004, 0xFFFF4A18, 0xFFFF8A3A, 0xFFFFD08A, 0xFFFF5A22, 0xFFFFA070), // Red Supergiant
    cp(0xFF4A1470, 0xFFC04AE0, 0xFFFF9AF0, 0xFFFFF4D0, 0xFFD25CFF, 0xFFFFC0F4), // Supernova
    cp(0xFF6A7AA0, 0xFFDCE8FF, 0xFFF4F8FF, 0xFFFFFFFF, 0xFFB8D0FF, 0xFFFFFFFF), // White Dwarf
    cp(0xFF0A3A8A, 0xFF3A9CFF, 0xFF9AE0FF, 0xFFFFFFFF, 0xFF48C0FF, 0xFFCBF0FF), // Pulsar
    cp(0xFF6A3A0A, 0xFFFFB02E, 0xFFFFD87A, 0xFFFFFFFF, 0xFFFFA020, 0xFFFFE0A0), // Collapse
    cp(0xFF05030C, 0xFF1A1030, 0xFF6A4AC0, 0xFFFFFFFF, 0xFF7A5AE0, 0xFFC8B4FF), // Singularity
    cp(0xFF3A1004, 0xFFFF7A1C, 0xFFFFB84A, 0xFFFFF0C0, 0xFFFF8A2A, 0xFFFFC880), // Accretion Disk
    cp(0xFF0A1A5A, 0xFF4A8CFF, 0xFFB0D8FF, 0xFFFFFFFF, 0xFF5AA8FF, 0xFFD8EEFF), // Quasar Jet
    cp(0xFF1A0A3A, 0xFF6A3AC0, 0xFFB48CFF, 0xFFFFE8FF, 0xFF8A5AFF, 0xFFD8C0FF), // Supermassive
    cp(0xFF1A1426, 0xFF6A5A82, 0xFFA89ABF, 0xFFFFE0F0, 0xFF9A7ABF, 0xFFD0C0E0), // Hawking Decay
    cp(0xFF6A5420, 0xFFFFD66A, 0xFFFFF0B0, 0xFFFFFFFF, 0xFFFFD27A, 0xFFFFF4D0), // Micro / Reset
)

fun starPalette(star: Int): CrystalPalette = PALETTES[star.coerceIn(0, PALETTES.size - 1)]

fun crystalPalette(info: FlameInfo): CrystalPalette = starPalette(info.star)

fun flameColors(info: FlameInfo): FlameColors {
    val p = crystalPalette(info)
    return FlameColors(outer = p.base, mid = p.glow, core = p.hot)
}

/** Name of the star being shown. */
fun flameName(info: FlameInfo): String = STAR_NAMES[info.star.coerceIn(0, STAR_NAMES.size - 1)]

/** "TIER 7", or "TIER 10 · FORM 3" on the black hole. */
fun flameTierLabel(info: FlameInfo): String = starTierLabel(info.star)

fun starTierLabel(star: Int): String =
    if (star < FlameEngine.FIRST_FORM) "TIER ${star + 1}" else "TIER 10 · FORM ${star - FlameEngine.FIRST_FORM + 1}"

/**
 * The streak star, drawn in code. Sixteen stars: nine of stellar evolution and the seven forms of a black hole. Each moves:
 * spirals turn, rays breathe, jets sweep, particles stream.
 */
@Composable
fun FlameView(info: FlameInfo, modifier: Modifier = Modifier, halo: Boolean = true) {
    val transition = rememberInfiniteTransition(label = "star")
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
        animationSpec = infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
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
        drawStar(info, sway, dance, flicker, rise, spin, halo)
    }
}

/** One line per star, in the order of [STAR_NAMES]. */
val STAR_DESCRIPTIONS: List<String> = listOf(
    "A cloud of gas and dust, turning, drawing itself into a core. Nothing has lit yet, but everything will.",
    "Too small to burn for real, glowing with the heat it was born with. A banded, dim ember.",
    "A small, red, patient star. It burns slowly and it will burn for a very long time.",
    "Steady, warm and golden, with a world in orbit. The kind of star a life can be built around.",
    "Young, enormous and blindingly blue. It burns fast, and it is not afraid of it.",
    "Swollen and red, its surface boiling in vast cells. Near the end, and magnificent.",
    "The explosion at the end of a giant's life. For a few weeks it outshines a galaxy.",
    "What the fire leaves behind: a small, white-hot ember the size of a world, cooling for ever.",
    "A spinning neutron star sweeping the dark with twin beams of light, keeping time like a lighthouse.",
    "The star falls in on itself. Nothing can hold the weight, and the collapse has begun.",
    "All of it, crushed into a point. Light bends round it, and a thin ring marks where it was.",
    "Matter spirals in and glows white-hot before it vanishes. The brightest thing in the dark is the edge of a hole.",
    "The hole feeds so hard that it throws two beams of light across the universe.",
    "A hole millions of suns wide, ringed with its own violet light. Whole galaxies turn round it.",
    "Even a black hole gives light back, one particle at a time, as it slowly fades.",
    "At the end, a point of light is left, and it is the seed of the next star. The cycle begins again.",
)

/** Streak days the star is showing. */
fun flameTotalDays(info: FlameInfo): Int = info.total

/** Days until the next star unlocks, or null once all sixteen are. */
fun flameDaysToNextStar(info: FlameInfo): Int? = FlameEngine.nextUnlock(info.total)?.second

/** Name of the next star to unlock, or null. */
fun flameNextStarName(info: FlameInfo): String? = FlameEngine.nextUnlock(info.total)?.let { STAR_NAMES[it.first] }

/** A star as it looks in the gallery: shown at the day it unlocks plus a little, so it is mid-growth. */
fun starPreviewInfo(star: Int, mend: Boolean = false): FlameInfo {
    val s = star.coerceIn(0, FlameEngine.STAR_COUNT - 1)
    return FlameEngine.info(FlameEngine.starUnlockDay(s), mend, s)
}
