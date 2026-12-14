package com.chileisha.diet.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID

object ImageCompressor {
    private const val MAX_DIMENSION = 1280
    private const val JPEG_QUALITY = 82

    suspend fun copyAndCompressToInternal(context: Context, uri: Uri): String = withContext(Dispatchers.IO) {
        val dir = File(context.filesDir, "pending_photos").apply { mkdirs() }
        val outFile = File(dir, "${UUID.randomUUID()}.jpg")

        val rawBytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: error("無法讀取圖片：$uri")

        val orientation = runCatching {
            rawBytes.inputStream().use { ExifInterface(it).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL) }
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, bounds)
        val sampleSize = calculateInSampleSize(bounds.outWidth, bounds.outHeight, MAX_DIMENSION)

        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOpts)
            ?: error("圖片解碼失敗")

        val rotated = rotateIfNeeded(decoded, orientation)
        val scaled = scaleDownIfNeeded(rotated, MAX_DIMENSION)

        outFile.outputStream().use { fos ->
            scaled.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, fos)
        }
        if (scaled !== rotated) scaled.recycle()
        if (rotated !== decoded) rotated.recycle()
        decoded.recycle()

        outFile.absolutePath
    }

    fun fileToBase64(path: String): String {
        val bytes = File(path).readBytes()
        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }

    private fun calculateInSampleSize(w: Int, h: Int, reqMax: Int): Int {
        var inSampleSize = 1
        while ((w / inSampleSize) > reqMax * 2 || (h / inSampleSize) > reqMax * 2) {
            inSampleSize *= 2
        }
        return inSampleSize
    }

    private fun rotateIfNeeded(bmp: Bitmap, orientation: Int): Bitmap {
        val angle = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        if (angle == 0f) return bmp
        val m = Matrix().apply { postRotate(angle) }
        return Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
    }

    private fun scaleDownIfNeeded(bmp: Bitmap, maxDim: Int): Bitmap {
        val maxSide = maxOf(bmp.width, bmp.height)
        if (maxSide <= maxDim) return bmp
        val ratio = maxDim.toFloat() / maxSide.toFloat()
        val nw = (bmp.width * ratio).toInt().coerceAtLeast(1)
        val nh = (bmp.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bmp, nw, nh, true)
    }
}
