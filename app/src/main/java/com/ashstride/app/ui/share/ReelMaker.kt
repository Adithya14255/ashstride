package com.ashstride.app.ui.share

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.Log
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.File
import java.util.concurrent.CancellationException

/** Makes a [Reel] into a picture or a video in the photos. Slow: never on the thread of the pages. */
object ReelMaker {
    /** The picture is twice the size of a story, the video exactly one. */
    private const val PICTURE_WIDTH = 2160
    const val FPS = 30

    /** Phones whose encoder does not take a full story get one of 720 by 1280. */
    private val FILMS = listOf(Triple(1080, 1920, 20_000_000), Triple(720, 1280, 10_000_000))

    fun grain(): ImageBitmap = Bitmap.createBitmap(MonthFilm.grain(), MonthFilm.GRAIN, MonthFilm.GRAIN, Bitmap.Config.ARGB_8888).asImageBitmap()

    fun savePicture(context: Context, reel: Reel): Uri? = Photos.picture(context, reel.file) { reel.picture(context, PICTURE_WIDTH).asAndroidBitmap() }

    /** [go] is asked before every frame, with the part that is done; it throws when nobody waits for the video any more. */
    fun saveFilm(context: Context, reel: Reel, go: (Float) -> Unit): Uri? {
        val folder = File(context.cacheDir, "film")
        folder.deleteRecursively()
        folder.mkdirs()
        try {
            for ((w, h, bits) in FILMS) {
                if (!FilmWriter.can(w, h, FPS)) continue
                val file = File(folder, "$w.mp4")
                try {
                    write(context, reel, file, w, h, bits, go)
                    return Photos.video(context, reel.file, file)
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

    internal fun write(context: Context, reel: Reel, file: File, w: Int, h: Int, bits: Int, go: (Float) -> Unit) {
        val paint = reel.painter(context, w, chip = true, grain = true)
        val count = (reel.seconds * FPS).toInt()
        FilmWriter(file, w, h, FPS, bits).use { out ->
            for (i in 0 until count) {
                go(i / count.toFloat())
                out.frame { paint(i / FPS.toFloat(), false) }
            }
            go(1f)
            out.finish()
        }
    }
}
