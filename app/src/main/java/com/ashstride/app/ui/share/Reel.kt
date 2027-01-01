package com.ashstride.app.ui.share

import android.content.Context
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.ashstride.app.domain.Constellations
import com.ashstride.app.domain.LedgerDay
import com.ashstride.app.ui.components.Halo
import com.ashstride.app.ui.components.LitBeast
import com.ashstride.app.ui.components.NewArt
import com.ashstride.app.ui.components.RingShaders
import com.ashstride.app.ui.components.ShaderPaint
import com.ashstride.app.ui.components.StarShaders
import com.ashstride.app.ui.components.beastProgram
import com.ashstride.app.ui.components.chipPicture
import com.ashstride.app.ui.profile.CardExport
import com.ashstride.app.ui.theme.AppFonts
import com.ashstride.app.ui.year.YearCard
import java.time.LocalDate
import java.util.stream.IntStream

/** Draws the moment [t] of a film, or with [still] the picture that is its last moment. */
typealias Painter = DrawScope.(t: Float, still: Boolean) -> Unit

/** What can be shared as a picture or a video of the size of a story: a month or a year. */
interface Reel {
    /** What the page is called. */
    val title: String
    /** The picture in words. */
    val about: String
    /** What it is called in the photos. */
    val file: String
    val seconds: Float

    /** Gets ready what is needed to draw it [width] wide. The programs run only on the graphics chip: [chip] is false where there is none. Slow. */
    fun painter(context: Context, width: Int, chip: Boolean, grain: Boolean): Painter

    /** The picture. Slow. */
    fun picture(context: Context, width: Int): ImageBitmap
}

class MonthReel(private val card: MonthCard) : Reel {
    private val film = MonthFilm(card)
    override val title = "Share your month"
    override val about = "${film.name} ${card.month.year}, ${card.kept} days kept"
    override val file = card.month.toString()
    override val seconds get() = film.seconds

    override fun painter(context: Context, width: Int, chip: Boolean, grain: Boolean): Painter {
        val key = Constellations.forMonth(card.month.monthValue).key
        val beast = NewArt.load(context, NewArt.beast(key), 620 * width / MonthCard.W)?.let { LitBeast(it, Halo.of(key, it), if (chip) beastProgram() else null) }
        val ink = MonthInk(beast, if (chip) ShaderPaint.compile(StarShaders.star(card.star.star)) else null, AppFonts.display(context), AppFonts.label(context), if (grain) ReelMaker.grain() else null)
        return { t, still -> with(film) { drawMonth(ink, t, still) } }
    }

    override fun picture(context: Context, width: Int): ImageBitmap {
        val height = width * MonthCard.H / MonthCard.W
        if (beastProgram() != null) {
            val paint = painter(context, width, chip = true, grain = false)
            chipPicture(width, height) { paint(seconds, true) }?.let { return it }
        }
        val paint = painter(context, width, chip = false, grain = false)
        return ImageBitmap(width, height).also {
            CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(it), Size(width.toFloat(), height.toFloat())) { paint(seconds, true) }
        }
    }
}

class YearReel(private val card: YearCard, byDate: Map<LocalDate, LedgerDay>, today: LocalDate) : Reel {
    private val film = YearFilm(card, byDate, today)
    override val title = "Share your year"
    override val about = "Your ${card.recap.year} on one picture"
    override val file = card.recap.year.toString()
    override val seconds get() = film.seconds

    override fun painter(context: Context, width: Int, chip: Boolean, grain: Boolean): Painter {
        val program = if (chip) beastProgram() else null
        // Twelve pictures at once: somebody waits for them.
        val arts = arrayOfNulls<LitBeast>(12)
        IntStream.range(0, 12).parallel().forEach { i ->
            val key = Constellations.ALL[i].key
            arts[i] = NewArt.load(context, NewArt.beast(key), 590 * width / YearCard.W)?.let { LitBeast(it, Halo.of(key, it), program) }
        }
        val display = AppFonts.display(context)
        val ink = YearInk(
            arts.toList(), if (chip) ShaderPaint.compile(StarShaders.star(card.star.flame.star)) else null, if (chip) RingShaders.compile() else null,
            display, AppFonts.label(context), if (grain) ReelMaker.grain() else null, YearFilm.figures(card.recap.year, display),
        )
        return { t, still -> with(film) { drawYear(ink, t, still) } }
    }

    override fun picture(context: Context, width: Int): ImageBitmap = CardExport.renderYear(context, card, width)
}
