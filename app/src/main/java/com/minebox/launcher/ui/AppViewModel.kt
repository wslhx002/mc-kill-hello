package com.minebox.launcher.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.minebox.launcher.data.di.ServiceLocator
import com.minebox.launcher.data.install.JavaRuntimeMissingException
import com.minebox.launcher.data.model.InstalledVersion
import com.minebox.launcher.data.model.LoaderType
import com.minebox.launcher.data.model.ModFileInfo
import com.minebox.launcher.data.model.ModHit
import com.minebox.launcher.data.model.ModSource
import com.minebox.launcher.data.remote.BmclApi
import com.minebox.launcher.data.remote.FabricApi
import com.minebox.launcher.data.remote.ForgeApi
import com.minebox.launcher.data.repo.PreflightItem
import com.minebox.launcher.data.runtime.RuntimeBundle
import com.minebox.launcher.data.runtime.RuntimeStatus
import com.minebox.launcher.data.store.Settings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class InstallState(
    val installing: Boolean = false,
    val progress: String = "",
    val error: String? = null,
    val doneId: String? = null
)

data class LoaderOptions(
    val fabricVersions: List<String> = emptyList(),
    val forgeVersions: List<String> = emptyList(),
    val neoForgeVersions: List<String> = emptyList(),
    val loading: Boolean = false,
    val error: String? = null
)

data class ModsState(
    val hits: List<ModHit> = emptyList(),
    val loading: Boolean = false,
    val error: String? = null,
    val offset: Int = 0,
    val total: Int = 0,
    val files: List<ModFileInfo> = emptyList(),
    val filesLoading: Boolean = false
)

data class LaunchUiState(
    val preparing: Boolean = false,
    val error: String? = null,
    val command: List<String> = emptyList(),
    val launched: Boolean = false,
    val log: String = "",
    val preflight: List<PreflightItem> = emptyList()
)

class AppViewModel : ViewModel() {
    private val gameRepo = ServiceLocator.gameRepository
    private val modRepo = ServiceLocator.modRepository
    private val settingsStore = ServiceLocator.settingsStore
    private val downloadManager = ServiceLocator.downloadManager
    private val runtimeInstaller = ServiceLocator.runtimeInstaller

    val settings: StateFlow<Settings> = settingsStore.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), Settings())

    val installed = MutableStateFlow<List<InstalledVersion>>(emptyList())
    val manifestVersions = MutableStateFlow<List<String>>(emptyList())
    val manifestLoading = MutableStateFlow(false)
    val install = MutableStateFlow(InstallState())
    val loaderOptions = MutableStateFlow(LoaderOptions())
    val mods = MutableStateFlow(ModsState())
    val launch = MutableStateFlow(LaunchUiState())
    val downloadTasks = downloadManager.tasks
    val messages = MutableSharedFlow<String>(extraBufferCapacity = 8)

    // ---- Runtime (JRE) ----
    val runtimeStatus = MutableStateFlow(RuntimeStatus())
    val runtimeBusy = MutableStateFlow(false)
    val runtimeMsg = MutableStateFlow("")
    val runtimeTest = MutableStateFlow("")
    val runtimeBundles: List<RuntimeBundle> = runtimeInstaller.bundles()

    private var currentQuery = ""
    private var currentSource = ModSource.MODRINTH
    private var currentLoader: LoaderType? = null
    private var currentGameVersion: String? = null

    init {
        refreshInstalled()
        refreshRuntime()
    }

    fun refreshInstalled() {
        installed.value = gameRepo.installedVersions()
    }

    // ---- Runtime actions ----
    fun refreshRuntime() {
        runtimeStatus.value = runtimeInstaller.status()
    }

    fun installRuntime(bundle: RuntimeBundle) {
        if (runtimeBusy.value) return
        runtimeBusy.value = true
        runtimeMsg.value = "准备安装…"
        runtimeTest.value = ""
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    runtimeInstaller.install(bundle) { msg ->
                        runtimeMsg.value = msg
                    }
                }
                refreshRuntime()
                runtimeMsg.value = "安装完成"
                messages.tryEmit("Java ${bundle.major} 运行时安装完成")
            } catch (e: Exception) {
                runtimeMsg.value = "安装失败: ${e.message}"
            } finally {
                runtimeBusy.value = false
            }
        }
    }

    fun deleteRuntime() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { runtimeInstaller.delete() }
            refreshRuntime()
            runtimeTest.value = ""
            runtimeMsg.value = "已删除运行时"
        }
    }

    fun testRuntime() {
        viewModelScope.launch {
            runtimeTest.value = "正在执行 java -version …"
            runtimeTest.value = runtimeInstaller.testRun()
        }
    }

    // ---- Versions ----
    fun loadManifest() {
        if (manifestLoading.value || manifestVersions.value.isNotEmpty()) return
        manifestLoading.value = true
        viewModelScope.launch {
            try {
                val m = withContext(Dispatchers.IO) { BmclApi.getManifest() }
                manifestVersions.value = m.versions.map { it.id }
            } catch (e: Exception) {
                messages.tryEmit("加载版本列表失败: ${e.message}")
            } finally {
                manifestLoading.value = false
            }
        }
    }

    fun loadLoaderVersions(gameVersion: String) {
        loaderOptions.value = LoaderOptions(loading = true)
        viewModelScope.launch {
            try {
                val results = withContext(Dispatchers.IO) {
                    listOf(
                        async { runCatching { FabricApi.getLoaderVersions(gameVersion) }.getOrDefault(emptyList()) },
                        async { runCatching { ForgeApi.forgeVersions(gameVersion) }.getOrDefault(emptyList()) },
                        async { runCatching { ForgeApi.neoForgeVersions(gameVersion) }.getOrDefault(emptyList()) }
                    ).awaitAll()
                }
                loaderOptions.value = LoaderOptions(
                    fabricVersions = results[0],
                    forgeVersions = results[1],
                    neoForgeVersions = results[2],
                    loading = false
                )
            } catch (e: Exception) {
                loaderOptions.value = LoaderOptions(loading = false, error = e.message)
            }
        }
    }

    fun doInstall(gameVersion: String, loader: LoaderType, loaderVersion: String?) {
        install.value = InstallState(installing = true, progress = "开始安装...")
        viewModelScope.launch {
            try {
                val id = gameRepo.install(gameVersion, loader, loaderVersion) { msg ->
                    install.value = install.value.copy(progress = msg)
                }
                install.value = InstallState(installing = false, doneId = id)
                refreshInstalled()
                settingsStore.setSelectedVersionId(id)
                messages.tryEmit("安装完成: $id")
            } catch (e: Exception) {
                install.value = InstallState(installing = false, error = e.message ?: "安装失败")
            }
        }
    }

    fun clearInstallDone() {
        install.value = install.value.copy(doneId = null, error = null)
    }

    fun deleteVersion(id: String) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) { gameRepo.deleteVersion(id) }
            refreshInstalled()
            messages.tryEmit("已删除 $id")
        }
    }

    // ---- Mods ----
    fun searchMods(
        query: String,
        source: ModSource,
        loader: LoaderType?,
        gameVersion: String?,
        reset: Boolean = true
    ) {
        currentQuery = query
        currentSource = source
        currentLoader = loader
        currentGameVersion = gameVersion
        val offset = if (reset) 0 else mods.value.offset
        if (reset) {
            mods.value = ModsState(loading = true, offset = 0)
        } else {
            mods.value = mods.value.copy(loading = true)
        }
        viewModelScope.launch {
            try {
                val (list, total) = withContext(Dispatchers.IO) {
                    modRepo.searchMods(source, query, loader, gameVersion, offset)
                }
                mods.value = mods.value.copy(
                    hits = if (reset) list else mods.value.hits + list,
                    loading = false,
                    offset = offset + list.size,
                    total = total,
                    error = null
                )
            } catch (e: Exception) {
                mods.value = mods.value.copy(loading = false, error = e.message ?: "搜索失败")
            }
        }
    }

    fun loadMoreMods() {
        if (mods.value.loading) return
        if (mods.value.total > 0 && mods.value.offset >= mods.value.total) return
        searchMods(currentQuery, currentSource, currentLoader, currentGameVersion, reset = false)
    }

    fun openModDetail(hit: ModHit) {
        mods.value = mods.value.copy(files = emptyList(), filesLoading = true)
        viewModelScope.launch {
            try {
                val files = withContext(Dispatchers.IO) {
                    modRepo.getFiles(currentSource, hit, currentLoader, currentGameVersion)
                }
                mods.value = mods.value.copy(files = files, filesLoading = false)
            } catch (e: Exception) {
                mods.value = mods.value.copy(filesLoading = false)
                messages.tryEmit("加载文件失败: ${e.message}")
            }
        }
    }

    fun installMod(file: ModFileInfo, versionId: String) {
        viewModelScope.launch {
            try {
                withContext(Dispatchers.IO) { gameRepo.enqueueModDownload(versionId, file) }
                messages.tryEmit("已下载模组: ${file.name}")
            } catch (e: Exception) {
                messages.tryEmit("下载失败: ${e.message}")
            }
        }
    }

    // ---- Launch ----
    fun launch(versionId: String) {
        launch.value = LaunchUiState(preparing = true, preflight = gameRepo.preflight(versionId))
        viewModelScope.launch {
            try {
                val plan = gameRepo.buildLaunchPlan(versionId)
                val cmd = gameRepo.buildLaunchCommand(plan)
                launch.value = launch.value.copy(preparing = false, command = cmd)
                try {
                    val process = gameRepo.startGame(plan)
                    delay(5000)
                    if (process.isAlive) {
                        launch.value = launch.value.copy(
                            launched = true,
                            log = gameRepo.readLaunchLog()
                        )
                        messages.tryEmit("JVM 进程已启动（PID ${process.pid()}）")
                    } else {
                        launch.value = launch.value.copy(
                            error = "JVM 已退出（exit=${process.exitValue()}）。详见下方日志。",
                            log = gameRepo.readLaunchLog()
                        )
                    }
                } catch (e: Exception) {
                    launch.value = launch.value.copy(error = "启动进程失败: ${e.message}")
                }
            } catch (e: JavaRuntimeMissingException) {
                launch.value = launch.value.copy(preparing = false, error = e.message)
            } catch (e: Exception) {
                launch.value = launch.value.copy(preparing = false, error = e.message)
            }
        }
    }

    fun refreshLaunchLog(versionId: String) {
        launch.value = launch.value.copy(log = gameRepo.readLaunchLog())
    }

    fun dismissLaunch() {
        launch.value = LaunchUiState()
    }

    fun minecraftPathHint(): String = gameRepo.minecraftPathHint()
    fun launchLogPath(): String = gameRepo.launchLogFile.absolutePath

    // ---- Settings ----
    fun setUsername(v: String) { viewModelScope.launch { settingsStore.setUsername(v) } }
    fun setMemoryMb(v: Int) { viewModelScope.launch { settingsStore.setMemoryMb(v) } }
    fun setJvmArgs(v: String) { viewModelScope.launch { settingsStore.setJvmArgs(v) } }
    fun setUseBmclapi(v: Boolean) { viewModelScope.launch { settingsStore.setUseBmclapi(v) } }
    fun setCurseforgeApiKey(v: String) { viewModelScope.launch { settingsStore.setCurseforgeApiKey(v) } }
    fun setSelectedVersionId(v: String) { viewModelScope.launch { settingsStore.setSelectedVersionId(v) } }
    fun setControlScale(v: Float) { viewModelScope.launch { settingsStore.setControlScale(v) } }
    fun setControlAlpha(v: Float) { viewModelScope.launch { settingsStore.setControlAlpha(v) } }
}
