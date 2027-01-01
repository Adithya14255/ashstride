package com.ashstride.app.ui

import com.ashstride.app.domain.FeatUnit
import java.text.NumberFormat
import java.util.Locale

object Fmt {
    private val nf: NumberFormat = NumberFormat.getIntegerInstance(Locale.US)
    fun n(v: Long): String = nf.format(v)
    fun n(v: Int): String = nf.format(v.toLong())
    /** How much of what a ladder counts, without its name: "82,300", "24.1 km", "46", "3". */
    fun feat(unit: FeatUnit, v: Double): String = if (unit == FeatUnit.KM) (if (v < 1_000) km(v) else n(v.toLong()) + " km") else n(v.toLong())
    fun km(v: Double): String = String.format(Locale.US, "%.1f km", v)
}
