package com.lexuga.smartexpensetracker.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.useContents
import kotlinx.cinterop.usePinned
import platform.CoreGraphics.CGRectMake
import platform.CoreGraphics.CGSizeMake
import platform.Foundation.NSData
import platform.UIKit.*
import platform.darwin.NSObject
import platform.posix.memcpy
import kotlin.math.max

@Composable
actual fun rememberMediaPickerLauncher(
    maxDimension: Int,
    compressionQuality: Int,
    onResult: (ByteArray?) -> Unit
): MediaPickerLauncher {
    return remember {
        object : MediaPickerLauncher {
            // Keep strong reference so GC doesn't collect delegate while sheet is open
            private var activeDelegate: NSObject? = null

            override fun launch(source: ImageSource) {
                val uiSource = when (source) {
                    ImageSource.CAMERA -> UIImagePickerControllerSourceType.UIImagePickerControllerSourceTypeCamera
                    ImageSource.GALLERY -> UIImagePickerControllerSourceType.UIImagePickerControllerSourceTypePhotoLibrary
                }

                if (!UIImagePickerController.isSourceTypeAvailable(uiSource)) {
                    onResult(null)
                    return
                }

                val picker = UIImagePickerController().apply {
                    sourceType = uiSource
                }

                val delegate = object : NSObject(),
                    UIImagePickerControllerDelegateProtocol,
                    UINavigationControllerDelegateProtocol {

                    override fun imagePickerController(
                        picker: UIImagePickerController,
                        didFinishPickingMediaWithInfo: Map<Any?, *>
                    ) {
                        val rawImage = didFinishPickingMediaWithInfo[UIImagePickerControllerOriginalImage] as? UIImage
                        val resized = rawImage?.resizeToMax(maxDimension.toDouble())
                        val jpegData = resized?.let {
                            UIImageJPEGRepresentation(it, compressionQuality / 100.0)
                        }
                        picker.dismissViewControllerAnimated(true) {
                            activeDelegate = null
                        }
                        onResult(jpegData?.toByteArray())
                    }

                    override fun imagePickerControllerDidCancel(picker: UIImagePickerController) {
                        picker.dismissViewControllerAnimated(true) {
                            activeDelegate = null
                        }
                        onResult(null)
                    }
                }

                activeDelegate = delegate
                picker.delegate = delegate

                val rootVC = UIApplication.sharedApplication.keyWindow?.rootViewController
                rootVC?.presentViewController(picker, animated = true, completion = null)
            }
        }
    }
}

@OptIn(ExperimentalForeignApi::class)
private fun UIImage.resizeToMax(maxDim: Double): UIImage {
    val (w, h) = size.useContents { width to height }
    val longest = max(w, h)
    if (longest <= maxDim) return this

    val scale = maxDim / longest
    val newSize = CGSizeMake(w * scale, h * scale)
    UIGraphicsBeginImageContextWithOptions(newSize, false, 1.0)
    drawInRect(CGRectMake(0.0, 0.0, w * scale, h * scale))
    val resized = UIGraphicsGetImageFromCurrentImageContext()
    UIGraphicsEndImageContext()
    return resized ?: this
}

@OptIn(ExperimentalForeignApi::class)
private fun NSData.toByteArray(): ByteArray {
    val size = length.toInt()
    val bytes = ByteArray(size)
    if (size > 0) {
        bytes.usePinned { pinned ->
            memcpy(pinned.addressOf(0), this.bytes, length)
        }
    }
    return bytes
}
