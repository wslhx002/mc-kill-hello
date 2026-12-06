package com.minebox.launcher.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.minebox.launcher.data.download.DownloadTask
import com.minebox.launcher.data.model.InstalledVersion
import com.minebox.launcher.data.model.LoaderType
import com.minebox.launcher.data.model.ModFileInfo
import com.minebox.launcher.data.model.ModHit
import com.minebox.launcher.data.model.ModSource
import com.minebox.launcher.data.model.VersionManifest
import com.minebox.launcher.data.remote.BmclApi
import com.minebox.launcher.data.remote.FabricApi
import com.minebox.launcher.data.remote.ForgeApi
import com.minebox.launcher.data.remote.MissingCurseForgeKeyException
import com.minebox.launcher.data.runtime.MineBoxRt
import com.minebox.launcher.data.runtime.RuntimeUiState
import com.minebox.launcher.data.store.AppSettings
import com.minebox.launcher.di.ServiceLocator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class InstallUiState(
    val running: Boolean = false,
    val visible: Boolean = false,
    val title: String = "",
    val stage: String = "",
    val progress: Float = 0f,
    val error: String? = null,
    val done: Boolean = false
)

data class LoaderOptionsState(
    val loading: Boolean = false,
    val versions: List<String> = emptyList(),
    val gameVersion: String = "",
    val loader: LoaderType = LoaderType.VANILLA,
    val error: String? = null
)

data class ModsUiState(
    val source: ModSource = ModSource.MODRINTH,
    val query: String = "",
    val loader: String = "fabric",
    val gameVersion: String = "",
    val loading: Boolean = false,
    val loadingMore: Boolean = false,
    val items: List<ModHit> = emptyList(),
    val page: Int = 0,
    val searched: Boolean = false,
    val error: String? = null,
    val missingApiKey: Boolean = false,
    val detail: ModDetailUiState? = null
)

data class ModDetailUiState(
    val hit: ModHit,
    val loading: Boolean = true,
    val files: List<ModFileInfo> = emptyList(),
    val error: String? = null
)

data class LaunchUiState(
    val title: String,
    val message: String,
    val command: String? = null,
    val success: Boolean = false
)

class AppViewModel : ViewModel() {
    private val settingsStore = ServiceLocator.settingsStore
    private val gameRepository = ServiceLocator.gameRepository
    private val modRepository = ServiceLocator.modRepository
    private val downloadManager = ServiceLocator.downloadManager
    private val runtimeInstaller = ServiceLocator.runtimeInstaller
    private val scope = viewModelScope

    val settings: StateFlow<AppSettings> = settingsStore.settings
        .stateIn(scope, SharingStarted.Eagerly, AppSettings())

    val downloadTasks: StateFlow<List<DownloadTask>> = downloadManager.tasks

    private val _installed = MutableStateFlow<List<InstalledVersion>>(emptyList())
    val installed: StateFlow<List<InstalledVersion>> = _installed.asStateFlow()

    private val _manifest = MutableStateFlow<VersionManifest?>(null)
    val manifest: StateFlow<VersionManifest?> = _manifest.asStateFlow()

    private val _manifestLoading = MutableStateFlow(false)
    val manifestLoading: StateFlow<Boolean> = _manifestLoading.asStateFlow()

    private val _manifestError = MutableStateFlow<String?>(null)
    val manifestError: StateFlow<String?> = _manifestError.asStateFlow()

    private val _install = MutableStateFlow(InstallUiState())
    val install: StateFlow<InstallUiState> = _install.asStateFlow()

    private val _loaderOptions = MutableStateFlow(LoaderOptionsState())
    val loaderOptions: StateFlow<LoaderOptionsState> = _loaderOptions.asStateFlow()

    private val _mods = MutableStateFlow(ModsUiState())
    val mods: StateFlow<ModsUiState> = _mods.asStateFlow()

    private val _launch = MutableStateFlow<LaunchUiState?>(null)
    val launch: StateFlow<LaunchUiState?> = _launch.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val messages = _messages.asSharedFlow()

    private val _runtime = MutableStateFlow(RuntimeUiState())
    val runtime: StateFlow<RuntimeUiState> = _runtime.asStateFlow()

    private var storageReady = false

    init {
        loadManifest()
        refreshInstalled()
        refreshRuntime()
        scope.launch { withContext(Dispatchers.IO) { MineBoxRt.ensureLoaded() } }
    }

    fun onStorageReady() {
        storageReady = true
        refreshInstalled()
    }

    // ------------------------------------------------------------ 设置

    fun saveUsername(name: String) {
        val trimmed = name.trim().ifBlank { "Steve" }.take(16)
        updateSettings { it.copy(username = trimmed) }
    }

    fun setMemory(mb: Int) {
        updateSettings { it.copy(memoryMb = mb.coerceIn(512, 8192)) }
    }

    fun setJvmArgs(args: String) {
        updateSettings { it.copy(jvmArgs = args) }
    }

    fun setUseBmclapi(enabled: Boolean) {
        updateSettings { it.copy(useBmclapi = enabled) }
        loadManifest()
    }

    fun setCurseForgeKey(key: String) {
        updateSettings { it.copy(curseforgeApiKey = key.trim()) }
    }

    fun setControlScale(scale: Float) {
        updateSettings { it.copy(controlScale = scale.coerceIn(0.7f, 1.4f)) }
    }

    fun setControlAlpha(alpha: Float) {
        updateSettings { it.copy(controlAlpha = alpha.coerceIn(0.35f, 1f)) }
    }

    fun selectVersion(id: String) {
        updateSettings { it.copy(selectedVersionId = id) }
    }

    private fun updateSettings(transform: (AppSettings) -> AppSettings) {
        scope.launch { settingsStore.update(transform) }
    }

    // ------------------------------------------------------------ 版本

    fun refreshInstalled() {
        scope.launch {
            val list = withContext(Dispatchers.IO) { gameRepository.installedVersions() }
            _installed.value = list
        }
    }

    fun minecraftPathHint(): String = gameRepository.gameDir.absolutePath

    fun loadManifest() {
        scope.launch {
            _manifestLoading.value = true
            _manifestError.value = null
            try {
                _manifest.value = BmclApi(settings.value.useBmclapi).manifest()
            } catch (t: Throwable) {
                _manifestError.value = t.message ?: "版本清单加载失败"
            } finally {
                _manifestLoading.value = false
            }
        }
    }

    fun loadLoaderVersions(gameVersion: String, loader: LoaderType) {
        if (loader == LoaderType.VANILLA) {
            _loaderOptions.value = LoaderOptionsState(gameVersion = gameVersion, loader = loader)
            return
        }
        val current = _loaderOptions.value
        if (current.loading && current.gameVersion == gameVersion && current.loader == loader) return
        _loaderOptions.value = LoaderOptionsState(
            loading = true,
            gameVersion = gameVersion,
            loader = loader
        )
        scope.launch {
            try {
                val versions = when (loader) {
                    LoaderType.FABRIC -> FabricApi.loaders(gameVersion)
                    LoaderType.FORGE -> ForgeApi.forgeVersions(gameVersion)
                    LoaderType.NEOFORGE -> ForgeApi.neoForgeVersions(gameVersion)
                    LoaderType.VANILLA -> emptyList()
                }
                _loaderOptions.value = LoaderOptionsState(
                    versions = versions,
                    gameVersion = gameVersion,
                    loader = loader
                )
            } catch (t: Throwable) {
                _loaderOptions.value = LoaderOptionsState(
                    gameVersion = gameVersion,
                    loader = loader,
                    error = t.message ?: "加载器版本获取失败"
                )
            }
        }
    }

    fun install(gameVersion: String, loader: LoaderType, loaderVersion: String?) {
        if (_install.value.running) {
            toast("已有安装任务正在进行")
            return
        }
        if (!storageReady) {
            toast("请先授予文件访问权限")
            return
        }
        val title = if (loader == LoaderType.VANILLA) {
            "安装 Minecraft $gameVersion"
        } else {
            "安装 $gameVersion · ${loader.label}"
        }
        _install.value = InstallUiState(
            running = true,
            visible = true,
            title = title,
            stage = "准备中",
            progress = 0f
        )
        scope.launch {
            try {
                val version = gameRepository.install(
                    gameVersionId = gameVersion,
                    loader = loader,
                    loaderVersion = loaderVersion,
                    useMirror = settings.value.useBmclapi
                ) { stage, progress ->
                    _install.update { state ->
                        if (state.running) state.copy(stage = stage, progress = progress) else state
                    }
                }
                settingsStore.update { it.copy(selectedVersionId = version.id) }
                refreshInstalled()
                _install.update {
                    it.copy(
                        running = false,
                        done = true,
                        progress = 1f,
                        stage = "安装完成",
                        title = "安装完成 · ${version.displayName}"
                    )
                }
            } catch (t: Throwable) {
                _install.update {
                    it.copy(
                        running = false,
                        stage = "安装失败",
                        error = t.message ?: t.javaClass.simpleName
                    )
                }
            }
        }
    }

    fun dismissInstall() {
        if (_install.value.running) return
        _install.value = InstallUiState()
    }

    fun deleteVersion(version: InstalledVersion) {
        scope.launch {
            try {
                gameRepository.deleteVersion(version)
                if (settings.value.selectedVersionId == version.id) {
                    settingsStore.update { it.copy(selectedVersionId = "") }
                }
                refreshInstalled()
                toast("已删除 ${version.id}")
            } catch (t: Throwable) {
                toast("删除失败：${t.message}")
            }
        }
    }

    fun launch(version: InstalledVersion) {
        scope.launch {
            try {
                val plan = gameRepository.buildLaunchPlan(version, settings.value)
                if (!plan.runtimeReady) {
                    _launch.value = LaunchUiState(
                        title = "缺少游戏运行时",
                        message = gameRepository.runtimeHint(),
                        command = plan.displayCommand,
                        success = false
                    )
                } else {
                    _launch.value = LaunchUiState(
                        title = "正在启动",
                        message = "正在启动 ${version.id}，游戏运行中…\n退出后此处显示结果。",
                        command = plan.displayCommand,
                        success = true
                    )
                    val code = withContext(Dispatchers.IO) { gameRepository.startGame(plan) }
                    val logPath = plan.logFile?.absolutePath.orEmpty()
                    val detail = if (code == 0) {
                        "Minecraft 正常退出（exit code 0）。\n日志：$logPath"
                    } else {
                        "Minecraft 退出，code=$code。\n日志：$logPath\n\n" +
                            "若未渲染出画面：当前尚未集成 Android OpenGL 桥接层，" +
                            "JVM 会在初始化图形时退出。这是预期的——运行时层已就绪，渲染层待集成。"
                    }
                    _launch.value = LaunchUiState(
                        title = "游戏已退出",
                        message = detail,
                        command = plan.displayCommand,
                        success = code == 0
                    )
                }
            } catch (t: Throwable) {
                _launch.value = LaunchUiState(
                    title = "启动失败",
                    message = t.message ?: "未知错误",
                    command = null,
                    success = false
                )
            }
        }
    }

    fun dismissLaunch() {
        _launch.value = null
    }

    // ------------------------------------------------------------ 运行时

    fun refreshRuntime() {
        _runtime.update { it.copy(items = runtimeInstaller.list(), error = null) }
    }

    fun installRuntime(id: String) {
        if (_runtime.value.installing) return
        scope.launch {
            _runtime.update {
                it.copy(installing = true, installingId = id, stage = "准备", progress = 0f, error = null)
            }
            try {
                runtimeInstaller.install(id) { stage, p ->
                    _runtime.update { it.copy(stage = stage, progress = p) }
                }
                _runtime.update { it.copy(installing = false, stage = "", progress = 0f) }
                refreshRuntime()
                toast("运行时安装完成")
            } catch (t: Throwable) {
                _runtime.update { it.copy(installing = false, error = t.message ?: "安装失败") }
            }
        }
    }

    fun uninstallRuntime(id: String) {
        scope.launch {
            try {
                runtimeInstaller.uninstall(id)
                refreshRuntime()
                toast("已卸载运行时")
            } catch (t: Throwable) {
                toast("卸载失败：${t.message}")
            }
        }
    }

    // ------------------------------------------------------------ 模组

    fun setModSource(source: ModSource) {
        if (_mods.value.source == source) return
        _mods.update { it.copy(source = source, items = emptyList(), page = 0, searched = false) }
        searchMods()
    }

    fun setModQuery(query: String) {
        _mods.update { it.copy(query = query) }
    }

    fun setModLoader(loader: String) {
        if (_mods.value.loader == loader) return
        _mods.update { it.copy(loader = loader, items = emptyList(), page = 0) }
        searchMods()
    }

    fun setModGameVersion(version: String) {
        if (_mods.value.gameVersion == version) return
        _mods.update { it.copy(gameVersion = version, items = emptyList(), page = 0) }
        searchMods()
    }

    fun ensureInitialModSearch() {
        if (!_mods.value.searched && _mods.value.items.isEmpty()) searchMods()
    }

    fun searchMods() {
        val state = _mods.value
        if (state.loading) return
        scope.launch {
            _mods.update { it.copy(loading = true, error = null, missingApiKey = false) }
            try {
                val hits = modRepository.search(
                    source = state.source,
                    query = state.query,
                    loader = state.loader.ifBlank { null },
                    gameVersion = state.gameVersion.ifBlank { null },
                    apiKey = settings.value.curseforgeApiKey,
                    page = 0
                )
                _mods.update {
                    it.copy(loading = false, items = hits, page = 0, searched = true)
                }
            } catch (t: Throwable) {
                _mods.update {
                    it.copy(
                        loading = false,
                        searched = true,
                        error = t.message ?: "搜索失败",
                        missingApiKey = t is MissingCurseForgeKeyException
                    )
                }
            }
        }
    }

    fun loadMoreMods() {
        val state = _mods.value
        if (state.loading || state.loadingMore || state.items.isEmpty()) return
        scope.launch {
            _mods.update { it.copy(loadingMore = true) }
            try {
                val nextPage = state.page + 1
                val hits = modRepository.search(
                    source = state.source,
                    query = state.query,
                    loader = state.loader.ifBlank { null },
                    gameVersion = state.gameVersion.ifBlank { null },
                    apiKey = settings.value.curseforgeApiKey,
                    page = nextPage
                )
                _mods.update {
                    it.copy(
                        loadingMore = false,
                        page = nextPage,
                        items = it.items + hits.filter { hit -> it.items.none { old -> old.id == hit.id } }
                    )
                }
            } catch (t: Throwable) {
                _mods.update { it.copy(loadingMore = false, error = t.message) }
            }
        }
    }

    fun openModDetail(hit: ModHit) {
        val state = _mods.value
        _mods.update { it.copy(detail = ModDetailUiState(hit = hit, loading = true)) }
        scope.launch {
            try {
                val files = modRepository.files(
                    source = hit.source,
                    projectId = hit.id,
                    loader = state.loader.ifBlank { null },
                    gameVersion = state.gameVersion.ifBlank { null },
                    apiKey = settings.value.curseforgeApiKey
                )
                _mods.update {
                    val detail = it.detail
                    if (detail == null || detail.hit.id != hit.id) it
                    else it.copy(detail = detail.copy(loading = false, files = files))
                }
            } catch (t: Throwable) {
                _mods.update {
                    val detail = it.detail
                    if (detail == null || detail.hit.id != hit.id) it
                    else it.copy(detail = detail.copy(loading = false, error = t.message))
                }
            }
        }
    }

    fun closeModDetail() {
        _mods.update { it.copy(detail = null) }
    }

    fun installMod(file: ModFileInfo, version: InstalledVersion) {
        if (file.downloadUrl.isBlank()) {
            toast("该文件未开放第三方下载，请前往网页手动下载")
            return
        }
        val deferred = gameRepository.enqueueModDownload(file, version)
        deferred.invokeOnCompletion { cause ->
            if (cause == null) {
                toast("已安装 ${file.fileName} → ${version.id}")
                refreshInstalled()
            } else {
                toast("模组下载失败：${cause.message ?: "未知错误"}")
            }
        }
    }

    // ------------------------------------------------------------ 杂项

    fun clearFinishedDownloads() {
        downloadManager.clearFinished()
    }

    fun toast(message: String) {
        _messages.tryEmit(message)
    }
}
