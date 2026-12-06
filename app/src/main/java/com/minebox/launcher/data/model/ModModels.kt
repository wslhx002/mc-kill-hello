package com.minebox.launcher.data.model

enum class ModSource(val label: String) {
    MODRINTH("Modrinth"),
    CURSEFORGE("CurseForge")
}

data class ModHit(
    val id: String,
    val slug: String,
    val title: String,
    val description: String,
    val iconUrl: String?,
    val downloads: Long,
    val follows: Long,
    val author: String,
    val categories: List<String>,
    val source: ModSource
)

data class ModFileInfo(
    val id: String,
    val name: String,
    val fileName: String,
    val downloadUrl: String,
    val gameVersions: List<String>,
    val loaders: List<String>,
    val releaseType: String,
    val fileSize: Long
)
