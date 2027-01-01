package com.ashstride.app.ui.share

import android.graphics.HardwareRenderer
import android.graphics.RenderNode
import android.graphics.SurfaceTexture
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.media.MediaFormat
import android.media.MediaMuxer
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLExt
import android.opengl.EGLSurface
import android.opengl.GLES11Ext
import android.opengl.GLES20
import android.os.Handler
import android.os.HandlerThread
import android.util.Log
import android.view.Surface
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.concurrent.Semaphore
import java.util.concurrent.TimeUnit

/**
 * Writes a video, frame after frame, into an MP4 file. Each frame is drawn on the graphics chip like the pages of the app, so that everything
 * looks the same, handed on as a texture and from there given to the phone's video encoder with its exact time. All calls come from one thread.
 */
class FilmWriter(file: File, val width: Int, val height: Int, private val fps: Int, bits: Int) : AutoCloseable {
    private val closing = ArrayList<() -> Unit>()
    private lateinit var codec: MediaCodec
    private lateinit var muxer: MediaMuxer
    private lateinit var renderer: HardwareRenderer
    private lateinit var texture: SurfaceTexture
    private lateinit var egl: Egl
    private val node = RenderNode("film")
    private val arrived = Semaphore(0)
    private val placed = FloatArray(16)
    private val info = MediaCodec.BufferInfo()
    private var track = -1
    private var frames = 0L

    init {
        try {
            open(file, bits)
        } catch (e: Exception) {
            close()
            throw e
        }
    }

    private fun open(file: File, bits: Int) {
        val (made, input) = encoder(width, height, fps, bits)
        codec = made
        closing += { codec.release() }
        closing += { input.release() }
        egl = Egl(input)
        closing += { egl.close() }
        codec.start()
        closing += { codec.stop() }

        val thread = HandlerThread("film").apply { start() }
        closing += { thread.quitSafely() }
        texture = SurfaceTexture(egl.texture)
        closing += { texture.release() }
        texture.setDefaultBufferSize(width, height)
        texture.setOnFrameAvailableListener({ arrived.release() }, Handler(thread.looper))
        val canvas = Surface(texture)
        closing += { canvas.release() }
        node.setPosition(0, 0, width, height)
        renderer = HardwareRenderer().apply {
            setSurface(canvas)
            isOpaque = true
            setContentRoot(node)
        }
        closing += { renderer.destroy() }

        muxer = MediaMuxer(file.path, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
        closing += { muxer.release() }
    }

    /** Draws the next frame and hands it to the encoder. */
    fun frame(draw: DrawScope.() -> Unit) {
        var there = false
        var said = 0
        // The phone may leave out a frame when it is busy. A film may not, so it is drawn again. One that is being drawn is waited for.
        for (go in 0 until 4) {
            CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(node.beginRecording()), Size(width.toFloat(), height.toFloat()), draw)
            node.endRecording()
            said = renderer.createRenderRequest().setWaitForPresent(true).syncAndDraw()
            there = arrived.tryAcquire(if (said and HardwareRenderer.SYNC_FRAME_DROPPED != 0) 1L else 5L, TimeUnit.SECONDS)
            if (there) break
        }
        check(there) { "No frame came ($said)" }
        arrived.drainPermits()
        texture.updateTexImage()
        texture.getTransformMatrix(placed)
        empty(false)
        egl.show(placed, width, height, frames * 1_000_000_000L / fps)
        frames++
    }

    /** Ends the film. Only after this the file can be played. */
    fun finish() {
        codec.signalEndOfInputStream()
        empty(true)
        check(track >= 0) { "The encoder gave nothing" }
        muxer.stop()
    }

    /** Takes from the encoder what is ready, and at the end all that is still coming. */
    private fun empty(end: Boolean) {
        val until = System.nanoTime() + 60_000_000_000L
        while (true) {
            val i = codec.dequeueOutputBuffer(info, if (end) 10_000L else 0L)
            when {
                i == MediaCodec.INFO_TRY_AGAIN_LATER -> if (!end) return else check(System.nanoTime() < until) { "The encoder does not end" }
                i == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> { track = muxer.addTrack(codec.outputFormat); muxer.start() }
                i >= 0 -> {
                    val data = codec.getOutputBuffer(i)
                    // The head of the stream is in the format already.
                    if (data != null && info.size > 0 && info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0) {
                        data.position(info.offset)
                        data.limit(info.offset + info.size)
                        muxer.writeSampleData(track, data, info)
                    }
                    codec.releaseOutputBuffer(i, false)
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) return
                }
            }
        }
    }

    /** Gives everything back, also what was only half set up. */
    override fun close() {
        for (one in closing.asReversed()) try { one() } catch (e: RuntimeException) { Log.w("Astride", "Film closing", e) }
        closing.clear()
    }

    companion object {
        private const val TYPE = MediaFormat.MIMETYPE_VIDEO_AVC

        /** Whether the phone has an encoder for videos of this size. */
        fun can(width: Int, height: Int, fps: Int): Boolean = name(width, height, fps) != null

        private fun name(width: Int, height: Int, fps: Int): String? = try {
            MediaCodecList(MediaCodecList.REGULAR_CODECS).findEncoderForFormat(MediaFormat.createVideoFormat(TYPE, width, height).apply { setInteger(MediaFormat.KEY_FRAME_RATE, fps) })
        } catch (e: RuntimeException) {
            null
        }

        /** The phone's own encoder and the surface that feeds it. In the best form it takes: H.264 High, else as it likes. */
        private fun encoder(width: Int, height: Int, fps: Int, bits: Int): Pair<MediaCodec, Surface> {
            val name = checkNotNull(name(width, height, fps)) { "No encoder for $width x $height" }
            var last: Exception? = null
            for (high in listOf(true, false)) {
                val codec = MediaCodec.createByCodecName(name)
                try {
                    val able = codec.codecInfo.getCapabilitiesForType(TYPE)
                    val format = MediaFormat.createVideoFormat(TYPE, width, height).apply {
                        setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
                        setInteger(MediaFormat.KEY_BIT_RATE, able.videoCapabilities.bitrateRange.clamp(bits))
                        setInteger(MediaFormat.KEY_FRAME_RATE, fps)
                        setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
                        setInteger(MediaFormat.KEY_COLOR_STANDARD, MediaFormat.COLOR_STANDARD_BT709)
                        setInteger(MediaFormat.KEY_COLOR_RANGE, MediaFormat.COLOR_RANGE_LIMITED)
                        setInteger(MediaFormat.KEY_COLOR_TRANSFER, MediaFormat.COLOR_TRANSFER_SDR_VIDEO)
                        if (high) {
                            setInteger(MediaFormat.KEY_PROFILE, MediaCodecInfo.CodecProfileLevel.AVCProfileHigh)
                            setInteger(MediaFormat.KEY_LEVEL, MediaCodecInfo.CodecProfileLevel.AVCLevel42)
                        }
                    }
                    codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
                    return codec to codec.createInputSurface()
                } catch (e: Exception) {
                    last = e
                    codec.release()
                }
            }
            throw checkNotNull(last)
        }
    }
}

/** The way from the texture a frame was drawn into to the encoder's surface. */
private class Egl(surface: Surface) : AutoCloseable {
    private val display: EGLDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
    private var context: EGLContext = EGL14.EGL_NO_CONTEXT
    private var window: EGLSurface = EGL14.EGL_NO_SURFACE
    private var program = 0
    val texture: Int
    private val corners = floats(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f)
    private val places = floats(0f, 0f, 1f, 0f, 0f, 1f, 1f, 1f)

    init {
        val version = IntArray(2)
        check(EGL14.eglInitialize(display, version, 0, version, 1)) { "EGL" }
        val configs = arrayOfNulls<EGLConfig>(1)
        val count = IntArray(1)
        val want = intArrayOf(
            EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8, EGL14.EGL_ALPHA_SIZE, 8,
            EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT, EGLExt.EGL_RECORDABLE_ANDROID, 1, EGL14.EGL_NONE,
        )
        check(EGL14.eglChooseConfig(display, want, 0, configs, 0, 1, count, 0) && count[0] > 0) { "EGL config" }
        context = EGL14.eglCreateContext(display, configs[0], EGL14.EGL_NO_CONTEXT, intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE), 0)
        window = EGL14.eglCreateWindowSurface(display, configs[0], surface, intArrayOf(EGL14.EGL_NONE), 0)
        try {
            check(context != EGL14.EGL_NO_CONTEXT && window != EGL14.EGL_NO_SURFACE && EGL14.eglMakeCurrent(display, window, window, context)) { "EGL surface" }
            program = GLES20.glCreateProgram()
            shader(GLES20.GL_VERTEX_SHADER, "attribute vec4 aAt; attribute vec4 aPlace; uniform mat4 uPlaced; varying vec2 vAt; void main() { gl_Position = aAt; vAt = (uPlaced * aPlace).xy; }")
            shader(GLES20.GL_FRAGMENT_SHADER, "#extension GL_OES_EGL_image_external : require\nprecision highp float; varying vec2 vAt; uniform samplerExternalOES uFrame; void main() { gl_FragColor = vec4(texture2D(uFrame, vAt).rgb, 1.0); }")
            GLES20.glLinkProgram(program)
            val linked = IntArray(1)
            GLES20.glGetProgramiv(program, GLES20.GL_LINK_STATUS, linked, 0)
            check(linked[0] != 0) { "GL program" }
            val name = IntArray(1)
            GLES20.glGenTextures(1, name, 0)
            texture = name[0]
            GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, texture)
            for (side in intArrayOf(GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_TEXTURE_MAG_FILTER)) GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, side, GLES20.GL_NEAREST)
            for (side in intArrayOf(GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_TEXTURE_WRAP_T)) GLES20.glTexParameteri(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, side, GLES20.GL_CLAMP_TO_EDGE)
        } catch (e: RuntimeException) {
            close()
            throw e
        }
    }

    private fun floats(vararg v: Float) = ByteBuffer.allocateDirect(v.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply { put(v); position(0) }

    private fun shader(kind: Int, source: String) {
        val s = GLES20.glCreateShader(kind)
        GLES20.glShaderSource(s, source)
        GLES20.glCompileShader(s)
        GLES20.glAttachShader(program, s)
    }

    /** Copies the frame onto the encoder's surface, to be shown at [nanos]. */
    fun show(placed: FloatArray, width: Int, height: Int, nanos: Long) {
        GLES20.glViewport(0, 0, width, height)
        GLES20.glUseProgram(program)
        GLES20.glUniformMatrix4fv(GLES20.glGetUniformLocation(program, "uPlaced"), 1, false, placed, 0)
        for ((name, data) in listOf("aAt" to corners, "aPlace" to places)) {
            val a = GLES20.glGetAttribLocation(program, name)
            GLES20.glEnableVertexAttribArray(a)
            GLES20.glVertexAttribPointer(a, 2, GLES20.GL_FLOAT, false, 0, data)
        }
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        EGLExt.eglPresentationTimeANDROID(display, window, nanos)
        check(EGL14.eglSwapBuffers(display, window)) { "EGL swap" }
    }

    override fun close() {
        EGL14.eglMakeCurrent(display, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_SURFACE, EGL14.EGL_NO_CONTEXT)
        if (window != EGL14.EGL_NO_SURFACE) EGL14.eglDestroySurface(display, window)
        if (context != EGL14.EGL_NO_CONTEXT) EGL14.eglDestroyContext(display, context)
        EGL14.eglReleaseThread()
    }
}
