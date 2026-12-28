package com.zenkit.notes.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import java.io.File
import java.util.UUID

/**
 * Stores note images as private app files (filesDir/images). Everything stays on device and works
 * offline; nothing is uploaded anywhere.
 */
class ImageStore(context: Context) {
    private val appContext = context.applicationContext

    private fun dir(): File = File(appContext.filesDir, "images").apply { mkdirs() }

    fun file(name: String): File = File(dir(), File(name).name)

    fun exists(name: String): Boolean = file(name).isFile

    fun import(uri: Uri): String? {
        return try {
            val mime = appContext.contentResolver.getType(uri)
            val ext = when (mime) {
                "image/png" -> "png"
                "image/webp" -> "webp"
                "image/gif" -> "gif"
                else -> "jpg"
            }
            val name = "img_${UUID.randomUUID().toString().take(8)}_${System.currentTimeMillis()}.$ext"
            val target = file(name)
            val input = appContext.contentResolver.openInputStream(uri) ?: return null
            input.use { source ->
                target.outputStream().use { output -> source.copyTo(output) }
            }
            if (target.length() <= 0L) {
                target.delete()
                null
            } else {
                name
            }
        } catch (_: Exception) {
            null
        }
    }

    fun importAll(uris: List<Uri>): List<String> = uris.mapNotNull { import(it) }

    fun delete(name: String) {
        runCatching { file(name).delete() }
    }

    fun loadBitmap(name: String, maxSide: Int = 1400): Bitmap? {
        val target = file(name)
        if (!target.isFile) return null
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(target.absolutePath, bounds)
            val w = bounds.outWidth
            val h = bounds.outHeight
            if (w <= 0 || h <= 0) return null
            var sample = 1
            while (w / sample > maxSide || h / sample > maxSide) sample *= 2
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            BitmapFactory.decodeFile(target.absolutePath, opts)
        } catch (_: Throwable) {
            null
        }
    }
}
