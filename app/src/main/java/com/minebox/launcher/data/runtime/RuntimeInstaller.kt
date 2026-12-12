package com.minebox.launcher.data.runtime

import android.content.Context
import android.os.Build
import com.minebox.launcher.data.download.DownloadManager
import com.minebox.launcher.data.store.SettingsStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.apache.commons.compress.compressors.xz.XZCompressorInputStream
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.nio.file.Files
import java.nio.file.Paths
import java.util.concurrent.TimeUnit

data class RuntimeBundle(val major: Int, val label: String, val url: String, val abi: String)

data class RuntimeStatus(
    val installed: Boolean = false,
    val javaVersion: String? = null,
    val javaPath: String? = null,
    val sizeBytes: Long = 0L,
    val abi: String = "",
    val supported: Boolean = true
)

/**
 * Downloads an Android-compatible OpenJDK (PojavLauncher JRE) into files/runtime so that
 * libpojavexec can dlopen its libjvm.so and create a JVM inside this process.
 */
class RuntimeInstaller(
    context: Context,
    private val downloadManager: DownloadManager,
    private val settingsStore: SettingsStore
) {
    private val appContext = context.applicationContext
    val runtimeDir: File = File(appContext.filesDir, "runtime")
    private val cacheDir: File = File(appContext.cacheDir, "jre")

    private companion object {
        /** GitHub release 在国内经常连不上，按顺序做多线路回退。 */
        val GITHUB_MIRRORS = listOf(
            "https://ghfast.top/",
            "https://gh-proxy.com/",
            "https://ghproxy.net/"
        )
        const val MIN_ARCHIVE_BYTES = 15L * 1024 * 1024

        const val JRE17_ARM64 =
            "https://github.com/PojavLauncherTeam/android-openjdk-build-multiarch/releases/download/jre17-ec28559/jre17-arm64-20210825-release.tar.xz"
        const val JRE17_X86_64 =
            "https://github.com/PojavLauncherTeam/android-openjdk-build-multiarch/releases/download/jre17-ec28559/jre17-x86_64-20210825-release.tar.xz"
        const val JRE17_ARM =
            "https://github.com/PojavLauncherTeam/android-openjdk-build-multiarch/releases/download/jre17-ec28559/jre17-arm-20210914-release.tar.xz"
        const val JRE17_X86 =
            "https://github.com/PojavLauncherTeam/android-openjdk-build-multiarch/releases/download/jre17-ec28559/jre17-x86-20220225-release.tar.xz"
        const val JRE8_ARM64 =
            "https://github.com/PojavLauncherTeam/android-openjdk-build-multiarch/releases/download/jre8-40df388/jre8-arm64-20220811-release.tar.xz"
    }

    fun abi(): String = Build.SUPPORTED_ABIS.firstOrNull() ?: "arm64-v8a"

    fun bundles(): List<RuntimeBundle> = when (abi()) {
        "arm64-v8a" -> listOf(
            RuntimeBundle(17, "Java 17 · arm64（1.17+ 推荐）", JRE17_ARM64, "arm64-v8a"),
            RuntimeBundle(8, "Java 8 · arm64（1.16 及以下）", JRE8_ARM64, "arm64-v8a"),
        )
        "x86_64" -> listOf(RuntimeBundle(17, "Java 17 · x86_64（模拟器）", JRE17_X86_64, "x86_64"))
        "armeabi-v7a" -> listOf(RuntimeBundle(17, "Java 17 · arm32", JRE17_ARM, "armeabi-v7a"))
        "x86" -> listOf(RuntimeBundle(17, "Java 17 · x86", JRE17_X86, "x86"))
        else -> emptyList()
    }

    fun javaExecutable(): File? {
        val java = File(runtimeDir, "bin/java")
        return if (java.exists() && java.canExecute()) java else null
    }

    fun status(): RuntimeStatus {
        val java = File(runtimeDir, "bin/java")
        if (!java.exists()) {
            return RuntimeStatus(installed = false, abi = abi(), supported = bundles().isNotEmpty())
        }
        return RuntimeStatus(
            installed = true,
            javaVersion = readReleaseVersion(),
            javaPath = java.absolutePath,
            sizeBytes = dirSize(runtimeDir),
            abi = abi()
        )
    }

    suspend fun install(bundle: RuntimeBundle, onProgress: (String) -> Unit): File =
        withContext(Dispatchers.IO) {
            cacheDir.mkdirs()
            val archive = File(cacheDir, "jre-${bundle.major}-${bundle.abi}.tar.xz")
            if (archive.exists() && archive.length() < MIN_ARCHIVE_BYTES) archive.delete()
            onProgress("下载 Java ${bundle.major} 运行时…")
            fetch(bundle.url, archive, "Java ${bundle.major} 运行时 (${bundle.abi})", onProgress)

            onProgress("解压运行时（约 160 MB，请稍候）…")
            runtimeDir.deleteRecursively()
            runtimeDir.mkdirs()
            try {
                extractTarXz(archive, runtimeDir, onProgress)
            } catch (e: Exception) {
                runtimeDir.deleteRecursively()
                throw IllegalStateException("解压失败: ${e.message}", e)
            }

            onProgress("设置可执行权限…")
            applyExecPermissions(runtimeDir)

            val java = File(runtimeDir, "bin/java")
            if (!java.exists()) {
                runtimeDir.deleteRecursively()
                error("解压后未找到 bin/java，安装失败")
            }
            java.setExecutable(true, false)
            archive.delete()
            onProgress("运行时安装完成")
            java
        }

    /** 依次尝试镜像与官方地址，任一成功即返回。 */
    private suspend fun fetch(
        url: String,
        target: File,
        label: String,
        onProgress: (String) -> Unit
    ): File {
        val mirrorFirst = settingsStore.settings.first().useBmclapi
        val mirrored = GITHUB_MIRRORS.map { it + url }
        val sources = if (mirrorFirst) mirrored + url else listOf(url) + mirrored
        var last: Exception? = null
        sources.forEachIndexed { index, src ->
            try {
                onProgress("下载 $label · 线路 ${index + 1}/${sources.size}")
                val file = downloadManager.download(src, target, null, displayName = label)
                val size = file.length()
                if (size >= MIN_ARCHIVE_BYTES) return file
                file.delete()
                last = IllegalStateException("线路 ${index + 1} 返回内容异常（$size 字节）")
            } catch (e: Exception) {
                last = e
            }
        }
        throw IllegalStateException(
            "下载失败（${sources.size} 条线路均不可用）: ${last?.message}",
            last
        )
    }

    fun delete() {
        runtimeDir.deleteRecursively()
    }

    suspend fun testRun(): String = withContext(Dispatchers.IO) {
        val java = javaExecutable() ?: return@withContext "未安装运行时"
        try {
            val p = ProcessBuilder(java.absolutePath, "-version").redirectErrorStream(true).start()
            val output = p.inputStream.bufferedReader().use { it.readText() }
            if (!p.waitFor(20, TimeUnit.SECONDS)) {
                p.destroyForcibly()
                return@withContext "执行超时"
            }
            "exit=${p.exitValue()}\n$output"
        } catch (e: Exception) {
            "执行失败: ${e.message}"
        }
    }

    private fun extractTarXz(archive: File, dest: File, onProgress: (String) -> Unit) {
        val destPath = dest.canonicalFile
        var count = 0
        FileInputStream(archive).use { fis ->
            BufferedInputStream(fis).use { bis ->
                XZCompressorInputStream(bis).use { xz ->
                    TarArchiveInputStream(xz).use { tar ->
                        while (true) {
                            val entry = tar.nextEntry ?: break
                            val name = entry.name.removePrefix("./").trimEnd('/')
                            if (name.isEmpty()) continue
                            val target = File(destPath, name).canonicalFile
                            if (!target.path.startsWith(destPath.path)) continue
                            when {
                                entry.isDirectory -> target.mkdirs()
                                entry.isSymbolicLink -> createSymlink(target, entry.linkName)
                                else -> {
                                    target.parentFile?.mkdirs()
                                    target.outputStream().use { out -> tar.copyTo(out) }
                                    if ((entry.mode and 0x40) != 0) target.setExecutable(true, false)
                                }
                            }
                            count++
                            if (count % 40 == 0) onProgress("解压中… 已处理 $count 个文件")
                        }
                    }
                }
            }
        }
        onProgress("解压完成，共 $count 个条目")
    }

    private fun createSymlink(link: File, targetName: String) {
        link.parentFile?.mkdirs()
        try {
            Files.deleteIfExists(link.toPath())
            Files.createSymbolicLink(link.toPath(), Paths.get(targetName))
        } catch (e: Exception) {
            val resolved = File(link.parentFile, targetName).canonicalFile
            if (resolved.exists() && resolved.isFile) resolved.copyTo(link, overwrite = true)
        }
    }

    private fun applyExecPermissions(root: File) {
        File(root, "bin").listFiles()?.forEach { it.setExecutable(true, false) }
        root.walkTopDown().forEach { f ->
            if (f.isFile && (f.name.endsWith(".so") || f.name == "jspawnhelper")) {
                f.setExecutable(true, false)
            }
        }
    }

    private fun readReleaseVersion(): String? {
        val release = File(runtimeDir, "release")
        if (!release.exists()) return null
        return try {
            release.readLines().firstOrNull { it.startsWith("JAVA_VERSION=") }
                ?.substringAfter("=")?.trim('"')
        } catch (e: Exception) {
            null
        }
    }

    private fun dirSize(dir: File): Long =
        dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
}
