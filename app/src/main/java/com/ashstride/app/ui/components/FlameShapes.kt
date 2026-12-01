package com.ashstride.app.ui.components

import androidx.compose.ui.graphics.Path

/**
 * The Ashstride mark: a four-point star with concave sides. Unit coordinates, square ([ASPECT] is 1). Used for every small
 * icon: navigation, goal pill, badges, avatar, journey marker, card ornaments.
 */
object FlameShapes {
    const val ASPECT = 1f

    /** The mark as one filled shape in the box at ([ox], [oy]) of size [w] x [h]. */
    fun silhouette(ox: Float, oy: Float, w: Float, h: Float): Path {
        fun x(u: Float) = ox + u * w
        fun y(v: Float) = oy + v * h
        val p = Path()
        p.moveTo(x(0.50f), y(0.00f))
        p.quadraticBezierTo(x(0.57f), y(0.43f), x(1.00f), y(0.50f))
        p.quadraticBezierTo(x(0.57f), y(0.57f), x(0.50f), y(1.00f))
        p.quadraticBezierTo(x(0.43f), y(0.57f), x(0.00f), y(0.50f))
        p.quadraticBezierTo(x(0.43f), y(0.43f), x(0.50f), y(0.00f))
        p.close()
        return p
    }

    /** The mark fitted and centred in a box of [boxW] x [boxH] at ([left], [top]). */
    fun silhouetteIn(left: Float, top: Float, boxW: Float, boxH: Float): Path {
        val s = minOf(boxW, boxH)
        return silhouette(left + (boxW - s) / 2f, top + (boxH - s) / 2f, s, s)
    }
}
