package com.lexuga.smartexpensetracker

import platform.Foundation.NSDate
import platform.Foundation.timeIntervalSince1970
import platform.UIKit.UIDevice

class IOSPlatform: Platform {
    override val name: String = UIDevice.currentDevice.systemName() + " " + UIDevice.currentDevice.systemVersion
}

actual fun getPlatform(): Platform = IOSPlatform()
actual fun Logger(text: String) {
    println("---> [IOS Logger] : $text")
}

actual fun getCurrentDateInMillis(): Long {
    return (NSDate().timeIntervalSince1970 * 1000).toLong()
}

actual fun getBaseUrl(): String = "https://generativelanguage.googleapis.com/v1beta/models/"