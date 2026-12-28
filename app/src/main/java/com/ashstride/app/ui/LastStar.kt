package com.ashstride.app.ui

import android.app.Activity
import android.content.Context
import android.os.Build
import com.ashstride.app.R
import com.ashstride.app.domain.FlameEngine

/**
 * The star that was worn the last time the app was open. The history takes a moment to read, and the eclipse of the opening should
 * have the colour of the star from its first frame, also in the picture the system shows before the app has even started.
 */
object LastStar {
    private const val FILE = "last_star"
    private const val STAR = "star"

    private fun prefs(context: Context) = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    /** The star of last time, or null if there was none: the eclipse then has the violet of the app's icon. */
    fun read(context: Context): Int? = prefs(context).getInt(STAR, -1).takeIf { it in 0 until FlameEngine.STAR_COUNT }

    fun wear(activity: Activity, star: Int) {
        if (star !in THEMES.indices || read(activity) == star) return
        prefs(activity).edit().putInt(STAR, star).apply()
        if (Build.VERSION.SDK_INT >= 31) activity.splashScreen.setSplashScreenTheme(THEMES[star])
    }

    private val THEMES = intArrayOf(
        R.style.Theme_Ashstride_Star0, R.style.Theme_Ashstride_Star1, R.style.Theme_Ashstride_Star2, R.style.Theme_Ashstride_Star3,
        R.style.Theme_Ashstride_Star4, R.style.Theme_Ashstride_Star5, R.style.Theme_Ashstride_Star6, R.style.Theme_Ashstride_Star7,
        R.style.Theme_Ashstride_Star8, R.style.Theme_Ashstride_Star9, R.style.Theme_Ashstride_Star10, R.style.Theme_Ashstride_Star11,
        R.style.Theme_Ashstride_Star12, R.style.Theme_Ashstride_Star13,
    )
}
