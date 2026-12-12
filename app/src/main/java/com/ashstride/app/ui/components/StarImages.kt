package com.ashstride.app.ui.components

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap

/** Photographic star textures (res/drawable-nodpi/star_*), loaded once at start-up. */
internal object StarImages {
    @Volatile private var map: Map<String, ImageBitmap> = emptyMap()

    fun load(ctx: Context) {
        if (map.isNotEmpty()) return
        val out = HashMap<String, ImageBitmap>()
        for (n in listOf("brown_dwarf", "red_dwarf", "yellow_dwarf", "blue_giant", "red_supergiant")) {
            for (part in listOf("disc", "glow")) {
                val id = ctx.resources.getIdentifier("star_${n}_$part", "drawable", ctx.packageName)
                if (id == 0) continue
                BitmapFactory.decodeResource(ctx.resources, id)?.let { out["${n}_$part"] = it.asImageBitmap() }
            }
        }
        map = out
    }

    fun get(key: String): ImageBitmap? = map[key]
}
