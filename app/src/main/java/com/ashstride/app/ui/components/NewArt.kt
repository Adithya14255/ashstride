package com.ashstride.app.ui.components

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import android.util.LruCache
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The second generation of the art: pictures of the places, badges and shader-drawn stars.
 *
 * A picture is used as soon as its file is in `app/src/main/assets/art`; only approved ones are copied there from
 * `design/proposals/art`. The shader stars have no files, so [STARS] turns them on once they are approved. Anything missing
 * (no picture, an older phone, a shader that will not compile) falls back to the drawing the app already had.
 */
object NewArt {
    const val STARS = true

    fun place(index: Int): String = "art/places/%02d.webp".format(java.util.Locale.ROOT, index)
    fun beast(key: String): String = "art/beasts/$key.webp"
    fun badge(name: String): String = "art/badges/$name.webp"

    // Pictures already decoded, by path and size, up to 80 MB: every small place, two or three large ones and an animal.
    private val cache = object : LruCache<String, ImageBitmap>(80 * 1024) {
        override fun sizeOf(key: String, value: ImageBitmap): Int = value.width * value.height / 256
    }

    fun cached(path: String, width: Int): ImageBitmap? = cache.get("$path@$width")

    /** Reads a picture from the assets at the smallest whole-number reduction that is still at least [width] pixels wide. */
    fun load(context: Context, path: String, width: Int): ImageBitmap? = cached(path, width) ?: try {
        val size = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.assets.open(path).use { BitmapFactory.decodeStream(it, null, size) }
        val o = BitmapFactory.Options()
        while (size.outWidth / (o.inSampleSize.coerceAtLeast(1) * 2) >= width) o.inSampleSize = o.inSampleSize.coerceAtLeast(1) * 2
        context.assets.open(path).use { BitmapFactory.decodeStream(it, null, o) }?.asImageBitmap()?.also { cache.put("$path@$width", it) }
    } catch (e: java.io.IOException) {
        null
    }
}

/** A picture from the assets about [width] pixels wide, or null while it loads or if it is missing. */
@Composable
fun rememberArt(path: String, width: Int): ImageBitmap? {
    val context = LocalContext.current.applicationContext
    // Keyed: without it the state would go on showing the picture before this one until the new one has been read.
    return key(path, width) {
        val picture by produceState(NewArt.cached(path, width)) {
            if (value == null) value = withContext(Dispatchers.IO) { NewArt.load(context, path, width) }
        }
        picture
    }
}

/** Reads pictures that are likely to be wanted next, so that they are there at once. */
@Composable
fun PreloadArt(paths: List<String>, width: Int) {
    val context = LocalContext.current.applicationContext
    LaunchedEffect(paths, width) { withContext(Dispatchers.IO) { for (p in paths) NewArt.load(context, p, width) } }
}

/** A shader program with its inputs. Only on Android 13 and newer: [compile] gives null anywhere else. */
class ShaderPaint private constructor(private val shader: Any) {
    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun setValues(name: String, values: FloatArray) {
        // A program may not use every input the caller knows about.
        try { (shader as RuntimeShader).setFloatUniform(name, values) } catch (e: IllegalArgumentException) { }
    }

    fun set(name: String, vararg values: Float) {
        if (Build.VERSION.SDK_INT >= 33) setValues(name, values)
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private fun setPicture(name: String, image: ImageBitmap) {
        // Smooth however far it is scaled: by itself a picture inside a program shows its pixels.
        val art = BitmapShader(image.asAndroidBitmap(), Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply { filterMode = BitmapShader.FILTER_MODE_LINEAR }
        try { (shader as RuntimeShader).setInputShader(name, art) } catch (e: IllegalArgumentException) { }
    }

    /** Gives the program a picture to read from. */
    fun picture(name: String, image: ImageBitmap) {
        if (Build.VERSION.SDK_INT >= 33) setPicture(name, image)
    }

    fun brush(): Brush = ShaderBrush(shader as Shader)

    companion object {
        fun compile(source: String): ShaderPaint? {
            if (!NewArt.STARS || Build.VERSION.SDK_INT < 33) return null
            return try { ShaderPaint(RuntimeShader(source)) } catch (e: RuntimeException) { null }
        }
    }
}
