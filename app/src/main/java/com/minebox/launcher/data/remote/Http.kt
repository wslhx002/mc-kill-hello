package com.minebox.launcher.data.remote

import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/** Returns the element unless it is a JSON null (which would otherwise throw on typed access). */
fun jsonOrNull(el: JsonElement?): JsonElement? = el?.takeUnless { it is JsonNull }

object Http {
    val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    val json: Json by lazy {
        Json {
            ignoreUnknownKeys = true
            isLenient = true
            coerceInputValues = true
            explicitNulls = false
        }
    }

    fun newCall(url: String, headers: Map<String, String> = emptyMap()): okhttp3.Response {
        val builder = Request.Builder().url(url)
        headers.forEach { (k, v) -> builder.header(k, v) }
        return client.newCall(builder.build()).execute()
    }

    fun getText(url: String, headers: Map<String, String> = emptyMap()): String {
        newCall(url, headers).use { resp ->
            if (!resp.isSuccessful) error("HTTP ${resp.code} for $url")
            return resp.body?.string().orEmpty()
        }
    }

    inline fun <reified T> decode(text: String): T = json.decodeFromString(text)
    inline fun <reified T> encode(value: T): String = json.encodeToString(value)
}
