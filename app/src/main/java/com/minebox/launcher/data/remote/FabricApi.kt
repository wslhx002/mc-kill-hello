package com.minebox.launcher.data.remote

import com.minebox.launcher.data.model.VersionJson
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

data class FetchedLoaderProfile(val json: VersionJson, val raw: String)

object FabricApi {
    private const val BASE = "https://meta.fabricmc.net/v2"

    suspend fun loaders(gameVersion: String): List<String> {
        val raw = Http.getText("$BASE/versions/loader/$gameVersion")
        val array = Http.json.parseToJsonElement(raw).jsonArray
        val stable = array.filter {
            it.jsonObject["stable"]?.jsonPrimitive?.booleanOrNull == true
        }
        val source = if (stable.isNotEmpty()) stable else array.toList()
        return source.mapNotNull {
            it.jsonObject["loader"]?.jsonObject?.get("version")?.jsonPrimitive?.content
        }.distinct()
    }

    suspend fun profile(gameVersion: String, loaderVersion: String): FetchedLoaderProfile {
        val raw = Http.getText("$BASE/versions/loader/$gameVersion/$loaderVersion/profile/json")
        return FetchedLoaderProfile(Http.decode(raw), raw)
    }
}
