package com.minebox.launcher.data.util

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.core.content.ContextCompat
import java.io.File

object StorageAccess {
    private const val ROOT_DIR = "mc-hello-qdq"
    private const val MC_DIR = ".minecraft"

    fun rootDir(): File = File(Environment.getExternalStorageDirectory(), ROOT_DIR)
    fun minecraftDir(): File = File(rootDir(), MC_DIR)

    fun hasAccess(context: Context): Boolean {
        val writeGranted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.WRITE_EXTERNAL_STORAGE
        ) == PackageManager.PERMISSION_GRANTED
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            // targetSdk 28 + requestLegacyExternalStorage=true: WRITE grants full legacy access.
            Environment.isExternalStorageManager() || writeGranted
        } else {
            writeGranted
        }
    }

    fun allFilesIntent(context: Context): Intent? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        return try {
            Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION).apply {
                data = Uri.parse("package:${context.packageName}")
            }
        } catch (e: Exception) {
            Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)
        }
    }

    fun ensureDirs() {
        listOf(
            minecraftDir(),
            File(minecraftDir(), "versions"),
            File(minecraftDir(), "libraries"),
            File(minecraftDir(), "assets"),
            File(minecraftDir(), "assets/objects"),
            File(minecraftDir(), "assets/indexes"),
            File(minecraftDir(), "logs"),
        ).forEach { it.mkdirs() }
    }

    fun permissionHint(): String {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            "需要授予「所有文件访问权限」，以便在 /storage/emulated/0/mc-hello-qdq/.minecraft 读写游戏文件"
        } else {
            "需要授予存储权限以读写游戏文件"
        }
    }
}
