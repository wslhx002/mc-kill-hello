package com.minebox.launcher.data.remote

import com.minebox.launcher.data.model.ModFileInfo
import com.minebox.launcher.data.model.ModHit
import com.minebox.launcher.data.model.ModSource
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import java.net.URLEncoder

object ModrinthApi {
    private const val BASE = "https://api.modrinth.com/v2"

    suspend fun search(
        query: String,
        loader: String?,
        gameVersion: String?,
        offset: Int,
        limit: Int = 20
    ): List<ModHit> {
        val facets = mutableListOf<JsonArray>()
        facets += JsonArray(listOf(JsonPrimitive("project_type:mod")))
        if (!loader.isNullOrBlank()) {
            facets += JsonArray(listOf(JsonPrimitive("categories:$loader")))
        }
        if (!gameVersion.isNullOrBlank()) {
            facets += JsonArray(listOf(JsonPrimitive("versions:$gameVersion")))
        }
        val url = buildString {
            append(BASE).append("/search?query=").append(encode(query))
            append("&limit=").append(limit)
            append("&offset=").append(offset)
            append("&index=relevance")
            if (facets.isNotEmpty()) {
                append("&facets=").append(encode(JsonArray(facets).toString()))
            }
        }
        val root = Http.json.parseToJsonElement(Http.getText(url)).jsonObject
        return root["hits"]?.jsonArray?.mapNotNull { element ->
            val hit = element.jsonObject
            val id = hit["project_id"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
            ModHit(
                id = id,
                slug = hit["slug"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                title = hit["title"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                description = hit["description"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                iconUrl = hit["icon_url"]?.jsonPrimitive?.contentOrNull,
                downloads = hit["downloads"]?.jsonPrimitive?.longOrNull ?: 0L,
                follows = hit["follows"]?.jsonPrimitive?.longOrNull ?: 0L,
                author = hit["author"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                categories = hit["categories"].jsonOrNull()?.jsonArray
                    ?.mapNotNull { it.jsonPrimitive.contentOrNull }.orEmpty(),
                source = ModSource.MODRINTH
            )
        }.orEmpty()
    }

    suspend fun files(
        projectId: String,
        loader: String?,
        gameVersion: String?
    ): List<ModFileInfo> {
        val url = buildString {
            append(BASE).append("/project/").append(encode(projectId)).append("/version?")
            if (!loader.isNullOrBlank()) {
                append("loaders=").append(encode("[\"$loader\"]")).append("&")
            }
            if (!gameVersion.isNullOrBlank()) {
                append("game_versions=").append(encode("[\"$gameVersion\"]"))
            }
        }.trimEnd('&', '?')
        val array = Http.json.parseToJsonElement(Http.getText(url)).jsonArray
        return array.mapNotNull { element ->
            val version = element.jsonObject
            val files = version["files"].jsonOrNull()?.jsonArray ?: return@mapNotNull null
            val primary = files.firstOrNull {
                it.jsonObject["primary"]?.jsonPrimitive?.booleanOrNull == true
            }?.jsonObject ?: files.firstOrNull()?.jsonObject ?: return@mapNotNull null
            ModFileInfo(
                id = version["id"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                name = version["name"]?.jsonPrimitive?.contentOrNull
                    ?: primary["filename"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                fileName = primary["filename"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                downloadUrl = primary["url"]?.jsonPrimitive?.contentOrNull.orEmpty(),
                gameVersions = version["game_versions"].jsonOrNull()?.jsonArray
                    ?.mapNotNull { it.jsonPrimitive.contentOrNull }.orEmpty(),
                loaders = version["loaders"].jsonOrNull()?.jsonArray
                    ?.mapNotNull { it.jsonPrimitive.contentOrNull }.orEmpty(),
                releaseType = version["version_type"]?.jsonPrimitive?.contentOrNull ?: "release",
                fileSize = primary["size"]?.jsonPrimitive?.longOrNull ?: 0L
            )
        }
    }

    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")

    private fun JsonElement?.jsonOrNull(): JsonElement? =
        if (this == null || this is JsonNull) null else this
}
