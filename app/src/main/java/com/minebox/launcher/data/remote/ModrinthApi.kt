package com.minebox.launcher.data.remote

import com.minebox.launcher.data.model.ModFileInfo
import com.minebox.launcher.data.model.ModHit
import com.minebox.launcher.data.model.ModSource
import kotlinx.serialization.json.add
import kotlinx.serialization.json.addJsonArray
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.net.URLEncoder

object ModrinthApi {
    private const val BASE = "https://api.modrinth.com/v2"
    private val headers = mapOf("User-Agent" to "MineBox/1.1 (launcher)")

    fun search(
        query: String,
        loader: String?,
        gameVersion: String?,
        offset: Int,
        limit: Int = 20
    ): Pair<List<ModHit>, Int> {
        val facetsJson = buildJsonArray {
            addJsonArray { add("project_type:mod") }
            if (loader != null) addJsonArray { add("categories:$loader") }
            if (gameVersion != null) addJsonArray { add("versions:$gameVersion") }
        }.toString()
        val url = buildString {
            append("$BASE/search?limit=$limit&offset=$offset")
            append("&facets=").append(enc(facetsJson))
            if (query.isNotBlank()) append("&query=").append(enc(query))
        }
        val text = Http.getText(url, headers)
        val obj = Http.json.parseToJsonElement(text).jsonObject
        val hits = obj["hits"]?.jsonArray ?: return emptyList<ModHit>() to 0
        val total = obj["total_hits"]?.jsonPrimitive?.intOrNull ?: hits.size
        val list = hits.mapNotNull { el ->
            val o = el.jsonObject
            val slug = o["slug"]?.jsonPrimitive?.contentOrNull ?: ""
            ModHit(
                source = ModSource.MODRINTH,
                id = o["project_id"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null,
                title = o["title"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null,
                description = o["description"]?.jsonPrimitive?.contentOrNull ?: "",
                iconUrl = jsonOrNull(o["icon_url"])?.jsonPrimitive?.contentOrNull,
                author = o["author"]?.jsonPrimitive?.contentOrNull ?: "",
                downloads = o["downloads"]?.jsonPrimitive?.longOrNull ?: 0,
                projectUrl = "https://modrinth.com/mod/$slug",
                gameVersions = jsonOrNull(o["game_versions"])?.jsonArray
                    ?.mapNotNull { it.jsonPrimitive.contentOrNull } ?: emptyList(),
                loaders = jsonOrNull(o["loaders"])?.jsonArray
                    ?.mapNotNull { it.jsonPrimitive.contentOrNull } ?: emptyList()
            )
        }
        return list to total
    }

    fun getProjectVersions(
        projectId: String,
        loader: String?,
        gameVersion: String?
    ): List<ModFileInfo> {
        val params = mutableListOf<String>()
        if (loader != null) params.add("loaders=" + enc("[\"$loader\"]"))
        if (gameVersion != null) params.add("game_versions=" + enc("[\"$gameVersion\"]"))
        val url = "$BASE/project/$projectId/version" +
            if (params.isNotEmpty()) "?" + params.joinToString("&") else ""
        val text = Http.getText(url, headers)
        val arr = Http.json.parseToJsonElement(text).jsonArray
        return arr.mapNotNull { el ->
            val o = el.jsonObject
            val files = jsonOrNull(o["files"])?.jsonArray ?: return@mapNotNull null
            val file = files.firstOrNull()?.jsonObject ?: return@mapNotNull null
            ModFileInfo(
                name = file["filename"]?.jsonPrimitive?.contentOrNull
                    ?: o["version_number"]?.jsonPrimitive?.contentOrNull ?: "unknown",
                version = o["version_number"]?.jsonPrimitive?.contentOrNull ?: "",
                url = file["url"]?.jsonPrimitive?.contentOrNull,
                size = file["size"]?.jsonPrimitive?.longOrNull ?: 0,
                sha1 = file["hashes"]?.jsonObject?.get("sha1")?.jsonPrimitive?.contentOrNull,
                gameVersions = jsonOrNull(o["game_versions"])?.jsonArray
                    ?.mapNotNull { it.jsonPrimitive.contentOrNull } ?: emptyList(),
                loaders = jsonOrNull(o["loaders"])?.jsonArray
                    ?.mapNotNull { it.jsonPrimitive.contentOrNull } ?: emptyList(),
                releaseType = o["version_type"]?.jsonPrimitive?.contentOrNull ?: "",
                date = o["date_published"]?.jsonPrimitive?.contentOrNull ?: ""
            )
        }
    }

    private fun enc(s: String): String = URLEncoder.encode(s, "UTF-8")
}
