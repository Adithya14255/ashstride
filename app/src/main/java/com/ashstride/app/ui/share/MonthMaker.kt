package com.ashstride.app.ui.share

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.ashstride.app.domain.Constellations
import com.ashstride.app.ui.components.Halo
import com.ashstride.app.ui.components.LitBeast
import com.ashstride.app.ui.components.NewArt
import com.ashstride.app.ui.components.ShaderPaint
import com.ashstride.app.ui.components.StarShaders
import com.ashstride.app.ui.components.beastProgram
import com.ashstride.app.ui.components.chipPicture
import com.ashstride.app.ui.theme.AppFonts
import java.io.File
import java.util.concurrent.CancellationException

/** Makes the month into a picture or a video in the photos. Slow: never on the thread of the pages. */
object MonthMaker {
    /** The picture is twice the size of a story, the video exactly one. */
    const val PICTURE_WIDTH = 2 * MonthCard.W
    const val FPS = 30

    /** Phones whose encoder does not take a full story get one of 720 by 1280. */
    private val FILMS = listOf(Triple(1080, 1920, 20_000_000), Triple(720, 1280, 10_000_000))

    fun grain(): ImageBitmap = Bitmap.createBitmap(MonthFilm.grain(), MonthFilm.GRAIN, MonthFilm.GRAIN, Bitmap.Config.ARGB_8888).asImageBitmap()

    /** What the painter needs for a picture [width] wide. The programs run only on the graphics chip: [chip] is false where there is none. */
    private fun ink(context: Context, card: MonthCard, width: Int, chip: Boolean, grain: Boolean): MonthInk {
        val key = Constellations.forMonth(card.month.monthValue).key
        val beast = NewArt.load(context, NewArt.beast(key), 620 * width / MonthCard.W)?.let { LitBeast(it, Halo.of(key, it), if (chip) beastProgram() else null) }
        return MonthInk(beast, if (chip) ShaderPaint.compile(StarShaders.star(card.star.star)) else null, AppFonts.display(context), AppFonts.label(context), if (grain) grain() else null)
    }

    fun picture(context: Context, card: MonthCard, width: Int = PICTURE_WIDTH): ImageBitmap {
        val height = width * MonthCard.H / MonthCard.W
        val film = MonthFilm(card)
        val lit = beastProgram() != null
        if (lit) {
            val ink = ink(context, card, width, chip = true, grain = false)
            chipPicture(width, height) { with(film) { drawMonth(ink, film.seconds, still = true) } }?.let { return it }
        }
        val ink = ink(context, card, width, chip = false, grain = false)
        return ImageBitmap(width, height).also {
            CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(it), Size(width.toFloat(), height.toFloat())) { with(film) { drawMonth(ink, film.seconds, still = true) } }
        }
    }

    private fun name(card: MonthCard) = card.month.toString()

    fun savePicture(context: Context, card: MonthCard): Uri? = Photos.picture(context, name(card)) { picture(context, card).asAndroidBitmap() }

    /** [go] is asked before every frame, with the part that is done; it throws when nobody waits for the video any more. */
    fun saveFilm(context: Context, card: MonthCard, go: (Float) -> Unit): Uri? {
        val folder = File(context.cacheDir, "film")
        folder.deleteRecursively()
        folder.mkdirs()
        try {
            for ((w, h, bits) in FILMS) {
                if (!FilmWriter.can(w, h, FPS)) continue
                val file = File(folder, "$w.mp4")
                try {
                    write(context, card, file, w, h, bits, go)
                    return Photos.video(context, name(card), file)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w("Astride", "No video of $w x $h", e)
                    file.delete()
                }
            }
            return null
        } finally {
            folder.deleteRecursively()
        }
    }

    internal fun write(context: Context, card: MonthCard, file: File, w: Int, h: Int, bits: Int, go: (Float) -> Unit) {
        val film = MonthFilm(card)
        val ink = ink(context, card, w, chip = true, grain = true)
        val count = (film.seconds * FPS).toInt()
        FilmWriter(file, w, h, FPS, bits).use { out ->
            for (i in 0 until count) {
                go(i / count.toFloat())
                out.frame { with(film) { drawMonth(ink, i / FPS.toFloat()) } }
            }
            go(1f)
            out.finish()
        }
    }
}
