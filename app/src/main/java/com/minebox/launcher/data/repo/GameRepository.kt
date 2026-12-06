package com.minebox.launcher.data.repo

import android.content.Context
import android.os.Build
import com.minebox.launcher.data.download.DownloadManager
import com.minebox.launcher.data.download.sha1
import com.minebox.launcher.data.install.ForgeInstaller
import com.minebox.launcher.data.model.Artifact
import com.minebox.launcher.data.model.AssetIndex
import com.minebox.launcher.data.model.InstallMeta
import com.minebox.launcher.data.model.InstalledVersion
import com.minebox.launcher.data.model.LaunchPlan
import com.minebox.launcher.data.model.Library
import com.minebox.launcher.data.model.LoaderType
import com.minebox.launcher.data.model.ManifestVersion
import com.minebox.launcher.data.model.ModFileInfo
import com.minebox.launcher.data.model.Rule
import com.minebox.launcher.data.model.VersionJson
import com.minebox.launcher.data.remote.BmclApi
import com.minebox.launcher.data.remote.FabricApi
import com.minebox.launcher.data.remote.Http
import com.minebox.launcher.data.runtime.InstalledRuntime
import com.minebox.launcher.data.runtime.MineBoxRt
import com.minebox.launcher.data.runtime.RuntimeInstaller
import com.minebox.launcher.data.store.AppSettings
import com.minebox.launcher.util.MavenUtils
import com.minebox.launcher.util.Rules
import com.minebox.launcher.util.StorageAccess
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.io.File
import java.io.IOException
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger
import java.util.zip.ZipInputStream

class GameRepository(
    private val context: Context,
    private val downloads: DownloadManager,
    private val runtime: RuntimeInstaller
) {
    val gameDir: File get() = StorageAccess.minecraftDir()
    val versionsDir: File get() = File(gameDir, "versions")
    val librariesDir: File get() = File(gameDir, "libraries")
    val assetsDir: File get() = File(gameDir, "assets")
    val runtimeDir: File get() = runtime.runtimeRoot
    private val cacheDir: File get() = context.cacheDir
    private val logDir: File get() = File(context.filesDir, "logs").apply { mkdirs() }

    // ---------------------------------------------------------------- 列表

    fun installedVersions(): List<InstalledVersion> {
        val dirs = versionsDir.listFiles()?.filter { it.isDirectory }.orEmpty()
        return dirs.mapNotNull { readInstalled(it) }
            .sortedByDescending { it.installedAt }
    }

    fun readInstalled(dir: File): InstalledVersion? {
        val jsonFile = dir.listFiles()?.firstOrNull {
            it.isFile && it.name.endsWith(".json") && it.name != "minebox.json"
        } ?: return null
        val versionJson = runCatching {
            Http.decode<VersionJson>(jsonFile.readText())
        }.getOrNull() ?: return null
        val meta = runCatching {
            File(dir, "minebox.json").takeIf { it.exists() }?.let {
                Http.decode<InstallMeta>(it.readText())
            }
        }.getOrNull()
        val gameVersion = meta?.gameVersion?.takeIf { it.isNotBlank() }
            ?: versionJson.inheritsFrom?.takeIf { it.isNotBlank() }
            ?: versionJson.id
        val loader = meta?.loader?.let { LoaderType.fromKey(it) } ?: detectLoader(versionJson)
        val loaderVersion = meta?.loaderVersion?.takeIf { it.isNotBlank() }
            ?: detectLoaderVersion(versionJson.id, gameVersion, loader)
        val modCount = File(dir, "mods").listFiles()?.count { it.isFile && it.extension.equals("jar", true) } ?: 0
        return InstalledVersion(
            id = versionJson.id.ifBlank { dir.name },
            gameVersion = gameVersion,
            loader = loader,
            loaderVersion = loaderVersion,
            dir = dir,
            installedAt = meta?.installedAt ?: dir.lastModified(),
            modCount = modCount
        )
    }

    private fun detectLoader(versionJson: VersionJson): LoaderType {
        val id = versionJson.id.lowercase()
        val main = versionJson.mainClass.lowercase()
        return when {
            id.startsWith("fabric-loader") || main.contains("fabric") -> LoaderType.FABRIC
            id.contains("neoforge") || main.contains("neoforge") -> LoaderType.NEOFORGE
            id.contains("forge") || main.contains("forge") -> LoaderType.FORGE
            else -> LoaderType.VANILLA
        }
    }

    private fun detectLoaderVersion(
        id: String,
        gameVersion: String,
        loader: LoaderType
    ): String? {
        if (loader == LoaderType.VANILLA) return null
        if (id.startsWith("fabric-loader-")) {
            return id.removePrefix("fabric-loader-").removeSuffix("-$gameVersion")
        }
        val marker = when (loader) {
            LoaderType.NEOFORGE -> "neoforge-"
            LoaderType.FORGE -> "-forge-"
            else -> ""
        }
        return id.substringAfter(marker, "").ifBlank { null }
    }

    suspend fun deleteVersion(version: InstalledVersion) = withContext(Dispatchers.IO) {
        version.dir.deleteRecursively()
    }

    // ---------------------------------------------------------------- 安装

    suspend fun install(
        gameVersionId: String,
        loader: LoaderType,
        loaderVersion: String?,
        useMirror: Boolean,
        onProgress: (String, Float) -> Unit
    ): InstalledVersion = withContext(Dispatchers.IO) {
        if (!StorageAccess.hasAccess(context)) {
            throw IOException(StorageAccess.permissionHint())
        }
        StorageAccess.ensureDirs()
        val api = BmclApi(useMirror)
        onProgress("获取版本清单", 0.01f)
        val manifest = api.manifest()
        val manifestVersion = manifest.versions.firstOrNull { it.id == gameVersionId }
            ?: throw IOException("未找到游戏版本 $gameVersionId")
        onProgress("解析版本信息", 0.03f)
        val fetched = api.fetchVersion(manifestVersion)
        onProgress("安装原版 $gameVersionId", 0.05f)
        ensureVanilla(api, manifestVersion, fetched.json, fetched.raw, onProgress)

        when (loader) {
            LoaderType.VANILLA -> {
                writeMeta(File(versionsDir, fetched.json.id), gameVersionId, LoaderType.VANILLA, null)
                readInstalled(File(versionsDir, fetched.json.id))
                    ?: throw IOException("原版安装失败")
            }
            LoaderType.FABRIC -> installFabric(api, gameVersionId, loaderVersion, onProgress)
            LoaderType.FORGE, LoaderType.NEOFORGE ->
                installForge(api, gameVersionId, loaderVersion, loader, onProgress)
        }
    }

    private suspend fun ensureVanilla(
        api: BmclApi,
        manifestVersion: ManifestVersion,
        versionJson: VersionJson,
        rawJson: String,
        onProgress: (String, Float) -> Unit
    ) {
        val versionDir = File(versionsDir, versionJson.id)
        versionDir.mkdirs()
        File(versionDir, "${versionJson.id}.json").writeText(rawJson)

        val client = versionJson.downloads?.client
        if (client != null && client.url.isNotBlank()) {
            onProgress("下载客户端 ${versionJson.id}", 0.10f)
            val clientJar = File(versionDir, "${versionJson.id}.jar")
            ensureFile(api.clientUrl(manifestVersion, versionJson), clientJar, client.sha1, client.size)
        }

        onProgress("下载依赖库", 0.16f)
        installLibraries(
            api = api,
            libraries = versionJson.libraries,
            start = 0.16f,
            end = 0.45f,
            nativesDir = File(versionDir, "natives"),
            onProgress = onProgress
        )

        onProgress("下载资源文件", 0.45f)
        installAssets(api, versionJson, 0.45f, 0.85f, onProgress)
    }

    private suspend fun installLibraries(
        api: BmclApi,
        libraries: List<Library>,
        start: Float,
        end: Float,
        nativesDir: File?,
        onProgress: (String, Float) -> Unit
    ) {
        val allowed = libraries.filter { Rules.allows(it.rules) }
        val total = allowed.size.coerceAtLeast(1)
        allowed.forEachIndexed { index, library ->
            val artifact = library.downloads?.artifact
            when {
                artifact != null && artifact.url.isNotBlank() -> {
                    val dest = File(librariesDir, artifact.path)
                    ensureFile(api.libraryUrl(artifact.url), dest, artifact.sha1, artifact.size)
                }
                !library.url.isNullOrBlank() && library.name.isNotBlank() -> {
                    val path = MavenUtils.path(library.name)
                    val dest = File(librariesDir, path)
                    ensureFile(library.url.trimEnd('/') + "/" + path, dest, library.sha1, library.size)
                }
            }
            if (nativesDir != null) {
                val nativeKey = library.natives?.get("linux")
                if (nativeKey != null) {
                    val nativeArtifact = library.downloads?.classifiers?.get(nativeKey)
                    if (nativeArtifact != null) {
                        val jar = File(librariesDir, nativeArtifact.path)
                        ensureFile(api.libraryUrl(nativeArtifact.url), jar, nativeArtifact.sha1, nativeArtifact.size)
                        extractNatives(jar, nativesDir, library)
                    }
                }
            }
            val progress = start + (end - start) * ((index + 1).toFloat() / total.toFloat())
            onProgress("下载依赖库 ${index + 1}/$total", progress)
        }
    }

    private suspend fun installAssets(
        api: BmclApi,
        versionJson: VersionJson,
        start: Float,
        end: Float,
        onProgress: (String, Float) -> Unit
    ) {
        val indexRef = versionJson.assetIndex ?: return
        if (indexRef.url.isBlank()) return
        val indexFile = File(assetsDir, "indexes/${indexRef.id}.json")
        ensureFile(indexRef.url, indexFile, indexRef.sha1, indexRef.size)
        val index = runCatching {
            Http.decode<AssetIndex>(indexFile.readText())
        }.getOrElse { throw IOException("资源索引解析失败") }
        val objects = index.objects.values.distinctBy { it.hash }
        val total = objects.size
        if (total == 0) return
        val counter = AtomicInteger(0)
        val semaphore = Semaphore(12)
        coroutineScope {
            objects.map { obj ->
                async(Dispatchers.IO) {
                    semaphore.withPermit {
                        val dest = File(assetsDir, "objects/${obj.hash.take(2)}/${obj.hash}")
                        if (!dest.exists() || dest.length() != obj.size) {
                            downloads.downloadDirect(api.assetObjectUrl(obj.hash), dest, obj.hash, obj.size)
                        }
                    }
                    val done = counter.incrementAndGet()
                    if (done % 20 == 0 || done == total) {
                        onProgress(
                            "下载资源 $done/$total",
                            start + (end - start) * (done.toFloat() / total.toFloat())
                        )
                    }
                }
            }.awaitAll()
        }
    }

    private suspend fun installFabric(
        api: BmclApi,
        gameVersionId: String,
        loaderVersion: String?,
        onProgress: (String, Float) -> Unit
    ): InstalledVersion {
        val profiles = FabricApi.loaders(gameVersionId)
        val chosen = loaderVersion?.takeIf { it.isNotBlank() }
            ?: profiles.firstOrNull()
            ?: throw IOException("该版本没有可用的 Fabric Loader")
        onProgress("获取 Fabric 配置", 0.86f)
        val profile = FabricApi.profile(gameVersionId, chosen)
        val id = profile.json.id
        if (id.isBlank()) throw IOException("Fabric profile 缺少 id")
        val versionDir = File(versionsDir, id)
        versionDir.mkdirs()
        File(versionDir, "$id.json").writeText(profile.raw)
        installLibraries(api, profile.json.libraries, 0.88f, 0.97f, null, onProgress)
        writeMeta(versionDir, gameVersionId, LoaderType.FABRIC, chosen)
        return readInstalled(versionDir) ?: throw IOException("Fabric 安装失败")
    }

    private suspend fun installForge(
        api: BmclApi,
        gameVersionId: String,
        loaderVersion: String?,
        loader: LoaderType,
        onProgress: (String, Float) -> Unit
    ): InstalledVersion {
        val chosen = loaderVersion?.takeIf { it.isNotBlank() }
            ?: throw IOException("请选择 ${loader.label} 版本")
        val installer = ForgeInstaller(context, downloads, gameDir, runtime)
        val versionDir = installer.install(api, gameVersionId, chosen, loader) { stage, progress ->
            onProgress(stage, 0.86f + progress * 0.13f)
        }
        writeMeta(versionDir, gameVersionId, loader, chosen)
        return readInstalled(versionDir) ?: throw IOException("${loader.label} 安装失败")
    }

    private fun writeMeta(dir: File, gameVersion: String, loader: LoaderType, loaderVersion: String?) {
        dir.mkdirs()
        val meta = InstallMeta(
            gameVersion = gameVersion,
            loader = loader.name,
            loaderVersion = loaderVersion,
            installedAt = System.currentTimeMillis()
        )
        File(dir, "minebox.json").writeText(Http.encode(meta))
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

    private fun extractNatives(jar: File, nativesDir: File, library: Library) {
        if (!jar.exists()) return
        val excludes = library.extract?.exclude.orEmpty()
        nativesDir.mkdirs()
        runCatching {
            ZipInputStream(jar.inputStream()).use { zip ->
                var entry = zip.nextEntry
                while (entry != null) {
                    val name = entry.name
                    val excluded = excludes.any { name.startsWith(it) }
                    if (!entry.isDirectory && !excluded && name.endsWith(".so")) {
                        val out = File(nativesDir, name.substringAfterLast('/'))
                        out.outputStream().use { output -> zip.copyTo(output) }
                    }
                    zip.closeEntry()
                    entry = zip.nextEntry
                }
            }
        }
    }

    // ---------------------------------------------------------------- 模组

    fun enqueueModDownload(file: ModFileInfo, version: InstalledVersion): Deferred<File> {
        val modsDir = File(version.dir, "mods").apply { mkdirs() }
        return downloads.enqueue(
            title = "模组 · ${file.name}",
            url = file.downloadUrl,
            dest = File(modsDir, file.fileName),
            subtitle = version.id
        )
    }

    // ---------------------------------------------------------------- 启动

    /** Java executable for the best installed runtime (used by Forge processors). */
    fun findJavaExecutable(): File? =
        runtime.selectFor(null)?.home?.let { File(it, "bin/java") }?.takeIf { it.exists() }

    fun runtimeHint(): String = buildString {
        append("未安装游戏运行时（Android OpenJDK）。\n\n")
        append("请在「设置 → 游戏运行时」中安装内置的 Java 运行时后再启动。\n\n")
        append("运行时位置：${runtime.runtimeRoot.absolutePath}")
    }

    private fun selectRuntimeForVersion(version: InstalledVersion): InstalledRuntime? {
        val chain = runCatching { loadChain(version.id) }.getOrNull().orEmpty()
        val base = chain.firstOrNull()?.second
        val major = base?.javaVersion?.majorVersion?.takeIf { it > 0 }
            ?: runtime.guessJavaMajor(version.gameVersion)
        return runtime.selectFor(major)
    }

    private fun jreLibDir(jreHome: File): String =
        if (File(jreHome, "lib/aarch64").exists()) "lib/aarch64" else "lib"

    private fun buildLdLibraryPath(jreHome: File): String {
        val lib = jreLibDir(jreHome)
        val parts = mutableListOf(
            File(jreHome, "$lib/server").absolutePath,
            File(jreHome, "$lib/jli").absolutePath,
            File(jreHome, lib).absolutePath,
            runtime.nativeLibDir
        )
        if (File("/system/lib64").exists()) parts += "/system/lib64"
        if (File("/vendor/lib64").exists()) parts += "/vendor/lib64"
        return parts.joinToString(":")
    }

    private fun buildEnv(jreHome: File): List<String> = listOf(
        "JAVA_HOME=${jreHome.absolutePath}",
        "HOME=${gameDir.absolutePath}",
        "TMPDIR=${cacheDir.absolutePath}"
    )

    suspend fun buildLaunchPlan(version: InstalledVersion, settings: AppSettings): LaunchPlan =
        withContext(Dispatchers.IO) {
            val chain = loadChain(version.id)
            if (chain.isEmpty()) throw IOException("版本文件缺失: ${version.id}")
            val base = chain.first().second
            val child = chain.last().second

            val mergedLibraries = LinkedHashMap<String, Library>()
            chain.forEach { (_, versionJson) ->
                versionJson.libraries.forEach { library ->
                    if (Rules.allows(library.rules)) mergedLibraries[library.name] = library
                }
            }
            val classpathFiles = mergedLibraries.values.mapNotNull { artifactFile(it) }.toMutableList()
            val baseId = base.id.ifBlank { version.gameVersion }
            val clientJar = File(versionsDir, "$baseId/$baseId.jar")
            if (clientJar.exists()) classpathFiles += clientJar
            val ownJar = File(version.dir, "${version.id}.jar")
            if (ownJar.exists()) classpathFiles += ownJar
            val classpath = classpathFiles
                .distinctBy { it.absolutePath }
                .joinToString(File.pathSeparator) { it.absolutePath }

            val nativesDir = File(versionsDir, "$baseId/natives")
            val username = settings.username.ifBlank { "Steve" }
            val uuid = offlineUuid(username).toString().replace("-", "")
            val assetIndex = base.assets.ifBlank { base.assetIndex?.id.orEmpty() }
            val vars = mapOf(
                "auth_player_name" to username,
                "version_name" to version.id,
                "game_directory" to gameDir.absolutePath,
                "assets_root" to assetsDir.absolutePath,
                "assets_index_name" to assetIndex,
                "auth_uuid" to uuid,
                "auth_access_token" to "0",
                "user_type" to "legacy",
                "version_type" to child.type.ifBlank { "release" },
                "user_properties" to "{}",
                "clientid" to "",
                "auth_xuid" to "",
                "launcher_name" to "MineBox",
                "launcher_version" to "1.0.0",
                "classpath" to classpath,
                "natives_directory" to nativesDir.absolutePath,
                "library_directory" to librariesDir.absolutePath,
                "classpath_separator" to File.pathSeparator
            )

            val jvmElements = chain.flatMap { it.second.arguments?.jvm.orEmpty() }
            val gameElements = chain.flatMap { it.second.arguments?.game.orEmpty() }
            val rawJvmArgs = expandArguments(jvmElements, vars)
            val jvmArgs = mutableListOf<String>()
            jvmArgs += "-Xmx${settings.memoryMb.coerceAtLeast(512)}M"
            jvmArgs += "-Xms512M"

            val rt = selectRuntimeForVersion(version)
            val jreHome = rt?.home
            val javaLibraryPath = listOf(nativesDir.absolutePath, runtime.nativeLibDir)
                .joinToString(File.pathSeparator)
            if (jreHome != null) {
                jvmArgs += "-Djava.home=${jreHome.absolutePath}"
            }
            jvmArgs += "-Djava.io.tmpdir=${cacheDir.absolutePath}"
            jvmArgs += "-Duser.home=${gameDir.absolutePath}"
            jvmArgs += "-Dos.name=Linux"
            jvmArgs += "-Dos.version=Android-${Build.VERSION.RELEASE}"
            if (rawJvmArgs.none { it.startsWith("-Djava.library.path") }) {
                jvmArgs += "-Djava.library.path=$javaLibraryPath"
            }
            jvmArgs += "-Djna.boot.library.path=${runtime.nativeLibDir}"
            jvmArgs += "-Djdk.lang.Process.launchMechanism=FORK"
            jvmArgs += "-Dminecraft.launcher.brand=MineBox"
            jvmArgs += "-Dminecraft.launcher.version=1.0.0"
            val customArgs = settings.jvmArgs.trim()
                .split(Regex("\\s+"))
                .filter { it.isNotBlank() }
            jvmArgs += customArgs
            var skipNext = false
            for (arg in rawJvmArgs) {
                if (skipNext) {
                    skipNext = false
                    continue
                }
                when {
                    arg == "-cp" -> skipNext = true
                    arg == classpath -> Unit
                    arg.startsWith("-Xmx") || arg.startsWith("-Xms") -> Unit
                    else -> jvmArgs += arg
                }
            }
            jvmArgs += listOf("-cp", classpath)

            val gameArgs = if (gameElements.isNotEmpty()) {
                expandArguments(gameElements, vars)
            } else {
                val legacy = chain.asReversed()
                    .firstNotNullOfOrNull { it.second.minecraftArguments?.takeIf { args -> args.isNotBlank() } }
                    ?: ""
                legacy.split(" ").mapNotNull { substitute(it, vars) }
            }

            val mainClass = child.mainClass.ifBlank { "net.minecraft.client.main.Main" }
            // argv[0] = "java" (JLI_Launch convention); the runtime is located via
            // LD_LIBRARY_PATH / -Djava.home rather than exec'ing a binary.
            val command = mutableListOf("java")
            command += jvmArgs
            command += mainClass
            command += gameArgs
            val ldPath = jreHome?.let { buildLdLibraryPath(it) }.orEmpty()
            val env = jreHome?.let { buildEnv(it) }.orEmpty()
            val logFile = File(logDir, "latest.log")
            LaunchPlan(
                command = command,
                workingDir = gameDir,
                javaExecutable = jreHome?.let { File(it, "bin/java") },
                jreHome = jreHome,
                ldLibraryPath = ldPath,
                env = env,
                logFile = logFile,
                runtimeReady = jreHome != null
            )
        }

    /**
     * Launch the game in-process via the native JVM bridge. Blocks until the
     * JVM exits. Must be called off the main thread.
     *
     * @return JVM exit code (0 = clean). Negative values indicate a bridge
     *         failure (e.g. libjli.so could not be loaded).
     */
    suspend fun startGame(plan: LaunchPlan): Int = withContext(Dispatchers.IO) {
        val jreHome = plan.jreHome ?: throw IOException(runtimeHint())
        if (plan.ldLibraryPath.isBlank()) throw IOException("运行时路径未就绪")
        if (!MineBoxRt.ensureLoaded()) {
            throw IOException("无法加载运行时桥 libmineboxrt.so，请检查 APK 完整性。")
        }
        plan.logFile?.parentFile?.mkdirs()
        MineBoxRt.launch(
            args = plan.command.toTypedArray(),
            ldLibraryPath = plan.ldLibraryPath,
            env = plan.env.toTypedArray(),
            logFile = plan.logFile?.absolutePath
                ?: File(logDir, "latest.log").absolutePath
        )
    }

    fun modsDir(version: InstalledVersion): File = File(version.dir, "mods")

    // ---------------------------------------------------------------- 内部工具

    private fun loadChain(id: String, depth: Int = 0): List<Pair<File, VersionJson>> {
        if (depth > 5) return emptyList()
        val dir = File(versionsDir, id)
        val jsonFile = dir.listFiles()?.firstOrNull {
            it.isFile && it.name.endsWith(".json") && it.name != "minebox.json"
        } ?: return emptyList()
        val versionJson = runCatching {
            Http.decode<VersionJson>(jsonFile.readText())
        }.getOrNull() ?: return emptyList()
        val parentId = versionJson.inheritsFrom
        val parents = if (parentId.isNullOrBlank()) {
            emptyList()
        } else {
            loadChain(parentId, depth + 1)
        }
        return parents + (dir to versionJson)
    }

    private fun artifactFile(library: Library): File? {
        val artifact: Artifact? = library.downloads?.artifact
        if (artifact != null && artifact.path.isNotBlank()) {
            return File(librariesDir, artifact.path)
        }
        if (library.name.isNotBlank()) {
            val file = MavenUtils.file(librariesDir, library.name)
            if (file.exists()) return file
        }
        return null
    }

    private fun expandArguments(
        elements: List<JsonElement>,
        vars: Map<String, String>
    ): List<String> {
        val result = mutableListOf<String>()
        for (element in elements) {
            when (element) {
                is JsonPrimitive -> {
                    if (element.isString) {
                        substitute(element.content, vars)?.let { result += it }
                    }
                }
                is JsonObject -> {
                    val rules = element["rules"]?.let {
                        runCatching { Http.decode<List<Rule>>(it.toString()) }.getOrDefault(emptyList())
                    } ?: emptyList()
                    if (Rules.allows(rules)) {
                        when (val value = element["value"]) {
                            is JsonPrimitive -> if (value.isString) {
                                substitute(value.content, vars)?.let { result += it }
                            }
                            is JsonArray -> value.forEach { item ->
                                if (item is JsonPrimitive && item.isString) {
                                    substitute(item.content, vars)?.let { result += it }
                                }
                            }
                            else -> Unit
                        }
                    }
                }
                else -> Unit
            }
        }
        return result
    }

    private val placeholderRegex = Regex("\\$\\{([^}]+)}")

    private fun substitute(input: String, vars: Map<String, String>): String? {
        var missing = false
        val replaced = placeholderRegex.replace(input) { match ->
            val value = vars[match.groupValues[1]]
            if (value == null) {
                missing = true
                match.value
            } else {
                value
            }
        }
        return if (missing) null else replaced
    }

    private fun offlineUuid(name: String): UUID =
        UUID.nameUUIDFromBytes("OfflinePlayer:$name".toByteArray(Charsets.UTF_8))
}
