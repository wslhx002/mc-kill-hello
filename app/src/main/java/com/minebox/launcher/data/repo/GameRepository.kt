package com.minebox.launcher.data.repo

import android.content.Context
import com.minebox.launcher.data.download.DownloadManager
import com.minebox.launcher.data.download.sha1
import com.minebox.launcher.data.install.ForgeInstaller
import com.minebox.launcher.data.install.JavaRuntimeMissingException
import com.minebox.launcher.data.model.AssetIndex
import com.minebox.launcher.data.model.AssetIndexJson
import com.minebox.launcher.data.model.InstallMeta
import com.minebox.launcher.data.model.InstalledVersion
import com.minebox.launcher.data.model.LaunchPlan
import com.minebox.launcher.data.model.Library
import com.minebox.launcher.data.model.LoaderType
import com.minebox.launcher.data.model.ModFileInfo
import com.minebox.launcher.data.model.Rule
import com.minebox.launcher.data.model.VersionJson
import com.minebox.launcher.data.remote.BmclApi
import com.minebox.launcher.data.remote.FabricApi
import com.minebox.launcher.data.remote.ForgeApi
import com.minebox.launcher.data.remote.Http
import com.minebox.launcher.data.runtime.RuntimeInstaller
import com.minebox.launcher.data.store.Settings
import com.minebox.launcher.data.store.SettingsStore
import com.minebox.launcher.data.util.MavenUtils
import com.minebox.launcher.data.util.Rules
import com.minebox.launcher.data.util.StorageAccess
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.decodeFromJsonElement
import java.io.File
import java.util.UUID
import java.util.zip.ZipFile

data class PreflightItem(val label: String, val ok: Boolean, val detail: String)

class GameRepository(
    private val context: Context,
    private val settingsStore: SettingsStore,
    private val downloadManager: DownloadManager,
    private val runtimeInstaller: RuntimeInstaller
) {
    val gameDir: File get() = StorageAccess.minecraftDir()
    val versionsDir: File get() = File(gameDir, "versions")
    val librariesDir: File get() = File(gameDir, "libraries")
    val assetsDir: File get() = File(gameDir, "assets")
    val nativesDir: File get() = File(gameDir, "natives")
    val runtimeDir: File get() = runtimeInstaller.runtimeDir
    val launchLogFile: File get() = File(gameDir, "logs/minebox-launch.log")

    fun findJavaExecutable(): File? = runtimeInstaller.javaExecutable()

    fun minecraftPathHint(): String = gameDir.absolutePath

    fun installedVersions(): List<InstalledVersion> {
        if (!versionsDir.exists()) return emptyList()
        return versionsDir.listFiles { f -> f.isDirectory && File(f, "${f.name}.json").exists() }
            ?.mapNotNull { readInstalled(it) }
            .orEmpty()
            .sortedByDescending { it.installedAt }
    }

    private fun readInstalled(dir: File): InstalledVersion? {
        val id = dir.name
        val jsonFile = File(dir, "$id.json")
        if (!jsonFile.exists()) return null
        val metaFile = File(dir, "minebox.json")
        val meta = if (metaFile.exists()) {
            try {
                Http.decode<InstallMeta>(metaFile.readText())
            } catch (e: Exception) {
                null
            }
        } else null
        var mainClass: String? = null
        var gameVersion = id
        try {
            val vj = Http.decode<VersionJson>(jsonFile.readText())
            mainClass = vj.mainClass
            vj.inheritsFrom?.let { gameVersion = it }
        } catch (_: Exception) {
        }
        return InstalledVersion(
            id = id,
            loader = meta?.loader ?: LoaderType.fromId(id),
            gameVersion = meta?.gameVersion?.ifBlank { gameVersion } ?: gameVersion,
            loaderVersion = meta?.loaderVersion ?: "",
            dir = dir,
            mainClass = mainClass,
            installedAt = meta?.installedAt ?: jsonFile.lastModified()
        )
    }

    suspend fun install(
        gameVersion: String,
        loader: LoaderType,
        loaderVersion: String?,
        onProgress: (String) -> Unit
    ): String = withContext(Dispatchers.IO) {
        StorageAccess.ensureDirs()
        val settings = settingsStore.settings.first()
        onProgress("安装原版 $gameVersion")
        ensureVanilla(gameVersion, settings, onProgress)
        val id = when (loader) {
            LoaderType.VANILLA -> gameVersion
            LoaderType.FABRIC -> installFabric(gameVersion, loaderVersion!!, settings, onProgress)
            LoaderType.FORGE -> installForge(gameVersion, loaderVersion!!, neoForge = false, onProgress)
            LoaderType.NEOFORGE -> installForge(gameVersion, loaderVersion!!, neoForge = true, onProgress)
        }
        writeMeta(id, loader, gameVersion, loaderVersion ?: "")
        onProgress("完成: $id")
        id
    }

    private suspend fun ensureVanilla(
        gameVersion: String,
        settings: Settings,
        onProgress: (String) -> Unit
    ) {
        val vj = BmclApi.getVersionJson(gameVersion)
        val vDir = File(versionsDir, gameVersion).apply { mkdirs() }
        val jsonFile = File(vDir, "$gameVersion.json")
        if (!jsonFile.exists()) jsonFile.writeText(Http.encode(vj))

        val client = vj.downloads["client"]
        if (client != null) {
            val url = if (settings.useBmclapi) BmclApi.clientUrl(gameVersion) else client.url
            onProgress("下载客户端 ($gameVersion)")
            downloadManager.download(
                url, File(vDir, "$gameVersion.jar"),
                client.sha1.takeIf { it.isNotBlank() }
            )
        }
        onProgress("下载依赖库")
        installLibraries(vj, settings)
        vj.assetIndex?.let {
            onProgress("下载资源文件")
            installAssets(it)
        }
    }

    private suspend fun installLibraries(vj: VersionJson, settings: Settings) {
        nativesDir.mkdirs()
        vj.libraries.filter { Rules.applies(it.rules) }.forEach { lib ->
            val artifact = lib.downloads?.artifact
            if (artifact != null && artifact.url.isNotBlank()) {
                val target = File(librariesDir, artifact.path.ifEmpty { MavenUtils.path(lib.name) })
                val url = if (settings.useBmclapi) BmclApi.rewriteLibraryUrl(artifact.url) else artifact.url
                downloadManager.download(url, target, artifact.sha1.takeIf { it.isNotBlank() })
            } else {
                val base = lib.url ?: "${BmclApi.MAVEN}/"
                val target = File(librariesDir, MavenUtils.path(lib.name))
                downloadManager.download(base + MavenUtils.path(lib.name), target, null)
            }
            val natives = lib.natives
            if (natives != null) {
                val classifier = natives["linux"]
                val natArtifact = lib.downloads?.classifiers?.get(classifier)
                if (natArtifact != null) {
                    val target = File(librariesDir, natArtifact.path)
                    val url = if (settings.useBmclapi) BmclApi.rewriteLibraryUrl(natArtifact.url) else natArtifact.url
                    downloadManager.download(url, target, natArtifact.sha1.takeIf { it.isNotBlank() })
                    extractNatives(target, nativesDir, lib.extract?.exclude)
                }
            }
        }
    }

    private fun extractNatives(jar: File, outDir: File, excludes: List<String>?) {
        outDir.mkdirs()
        ZipFile(jar).use { zip ->
            zip.entries().asSequence().forEach { entry ->
                if (entry.isDirectory) return@forEach
                val name = entry.name
                if (!name.endsWith(".so")) return@forEach
                if (excludes != null && excludes.any { name.startsWith(it) }) return@forEach
                val f = File(outDir, name.substringAfterLast('/'))
                zip.getInputStream(entry).use { input ->
                    f.outputStream().use { input.copyTo(it) }
                }
            }
        }
    }

    private suspend fun installAssets(index: AssetIndex) {
        val idxDir = File(assetsDir, "indexes").apply { mkdirs() }
        val idxFile = File(idxDir, "${index.id}.json")
        if (!idxFile.exists() ||
            (index.sha1.isNotBlank() && idxFile.sha1() != index.sha1)
        ) {
            downloadManager.download(index.url, idxFile, index.sha1.takeIf { it.isNotBlank() })
        }
        val indexJson = Http.decode<AssetIndexJson>(idxFile.readText())
        val semaphore = Semaphore(12)
        coroutineScope {
            indexJson.objects.values.map { obj ->
                async {
                    semaphore.withPermit {
                        val target = File(assetsDir, "objects/${obj.hash.substring(0, 2)}/${obj.hash}")
                        downloadManager.downloadDirect(BmclApi.assetUrl(obj.hash), target, obj.hash)
                    }
                }
            }.awaitAll()
        }
    }

    private suspend fun installFabric(
        gameVersion: String,
        loaderVersion: String,
        settings: Settings,
        onProgress: (String) -> Unit
    ): String {
        onProgress("获取 Fabric $loaderVersion 配置")
        val profile = FabricApi.getProfile(gameVersion, loaderVersion)
        val id = profile.id
        val vDir = File(versionsDir, id).apply { mkdirs() }
        File(vDir, "$id.json").writeText(Http.encode(profile))
        onProgress("下载 Fabric 依赖库")
        installLibraries(profile, settings)
        return id
    }

    private suspend fun installForge(
        gameVersion: String,
        loaderVersion: String,
        neoForge: Boolean,
        onProgress: (String) -> Unit
    ): String {
        val installerUrl = if (neoForge) {
            ForgeApi.neoForgeInstallerUrl(loaderVersion)
        } else {
            ForgeApi.forgeInstallerUrl(gameVersion, loaderVersion)
        }
        val installersDir = File(gameDir, "installers").apply { mkdirs() }
        val installerJar = File(installersDir, "loader-installer.jar")
        onProgress("下载加载器安装器")
        downloadManager.download(installerUrl, installerJar, null)

        val useBmcl = settingsStore.settings.first().useBmclapi
        val installer = ForgeInstaller(
            downloadManager = downloadManager,
            runtimeDir = runtimeDir,
            gameDir = gameDir,
            librariesDir = librariesDir,
            versionsDir = versionsDir,
            findJava = { findJavaExecutable() },
            useBmclapi = useBmcl,
            onLog = onProgress
        )
        return installer.install(installerJar, gameVersion, loaderVersion, neoForge)
    }

    private fun writeMeta(id: String, loader: LoaderType, gameVersion: String, loaderVersion: String) {
        val meta = InstallMeta(id, loader, gameVersion, loaderVersion, System.currentTimeMillis())
        File(versionsDir, "$id/minebox.json").writeText(Http.encode(meta))
    }

    fun deleteVersion(id: String) {
        File(versionsDir, id).deleteRecursively()
    }

    private fun loadChain(versionId: String): List<VersionJson> {
        val chain = mutableListOf<VersionJson>()
        var current = versionId
        val seen = mutableSetOf<String>()
        while (current !in seen) {
            seen.add(current)
            val file = File(versionsDir, "$current/$current.json")
            if (!file.exists()) break
            val vj = try {
                Http.decode<VersionJson>(file.readText())
            } catch (e: Exception) {
                break
            }
            chain.add(vj)
            current = vj.inheritsFrom ?: break
        }
        return chain
    }

    fun preflight(versionId: String): List<PreflightItem> {
        val chain = loadChain(versionId)
        val rootGame = chain.lastOrNull()?.id ?: versionId
        val javaOk = findJavaExecutable() != null
        val clientJar = File(versionsDir, "$rootGame/$rootGame.jar")
        val libCount = File(librariesDir, "net/minecraft").let { if (it.exists()) 1 else 0 }
        val assetsOk = File(assetsDir, "indexes").listFiles()?.isNotEmpty() == true
        val nativesOk = nativesDir.listFiles()?.isNotEmpty() == true
        return listOf(
            PreflightItem(
                "Java 运行时", javaOk,
                if (javaOk) runtimeInstaller.status().javaVersion?.let { "已安装 Java $it" } ?: "已安装"
                else "未安装，去「设置 → 运行环境」安装"
            ),
            PreflightItem("客户端 jar", clientJar.exists(), if (clientJar.exists()) "已就绪" else "缺少 $rootGame.jar"),
            PreflightItem("依赖库", libCount > 0, if (libCount > 0) "libraries 已存在" else "缺少 libraries"),
            PreflightItem("资源文件", assetsOk, if (assetsOk) "资源索引已就绪" else "缺少 assets/indexes"),
            PreflightItem("本地库", nativesOk, if (nativesOk) "已解压" else "尚未解压 natives"),
            PreflightItem("启动日志", launchLogFile.exists(), launchLogFile.absolutePath),
        )
    }

    suspend fun buildLaunchPlan(versionId: String): LaunchPlan = withContext(Dispatchers.IO) {
        val settings = settingsStore.settings.first()
        val chain = loadChain(versionId)
        if (chain.isEmpty()) error("未找到版本 $versionId")
        val root = chain.last()
        val gameVersion = root.id
        val mainClass = chain.firstNotNullOfOrNull { it.mainClass }
            ?: error("缺少主类")

        val libs = linkedMapOf<String, Library>()
        chain.forEach { vj ->
            vj.libraries.filter { Rules.applies(it.rules) }.forEach { lib ->
                if (lib.name !in libs) libs[lib.name] = lib
            }
        }

        val cp = mutableListOf<String>()
        libs.values.forEach { lib ->
            val artifact = lib.downloads?.artifact
            val rel = artifact?.path?.takeIf { it.isNotBlank() } ?: MavenUtils.path(lib.name)
            val f = File(librariesDir, rel)
            if (f.exists()) cp.add(f.absolutePath)
        }
        val clientJar = File(versionsDir, "$gameVersion/$gameVersion.jar")
        if (clientJar.exists()) cp.add(clientJar.absolutePath)

        val name = settings.username.ifBlank { "Steve" }
        val uuid = offlineUuid(name)
        val indexName = chain.firstNotNullOfOrNull { it.assetIndex?.id } ?: root.assets
        val ctx = mapOf(
            "natives_directory" to nativesDir.absolutePath,
            "launcher_name" to "MineBox",
            "launcher_version" to "1.1.0",
            "classpath" to cp.joinToString(File.pathSeparator),
            "game_directory" to gameDir.absolutePath,
            "assets_root" to assetsDir.absolutePath,
            "assets_index_name" to indexName,
            "version_name" to versionId,
            "version_type" to chain.first().type.ifBlank { "release" },
            "user_name" to name,
            "auth_uuid" to uuid,
            "auth_access_token" to "0",
            "auth_session" to "0",
            "user_type" to "legacy",
            "resolution_width" to "854",
            "resolution_height" to "480"
        )

        val jvmArgs = mutableListOf<String>()
        jvmArgs.add("-Xmx${settings.memoryMb}m")
        jvmArgs.add("-Djava.library.path=${nativesDir.absolutePath}")
        jvmArgs.add("-Dminebox.launcher=1.1.0")
        chain.forEach { vj ->
            vj.arguments?.jvm?.forEach { jvmArgs.addAll(evalArg(it, ctx)) }
        }
        settings.jvmArgs.split(Regex("\\s+")).filter { it.isNotBlank() }.forEach { jvmArgs.add(it) }

        val gameArgs = mutableListOf<String>()
        chain.forEach { vj ->
            vj.arguments?.game?.forEach { gameArgs.addAll(evalArg(it, ctx)) }
            vj.minecraftArguments?.let { raw ->
                substitute(raw, ctx).split(Regex("\\s+")).filter { it.isNotBlank() }
                    .forEach { gameArgs.add(it) }
            }
        }

        val java = findJavaExecutable() ?: throw JavaRuntimeMissingException()
        LaunchPlan(
            versionId = versionId,
            mainClass = mainClass,
            classpath = cp,
            jvmArgs = dedupeClasspath(jvmArgs),
            gameArgs = gameArgs,
            workingDir = gameDir,
            java = java
        )
    }

    fun buildLaunchCommand(plan: LaunchPlan): List<String> =
        listOf(plan.java.absolutePath) + plan.jvmArgs + plan.mainClass + plan.gameArgs

    /** Starts the JVM as a child process and streams its output into logs/minebox-launch.log. */
    fun startGame(plan: LaunchPlan): Process {
        val cmd = buildLaunchCommand(plan)
        launchLogFile.parentFile?.mkdirs()
        launchLogFile.writeText("") // fresh log for this launch
        val pb = ProcessBuilder(cmd)
            .directory(plan.workingDir)
            .redirectErrorStream(true)
            .redirectOutput(ProcessBuilder.Redirect.appendTo(launchLogFile))
        return pb.start()
    }

    fun readLaunchLog(maxLines: Int = 200): String {
        if (!launchLogFile.exists()) return "（暂无日志）"
        val lines = launchLogFile.readLines()
        return lines.takeLast(maxLines).joinToString("\n")
    }

    suspend fun enqueueModDownload(versionId: String, file: ModFileInfo): File {
        val dir = File(versionsDir, "$versionId/mods").apply { mkdirs() }
        val target = File(dir, file.name)
        val url = file.url ?: error("该文件没有可用下载链接")
        return downloadManager.download(url, target, file.sha1)
    }

    private fun dedupeClasspath(args: List<String>): List<String> {
        val result = mutableListOf<String>()
        var cpSeen = false
        var i = 0
        while (i < args.size) {
            val a = args[i]
            if ((a == "-cp" || a == "-classpath") && i + 1 < args.size) {
                if (!cpSeen) {
                    result.add(a)
                    result.add(args[i + 1])
                    cpSeen = true
                }
                i += 2
                continue
            }
            result.add(a)
            i++
        }
        return result
    }

    private fun evalArg(el: JsonElement, ctx: Map<String, String>): List<String> {
        return when (el) {
            is JsonPrimitive -> listOf(substitute(el.content, ctx))
            is JsonObject -> {
                val rulesEl = el["rules"]
                val include = if (rulesEl is JsonArray) {
                    try {
                        val rules = Http.json.decodeFromJsonElement<List<Rule>>(rulesEl)
                        Rules.applies(rules)
                    } catch (e: Exception) {
                        true
                    }
                } else true
                if (!include) return emptyList()
                when (val v = el["value"]) {
                    is JsonPrimitive -> listOf(substitute(v.content, ctx))
                    is JsonArray -> v.mapNotNull {
                        (it as? JsonPrimitive)?.content?.let { c -> substitute(c, ctx) }
                    }
                    else -> emptyList()
                }
            }
            else -> emptyList()
        }
    }

    private fun substitute(s: String, ctx: Map<String, String>): String {
        var out = s
        ctx.forEach { (k, v) -> out = out.replace("\${$k}", v) }
        return out
    }

    private fun offlineUuid(name: String): String =
        UUID.nameUUIDFromBytes("OfflinePlayer:$name".toByteArray()).toString()
}
