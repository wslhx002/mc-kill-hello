package com.minebox.launcher.data.remote

/**
 * Forge / NeoForge 官方 Maven。
 */
object ForgeApi {
    private const val FORGE_META =
        "https://maven.minecraftforge.net/net/minecraftforge/forge/maven-metadata.xml"
    private const val NEO_META =
        "https://maven.neoforged.net/releases/net/neoforged/neoforge/maven-metadata.xml"

    suspend fun forgeVersions(gameVersion: String): List<String> {
        val xml = Http.getText(FORGE_META)
        return extractVersions(xml)
            .filter { it.startsWith("$gameVersion-") }
            .sortedWith(compareByDescending { weight(it.substringAfter("$gameVersion-")) })
    }

    fun forgeInstallerUrl(fullVersion: String): String =
        "https://maven.minecraftforge.net/net/minecraftforge/forge/$fullVersion/forge-$fullVersion-installer.jar"

    suspend fun neoForgeVersions(gameVersion: String): List<String> {
        val xml = Http.getText(NEO_META)
        val prefix = neoPrefix(gameVersion) ?: return emptyList()
        return extractVersions(xml)
            .filter { it.startsWith("$prefix.") && !it.contains("-") }
            .sortedWith(compareByDescending { weight(it.removePrefix("$prefix.")) })
    }

    fun neoForgeInstallerUrl(version: String): String =
        "https://maven.neoforged.net/releases/net/neoforged/neoforge/$version/neoforge-$version-installer.jar"

    /** 1.21.1 -> 21.1 / 1.21 -> 21.0 / 1.20.4 -> 20.4 */
    fun neoPrefix(mcVersion: String): String? {
        val parts = mcVersion.split(".")
        if (parts.size < 2) return null
        val minor = parts[1].toIntOrNull() ?: return null
        val patch = parts.getOrNull(2)?.toIntOrNull() ?: 0
        return "$minor.$patch"
    }

    private fun extractVersions(xml: String): List<String> =
        Regex("<version>([^<]+)</version>")
            .findAll(xml)
            .map { it.groupValues[1].trim() }
            .distinct()
            .toList()

    private fun weight(version: String): Long =
        version.split('.', '-').fold(0L) { acc, part ->
            acc * 1000L + (part.toLongOrNull() ?: 0L)
        }
}
