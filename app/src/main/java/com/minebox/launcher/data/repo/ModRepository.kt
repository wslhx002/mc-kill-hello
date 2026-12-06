package com.minebox.launcher.data.repo

import com.minebox.launcher.data.model.ModFileInfo
import com.minebox.launcher.data.model.ModHit
import com.minebox.launcher.data.model.ModSource
import com.minebox.launcher.data.remote.CurseForgeApi
import com.minebox.launcher.data.remote.ModrinthApi

class ModRepository {

    suspend fun search(
        source: ModSource,
        query: String,
        loader: String?,
        gameVersion: String?,
        apiKey: String,
        page: Int
    ): List<ModHit> = when (source) {
        ModSource.MODRINTH -> ModrinthApi.search(
            query = query,
            loader = loader,
            gameVersion = gameVersion,
            offset = page * PAGE_SIZE,
            limit = PAGE_SIZE
        )
        ModSource.CURSEFORGE -> CurseForgeApi.search(
            apiKey = apiKey,
            query = query,
            loaderType = curseForgeLoader(loader),
            gameVersion = gameVersion,
            page = page
        )
    }

    suspend fun files(
        source: ModSource,
        projectId: String,
        loader: String?,
        gameVersion: String?,
        apiKey: String
    ): List<ModFileInfo> = when (source) {
        ModSource.MODRINTH -> ModrinthApi.files(projectId, loader, gameVersion)
        ModSource.CURSEFORGE -> CurseForgeApi.files(
            apiKey = apiKey,
            modId = projectId,
            loaderType = curseForgeLoader(loader),
            gameVersion = gameVersion
        )
    }

    private fun curseForgeLoader(loader: String?): Int? = when (loader) {
        "fabric" -> 4
        "forge" -> 1
        "neoforge" -> 6
        "quilt" -> 5
        else -> null
    }

    companion object {
        const val PAGE_SIZE = 20
    }
}
