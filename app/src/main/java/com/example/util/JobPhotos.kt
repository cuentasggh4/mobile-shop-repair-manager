package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream

/** Evidence photos of a job (device condition at intake, damage, etc.), stored in app-private storage. */
object JobPhotos {
    private const val MAX_SIDE = 1280
    private const val JPEG_QUALITY = 82

    private fun dir(context: Context): File =
        File(context.applicationContext.filesDir, "job_photos").also { it.mkdirs() }

    fun file(context: Context, name: String): File = File(dir(context), name)

    /** A new empty file the camera can write to. */
    fun newPhotoFile(context: Context): File =
        File(dir(context), "p_${System.currentTimeMillis()}_${(0..9999).random()}.jpg")

    fun uriFor(context: Context, file: File): Uri =
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)

    /** Shrinks the photo in place so storage and sync stay small. Returns false when it is unreadable. */
    fun compressInPlace(file: File): Boolean = try {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            false
        } else {
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_SIDE) sample *= 2
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            val bmp = BitmapFactory.decodeFile(file.absolutePath, opts)
            if (bmp == null) {
                false
            } else {
                FileOutputStream(file).use { bmp.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, it) }
                bmp.recycle()
                true
            }
        }
    } catch (_: Exception) {
        false
    }

    /** Copies a picked gallery image into app storage. Returns the stored file name or null. */
    fun importFromUri(context: Context, uri: Uri): String? {
        return try {
            val target = newPhotoFile(context)
            val input = context.contentResolver.openInputStream(uri)
            if (input == null) {
                null
            } else {
                input.use { stream -> FileOutputStream(target).use { out -> stream.copyTo(out) } }
                if (compressInPlace(target)) {
                    target.name
                } else {
                    target.delete()
                    null
                }
            }
        } catch (_: Exception) {
            null
        }
    }

    fun loadBitmap(context: Context, name: String, maxSide: Int = 480): Bitmap? = try {
        val f = file(context, name)
        if (!f.exists()) null else {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(f.absolutePath, bounds)
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) sample *= 2
            BitmapFactory.decodeFile(f.absolutePath, BitmapFactory.Options().apply { inSampleSize = sample })
        }
    } catch (_: Exception) {
        null
    }

    fun delete(context: Context, name: String) {
        runCatching { file(context, name).delete() }
    }
}
