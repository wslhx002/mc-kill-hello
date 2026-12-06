package com.minebox.launcher.data.store

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "minebox_settings")

data class AppSettings(
    val username: String = "Steve",
    val memoryMb: Int = 2048,
    val jvmArgs: String = "",
    val useBmclapi: Boolean = true,
    val curseforgeApiKey: String = "",
    val selectedVersionId: String = "",
    val controlScale: Float = 1f,
    val controlAlpha: Float = 0.9f
)

class SettingsStore(private val context: Context) {

    private object Keys {
        val username = stringPreferencesKey("username")
        val memoryMb = intPreferencesKey("memory_mb")
        val jvmArgs = stringPreferencesKey("jvm_args")
        val useBmclapi = booleanPreferencesKey("use_bmclapi")
        val curseforgeKey = stringPreferencesKey("curseforge_key")
        val selectedVersion = stringPreferencesKey("selected_version")
        val controlScale = floatPreferencesKey("control_scale")
        val controlAlpha = floatPreferencesKey("control_alpha")
    }

    val settings: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        AppSettings(
            username = prefs[Keys.username] ?: "Steve",
            memoryMb = prefs[Keys.memoryMb] ?: 2048,
            jvmArgs = prefs[Keys.jvmArgs] ?: "",
            useBmclapi = prefs[Keys.useBmclapi] ?: true,
            curseforgeApiKey = prefs[Keys.curseforgeKey] ?: "",
            selectedVersionId = prefs[Keys.selectedVersion] ?: "",
            controlScale = prefs[Keys.controlScale] ?: 1f,
            controlAlpha = prefs[Keys.controlAlpha] ?: 0.9f
        )
    }

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        context.dataStore.edit { prefs ->
            val old = AppSettings(
                username = prefs[Keys.username] ?: "Steve",
                memoryMb = prefs[Keys.memoryMb] ?: 2048,
                jvmArgs = prefs[Keys.jvmArgs] ?: "",
                useBmclapi = prefs[Keys.useBmclapi] ?: true,
                curseforgeApiKey = prefs[Keys.curseforgeKey] ?: "",
                selectedVersionId = prefs[Keys.selectedVersion] ?: "",
                controlScale = prefs[Keys.controlScale] ?: 1f,
                controlAlpha = prefs[Keys.controlAlpha] ?: 0.9f
            )
            val new = transform(old)
            prefs[Keys.username] = new.username
            prefs[Keys.memoryMb] = new.memoryMb
            prefs[Keys.jvmArgs] = new.jvmArgs
            prefs[Keys.useBmclapi] = new.useBmclapi
            prefs[Keys.curseforgeKey] = new.curseforgeApiKey
            prefs[Keys.selectedVersion] = new.selectedVersionId
            prefs[Keys.controlScale] = new.controlScale
            prefs[Keys.controlAlpha] = new.controlAlpha
        }
    }
}
