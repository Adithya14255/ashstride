package com.ashstride.app.ui.theme

import android.content.Context
import android.graphics.Typeface
import androidx.core.content.res.ResourcesCompat
import com.ashstride.app.R

/** Bundled Cormorant + Work Sans for Canvas [android.graphics.Paint] text (charts, card export). */
object AppFonts {
    fun display(context: Context): Typeface? = ResourcesCompat.getFont(context, R.font.cormorant_garamond)

    fun displayItalic(context: Context): Typeface? =
        ResourcesCompat.getFont(context, R.font.cormorant_garamond_italic)

    fun label(context: Context): Typeface? = ResourcesCompat.getFont(context, R.font.work_sans)
}