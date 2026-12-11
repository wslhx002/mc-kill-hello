package com.minebox.launcher.data.util

object MavenUtils {
    fun path(coordinate: String): String {
        var ext = "jar"
        val atIdx = coordinate.indexOf('@')
        val main = if (atIdx >= 0) {
            ext = coordinate.substring(atIdx + 1)
            coordinate.substring(0, atIdx)
        } else coordinate
        val parts = main.split(":")
        val group = parts[0]
        val artifact = parts[1]
        val version = parts[2]
        val classifier = parts.getOrNull(3)
        val fileName = buildString {
            append(artifact).append("-").append(version)
            if (!classifier.isNullOrEmpty()) append("-").append(classifier)
            append(".").append(ext)
        }
        return "${group.replace('.', '/')}/$artifact/$version/$fileName"
    }

    fun fileName(coordinate: String): String = path(coordinate).substringAfterLast('/')
}
