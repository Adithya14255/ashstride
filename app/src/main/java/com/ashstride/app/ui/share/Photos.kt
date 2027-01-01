package com.ashstride.app.ui.share

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.provider.MediaStore
import android.util.Log
import com.ashstride.app.ui.say
import java.io.File
import java.io.OutputStream

/** What the app makes for you to keep: pictures in Pictures/Astride, videos in Movies/Astride. Nothing leaves the phone unless you share it. */
object Photos {
    const val PICTURE = "image/png"
    const val VIDEO = "video/mp4"

    /** Where the picture is now, or null when it could not be saved. */
    fun picture(context: Context, name: String, draw: () -> Bitmap): Uri? =
        keep(context, MediaStore.Images.Media.EXTERNAL_CONTENT_URI, "Pictures/Astride", "$name.png", PICTURE) { draw().compress(Bitmap.CompressFormat.PNG, 100, it) }

    fun video(context: Context, name: String, file: File): Uri? =
        keep(context, MediaStore.Video.Media.EXTERNAL_CONTENT_URI, "Movies/Astride", "$name.mp4", VIDEO) { out -> file.inputStream().use { it.copyTo(out) } > 0L }

    /** The others see it only when it is whole, and nothing half written stays behind. */
    private fun keep(context: Context, shelf: Uri, folder: String, name: String, type: String, write: (OutputStream) -> Boolean): Uri? {
        val resolver = context.contentResolver
        var uri: Uri? = null
        val whole = try {
            uri = resolver.insert(
                shelf,
                ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, "astride_${name.substringBeforeLast('.')}_${System.currentTimeMillis()}.${name.substringAfterLast('.')}")
                    put(MediaStore.MediaColumns.MIME_TYPE, type)
                    put(MediaStore.MediaColumns.RELATIVE_PATH, folder)
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                },
            )
            val written = uri != null && resolver.openOutputStream(uri)?.use(write) == true
            if (written) resolver.update(uri!!, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
            written
        } catch (e: Exception) {
            Log.w("Astride", "Not saved", e)
            false
        }
        if (whole) return uri
        try { uri?.let { resolver.delete(it, null, null) } } catch (e: RuntimeException) { Log.w("Astride", "Not removed", e) }
        return null
    }

    /** Whether what was saved there can still be opened: it may have been deleted from the photos meanwhile. */
    fun there(context: Context, uri: Uri): Boolean = try {
        context.contentResolver.openFileDescriptor(uri, "r")?.use { true } ?: false
    } catch (e: Exception) {
        false
    }

    /** Lets the person choose the app that gets it: Instagram offers its stories there. */
    fun share(context: Context, uri: Uri, type: String) {
        val send = Intent(Intent.ACTION_SEND).apply {
            setType(type)
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri(null, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            context.startActivity(Intent.createChooser(send, null).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
        } catch (e: ActivityNotFoundException) {
            say(context, "No app here can take it.")
        }
    }
}
