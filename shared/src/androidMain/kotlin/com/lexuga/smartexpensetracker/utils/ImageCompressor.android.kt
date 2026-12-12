package com.lexuga.smartexpensetracker.utils

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.roundToInt
import androidx.core.graphics.scale

actual fun compressImage(bytes: ByteArray, maxDimension: Int, quality: Int): ByteArray {
    // 1. Read dimensions without allocating full pixel memory
    val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, boundsOptions)

    val origWidth = boundsOptions.outWidth
    val origHeight = boundsOptions.outHeight
    if (origWidth <= 0 || origHeight <= 0) return bytes

    // 2. Calculate power-of-2 subsampling for fast, low-memory decoding
    var inSampleSize = 1
    while (max(origWidth / inSampleSize, origHeight / inSampleSize) > maxDimension * 2) {
        inSampleSize *= 2
    }

    val decodeOptions = BitmapFactory.Options().apply { this.inSampleSize = inSampleSize }
    val sampledBitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOptions)
        ?: return bytes

    // 3. Exact scale to maxDimension
    val longestSide = max(sampledBitmap.width, sampledBitmap.height)
    val finalBitmap = if (longestSide > maxDimension) {
        val scale = maxDimension.toFloat() / longestSide
        sampledBitmap.scale(
            (sampledBitmap.width * scale).roundToInt(),
            (sampledBitmap.height * scale).roundToInt()
        ).also { if (it != sampledBitmap) sampledBitmap.recycle() }
    } else {
        sampledBitmap
    }

    return ByteArrayOutputStream().use { out ->
        finalBitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
        finalBitmap.recycle()
        out.toByteArray()
    }
}
