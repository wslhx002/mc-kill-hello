package com.minebox.launcher.data.install

import com.minebox.launcher.data.download.DownloadManager
import com.minebox.launcher.data.download.sha1
import com.minebox.launcher.data.model.InstallProfile
import com.minebox.launcher.data.model.Library
import com.minebox.launcher.data.model.VersionJson
import com.minebox.launcher.data.remote.BmclApi
import com.minebox.launcher.data.remote.Http
import com.minebox.launcher.data.util.MavenUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.jar.JarFile
import java.util.zip.ZipFile

class JavaRuntimeMissingException : Exception(
    "未找到 Java 运行时。请将 JRE 放到应用 files/runtime/ 目录（需包含 bin/java）后重试。"
)

interface JavaRunner {
    fun exec(args: List<String>, workingDir: File? = null): Int
}

class ProcessJavaRunner(
    private val java: File,
    private val onLog: (String) -> Unit = {}
) : JavaRunner {
    override fun exec(args: List<String>, workingDir: File?): Int {
        if (!java.exists()) throw JavaRuntimeMissingException()
        val pb = ProcessBuilder(listOf(java.absolutePath) + args)
            .redirectErrorStream(true)
        workingDir?.let { pb.directory(it) }
        val p = pb.start()
        p.inputStream.bufferedReader().forEachLine { onLog(it) }
        return p.waitFor()
    }
}

object JarManifest {
    fun mainClass(jar: File): String? = try {
        JarFile(jar).use { it.manifest?.mainAttributes?.getValue("Main-Class") }
    } catch (e: Exception) {
        null
    }
}

private data class ProcessorContext(
    val gameDir: File,
    val librariesDir: File,
    val versionsDir: File,
    val minecraftJar: File,
    val installerJar: File,
    val gameVersion: String,
    val side: String = "client"
)

class ForgeInstaller(
    private val downloadManager: DownloadManager,
    private val runtimeDir: File,
    private val gameDir: File,
    private val librariesDir: File,
    private val versionsDir: File,
    private val findJava: () -> File?,
    private val useBmclapi: Boolean = true,
    private val onLog: (String) -> Unit = {}
) {
    private val workDir = File(runtimeDir.parentFile, "forge-install").apply { mkdirs() }
    private val dataDir = File(workDir, "data").apply { mkdirs() }

    suspend fun install(
        installerJar: File,
        gameVersion: String,
        loaderVersion: String,
        isNeoForge: Boolean
    ): String = withContext(Dispatchers.IO) {
        installerJarRef = installerJar
        onLog("解析安装器 ${installerJar.name}")
        val profile = ZipFile(installerJar).use { zip ->
            val text = zip.readTextEntry("install_profile.json")
                ?: error("安装器缺少 install_profile.json")
            Http.decode<InstallProfile>(text)
        }

        // Extract embedded version.json
        val versionJsonText: String = ZipFile(installerJar).use { zip ->
            (profile.json?.let { zip.readTextEntry(it.removePrefix("/")) }
                ?: zip.readTextEntry("version.json"))
                ?: error("安装器缺少 version.json")
        }
        val versionJson = Http.decode<VersionJson>(versionJsonText)
        val versionId = versionJson.id

        // 1. Download installer-tool libraries (profile.libraries)
        onLog("下载安装工具依赖 (${profile.libraries.size})")
        profile.libraries.forEach { downloadLibrary(it) }

        // 2. Download version libraries
        onLog("下载版本库 (${versionJson.libraries.size})")
        versionJson.libraries.forEach { downloadLibrary(it) }

        // 3. Legacy path: extract install.filePath into libraries
        val legacy = profile.install
        if (legacy != null && legacy.filePath != null) {
            val target = legacy.path?.let { File(librariesDir, MavenUtils.path(it)) }
                ?: error("legacy install 缺少 path")
            target.parentFile?.mkdirs()
            ZipFile(installerJar).use { zip ->
                val entry = zip.getEntry(legacy.filePath.removePrefix("/"))
                    ?: error("安装器缺少文件 ${legacy.filePath}")
                zip.getInputStream(entry).use { input ->
                    target.outputStream().use { input.copyTo(it) }
                }
            }
            onLog("已提取 legacy 文件 ${target.name}")
        }

        // 4. Run processors (modern installers)
        if (profile.processors.isNotEmpty()) {
            val java = findJava() ?: throw JavaRuntimeMissingException()
            val runner = ProcessJavaRunner(java, onLog)
            val ctx = ProcessorContext(
                gameDir = gameDir,
                librariesDir = librariesDir,
                versionsDir = versionsDir,
                minecraftJar = File(versionsDir, "$gameVersion/$gameVersion.jar"),
                installerJar = installerJar,
                gameVersion = gameVersion
            )
            val resolvedData = profile.data.mapValues { (_, v) -> resolveData(v, ctx, "client") }
                .filterValues { it != null }
                .mapValues { it.value!! }

            for (proc in profile.processors) {
                if (!proc.sides.isNullOrEmpty() && "client" !in proc.sides) continue
                onLog("运行 processor: ${proc.jar}")
                val jarPath = resolveLibraryPath(proc.jar)
                val mainClass = JarManifest.mainClass(jarPath)
                    ?: error("无法读取 ${proc.jar} 的 Main-Class")
                val classpath = buildList {
                    add(jarPath.absolutePath)
                    proc.classpath.forEach { add(resolveLibraryPath(it).absolutePath) }
                }.joinToString(File.pathSeparator)

                val args = proc.args.map { resolveArg(it, resolvedData, ctx) }
                val cmd = listOf("-cp", classpath, mainClass) + args
                val code = runner.exec(cmd, workingDir = workDir)
                if (code != 0) error("processor 失败 (exit=$code): ${proc.jar}")

                // verify outputs
                proc.outputs.forEach { (outArg, expected) ->
                    val target = resolveArg(outArg, resolvedData, ctx)
                    val expectedSha = resolveArg(expected, resolvedData, ctx)
                    val f = File(target)
                    if (!f.exists()) error("processor 输出缺失: ${f.name}")
                    if (expectedSha.isNotBlank() && expectedSha.all { it.isLetterOrDigit() }) {
                        val actual = f.sha1()
                        if (!actual.equals(expectedSha, ignoreCase = true)) {
                            error("processor 输出校验失败: ${f.name}")
                        }
                    }
                }
            }
        }

        // 5. Write version json
        val versionDir = File(versionsDir, versionId).apply { mkdirs() }
        File(versionDir, "$versionId.json").writeText(versionJsonText)
        onLog("安装完成: $versionId")
        versionId
    }

    private fun resolveData(el: kotlinx.serialization.json.JsonElement, ctx: ProcessorContext, side: String): String? {
        val primitive = when (el) {
            is kotlinx.serialization.json.JsonObject ->
                (el[side] ?: el["server"]) as? kotlinx.serialization.json.JsonPrimitive
            is kotlinx.serialization.json.JsonPrimitive -> el
            else -> null
        } ?: return null
        return resolveToken(primitive.content, ctx)
    }

    private fun resolveToken(token: String, ctx: ProcessorContext): String? {
        return when {
            token.startsWith("/") -> extractResource(token).absolutePath
            token.startsWith("[") && token.endsWith("]") ->
                resolveLibraryPath(token.removeSurrounding("[", "]")).absolutePath
            token.startsWith("'") && token.endsWith("'") -> token.removeSurrounding("'")
            else -> token
        }
    }

    private fun resolveArg(arg: String, data: Map<String, String>, ctx: ProcessorContext): String {
        return when {
            arg.startsWith("[") && arg.endsWith("]") ->
                resolveLibraryPath(arg.removeSurrounding("[", "]")).absolutePath
            arg.startsWith("'") && arg.endsWith("'") -> arg.removeSurrounding("'")
            arg.startsWith("/") -> extractResource(arg).absolutePath
            else -> {
                var s = arg
                s = s.replace("{ROOT}", ctx.gameDir.absolutePath)
                    .replace("{LIBRARY_DIR}", ctx.librariesDir.absolutePath)
                    .replace("{MINECRAFT_VERSION}", ctx.gameVersion)
                    .replace("{SIDE}", ctx.side)
                    .replace("{INSTALLER}", ctx.installerJar.absolutePath)
                    .replace("{MINECRAFT_JAR}", ctx.minecraftJar.absolutePath)
                data.forEach { (k, v) -> s = s.replace("{$k}", v) }
                s
            }
        }
    }

    private fun extractResource(path: String): File {
        val clean = path.removePrefix("/")
        val out = File(dataDir, clean)
        if (out.exists()) return out
        out.parentFile?.mkdirs()
        // Re-open installer jar — find it from last used installer via ctx? We keep ref.
        // Simpler: search workDir for installer; but we don't store it. Re-open by scanning dataDir parent.
        // To avoid complexity, re-scan: the caller passes installerJar; store it in a field set at install().
        installerJarRef?.let { jar ->
            ZipFile(jar).use { zip ->
                val entry = zip.getEntry(clean) ?: return out
                zip.getInputStream(entry).use { input ->
                    out.outputStream().use { input.copyTo(it) }
                }
            }
        }
        return out
    }

    private var installerJarRef: File? = null

    private fun resolveLibraryPath(coord: String): File =
        File(librariesDir, MavenUtils.path(coord))

    private suspend fun downloadLibrary(lib: Library) {
        val artifact = lib.downloads?.artifact
        val target = File(librariesDir, MavenUtils.path(lib.name))
        val url = when {
            artifact?.url?.isNotBlank() == true ->
                if (useBmclapi) BmclApi.rewriteLibraryUrl(artifact.url) else artifact.url
            lib.url != null -> lib.url!! + MavenUtils.path(lib.name)
            else -> "${BmclApi.MAVEN}/${MavenUtils.path(lib.name)}"
        }
        downloadManager.download(
            url, target,
            artifact?.sha1?.takeIf { it.isNotBlank() },
            displayName = lib.name.substringAfterLast(':')
        )
    }

    private fun ZipFile.readTextEntry(name: String): String? {
        val entry = getEntry(name) ?: return null
        return getInputStream(entry).bufferedReader().use { it.readText() }
    }
}
