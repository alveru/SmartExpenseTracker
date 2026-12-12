package com.lexuga.smartexpensetracker.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import java.io.ByteArrayOutputStream
import kotlin.math.max
import kotlin.math.roundToInt
import androidx.core.graphics.scale

@Composable
actual fun rememberMediaPickerLauncher(
    maxDimension: Int,
    compressionQuality: Int,
    onResult: (ByteArray?) -> Unit
): MediaPickerLauncher {
    val context = LocalContext.current

    // 1. Native Android Photo Picker (No permissions needed)
    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        val bytes = uri?.let { context.uriToCompressedJpeg(it, maxDimension, compressionQuality) }
        onResult(bytes)
    }

    // 2. Native Android Camera
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview()
    ) { bitmap: Bitmap? ->
        val bytes = bitmap?.let { it.toCompressedJpeg(maxDimension, compressionQuality) }
        onResult(bytes)
    }

    return remember(galleryLauncher, cameraLauncher) {
        object : MediaPickerLauncher {
            override fun launch(source: ImageSource) {
                when (source) {
                    ImageSource.CAMERA -> cameraLauncher.launch(null)
                    ImageSource.GALLERY -> galleryLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                }
            }
        }
    }
}

private fun Context.uriToCompressedJpeg(uri: Uri, maxDim: Int, quality: Int): ByteArray? {
    return contentResolver.openInputStream(uri)?.use { stream ->
        BitmapFactory.decodeStream(stream)?.toCompressedJpeg(maxDim, quality)
    }
}

private fun Bitmap.toCompressedJpeg(maxDim: Int, quality: Int): ByteArray {
    val longestSide = max(width, height)
    val scaled = if (longestSide > maxDim) {
        val scale = maxDim.toFloat() / longestSide
        this.scale((width * scale).roundToInt(), (height * scale).roundToInt())
    } else {
        this
    }
    return ByteArrayOutputStream().use { out ->
        scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
        out.toByteArray()
    }
}
