package com.ashstride.app.ui.theme

import android.content.Context
import android.graphics.Paint
import android.graphics.Typeface
import androidx.core.content.res.ResourcesCompat
import com.ashstride.app.R

/**
 * Bundled Cormorant + Work Sans for Canvas [Paint] text (charts, card export). Both are variable fonts, so a weight is
 * applied with [weigh] rather than by picking a different typeface.
 */
object AppFonts {
    fun display(context: Context): Typeface? = ResourcesCompat.getFont(context, R.font.cormorant_garamond)

    fun displayItalic(context: Context): Typeface? =
        ResourcesCompat.getFont(context, R.font.cormorant_garamond_italic)

    fun label(context: Context): Typeface? = ResourcesCompat.getFont(context, R.font.work_sans)
}

/** Sets the variable-font weight of a Paint (100..900). */
fun Paint.weigh(weight: Int): Paint {
    fontVariationSettings = "'wght' $weight"
    return this
}
