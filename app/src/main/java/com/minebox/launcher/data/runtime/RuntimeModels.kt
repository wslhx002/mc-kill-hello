package com.minebox.launcher.data.runtime

import java.io.File

/** A runtime bundled inside the APK (under assets/runtime/<id>/). */
data class BundledRuntime(
    val id: String,
    val javaMajor: Int,
    val label: String,
    val assetDir: String
)

/** Installation status of a runtime on disk. */
data class InstalledRuntime(
    val id: String,
    val javaMajor: Int,
    val label: String,
    val home: File,
    val version: String,
    val installed: Boolean
)

data class RuntimeUiState(
    val items: List<InstalledRuntime> = emptyList(),
    val installing: Boolean = false,
    val installingId: String = "",
    val stage: String = "",
    val progress: Float = 0f,
    val error: String? = null
)
