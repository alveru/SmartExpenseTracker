package com.lexuga.smartexpensetracker.utils

import kotlin.math.abs
import kotlin.math.roundToLong

fun Double.formatCurrency(): String {
    val cents = (abs(this) * 100).roundToLong()
    val whole = cents / 100
    val fraction = (cents % 100).toString().padStart(2, '0')
    val formattedWhole = whole.toString()
        .reversed()
        .chunked(3)
        .joinToString(",")
        .reversed()
    val sign = if (this < 0) "-" else ""
    return "$sign$$formattedWhole.$fraction"
}