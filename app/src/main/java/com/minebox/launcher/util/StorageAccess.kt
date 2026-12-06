package com.minebox.launcher.util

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

/**
 * FCL 风格的游戏目录：/storage/emulated/0/mc-hello-qdq/.minecraft/
 *
 * Android 11+ 写入公共存储目录需要「所有文件访问权限」。
 */
object StorageAccess {
    const val ROOT_FOLDER = "mc-hello-qdq"
    const val MINECRAFT_FOLDER = ".minecraft"

    fun minecraftDir(): File =
        File(Environment.getExternalStorageDirectory(), "$ROOT_FOLDER/$MINECRAFT_FOLDER")

    fun hasAccess(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.WRITE_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
        }
    }

    fun allFilesIntent(context: Context): Intent =
        Intent(
            Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
            Uri.parse("package:${context.packageName}")
        )

    fun allFilesFallbackIntent(): Intent =
        Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)

    fun ensureDirs(): File {
        val root = minecraftDir()
        File(root, "versions").mkdirs()
        File(root, "libraries").mkdirs()
        File(root, "assets/indexes").mkdirs()
        File(root, "assets/objects").mkdirs()
        File(root, "installers").mkdirs()
        return root
    }

    fun permissionHint(): String =
        "需要访问 ${minecraftDir().absolutePath} 来存放版本、依赖和模组。请在系统设置中授予「所有文件访问权限」。"
}
