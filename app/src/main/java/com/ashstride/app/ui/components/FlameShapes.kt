package com.ashstride.app.ui.components

import androidx.compose.ui.graphics.Path

/**
 * The Ashstride flame mark: one tall tongue with a smaller tongue at its right shoulder, on a round base. Unit
 * coordinates (u across, v down, both 0..1); the mark is [ASPECT] wide for every 1.0 of height. Used for every small
 * icon: navigation, goal pill, badges, avatar, journey marker, card ornaments.
 */
object FlameShapes {
    const val ASPECT = 0.78f

    /** The mark as one filled shape in the box at ([ox], [oy]) of size [w] x [h]. */
    fun silhouette(ox: Float, oy: Float, w: Float, h: Float): Path {
        fun x(u: Float) = ox + u * w
        fun y(v: Float) = oy + v * h
        val p = Path()
        p.moveTo(x(0.50f), y(1.00f))
        p.cubicTo(x(0.20f), y(1.00f), x(0.00f), y(0.80f), x(0.03f), y(0.58f))
        p.cubicTo(x(0.06f), y(0.38f), x(0.30f), y(0.28f), x(0.42f), y(0.00f))
        p.cubicTo(x(0.54f), y(0.20f), x(0.62f), y(0.30f), x(0.63f), y(0.44f))
        p.cubicTo(x(0.67f), y(0.36f), x(0.72f), y(0.28f), x(0.76f), y(0.20f))
        p.cubicTo(x(0.97f), y(0.40f), x(1.00f), y(0.60f), x(0.97f), y(0.72f))
        p.cubicTo(x(0.93f), y(0.90f), x(0.76f), y(1.00f), x(0.50f), y(1.00f))
        p.close()
        return p
    }

    /** The hot inner tongue of the mark, for two-tone icons. */
    fun core(ox: Float, oy: Float, w: Float, h: Float): Path {
        fun x(u: Float) = ox + u * w
        fun y(v: Float) = oy + v * h
        val p = Path()
        p.moveTo(x(0.50f), y(0.96f))
        p.cubicTo(x(0.32f), y(0.96f), x(0.24f), y(0.84f), x(0.27f), y(0.72f))
        p.cubicTo(x(0.30f), y(0.60f), x(0.44f), y(0.56f), x(0.47f), y(0.40f))
        p.cubicTo(x(0.58f), y(0.52f), x(0.74f), y(0.62f), x(0.72f), y(0.76f))
        p.cubicTo(x(0.70f), y(0.90f), x(0.62f), y(0.96f), x(0.50f), y(0.96f))
        p.close()
        return p
    }

    /** The mark fitted and centred in a box of [boxW] x [boxH] at ([left], [top]). */
    fun silhouetteIn(left: Float, top: Float, boxW: Float, boxH: Float): Path {
        var h = boxH
        var w = h * ASPECT
        if (w > boxW) {
            w = boxW
            h = w / ASPECT
        }
        return silhouette(left + (boxW - w) / 2f, top + (boxH - h) / 2f, w, h)
    }

    /** The inner tongue fitted like [silhouetteIn]. */
    fun coreIn(left: Float, top: Float, boxW: Float, boxH: Float): Path {
        var h = boxH
        var w = h * ASPECT
        if (w > boxW) {
            w = boxW
            h = w / ASPECT
        }
        return core(left + (boxW - w) / 2f, top + (boxH - h) / 2f, w, h)
    }
}
