package com.ashstride.app.ui.components

import android.graphics.Bitmap
import android.graphics.HardwareRenderer
import android.graphics.PixelFormat
import android.graphics.RenderNode
import android.hardware.HardwareBuffer
import android.media.ImageReader
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection

/**
 * What [draw] paints, as a picture of [w] by [h] pixels, made on the graphics chip. The programs that draw the stars run only there,
 * and neither the export picture nor the home-screen widget has a window to draw them in. Null when the phone cannot do it.
 */
fun chipPicture(w: Int, h: Int, density: Float = 1f, draw: DrawScope.() -> Unit): ImageBitmap? {
    var reader: ImageReader? = null
    var renderer: HardwareRenderer? = null
    return try {
        val r = ImageReader.newInstance(w, h, PixelFormat.RGBA_8888, 1, HardwareBuffer.USAGE_GPU_COLOR_OUTPUT or HardwareBuffer.USAGE_GPU_SAMPLED_IMAGE)
        reader = r
        val node = RenderNode("chipPicture").apply { setPosition(0, 0, w, h) }
        val hw = HardwareRenderer().apply {
            setSurface(r.surface)
            isOpaque = false
            setContentRoot(node)
        }
        renderer = hw
        CanvasDrawScope().draw(Density(density), LayoutDirection.Ltr, Canvas(node.beginRecording()), Size(w.toFloat(), h.toFloat()), draw)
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
