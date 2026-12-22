package com.example.calorietracker.core.image

import android.content.Context
import android.graphics.*
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import java.io.File
import java.util.UUID
import kotlinx.coroutines.*

class ImageStorageManager(private val context: Context) {
    private fun newFile(ext: String): File {
        val dir = File(context.filesDir, "meals")
        check(dir.isDirectory || dir.mkdirs())
        return File(dir, "${UUID.randomUUID()}.$ext")
    }

    suspend fun cameraTarget() = withContext(Dispatchers.IO) { newFile("tmp") }

    suspend fun compress(uri: Uri, original: File? = null) =
        withContext(Dispatchers.IO) {
            fun input() = checkNotNull(context.contentResolver.openInputStream(uri))
            try {
                val exif = input().use { ExifInterface(it) }
                val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                input().use { BitmapFactory.decodeStream(it, null, options) }
                val longest = maxOf(options.outWidth, options.outHeight)
                require(longest > 0)
                while (longest / options.inSampleSize.coerceAtLeast(1) > 2560) {
                    options.inSampleSize = options.inSampleSize.coerceAtLeast(1) * 2
                }
                options.inJustDecodeBounds = false
                val src =
                    checkNotNull(input().use { BitmapFactory.decodeStream(it, null, options) })
                val scale = minOf(1f, 1280f / maxOf(src.width, src.height))
                val matrix =
                    Matrix().apply {
                        setScale(if (exif.isFlipped) -scale else scale, scale)
                        postRotate(exif.rotationDegrees.toFloat())
                    }
                val result = Bitmap.createBitmap(src, 0, 0, src.width, src.height, matrix, true)
                val file = newFile("jpg")
                try {
                    file.outputStream().use {
                        check(result.compress(Bitmap.CompressFormat.JPEG, 80, it))
                    }
                    file.absolutePath
                } catch (e: Exception) {
                    remove(file.path)
                    throw e
                } finally {
                    if (src !== result) src.recycle()
                    result.recycle()
                }
            } finally {
                original?.let { remove(it.path) }
            }
        }

    suspend fun discard(path: String) = withContext(Dispatchers.IO) { remove(path) }

    private fun remove(path: String) {
        val f = File(path)
        check(!f.exists() || f.delete())
    }
}
