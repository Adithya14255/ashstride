package com.ashstride.app.ui.profile

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.provider.MediaStore
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.ashstride.app.domain.Constellations
import com.ashstride.app.ui.components.NewArt
import com.ashstride.app.ui.components.RingShaders
import com.ashstride.app.ui.components.ShaderPaint
import com.ashstride.app.ui.components.StarShaders
import com.ashstride.app.ui.components.chipPicture
import com.ashstride.app.ui.theme.AppFonts
import com.ashstride.app.ui.widget.WidgetFacts
import com.ashstride.app.ui.widget.drawWidgetStar
import com.ashstride.app.ui.widget.drawWidgetStarPlain
import com.ashstride.app.ui.year.YearCard
import com.ashstride.app.ui.year.YearPictures
import com.ashstride.app.ui.year.drawYearCard

/** Paints the cards and saves them as PNG in Pictures/Astride. Nothing leaves the phone unless you share it. */
object CardExport {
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

    /** The picture of a year, [width] pixels wide. */
    fun renderYear(context: Context, year: YearCard, width: Int): ImageBitmap {
        val art = YearPictures(starPicture(year.star, 1080, 772), Constellations.ALL.map { NewArt.load(context, NewArt.beast(it.key), 200) })
        val height = width * YearCard.H / YearCard.W
        return ImageBitmap(width, height).also {
            CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(it), Size(width.toFloat(), height.toFloat())) {
                drawYearCard(year, art, AppFonts.display(context), AppFonts.label(context))
            }
        }
    }

    fun saveYear(context: Context, year: YearCard): Boolean = keep(context, year.recap.year.toString()) { renderYear(context, year, YearCard.W) }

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
