package com.minebox.launcher.data.store

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class Settings(
    val username: String = "Steve",
    val memoryMb: Int = 2048,
    val jvmArgs: String = "-XX:+UseG1GC -XX:+UnlockExperimentalVMOptions",
    val useBmclapi: Boolean = true,
    val curseforgeApiKey: String = "",
    val selectedVersionId: String = "",
    val controlScale: Float = 1.0f,
    val controlAlpha: Float = 0.85f,
)

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "minebox_settings")

class SettingsStore(private val context: Context) {
    private object Keys {
        val username = stringPreferencesKey("username")
        val memoryMb = intPreferencesKey("memoryMb")
        val jvmArgs = stringPreferencesKey("jvmArgs")
        val useBmclapi = booleanPreferencesKey("useBmclapi")
        val curseforgeApiKey = stringPreferencesKey("curseforgeApiKey")
        val selectedVersionId = stringPreferencesKey("selectedVersionId")
        val controlScale = floatPreferencesKey("controlScale")
        val controlAlpha = floatPreferencesKey("controlAlpha")
    }

    val settings: Flow<Settings> = context.dataStore.data.map { p ->
        Settings(
            username = p[Keys.username] ?: "Steve",
            memoryMb = p[Keys.memoryMb] ?: 2048,
            jvmArgs = p[Keys.jvmArgs] ?: "-XX:+UseG1GC -XX:+UnlockExperimentalVMOptions",
            useBmclapi = p[Keys.useBmclapi] ?: true,
            curseforgeApiKey = p[Keys.curseforgeApiKey] ?: "",
            selectedVersionId = p[Keys.selectedVersionId] ?: "",
            controlScale = p[Keys.controlScale] ?: 1.0f,
            controlAlpha = p[Keys.controlAlpha] ?: 0.85f,
        )
    }

    suspend fun setUsername(v: String) = context.dataStore.edit { it[Keys.username] = v }
    suspend fun setMemoryMb(v: Int) = context.dataStore.edit { it[Keys.memoryMb] = v }
    suspend fun setJvmArgs(v: String) = context.dataStore.edit { it[Keys.jvmArgs] = v }
    suspend fun setUseBmclapi(v: Boolean) = context.dataStore.edit { it[Keys.useBmclapi] = v }
    suspend fun setCurseforgeApiKey(v: String) = context.dataStore.edit { it[Keys.curseforgeApiKey] = v }
    suspend fun setSelectedVersionId(v: String) = context.dataStore.edit { it[Keys.selectedVersionId] = v }
    suspend fun setControlScale(v: Float) = context.dataStore.edit { it[Keys.controlScale] = v }
    suspend fun setControlAlpha(v: Float) = context.dataStore.edit { it[Keys.controlAlpha] = v }
}
