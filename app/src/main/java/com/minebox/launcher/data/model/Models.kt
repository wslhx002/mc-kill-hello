package com.minebox.launcher.data.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import java.io.File

@Serializable
data class VersionManifest(
    val latest: Latest? = null,
    val versions: List<VersionEntry> = emptyList()
) {
    @Serializable
    data class Latest(val release: String = "", val snapshot: String = "")

    @Serializable
    data class VersionEntry(
        val id: String,
        val type: String = "",
        val url: String = "",
        val time: String = "",
        val releaseTime: String = "",
        val sha1: String = ""
    )
}

@Serializable
data class Artifact(
    val path: String = "",
    val url: String = "",
    val sha1: String = "",
    val size: Long = 0
)

@Serializable
data class RuleOs(
    val name: String? = null,
    val version: String? = null,
    val arch: String? = null
)

@Serializable
enum class RuleAction {
    @SerialName("allow") ALLOW,
    @SerialName("disallow") DISALLOW
}

@Serializable
data class Rule(
    val action: RuleAction = RuleAction.ALLOW,
    val os: RuleOs? = null,
    val features: Map<String, Boolean>? = null
)

@Serializable
data class LibraryDownloads(
    val artifact: Artifact? = null,
    val classifiers: Map<String, Artifact>? = null
)

@Serializable
data class Extract(val exclude: List<String>? = null)

@Serializable
data class Library(
    val name: String = "",
    val downloads: LibraryDownloads? = null,
    val url: String? = null,
    val natives: Map<String, String>? = null,
    val rules: List<Rule>? = null,
    val extract: Extract? = null
)

@Serializable
data class AssetIndex(
    val id: String = "",
    val sha1: String = "",
    val size: Long = 0,
    val totalSize: Long = 0,
    val url: String = ""
)

@Serializable
data class AssetObject(
    val hash: String = "",
    val size: Long = 0
)

@Serializable
data class AssetIndexJson(
    val objects: Map<String, AssetObject> = emptyMap()
)

@Serializable
data class Arguments(
    val game: List<JsonElement> = emptyList(),
    val jvm: List<JsonElement> = emptyList()
)

@Serializable
data class JavaVersion(
    val component: String = "",
    val majorVersion: Int = 8
)

@Serializable
data class VersionJson(
    val id: String = "",
    val type: String = "",
    val time: String = "",
    val releaseTime: String = "",
    val downloads: Map<String, Artifact> = emptyMap(),
    val libraries: List<Library> = emptyList(),
    val assetIndex: AssetIndex? = null,
    val assets: String = "",
    val mainClass: String? = null,
    val minecraftArguments: String? = null,
    val arguments: Arguments? = null,
    val javaVersion: JavaVersion? = null,
    val inheritsFrom: String? = null,
    val logging: JsonElement? = null
)

// ---- Forge / NeoForge install profile ----

@Serializable
data class Processor(
    val jar: String = "",
    val classpath: List<String> = emptyList(),
    val args: List<String> = emptyList(),
    val outputs: Map<String, String> = emptyMap(),
    val sides: List<String>? = null
)

@Serializable
data class LegacyInstall(
    val profileName: String? = null,
    val target: String? = null,
    val path: String? = null,
    val version: String? = null,
    val filePath: String? = null,
    val minecraft: String? = null
)

@Serializable
data class InstallProfile(
    val spec: Int? = null,
    val profile: String? = null,
    val version: String? = null,
    val json: String? = null,
    val path: String? = null,
    val minecraft: String? = null,
    val libraries: List<Library> = emptyList(),
    val processors: List<Processor> = emptyList(),
    val data: Map<String, JsonElement> = emptyMap(),
    val install: LegacyInstall? = null
)

// ---- Runtime / install metadata ----

enum class LoaderType(
    val displayName: String,
    val modrinthName: String?,
    val curseForgeType: Int?
) {
    VANILLA("原版", null, null),
    FABRIC("Fabric", "fabric", 4),
    FORGE("Forge", "forge", 1),
    NEOFORGE("NeoForge", "neoforge", 6);

    companion object {
        fun fromId(id: String?): LoaderType = when {
            id == null -> VANILLA
            id.contains("fabric", ignoreCase = true) -> FABRIC
            id.contains("neoforge", ignoreCase = true) -> NEOFORGE
            id.contains("forge", ignoreCase = true) -> FORGE
            else -> VANILLA
        }
    }
}

@Serializable
data class InstallMeta(
    val id: String = "",
    val loader: LoaderType = LoaderType.VANILLA,
    val gameVersion: String = "",
    val loaderVersion: String = "",
    val installedAt: Long = 0L
)

data class InstalledVersion(
    val id: String,
    val loader: LoaderType,
    val gameVersion: String,
    val loaderVersion: String,
    val dir: File,
    val mainClass: String?,
    val installedAt: Long
)

data class LaunchPlan(
    val versionId: String,
    val mainClass: String,
    val classpath: List<String>,
    val jvmArgs: List<String>,
    val gameArgs: List<String>,
    val workingDir: File,
    val java: File
)
