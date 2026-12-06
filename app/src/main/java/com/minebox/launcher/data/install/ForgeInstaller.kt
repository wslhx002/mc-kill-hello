package com.minebox.launcher.data.install

import android.content.Context
import android.util.Log
import com.minebox.launcher.data.download.DownloadManager
import com.minebox.launcher.data.download.sha1
import com.minebox.launcher.data.model.InstallProfile
import com.minebox.launcher.data.model.LoaderType
import com.minebox.launcher.data.model.Processor
import com.minebox.launcher.data.model.VersionJson
import com.minebox.launcher.data.remote.BmclApi
import com.minebox.launcher.data.remote.ForgeApi
import com.minebox.launcher.data.remote.Http
import com.minebox.launcher.data.runtime.RuntimeInstaller
import com.minebox.launcher.util.MavenUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.zip.ZipFile

class JavaRuntimeMissingException : IOException(
    "缺少 Java 运行时，无法执行 Forge / NeoForge 安装处理器。请先在「设置 → 游戏运行时」中安装运行时。"
)

interface JavaRunner {
    suspend fun run(
        classpath: List<File>,
        mainClass: String,
        args: List<String>,
        workDir: File
    ): Int
}

class ProcessJavaRunner(private val java: File) : JavaRunner {
    override suspend fun run(
        classpath: List<File>,
        mainClass: String,
        args: List<String>,
        workDir: File
    ): Int = withContext(Dispatchers.IO) {
        val command = mutableListOf(
            java.absolutePath,
            "-cp",
            classpath.joinToString(File.pathSeparator) { it.absolutePath },
            mainClass
        )
        command += args
        Log.d("MineBoxForge", "Run: ${command.joinToString(" ")}")
        val process = ProcessBuilder(command)
            .directory(workDir)
            .redirectErrorStream(true)
            .start()
        process.inputStream.bufferedReader().useLines { lines ->
            lines.forEach { Log.d("MineBoxForge", it) }
        }
        process.waitFor()
    }
}

/**
 * 解析 Forge / NeoForge 安装器（install_profile.json + processors）。
 *
 * 说明：现代 Forge/NeoForge 必须运行安装器处理器，需要 Java 运行时。
 * 运行时由 [RuntimeInstaller] 管理（APK 内置的 Android OpenJDK）。
 * 注意：Android 7+ 可能禁止 exec 应用私有目录的二进制，若处理器执行被
 * SELinux 拒绝，请改用支持运行时桥接的安装方式。
 */
class ForgeInstaller(
    private val context: Context,
    private val downloads: DownloadManager,
    private val gameDir: File,
    private val runtime: RuntimeInstaller
) {
    private val versionsDir = File(gameDir, "versions")
    private val librariesDir = File(gameDir, "libraries")
    private val installersDir = File(gameDir, "installers")

    suspend fun install(
        api: BmclApi,
        gameVersion: String,
        loaderVersion: String,
        loader: LoaderType,
        onProgress: (String, Float) -> Unit
    ): File = withContext(Dispatchers.IO) {
        val installerUrl = when (loader) {
            LoaderType.FORGE -> ForgeApi.forgeInstallerUrl(loaderVersion)
            LoaderType.NEOFORGE -> ForgeApi.neoForgeInstallerUrl(loaderVersion)
            else -> throw IllegalArgumentException("不是 Forge 系加载器")
        }
        installersDir.mkdirs()
        val installerFile = File(installersDir, installerUrl.substringAfterLast('/'))
        onProgress("下载 ${loader.label} 安装器", 0.01f)
        if (!installerFile.exists() || installerFile.length() == 0L) {
            downloads.downloadDirect(installerUrl, installerFile)
        }

        ZipFile(installerFile).use { zip ->
            val profileEntry = zip.getEntry("install_profile.json")
                ?: throw IOException("安装器缺少 install_profile.json")
            val profileText = zip.getInputStream(profileEntry).readBytes().decodeToString()
            val profile = Http.decode<InstallProfile>(profileText)

            val versionText = readVersionJson(zip, profile)
            val versionJson = Http.decode<VersionJson>(versionText)
            val versionDir = File(versionsDir, versionJson.id.ifBlank { "forge-$loaderVersion" })
            versionDir.mkdirs()
            File(versionDir, "${versionJson.id}.json").writeText(versionText)

            onProgress("下载 ${loader.label} 依赖库", 0.10f)
            downloadLibraries(api, profile.libraries, 0.10f, 0.48f, onProgress)
            downloadLibraries(api, versionJson.libraries, 0.48f, 0.62f, onProgress)

            if (profile.install != null) {
                installLegacy(zip, profile, onProgress)
            } else {
                onProgress("准备安装处理器", 0.65f)
                runProcessors(zip, profile, versionJson, gameVersion, installerFile, onProgress)
            }
            onProgress("完成 ${loader.label} 安装", 0.99f)
            versionDir
        }
    }

    private fun readVersionJson(zip: ZipFile, profile: InstallProfile): String {
        val entryName = profile.json.trimStart('/').ifBlank { "version.json" }
        zip.getEntry(entryName)?.let { entry ->
            return zip.getInputStream(entry).readBytes().decodeToString()
        }
        profile.versionInfo?.let { return Http.encode(it) }
        throw IOException("安装器缺少 version.json")
    }

    private suspend fun downloadLibraries(
        api: BmclApi,
        libraries: List<com.minebox.launcher.data.model.Library>,
        start: Float,
        end: Float,
        onProgress: (String, Float) -> Unit
    ) {
        if (libraries.isEmpty()) return
        libraries.forEachIndexed { index, library ->
            val artifact = library.downloads?.artifact
            when {
                artifact != null && artifact.url.isNotBlank() && artifact.path.isNotBlank() -> {
                    val dest = File(librariesDir, artifact.path)
                    ensureFile(api.libraryUrl(artifact.url), dest, artifact.sha1, artifact.size)
                }
                !library.url.isNullOrBlank() && library.name.isNotBlank() -> {
                    val path = MavenUtils.path(library.name)
                    ensureFile(
                        library.url.trimEnd('/') + "/" + path,
                        File(librariesDir, path),
                        library.sha1,
                        library.size
                    )
                }
            }
            val progress = start + (end - start) * ((index + 1).toFloat() / libraries.size.toFloat())
            onProgress("下载依赖库 ${index + 1}/${libraries.size}", progress)
        }
    }

    private suspend fun ensureFile(url: String, dest: File, sha1: String?, size: Long) {
        dest.parentFile?.mkdirs()
        if (dest.exists() &&
            (size <= 0 || dest.length() == size) &&
            (sha1.isNullOrBlank() || sha1.equals(dest.sha1(), ignoreCase = true))
        ) {
            return
        }
        downloads.downloadDirect(url, dest, sha1?.takeIf { it.isNotBlank() }, size)
    }

    private suspend fun installLegacy(
        zip: ZipFile,
        profile: InstallProfile,
        onProgress: (String, Float) -> Unit
    ) {
        val install = profile.install ?: return
        onProgress("解压旧版 Forge", 0.8f)
        val entry = zip.getEntry(install.filePath)
            ?: throw IOException("安装器缺少 ${install.filePath}")
        val dest = File(librariesDir, install.filePath.removePrefix("maven/"))
        dest.parentFile?.mkdirs()
        zip.getInputStream(entry).use { input ->
            dest.outputStream().use { output -> input.copyTo(output) }
        }
    }

    private suspend fun runProcessors(
        zip: ZipFile,
        profile: InstallProfile,
        versionJson: VersionJson,
        gameVersion: String,
        installerFile: File,
        onProgress: (String, Float) -> Unit
    ) {
        val java = runtime.selectFor(runtime.guessJavaMajor(gameVersion))
            ?.home?.let { File(it, "bin/java") }?.takeIf { it.exists() }
            ?: throw JavaRuntimeMissingException()
        val runner = ProcessJavaRunner(java)
        val side = "client"
        val minecraftJar = File(versionsDir, "$gameVersion/$gameVersion.jar")
        if (!minecraftJar.exists()) {
            throw IOException("原版客户端 jar 缺失：${minecraftJar.absolutePath}")
        }
        val tempDir = File(versionsDir, "installer-tmp").apply { mkdirs() }

        val rawData = profile.data.mapValues { (_, values) ->
            values[side] ?: values["server"] ?: ""
        }
        val data = rawData.mapValues { (_, raw) ->
            resolveDataValue(raw, zip, tempDir)
        }

        val processors = profile.processors.filter { processor ->
            processor.sides.isEmpty() || processor.sides.contains(side)
        }
        processors.forEachIndexed { index, processor ->
            onProgress(
                "运行安装处理器 ${index + 1}/${processors.size}",
                index.toFloat() / processors.size.toFloat()
            )
            runProcessor(processor, runner, data, minecraftJar, gameVersion, side, installerFile)
        }
        tempDir.deleteRecursively()
        Log.d("MineBoxForge", "Processors done: ${versionJson.id}")
    }

    private suspend fun runProcessor(
        processor: Processor,
        runner: JavaRunner,
        data: Map<String, String>,
        minecraftJar: File,
        gameVersion: String,
        side: String,
        installerFile: File
    ) {
        val processorJar = MavenUtils.file(librariesDir, processor.jar)
        if (!processorJar.exists()) throw IOException("缺少处理器 ${processor.jar}")
        val classpath = (listOf(processor.jar) + processor.classpath)
            .map { MavenUtils.file(librariesDir, it) }
        val missing = classpath.filterNot { it.exists() }
        if (missing.isNotEmpty()) {
            throw IOException("缺少处理器依赖：${missing.take(3).joinToString { it.name }}")
        }
        val mainClass = JarManifest.mainClass(processorJar)
            ?: throw IOException("处理器缺少 Main-Class：${processorJar.name}")
        val args = processor.args.map {
            resolveArg(it, data, minecraftJar, side, installerFile, gameVersion)
        }
        val code = runner.run(classpath, mainClass, args, gameDir)
        if (code != 0) {
            throw IOException("处理器 ${processorJar.name} 退出码 $code")
        }
        processor.outputs.forEach { (output, hashPlaceholder) ->
            val outputPath = resolveArg(output, data, minecraftJar, side, installerFile, gameVersion)
            val expected = resolveArg(hashPlaceholder, data, minecraftJar, side, installerFile, gameVersion)
            val file = File(outputPath)
            if (!file.exists()) throw IOException("处理器输出缺失：${file.name}")
            if (expected.length == 40 && !expected.equals(file.sha1(), ignoreCase = true)) {
                throw IOException("处理器输出校验失败：${file.name}")
            }
        }
    }

    private fun resolveDataValue(raw: String, zip: ZipFile, tempDir: File): String {
        val value = raw.trim()
        return when {
            value.startsWith("[") && value.endsWith("]") ->
                MavenUtils.file(librariesDir, value.substring(1, value.length - 1)).absolutePath
            value.startsWith("'") && value.endsWith("'") ->
                value.substring(1, value.length - 1)
            value.startsWith("/") -> {
                val entryName = value.removePrefix("/")
                val entry = zip.getEntry(entryName)
                    ?: throw IOException("安装器缺少 $entryName")
                val out = File(tempDir, entryName.replace('/', '_'))
                zip.getInputStream(entry).use { input ->
                    out.outputStream().use { output -> input.copyTo(output) }
                }
                out.absolutePath
            }
            else -> value
        }
    }

    private fun resolveArg(
        arg: String,
        data: Map<String, String>,
        minecraftJar: File,
        side: String,
        installerFile: File,
        gameVersion: String
    ): String {
        val value = arg.trim()
        return when {
            value.startsWith("[") && value.endsWith("]") ->
                MavenUtils.file(librariesDir, value.substring(1, value.length - 1)).absolutePath
            value.startsWith("'") && value.endsWith("'") ->
                value.substring(1, value.length - 1)
            value.startsWith("{") && value.endsWith("}") -> {
                when (val key = value.substring(1, value.length - 1)) {
                    "MINECRAFT_JAR" -> minecraftJar.absolutePath
                    "INSTALLER" -> installerFile.absolutePath
                    "ROOT" -> gameDir.absolutePath
                    "SIDE" -> side
                    "MINECRAFT_VERSION" -> gameVersion
                    "LIBRARY_DIR" -> librariesDir.absolutePath
                    else -> data[key] ?: value
                }
            }
            else -> value
        }
    }
}

object JarManifest {
    fun mainClass(jar: File): String? = runCatching {
        ZipFile(jar).use { zip ->
            val entry = zip.getEntry("META-INF/MANIFEST.MF") ?: return null
            val text = zip.getInputStream(entry).readBytes().decodeToString()
            val match = Regex(
                "Main-Class:\\s*(.+(?:\\r?\\n .+)*)",
                RegexOption.IGNORE_CASE
            ).find(text) ?: return null
            match.groupValues[1].replace(Regex("\\r?\\n "), "").trim()
        }
    }.getOrNull()
}
