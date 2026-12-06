package com.minebox.launcher.data.remote

import com.minebox.launcher.data.model.ModFileInfo
import com.minebox.launcher.data.model.ModHit
import com.minebox.launcher.data.model.ModSource
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.net.URLEncoder

class MissingCurseForgeKeyException :
    IllegalStateException("CurseForge 需要 API Key，请先在「设置 → 模组 API」中填写。")

object CurseForgeApi {
    private const val BASE = "https://api.curseforge.com/v1"
    private const val MINECRAFT_GAME_ID = 432
    private const val MOD_CLASS_ID = 6

    suspend fun search(
        apiKey: String,
        query: String,
        loaderType: Int?,
        gameVersion: String?,
        page: Int,
        pageSize: Int = 20
    ): List<ModHit> {
        if (apiKey.isBlank()) throw MissingCurseForgeKeyException()
        val url = buildString {
            append(BASE)
            append("/mods/search?gameId=").append(MINECRAFT_GAME_ID)
            append("&classId=").append(MOD_CLASS_ID)
            append("&sortField=2&sortOrder=desc")
            append("&pageSize=").append(pageSize)
            append("&index=").append(page * pageSize)
            append("&searchFilter=").append(encode(query))
            if (loaderType != null) append("&modLoaderType=").append(loaderType)
            if (!gameVersion.isNullOrBlank()) append("&gameVersion=").append(encode(gameVersion))
        }
        val root = Http.json.parseToJsonElement(Http.getText(url, mapOf("x-api-key" to apiKey))).jsonObject
        return root["data"]?.jsonArray?.mapNotNull { element ->
            val mod = element.jsonObject
            val id = mod["id"]?.jsonPrimitive?.longOrNull ?: return@mapNotNull null
            ModHit(
                id = id.toString(),
                slug = mod["slug"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                title = mod["name"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                description = mod["summary"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                iconUrl = mod["logo"].jsonOrNull()?.jsonObject
                    ?.get("thumbnailUrl")?.jsonPrimitive?.contentOrNull,
                downloads = mod["downloadCount"]?.jsonPrimitive?.longOrNull ?: 0L,
                follows = mod["thumbsUpCount"]?.jsonPrimitive?.longOrNull ?: 0L,
                author = mod["authors"].jsonOrNull()?.jsonArray?.firstOrNull()
                    ?.jsonObject?.get("name")?.jsonPrimitive?.contentOrNull.orEmpty(),
                categories = mod["categories"].jsonOrNull()?.jsonArray
                    ?.mapNotNull { it.jsonObject["name"]?.jsonPrimitive?.contentOrNull }.orEmpty(),
                source = ModSource.CURSEFORGE
            )
        }.orEmpty()
    }

    suspend fun files(
        apiKey: String,
        modId: String,
        loaderType: Int?,
        gameVersion: String?
    ): List<ModFileInfo> {
        if (apiKey.isBlank()) throw MissingCurseForgeKeyException()
        val url = buildString {
            append(BASE).append("/mods/").append(modId).append("/files?pageSize=50")
            if (loaderType != null) append("&modLoaderType=").append(loaderType)
            if (!gameVersion.isNullOrBlank()) append("&gameVersion=").append(encode(gameVersion))
        }
        val root = Http.json.parseToJsonElement(Http.getText(url, mapOf("x-api-key" to apiKey))).jsonObject
        return root["data"]?.jsonArray?.mapNotNull { element ->
            val file = element.jsonObject
            val id = file["id"]?.jsonPrimitive?.longOrNull ?: return@mapNotNull null
            val fileName = file["fileName"]?.jsonPrimitive?.contentOrNull.orEmpty()
            val releaseType = when (file["releaseType"]?.jsonPrimitive?.longOrNull) {
                1L -> "release"
                2L -> "beta"
                3L -> "alpha"
                else -> "release"
            }
            ModFileInfo(
                id = id.toString(),
                name = file["displayName"]?.jsonPrimitive?.contentOrNull ?: fileName,
                fileName = fileName,
                downloadUrl = file["downloadUrl"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                gameVersions = file["gameVersions"].jsonOrNull()?.jsonArray
                    ?.mapNotNull { it.jsonPrimitive.contentOrNull }.orEmpty(),
                loaders = emptyList(),
                releaseType = releaseType,
                fileSize = file["fileLength"]?.jsonPrimitive?.longOrNull ?: 0L
            )
        }.orEmpty()
    }

    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")

    private fun JsonElement?.jsonOrNull(): JsonElement? =
        if (this == null || this is JsonNull) null else this
}
