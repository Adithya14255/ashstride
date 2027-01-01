package com.ashstride.app.ui.theme

import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import androidx.core.content.res.ResourcesCompat
import com.ashstride.app.R

/**
 * The two bundled fonts for text drawn on a Canvas with a [Paint] (charts, export cards, the widget). Figtree is a variable
 * font, so its weight is set with [weigh]; Marcellus has only one.
 */
object AppFonts {
    fun display(context: Context): Typeface? = ResourcesCompat.getFont(context, R.font.marcellus)

    fun label(context: Context): Typeface? = ResourcesCompat.getFont(context, R.font.figtree)
}

/** Sets the weight of a Paint that uses Figtree (300..900). It does nothing to Marcellus. */
fun Paint.weigh(weight: Int): Paint {
    fontVariationSettings = "'wght' $weight"
    return this
}
