package com.ashstride.app.widget

import android.content.Context
import android.content.res.Configuration
import android.graphics.Bitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import com.ashstride.app.domain.NoteChoice
import com.ashstride.app.domain.NoteLook
import com.ashstride.app.domain.NotificationRules
import com.ashstride.app.domain.WalkPace
import com.ashstride.app.ui.components.RingShaders
import com.ashstride.app.ui.components.ShaderPaint
import com.ashstride.app.ui.components.StarShaders
import com.ashstride.app.ui.components.chipPicture
import com.ashstride.app.ui.components.starPalette
import com.ashstride.app.ui.theme.AppFonts
import com.ashstride.app.ui.widget.NoteDay
import com.ashstride.app.ui.widget.NoteFace
import com.ashstride.app.ui.widget.NoteFacts
import com.ashstride.app.ui.widget.drawNoteArt
import com.ashstride.app.ui.widget.drawNoteInk
import com.ashstride.app.ui.widget.drawWidgetStar
import com.ashstride.app.ui.widget.drawWidgetStarPlain
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.roundToInt

/** One size of the notification of today's steps: the pictures, if it has any, and the words in white that lie on them. */
class NotePictures(val art: Bitmap?, val ink: Bitmap) {
    companion object {
        /** A notification that weighs too much is thrown away by the phone. Light is soft, so it needs fewer pixels than words. */
        private const val ART_DENSITY = 2.5f
        private const val INK_DENSITY = 3f

        fun of(context: Context, large: Boolean, f: NoteFacts, c: NoteChoice, day: Boolean): NotePictures {
            val dp = context.resources.displayMetrics.density
            val high = if (large) NoteFace.large(c.look) else NoteFace.SMALL
            fun side(length: Int, density: Float) = (length * density).roundToInt().coerceAtLeast(1)
            // In halves, so that both have whole pixels at the edges and lie exactly on each other.
            val even = ceil(dp * 2f) / 2f
            val a = minOf(even, ART_DENSITY)
            val i = minOf(even, INK_DENSITY)
            return NotePictures(
                art = if (c.look == NoteLook.NUMBER) null else art(side(NoteFace.WIDTH, a), side(high, a), a, c.look, large, f, day),
                ink = picture(side(NoteFace.WIDTH, i), side(high, i), i) { drawNoteInk(c.look, large, f, c, AppFonts.display(context), AppFonts.label(context)) },
            )
        }

        private fun art(w: Int, h: Int, density: Float, look: NoteLook, large: Boolean, f: NoteFacts, day: Boolean): Bitmap {
            val star = if (look == NoteLook.WEEK) null else ShaderPaint.compile(StarShaders.star(f.sky.flame.star))
            val ring = if (star == null) null else RingShaders.compile()
            val drawn = if (star == null || ring == null) null
            else chipPicture(w, h, density) { drawNoteArt(look, large, f, day) { ringed -> drawWidgetStar(star, if (ringed) ring else null, f.sky) } }
            return drawn?.asAndroidBitmap() ?: picture(w, h, density) { drawNoteArt(look, large, f, day) { ringed -> drawWidgetStarPlain(f.sky, ringed = ringed) } }
        }

        /** The colour of the words on light notifications ([day]) or dark ones. */
        fun ink(c: NoteChoice, star: Int, day: Boolean): Color = when {
            c.tinted -> starPalette(star).run { if (day) base else light }
            day -> Color(0xFF1B1626)
            else -> Color.White
        }

        /** Whether the phone, and with it its notifications, is set to light. */
        fun day(context: Context): Boolean =
            context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK != Configuration.UI_MODE_NIGHT_YES
    }
}

/** What the notification has to say of [now]. [pace] is how many steps a minute this person walks. */
fun noteFacts(now: SkyNow, c: NoteChoice, pace: Int): NoteFacts {
    val f = now.facts
    val days = now.ledger.associateBy { it.date }
    val week = (6L downTo 0L).map { back ->
        val date = now.today.minusDays(back)
        val d = days[date]
        NoteDay(date.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault()), if (d == null || d.goal <= 0) 0f else d.steps.toFloat() / d.goal)
    }
    return NoteFacts(f, week, NotificationRules.noteExtra(c.extra, f.goal - f.steps, WalkPace.minutes(f.goal - f.steps, pace), f.streak, days[now.today]?.distanceKm ?: 0.0))
}
