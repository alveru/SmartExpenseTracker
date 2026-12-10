package com.lexuga.smartexpensetracker

import android.os.Build
import android.util.Log

class AndroidPlatform : Platform {
    override val name: String = "Android ${Build.VERSION.SDK_INT}"
}

actual fun getPlatform(): Platform = AndroidPlatform()

actual fun Logger(text: String) {
    try {
        Log.d("Android Logger", "---> [Android Logger] : $text")
    } catch(e: Exception) {
        println("---> [Android Logger] (JVM) : $text")
    }
}

actual fun getCurrentDateInMillis(): Long = System.currentTimeMillis()
actual fun getBaseUrl() : String = "https://generativelanguage.googleapis.com/v1beta/models/"