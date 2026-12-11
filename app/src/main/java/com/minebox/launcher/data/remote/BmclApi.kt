package com.minebox.launcher.data.remote

import com.minebox.launcher.data.model.VersionJson
import com.minebox.launcher.data.model.VersionManifest

object BmclApi {
    const val BASE = "https://bmclapi2.bangbang93.com"
    const val MAVEN = "https://bmclapi2.bangbang93.com/maven"

    fun manifestUrl() = "$BASE/mc/game/version_manifest_v2.json"
    fun versionJsonUrl(id: String) = "$BASE/version/$id/json"
    fun clientUrl(id: String) = "$BASE/version/$id/client"
    fun assetUrl(hash: String) = "$BASE/assets/${hash.substring(0, 2)}/$hash"

    /** Rewrite Mojang/Forge/NeoForge maven URLs onto the BMCLAPI mirror. */
    fun rewriteLibraryUrl(original: String): String {
        return original
            .replace("https://libraries.minecraft.net/", "$MAVEN/")
            .replace("http://libraries.minecraft.net/", "$MAVEN/")
            .replace("https://maven.minecraftforge.net/", "$MAVEN/")
            .replace("https://files.minecraftforge.net/maven/", "$MAVEN/")
            .replace("https://maven.neoforged.net/releases/", "$MAVEN/")
    }

    fun getManifest(): VersionManifest = Http.decode(Http.getText(manifestUrl()))

    fun getVersionJson(id: String): VersionJson = Http.decode(Http.getText(versionJsonUrl(id)))
}
