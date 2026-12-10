package com.lexuga.smartexpensetracker

interface Platform {
    val name: String
}

expect fun getPlatform(): Platform

expect fun Logger(text: String)

expect fun getBaseUrl() : String

expect fun getCurrentDateInMillis() : Long
