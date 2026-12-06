package com.minebox.launcher.ui

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun Long.toSizeText(): String {
    if (this <= 0L) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB")
    var value = toDouble()
    var index = 0
    while (value >= 1024 && index < units.lastIndex) {
        value /= 1024
        index++
    }
    return if (index == 0) {
        "${value.toLong()} ${units[index]}"
    } else {
        String.format(Locale.US, "%.1f %s", value, units[index])
    }
}

fun Long.toCountText(): String = when {
    this >= 10_000_000 -> String.format(Locale.US, "%.1fM", this / 1_000_000.0)
    this >= 1_000_000 -> String.format(Locale.US, "%.1fM", this / 1_000_000.0)
    this >= 1_000 -> String.format(Locale.US, "%.1fK", this / 1_000.0)
    else -> toString()
}

fun Long.toDateText(): String =
    SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date(this))
