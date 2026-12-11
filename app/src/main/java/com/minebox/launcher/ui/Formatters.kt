package com.minebox.launcher.ui

fun Long.toSizeText(): String {
    if (this <= 0) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    var size = toDouble()
    var i = 0
    while (size >= 1024 && i < units.size - 1) {
        size /= 1024
        i++
    }
    return "%.1f %s".format(size, units[i])
}

fun Long.toCountText(): String {
    return when {
        this >= 1_000_000 -> "%.1fM".format(this / 1_000_000.0)
        this >= 1_000 -> "%.1fK".format(this / 1_000.0)
        else -> toString()
    }
}

fun String.toDateText(): String = if (contains("T")) substringBefore("T") else this
