package com.ashstride.app.ui.profile

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.provider.MediaStore
import android.util.Log
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.ashstride.app.domain.Constellations
import com.ashstride.app.ui.components.Halo
import com.ashstride.app.ui.components.LitBeast
import com.ashstride.app.ui.components.NewArt
import com.ashstride.app.ui.components.RingShaders
import com.ashstride.app.ui.components.ShaderPaint
import com.ashstride.app.ui.components.StarShaders
import com.ashstride.app.ui.components.beastProgram
import com.ashstride.app.ui.components.chipPicture
import com.ashstride.app.ui.theme.AppFonts
import com.ashstride.app.ui.widget.WidgetFacts
import com.ashstride.app.ui.widget.drawWidgetStar
import com.ashstride.app.ui.widget.drawWidgetStarPlain
import com.ashstride.app.ui.year.YearCard
import com.ashstride.app.ui.year.YearWheel
import com.ashstride.app.ui.year.drawYearCard
import com.ashstride.app.ui.year.onYearCard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Paints the cards and saves them as PNG in Pictures/Astride. Nothing leaves the phone unless you share it. */
object CardExport {
    private val turn = Mutex()

    /**
     * Does [work] on a picture, one at a time: each takes the phone a moment, and somebody who taps through the stars asks for many. Those that
     * are no longer wanted when their turn comes are never drawn. Null when it could not be done.
     */
    suspend fun <T : Any> alone(work: () -> T): T? = turn.withLock {
        withContext(Dispatchers.Default) {
            try { work() } catch (e: Exception) { Log.w("Astride", "No picture", e); null }
        }
    }

    /** A saved card is this many times the size it is designed in. */
    private const val SCALE = 2

    fun render(context: Context, card: ShareCardData, which: ShareCard, width: Int): ImageBitmap {
        val f = card.facts
        val pictures = SharePictures(
            star = starPicture(card.star, 2 * STAR_W, 2 * STAR_H),
            place = card.behind?.let { NewArt.load(context, NewArt.place(it.index), width) },
            rank = NewArt.load(context, f.rankArt, 256),
            badges = f.badges.map { NewArt.load(context, it.art, 256) },
            months = f.months.map { NewArt.load(context, it.art, 256) },
        )
        val height = width * which.h / which.w
        val image = ImageBitmap(width, height)
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(image), Size(width.toFloat(), height.toFloat())) {
            drawShareCard(which, card, pictures, AppFonts.display(context), AppFonts.label(context))
        }
        return image
    }

    /**
     * The star in its ring. The programs that draw both run only on the graphics chip and a card is painted without it, so they are
     * drawn there first and copied. Phones that cannot do that get the drawn star.
     */
    private fun starPicture(f: WidgetFacts, w: Int, h: Int): ImageBitmap {
        val shader = ShaderPaint.compile(StarShaders.star(f.flame.star))
        val ring = RingShaders.compile()
        if (shader != null && ring != null) chipPicture(w, h) { drawWidgetStar(shader, ring, f) }?.let { return it }
        return ImageBitmap(w, h).also {
            CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(it), Size(w.toFloat(), h.toFloat())) { drawWidgetStarPlain(f) }
        }
    }

    fun save(context: Context, card: ShareCardData, which: ShareCard): Boolean =
        keep(context, which.name.lowercase(java.util.Locale.ROOT)) { render(context, card, which, which.w * SCALE) }

    /** The picture of a year, [width] pixels wide, with everything on its wheel lit that will be. */
    fun renderYear(context: Context, year: YearCard, width: Int): ImageBitmap {
        val k = width / YearCard.W.toFloat()
        val r = year.recap
        val arts = Constellations.ALL.map { b -> NewArt.load(context, NewArt.beast(b.key), (200 * k).toInt())?.let { b.key to it } }
        val runs = YearWheel.runs(r)
        fun DrawScope.wheel(program: ShaderPaint?) {
            val beasts = arts.map { a -> a?.let { LitBeast(it.second, Halo.of(it.first, it.second), program) } }
            with(YearWheel) { drawYearWheel(r, beasts, runs, year.tones, YearWheel.RESTS, moving = false) }
        }
        // The program that lights the months runs only on the graphics chip as well, so the wheel, a square across the picture, comes from there.
        val top = (YearWheel.MID.y - YearCard.W / 2f) * k
        val lit = if (r.full.isEmpty()) null else beastProgram()?.let { p -> chipPicture(width, width) { translate(0f, -top) { onYearCard { wheel(p) } } } }
        return yearSky(context, year, width, starPicture(year.star, (YearWheel.STAR.width * k).toInt(), (YearWheel.STAR.height * k).toInt())) {
            if (lit != null) drawImage(lit, Offset(0f, top)) else onYearCard { wheel(null) }
        }
    }

    /** The picture of a year without its wheel, for the page on which that is alive. The star is only on it when the phone has to draw it plainly. */
    fun renderYearSky(context: Context, year: YearCard, width: Int, star: Boolean): ImageBitmap =
        yearSky(context, year, width, if (star) starPicture(year.star, 1080, 772) else null) {}

    private fun yearSky(context: Context, year: YearCard, width: Int, star: ImageBitmap?, more: DrawScope.() -> Unit): ImageBitmap {
        val height = width * YearCard.H / YearCard.W
        return ImageBitmap(width, height).also {
            CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(it), Size(width.toFloat(), height.toFloat())) {
                drawYearCard(year, star, AppFonts.display(context), AppFonts.label(context))
                more()
            }
        }
    }

    fun saveYear(context: Context, year: YearCard): Boolean = keep(context, year.recap.year.toString()) { renderYear(context, year, YearCard.W * SCALE) }

    /** Puts a picture into Pictures/Astride. False when that did not work. */
    private fun keep(context: Context, name: String, draw: () -> ImageBitmap): Boolean = try {
        val picture = draw().asAndroidBitmap()
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, "astride_${name}_${System.currentTimeMillis()}.png")
            put(MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Astride")
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
        if (uri == null) false else {
            val written = try {
                resolver.openOutputStream(uri)?.use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) } ?: false
            } catch (e: Exception) {
                false
            }
            // Nothing half written stays behind in the photos.
            if (!written) resolver.delete(uri, null, null)
            written
        }
    } catch (e: Exception) {
        false
    }
}
