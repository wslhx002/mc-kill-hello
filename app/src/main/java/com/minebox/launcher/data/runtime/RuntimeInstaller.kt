package com.minebox.launcher.data.runtime

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.apache.commons.compress.archivers.tar.TarArchiveInputStream
import org.tukaani.xz.XZInputStream
import java.io.File
import java.io.IOException

/**
 * Manages the Android OpenJDK runtimes bundled inside the APK.
 *
 * Runtimes live under `filesDir/runtime/<id>/`. They are OpenJDK Android builds
 * (GPLv2 + Classpath exception) and do not trigger any copyleft obligation on
 * the rest of the app.
 */
class RuntimeInstaller(private val context: Context) {

    val runtimeRoot: File get() = File(context.filesDir, "runtime")

    val nativeLibDir: String get() = context.applicationInfo.nativeLibraryDir

    /** Runtimes shipped in this APK (arm64-v8a). Add more by dropping assets + a line here. */
    val bundled: List<BundledRuntime> = listOf(
        BundledRuntime("jre-21", 21, "Java 21", "runtime/jre-21")
    )

    fun bundledIds(): List<String> = bundled.map { it.id }

    fun bundledDef(id: String): BundledRuntime? = bundled.firstOrNull { it.id == id }

    fun list(): List<InstalledRuntime> = bundled.map { def ->
        val home = File(runtimeRoot, def.id)
        InstalledRuntime(
            id = def.id,
            javaMajor = def.javaMajor,
            label = def.label,
            home = home,
            version = installedVersion(def.id).orEmpty(),
            installed = isInstalled(def.id)
        )
    }

    fun installedVersion(id: String): String? {
        val f = File(runtimeRoot, "$id/.minebox-rt-version")
        return if (f.exists()) f.readText().trim().takeIf { it.isNotEmpty() } else null
    }

    fun isInstalled(id: String): Boolean {
        if (installedVersion(id) == null) return false
        val home = File(runtimeRoot, id)
        if (!File(home, "bin/java").exists()) return false
        return File(home, "lib/libjli.so").exists() ||
            File(home, "lib/aarch64/jli/libjli.so").exists()
    }

    /** Pick an installed runtime suitable for the requested Java major version. */
    fun selectFor(javaMajor: Int?): InstalledRuntime? {
        val available = list().filter { it.installed }
        if (available.isEmpty()) return null
        val want = javaMajor ?: 21
        return available.firstOrNull { it.javaMajor == want }
            ?: available.maxByOrNull { it.javaMajor }
    }

    /** Best-guess Java major for a Minecraft version when the json omits it. */
    fun guessJavaMajor(gameVersion: String): Int {
        val parts = gameVersion.split(".").mapNotNull { it.toIntOrNull() }
        val minor = parts.getOrNull(1) ?: 0
        val patch = parts.getOrNull(2) ?: 0
        return when {
            minor >= 21 || (minor == 20 && patch >= 5) -> 21   // 1.20.5+
            minor >= 17 -> 17                                   // 1.17 - 1.20.4
            else -> 8                                           // 1.16 and below
        }
    }

    suspend fun install(id: String, onProgress: (String, Float) -> Unit) =
        withContext(Dispatchers.IO) {
            val def = bundledDef(id) ?: throw IOException("未内置运行时 $id")
            onProgress("准备安装 ${def.label}", 0.02f)
            val dest = File(runtimeRoot, id)
            if (dest.exists()) dest.deleteRecursively()
            dest.mkdirs()

            val totalEntries = 320f
            var done = 0

            // 1) architecture-independent core (modules, security, ...)
            onProgress("解压运行时核心", 0.05f)
            done += extractTarXz("${def.assetDir}/universal.tar.xz", dest) { p ->
                onProgress("解压运行时核心", 0.05f + 0.6f * p)
            }
            // 2) arm64 binaries + native libs (libjli.so, libjvm.so, ...)
            onProgress("解压原生库", 0.66f)
            extractTarXz("${def.assetDir}/bin-arm64.tar.xz", dest) { p ->
                onProgress("解压原生库", 0.66f + 0.3f * p)
            }
            // 3) marker
            val version = runCatching {
                context.assets.open("${def.assetDir}/version").bufferedReader().use { it.readText() }
            }.getOrDefault("").trim()
            File(dest, ".minebox-rt-version").writeText(version.ifBlank { "installed" })

            // 4) sanity check
            if (!File(dest, "bin/java").exists() ||
                (!File(dest, "lib/libjli.so").exists() &&
                    !File(dest, "lib/aarch64/jli/libjli.so").exists())) {
                throw IOException("运行时解压不完整：缺少 bin/java 或 libjli.so")
            }
            onProgress("安装完成", 1f)
            Log.d(TAG, "installed runtime $id -> ${dest.absolutePath} ($done entries)")
        }

    suspend fun uninstall(id: String) = withContext(Dispatchers.IO) {
        File(runtimeRoot, id).deleteRecursively()
    }

    private fun extractTarXz(
        assetPath: String,
        dest: File,
        onProgress: (Float) -> Unit
    ): Int = try {
        var count = 0
        context.assets.open(assetPath).use { input ->
            TarArchiveInputStream(XZInputStream(input)).use { tar ->
                while (true) {
                    val entry = tar.nextEntry ?: break
                    val name = entry.name.trimStart('/').removePrefix("./")
                    if (name.isEmpty()) continue
                    val out = File(dest, name)
                    if (!entry.isDirectory) {
                        out.parentFile?.mkdirs()
                        out.outputStream().use { tar.copyTo(it) }
                    } else {
                        out.mkdirs()
                    }
                    count++
                    if (count % 16 == 0) onProgress((count % 320) / 320f)
                }
            }
        }
        onProgress(1f)
        count
    } catch (t: Throwable) {
        throw IOException("解压 $assetPath 失败: ${t.message}", t)
    }

    companion object {
        private const val TAG = "MineBoxRuntime"
    }
}
