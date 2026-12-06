package com.minebox.launcher.data.remote

import com.minebox.launcher.data.model.ManifestVersion
import com.minebox.launcher.data.model.VersionJson
import com.minebox.launcher.data.model.VersionManifest

data class FetchedVersion(val json: VersionJson, val raw: String)

/**
 * 下载源统一走 BMCLAPI（可切换到官方源）。
 * 资源对象：/assets/{hash:2}/{hash}
 * 依赖库：  /maven/...
 * 客户端：  /version/{id}/client
 */
class BmclApi(private val useMirror: Boolean) {

    companion object {
        const val MIRROR = "https://bmclapi2.bangbang93.com"
        const val OFFICIAL_MANIFEST = "https://launchermeta.mojang.com/mc/game/version_manifest_v2.json"
        const val OFFICIAL_ASSETS = "https://resources.download.minecraft.net"
    }

    suspend fun manifest(): VersionManifest {
        if (!useMirror) return Http.decode(Http.getText(OFFICIAL_MANIFEST))
        return try {
            Http.decode(Http.getText("$MIRROR/mc/game/version_manifest_v2.json"))
        } catch (_: Throwable) {
            Http.decode(Http.getText(OFFICIAL_MANIFEST))
        }
    }

    suspend fun fetchVersion(version: ManifestVersion): FetchedVersion {
        val raw = if (useMirror) {
            runCatching { Http.getText("$MIRROR/version/${version.id}/json") }
                .getOrElse { Http.getText(version.url) }
        } else {
            Http.getText(version.url)
        }
        return FetchedVersion(Http.decode(raw), raw)
    }

    fun clientUrl(version: ManifestVersion, versionJson: VersionJson): String {
        val original = versionJson.downloads?.client?.url.orEmpty()
        return if (useMirror && version.id.isNotBlank()) "$MIRROR/version/${version.id}/client" else original
    }

    fun libraryUrl(url: String): String {
        if (!useMirror || url.isBlank()) return url
        return url.replace("https://libraries.minecraft.net/", "$MIRROR/maven/")
    }

    fun assetObjectUrl(hash: String): String {
        val suffix = "${hash.take(2)}/$hash"
        return if (useMirror) "$MIRROR/assets/$suffix" else "$OFFICIAL_ASSETS/$suffix"
    }
}
