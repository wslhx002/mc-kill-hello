package com.minebox.launcher.data.remote

import com.minebox.launcher.data.model.ModFileInfo
import com.minebox.launcher.data.model.ModHit
import com.minebox.launcher.data.model.ModSource
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.net.URLEncoder

class MissingCurseForgeKeyException : Exception("缺少 CurseForge API Key，请在设置中填写后重试")

object CurseForgeApi {
    private const val BASE = "https://api.curseforge.com/v1"
    private const val GAME_ID = 432
    private const val MOD_CLASS_ID = 6

    fun search(
        apiKey: String?,
        query: String,
        loaderType: Int?,
        gameVersion: String?,
        index: Int,
        pageSize: Int = 20
    ): Pair<List<ModHit>, Int> {
        if (apiKey.isNullOrBlank()) throw MissingCurseForgeKeyException()
        val url = buildString {
            append("$BASE/mods/search?gameId=$GAME_ID&classId=$MOD_CLASS_ID&sortField=2&pageSize=$pageSize&index=$index")
            if (query.isNotBlank()) append("&searchFilter=").append(enc(query))
            if (loaderType != null) append("&modLoaderType=$loaderType")
            if (gameVersion != null) append("&gameVersion=").append(enc(gameVersion))
        }
        val text = Http.getText(url, mapOf("x-api-key" to apiKey))
        val obj = Http.json.parseToJsonElement(text).jsonObject
        val data = obj["data"]?.jsonArray ?: return emptyList<ModHit>() to 0
        val total = obj["pagination"]?.jsonObject?.get("totalCount")
            ?.jsonPrimitive?.intOrNull ?: data.size
        val list = data.mapNotNull { el ->
            val o = el.jsonObject
            val id = o["id"]?.jsonPrimitive?.longOrNull?.toString() ?: return@mapNotNull null
            val authors = jsonOrNull(o["authors"])?.jsonArray
                ?.mapNotNull { it.jsonObject["name"]?.jsonPrimitive?.contentOrNull } ?: emptyList()
            val logo = jsonOrNull(o["logo"])?.jsonObject
                ?.get("thumbnailUrl")?.jsonPrimitive?.contentOrNull
            val gameVersions = jsonOrNull(o["gameVersions"])?.jsonArray
                ?.mapNotNull { it.jsonPrimitive.contentOrNull } ?: emptyList()
            val loaders = jsonOrNull(o["latestFilesIndexes"])?.jsonArray
                ?.mapNotNull { it.jsonObject["modLoader"]?.jsonPrimitive?.contentOrNull }
                ?.distinct() ?: emptyList()
            val websiteUrl = jsonOrNull(o["links"])?.jsonObject
                ?.get("websiteUrl")?.jsonPrimitive?.contentOrNull
            ModHit(
                source = ModSource.CURSEFORGE,
                id = id,
                title = o["name"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null,
                description = o["summary"]?.jsonPrimitive?.contentOrNull ?: "",
                iconUrl = logo,
                author = authors.firstOrNull() ?: "",
                downloads = o["downloadCount"]?.jsonPrimitive?.longOrNull ?: 0,
                projectUrl = websiteUrl,
                gameVersions = gameVersions,
                loaders = loaders
            )
        }
        return list to total
    }

    fun getModFiles(apiKey: String?, modId: String): List<ModFileInfo> {
        if (apiKey.isNullOrBlank()) throw MissingCurseForgeKeyException()
        val text = Http.getText("$BASE/mods/$modId/files", mapOf("x-api-key" to apiKey))
        val obj = Http.json.parseToJsonElement(text).jsonObject
        val data = obj["data"]?.jsonArray ?: return emptyList()
        return data.mapNotNull { el ->
            val o = el.jsonObject
            val gameVersions = jsonOrNull(o["gameVersions"])?.jsonArray
                ?.mapNotNull { it.jsonPrimitive.contentOrNull } ?: emptyList()
            ModFileInfo(
                name = o["displayName"]?.jsonPrimitive?.contentOrNull
                    ?: o["fileName"]?.jsonPrimitive?.contentOrNull ?: "unknown",
                version = o["fileName"]?.jsonPrimitive?.contentOrNull ?: "",
                url = o["downloadUrl"]?.jsonPrimitive?.contentOrNull,
                size = o["fileSize"]?.jsonPrimitive?.longOrNull ?: 0,
                sha1 = null,
                gameVersions = gameVersions,
                loaders = emptyList(),
                releaseType = o["releaseType"]?.jsonPrimitive?.intOrNull
                    ?.let { releaseTypeName(it) } ?: "",
                date = o["fileDate"]?.jsonPrimitive?.contentOrNull ?: ""
            )
        }
    }

    private fun releaseTypeName(t: Int): String = when (t) {
        1 -> "Release"
        2 -> "Beta"
        3 -> "Alpha"
        else -> "未知"
    }

    private fun enc(s: String): String = URLEncoder.encode(s, "UTF-8")
}
