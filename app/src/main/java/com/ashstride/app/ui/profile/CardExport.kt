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
import com.ashstride.app.ui.components.NewArt
import com.ashstride.app.ui.components.RingShaders
import com.ashstride.app.ui.components.ShaderPaint
import com.ashstride.app.ui.components.StarShaders
import com.ashstride.app.ui.components.chipPicture
import com.ashstride.app.ui.theme.AppFonts
import com.ashstride.app.ui.widget.WidgetFacts
import com.ashstride.app.ui.widget.drawWidgetStar
import com.ashstride.app.ui.widget.drawWidgetStarPlain

/** Paints the cards and saves them as PNG in Pictures/Astride. Nothing leaves the phone unless you share it. */
object CardExport {
    /** A saved card is this many times the size it is designed in. */
    private const val SCALE = 2

    fun render(context: Context, card: ShareCardData, which: ShareCard, width: Int): ImageBitmap {
        val f = card.facts
        val pictures = SharePictures(
            star = starPicture(card.star, 2 * STAR_W, 2 * STAR_H),
            place = if (which == ShareCard.PLACE) NewArt.load(context, NewArt.place(f.placeIndex), width) else null,
            rank = NewArt.load(context, f.rankArt, 256),
            badges = f.badges.map { NewArt.load(context, it.art, 256) },
            months = f.months.map { NewArt.load(context, it.art, 256) },
        )
        val height = width * which.h / which.w
        val image = ImageBitmap(width, height)
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(image), Size(width.toFloat(), height.toFloat())) {
            drawShareCard(which, f, pictures, AppFonts.display(context), AppFonts.label(context))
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

    fun save(context: Context, card: ShareCardData, which: ShareCard): Boolean {
        return try {
            val picture = render(context, card, which, which.w * SCALE).asAndroidBitmap()
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, "astride_${which.name.lowercase(java.util.Locale.ROOT)}_${System.currentTimeMillis()}.png")
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Astride")
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return false
            val written = try {
                resolver.openOutputStream(uri)?.use { picture.compress(Bitmap.CompressFormat.PNG, 100, it) } ?: false
            } catch (e: Exception) {
                false
            }
            // Nothing half written stays behind in the photos.
            if (!written) resolver.delete(uri, null, null)
            written
        } catch (e: Exception) {
            false
        }
    }
}
