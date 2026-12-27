package com.ashstride.app.ui.profile

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.HardwareRenderer
import android.graphics.PixelFormat
import android.graphics.RenderNode
import android.hardware.HardwareBuffer
import android.media.ImageReader
import android.provider.MediaStore
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas as ComposeCanvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.ashstride.app.domain.FlameInfo
import com.ashstride.app.ui.components.NewArt
import com.ashstride.app.ui.components.ShaderPaint
import com.ashstride.app.ui.components.StarShaders
import com.ashstride.app.ui.components.drawShaderStar

/** Saves card and stat sheet side by side as one PNG in Pictures/Astride. Nothing leaves the device unless you share it. */
object ProfileCard {
    private const val PX_W = 3072
    private const val PX_H = 1728

    /** The star of the card is painted once at this size. */
    private const val STAR_PX = 1080

    /**
     * The star of [info] as a picture. The programs that draw the new stars run only on the graphics chip, and the sheet itself is
     * painted without it, so the star is drawn there first and copied. Null on phones that cannot; the card then uses the drawn star.
     */
    private fun starPicture(info: FlameInfo): ImageBitmap? {
        val shader = ShaderPaint.compile(StarShaders.star(info.star)) ?: return null
        var reader: ImageReader? = null
        var renderer: HardwareRenderer? = null
        return try {
            val usage = HardwareBuffer.USAGE_GPU_COLOR_OUTPUT or HardwareBuffer.USAGE_GPU_SAMPLED_IMAGE
            val r = ImageReader.newInstance(STAR_PX, STAR_PX, PixelFormat.RGBA_8888, 1, usage)
            reader = r
            val node = RenderNode("cardStar").apply { setPosition(0, 0, STAR_PX, STAR_PX) }
            val hw = HardwareRenderer().apply {
                setSurface(r.surface)
                isOpaque = false
                setContentRoot(node)
            }
            renderer = hw
            paint(ComposeCanvas(node.beginRecording()), STAR_PX, STAR_PX) { drawShaderStar(shader, info, 7f) }
            node.endRecording()
            hw.createRenderRequest().setWaitForPresent(true).syncAndDraw()
            r.acquireNextImage()?.use { image ->
                image.hardwareBuffer?.use { buffer -> Bitmap.wrapHardwareBuffer(buffer, null)?.copy(Bitmap.Config.ARGB_8888, false)?.asImageBitmap() }
            }
        } catch (e: RuntimeException) {
            null
        } finally {
            renderer?.destroy()
            reader?.close()
        }
    }

    private fun paint(canvas: ComposeCanvas, w: Int, h: Int, draw: DrawScope.() -> Unit) =
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, canvas, Size(w.toFloat(), h.toFloat()), draw)

    fun render(context: Context, d: CardData): Bitmap {
        val displayTf = CardFonts.display(context)
        val labelTf = CardFonts.label(context)
        val star = starPicture(d.flame)
        val scene = CardScene(NewArt.load(context, NewArt.place(d.placeIndex), PX_W / 2), d.placeIndex, star?.let { s -> { drawCardStar(s, d.flame) } })
        val medals = d.showcase.map { NewArt.load(context, it.art, 384) }
        val image = ImageBitmap(PX_W, PX_H)
        paint(ComposeCanvas(image), PX_W, PX_H) {
            drawSheet(d, displayTf, labelTf, cardTiltX = 0.35f, cardTiltY = -0.18f, cardAnimT = 0.41f, panelT = 0.45f, scene = scene, medals = medals)
        }
        return image.asAndroidBitmap()
    }

    fun save(context: Context, d: CardData): Boolean {
        return try {
            val bmp = render(context, d)
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, "ashstride_card_" + System.currentTimeMillis() + ".png")
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Astride")
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            if (uri == null) {
                false
            } else {
                resolver.openOutputStream(uri)?.use { out -> bmp.compress(Bitmap.CompressFormat.PNG, 100, out) }
                true
            }
        } catch (e: Exception) {
            false
        }
    }
}
