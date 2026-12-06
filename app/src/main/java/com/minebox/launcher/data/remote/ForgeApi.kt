package com.minebox.launcher.data.remote

object ForgeApi {
    private const val FORGE_META =
        "https://maven.minecraftforge.net/net/minecraftforge/forge/maven-metadata.xml"
    private const val NEOFORGE_META =
        "https://maven.neoforged.net/releases/net/neoforged/neoforge/maven-metadata.xml"

    private val versionRegex = Regex("<version>([^<]+)</version>")

    fun parseVersions(xml: String): List<String> =
        versionRegex.findAll(xml).map { it.groupValues[1] }.toList()

    fun forgeVersions(gameVersion: String): List<String> {
        val text = Http.getText(FORGE_META)
        return parseVersions(text).filter { it.startsWith("$gameVersion-") }.reversed()
    }

    fun neoForgeVersions(gameVersion: String): List<String> {
        val prefix = neoPrefix(gameVersion)
        val text = try {
            Http.getText(NEOFORGE_META)
        } catch (e: Exception) {
            return emptyList()
        }
        return parseVersions(text).filter { it.startsWith(prefix) }.reversed()
    }

    /** 1.21.1 -> "21.1", 1.21 -> "21.0", 1.20.4 -> "20.4" */
    fun neoPrefix(mc: String): String {
        val parts = mc.removePrefix("1.").split(".")
        val minor = parts.getOrNull(0) ?: "0"
        val patch = parts.getOrNull(1) ?: "0"
        return "$minor.$patch"
    }

    fun forgeInstallerUrl(gameVersion: String, forgeVersion: String): String {
        val base = "$gameVersion-$forgeVersion"
        return "https://maven.minecraftforge.net/net/minecraftforge/forge/$base/forge-$base-installer.jar"
    }

    fun neoForgeInstallerUrl(neoVersion: String): String =
        "https://maven.neoforged.net/releases/net/neoforged/neoforge/$neoVersion/neoforge-$neoVersion-installer.jar"
}
