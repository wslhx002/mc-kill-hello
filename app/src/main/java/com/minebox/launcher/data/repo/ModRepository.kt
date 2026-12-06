package com.minebox.launcher.data.repo

import com.minebox.launcher.data.download.DownloadManager
import com.minebox.launcher.data.model.LoaderType
import com.minebox.launcher.data.model.ModFileInfo
import com.minebox.launcher.data.model.ModHit
import com.minebox.launcher.data.model.ModSource
import com.minebox.launcher.data.remote.CurseForgeApi
import com.minebox.launcher.data.remote.ModrinthApi
import com.minebox.launcher.data.store.SettingsStore
import kotlinx.coroutines.flow.first

class ModRepository(
    private val downloadManager: DownloadManager,
    private val settingsStore: SettingsStore
) {
    suspend fun searchMods(
        source: ModSource,
        query: String,
        loader: LoaderType?,
        gameVersion: String?,
        offset: Int
    ): Pair<List<ModHit>, Int> {
        return when (source) {
            ModSource.MODRINTH ->
                ModrinthApi.search(query, loader?.modrinthName, gameVersion, offset)
            ModSource.CURSEFORGE -> {
                val key = settingsStore.settings.first().curseforgeApiKey
                CurseForgeApi.search(key, query, loader?.curseForgeType, gameVersion, offset)
            }
        }
    }

    suspend fun getFiles(
        source: ModSource,
        hit: ModHit,
        loader: LoaderType?,
        gameVersion: String?
    ): List<ModFileInfo> {
        return when (source) {
            ModSource.MODRINTH ->
                ModrinthApi.getProjectVersions(hit.id, loader?.modrinthName, gameVersion)
            ModSource.CURSEFORGE -> {
                val key = settingsStore.settings.first().curseforgeApiKey
                CurseForgeApi.getModFiles(key, hit.id)
            }
        }
    }
}
