package com.minebox.launcher.data.remote

import com.minebox.launcher.data.model.VersionJson
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

object FabricApi {
    const val BASE = "https://meta.fabricmc.net/v2"
    fun loadersUrl(game: String) = "$BASE/versions/loader/$game"
    fun profileUrl(game: String, loader: String) = "$BASE/versions/loader/$game/$loader/profile/json"

    fun getLoaderVersions(gameVersion: String): List<String> {
        val text = Http.getText(loadersUrl(gameVersion))
        val arr = Http.json.parseToJsonElement(text).jsonArray
        val loaders = arr.mapNotNull { el ->
            val loader = el.jsonObject["loader"]?.jsonObject ?: return@mapNotNull null
            val stable = loader["stable"]?.jsonPrimitive?.booleanOrNull ?: true
            val version = loader["version"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
            version to stable
        }
        val stable = loaders.filter { it.second }.map { it.first }
        return stable.ifEmpty { loaders.map { it.first } }
    }

    fun getProfile(gameVersion: String, loaderVersion: String): VersionJson =
        Http.decode(Http.getText(profileUrl(gameVersion, loaderVersion)))
}
