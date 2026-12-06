package com.minebox.launcher.data.model

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import java.io.File

@Serializable
data class VersionManifest(
    val latest: LatestVersions = LatestVersions(),
    val versions: List<ManifestVersion> = emptyList()
)

@Serializable
data class LatestVersions(
    val release: String = "",
    val snapshot: String = ""
)

@Serializable
data class ManifestVersion(
    val id: String = "",
    val type: String = "release",
    val url: String = "",
    val time: String = "",
    val releaseTime: String = "",
    val sha1: String = "",
    val complianceLevel: Int = 0
)

@Serializable
data class VersionJson(
    val id: String = "",
    val type: String = "release",
    val mainClass: String = "",
    val assets: String = "",
    val assetIndex: AssetIndexRef? = null,
    val downloads: VersionDownloads? = null,
    val libraries: List<Library> = emptyList(),
    val arguments: Arguments? = null,
    val minecraftArguments: String? = null,
    val javaVersion: JavaVersion? = null,
    val releaseTime: String = "",
    val time: String = "",
    val inheritsFrom: String? = null,
    val minimumLauncherVersion: Int = 0,
    val logging: JsonElement? = null,
    val complianceLevel: Int = 0
)

@Serializable
data class AssetIndexRef(
    val id: String = "",
    val sha1: String = "",
    val size: Long = 0,
    val totalSize: Long = 0,
    val url: String = ""
)

@Serializable
data class VersionDownloads(
    val client: Artifact? = null,
    val server: Artifact? = null,
    @kotlinx.serialization.SerialName("client_mappings") val clientMappings: Artifact? = null,
    @kotlinx.serialization.SerialName("server_mappings") val serverMappings: Artifact? = null
)

@Serializable
data class Library(
    val name: String = "",
    val downloads: LibraryDownloads? = null,
    val natives: Map<String, String> = emptyMap(),
    val rules: List<Rule> = emptyList(),
    val extract: ExtractRule? = null,
    val url: String? = null,
    val sha1: String? = null,
    val size: Long = 0,
    val path: String? = null
)

@Serializable
data class LibraryDownloads(
    val artifact: Artifact? = null,
    val classifiers: Map<String, Artifact>? = null
)

@Serializable
data class Artifact(
    val path: String = "",
    val sha1: String = "",
    val size: Long = 0,
    val url: String = ""
)

@Serializable
data class Rule(
    val action: String = "allow",
    val os: OsRule? = null,
    val features: Map<String, Boolean>? = null
)

@Serializable
data class OsRule(
    val name: String? = null,
    val version: String? = null,
    val arch: String? = null
)

@Serializable
data class ExtractRule(
    val exclude: List<String> = emptyList()
)

@Serializable
data class Arguments(
    val game: List<JsonElement> = emptyList(),
    val jvm: List<JsonElement> = emptyList()
)

@Serializable
data class JavaVersion(
    val component: String = "",
    val majorVersion: Int = 0
)

@Serializable
data class AssetIndex(
    val objects: Map<String, AssetObject> = emptyMap())
{
    val all: List<AssetObject> get() = objects.values.toList()
}

@Serializable
data class AssetObject(
    val hash: String = "",
    val size: Long = 0
)

/** Forge / NeoForge installer profile (install_profile.json). */
@Serializable
data class InstallProfile(
    val spec: Int = 0,
    val profile: String = "",
    val version: String = "",
    val path: String? = null,
    val minecraft: String = "",
    val serverJarPath: String = "",
    val data: Map<String, Map<String, String>> = emptyMap(),
    val processors: List<Processor> = emptyList(),
    val libraries: List<Library> = emptyList(),
    val json: String = "/version.json",
    val install: LegacyInstall? = null,
    val versionInfo: VersionJson? = null
)

@Serializable
data class Processor(
    val sides: List<String> = emptyList(),
    val jar: String = "",
    val classpath: List<String> = emptyList(),
    val args: List<String> = emptyList(),
    val outputs: Map<String, String> = emptyMap()
)

@Serializable
data class LegacyInstall(
    val path: String = "",
    val filePath: String = "",
    val minecraft: String = ""
)

enum class LoaderType(
    val label: String,
    val modrinthName: String?,
    val curseForgeType: Int?
) {
    VANILLA("原版", null, null),
    FABRIC("Fabric", "fabric", 4),
    FORGE("Forge", "forge", 1),
    NEOFORGE("NeoForge", "neoforge", 6);

    companion object {
        fun fromKey(key: String?): LoaderType = entries.firstOrNull { it.name.equals(key, true) } ?: VANILLA
    }
}

@Serializable
data class InstallMeta(
    val gameVersion: String = "",
    val loader: String = "VANILLA",
    val loaderVersion: String? = null,
    val installedAt: Long = 0
)

data class InstalledVersion(
    val id: String,
    val gameVersion: String,
    val loader: LoaderType,
    val loaderVersion: String?,
    val dir: File,
    val installedAt: Long,
    val modCount: Int = 0
) {
    val displayName: String
        get() = when (loader) {
            LoaderType.VANILLA -> gameVersion
            else -> "$gameVersion · ${loader.label}${if (loaderVersion.isNullOrBlank()) "" else " $loaderVersion"}"
        }
}

data class LaunchPlan(
    val command: List<String>,
    val workingDir: File,
    val javaExecutable: File?,
    val jreHome: File? = null,
    val ldLibraryPath: String = "",
    val env: List<String> = emptyList(),
    val logFile: File? = null,
    val runtimeReady: Boolean = false
) {
    val displayCommand: String
        get() = command.joinToString(" ") { arg ->
            if (arg.contains(' ')) "\"$arg\"" else arg
        }

    val runtimeAvailable: Boolean get() = jreHome != null
}
