package com.minebox.launcher.util

import java.io.File

object MavenUtils {

    /**
     * group:artifact:version[:classifier][@ext] -> 本地 maven 相对路径
     */
    fun path(coordinate: String): String {
        var coord = coordinate.trim()
        var ext = "jar"
        if (coord.contains("@")) {
            ext = coord.substringAfterLast("@")
            coord = coord.substringBeforeLast("@")
        }
        val parts = coord.split(":")
        if (parts.size < 3) return coord
        val group = parts[0]
        val artifact = parts[1]
        val version = parts[2]
        val classifier = parts.getOrNull(3)
        val fileName = buildString {
            append(artifact).append('-').append(version)
            if (!classifier.isNullOrBlank()) append('-').append(classifier)
            append('.').append(ext)
        }
        return "${group.replace('.', '/')}/$artifact/$version/$fileName"
    }

    fun file(librariesDir: File, coordinate: String): File = File(librariesDir, path(coordinate))
}
