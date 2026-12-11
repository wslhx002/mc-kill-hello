package com.minebox.launcher.data.model

enum class ModSource(val displayName: String) {
    MODRINTH("Modrinth"),
    CURSEFORGE("CurseForge")
}

data class ModHit(
    val source: ModSource,
    val id: String,
    val title: String,
    val description: String,
    val iconUrl: String?,
    val author: String,
    val downloads: Long,
    val projectUrl: String?,
    val gameVersions: List<String> = emptyList(),
    val loaders: List<String> = emptyList()
)

data class ModFileInfo(
    val name: String,
    val version: String,
    val url: String?,
    val size: Long,
    val sha1: String?,
    val gameVersions: List<String>,
    val loaders: List<String>,
    val releaseType: String,
    val date: String
)
