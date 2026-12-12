package com.lexuga.smartexpensetracker.utils

import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.useContents
import kotlinx.cinterop.usePinned
import platform.CoreGraphics.CGRectMake
import platform.CoreGraphics.CGSizeMake
import platform.Foundation.NSData
import platform.Foundation.create
import platform.UIKit.*
import platform.posix.memcpy
import kotlin.math.max

@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
actual fun compressImage(bytes: ByteArray, maxDimension: Int, quality: Int): ByteArray {
    val nsData = bytes.usePinned { pinned ->
        NSData.create(bytes = pinned.addressOf(0), length = bytes.size.toULong())
    }
    val image = UIImage.imageWithData(nsData) ?: return bytes

    val (w, h) = image.size.useContents { width to height }
    val longest = max(w, h)
    val targetImage = if (longest > maxDimension) {
        val scale = maxDimension.toDouble() / longest
        val newSize = CGSizeMake(w * scale, h * scale)
        UIGraphicsBeginImageContextWithOptions(newSize, false, 1.0)
        image.drawInRect(CGRectMake(0.0, 0.0, w * scale, h * scale))
        val resized = UIGraphicsGetImageFromCurrentImageContext()
        UIGraphicsEndImageContext()
        resized ?: image
    } else {
        image
    }

    val jpegData = UIImageJPEGRepresentation(targetImage, quality / 100.0) ?: return bytes
    val size = jpegData.length.toInt()
    val result = ByteArray(size)
    if (size > 0) {
        result.usePinned { pinned ->
            memcpy(pinned.addressOf(0), jpegData.bytes, jpegData.length)
        }
    }
    return result
}
