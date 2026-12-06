package com.minebox.launcher.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.minebox.launcher.data.model.InstalledVersion
import com.minebox.launcher.data.model.LoaderType
import com.minebox.launcher.data.model.ManifestVersion
import com.minebox.launcher.data.model.VersionManifest
import com.minebox.launcher.ui.AppViewModel
import com.minebox.launcher.ui.LoaderOptionsState
import com.minebox.launcher.ui.components.EmptyState
import com.minebox.launcher.ui.components.LoaderBadge
import com.minebox.launcher.ui.theme.MineGreen
import com.minebox.launcher.ui.theme.MineSurface
import com.minebox.launcher.ui.theme.MineTextDim
import com.minebox.launcher.ui.toDateText

@Composable
fun VersionsScreen(vm: AppViewModel) {
    val installed by vm.installed.collectAsStateWithLifecycle()
    val manifest by vm.manifest.collectAsStateWithLifecycle()
    val manifestLoading by vm.manifestLoading.collectAsStateWithLifecycle()
    val manifestError by vm.manifestError.collectAsStateWithLifecycle()
    val loaderOptions by vm.loaderOptions.collectAsStateWithLifecycle()

    var showInstallSheet by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<InstalledVersion?>(null) }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("版本管理", style = MaterialTheme.typography.headlineMedium)
                        Text(
                            "原版 / Fabric / Forge / NeoForge",
                            style = MaterialTheme.typography.bodySmall,
                            color = MineTextDim
                        )
                    }
                    IconButton(onClick = vm::loadManifest) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "刷新版本清单")
                    }
                }
            }
            if (installed.isEmpty()) {
                item {
                    EmptyState(
                        icon = Icons.Rounded.SportsEsports,
                        title = "没有已安装的版本",
                        subtitle = "点击右下角 + 安装原版或加载器版本。",
                        actionText = "安装版本",
                        onAction = { showInstallSheet = true }
                    )
                }
            } else {
                items(installed, key = { it.id }) { version ->
                    VersionRow(
                        version = version,
                        onLaunch = { vm.launch(version) },
                        onDelete = { deleteTarget = version }
                    )
                }
            }
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MineSurface
                ) {
                    Column(Modifier.fillMaxWidth().padding(16.dp)) {
                        Text("游戏目录", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            vm.minecraftPathHint(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MineTextDim
                        )
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showInstallSheet = true },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp),
            containerColor = MineGreen,
            contentColor = Color(0xFF04250F)
        ) {
            Icon(Icons.Rounded.Add, contentDescription = "安装新版本")
        }
    }

    if (showInstallSheet) {
        InstallSheet(
            vm = vm,
            manifest = manifest,
            manifestLoading = manifestLoading,
            manifestError = manifestError,
            loaderOptions = loaderOptions,
            onDismiss = { showInstallSheet = false }
        )
    }

    deleteTarget?.let { version ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("删除版本") },
            text = {
                Text(
                    "将删除 ${version.id} 及其模组、配置，无法恢复。确定继续吗？",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        vm.deleteVersion(version)
                        deleteTarget = null
                    }
                ) { Text("删除", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("取消") }
            }
        )
    }
}

@Composable
private fun VersionRow(
    version: InstalledVersion,
    onLaunch: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(shape = RoundedCornerShape(22.dp), color = MineSurface) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .background(
                        MaterialTheme.colorScheme.primaryContainer,
                        RoundedCornerShape(16.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Rounded.SportsEsports,
                    contentDescription = null,
                    tint = MineGreen,
                    modifier = Modifier.size(26.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(version.gameVersion, style = MaterialTheme.typography.titleLarge)
                    Spacer(Modifier.width(8.dp))
                    LoaderBadge(version.loader)
                }
                Text(
                    version.displayName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MineTextDim,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    "${version.modCount} 个模组 · ${version.installedAt.toDateText()}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MineTextDim
                )
            }
            IconButton(onClick = onLaunch) {
                Icon(
                    Icons.Rounded.PlayArrow,
                    contentDescription = "启动",
                    tint = MineGreen
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Rounded.DeleteOutline,
                    contentDescription = "删除",
                    tint = MineTextDim
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun InstallSheet(
    vm: AppViewModel,
    manifest: VersionManifest?,
    manifestLoading: Boolean,
    manifestError: String?,
    loaderOptions: LoaderOptionsState,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var gameVersion by remember { mutableStateOf("") }
    var loader by remember { mutableStateOf(LoaderType.VANILLA) }
    var loaderVersion by remember { mutableStateOf<String?>(null) }
    var gameSearch by remember { mutableStateOf("") }
    var loaderMenu by remember { mutableStateOf(false) }

    LaunchedEffect(manifest) {
        if (gameVersion.isBlank()) {
            gameVersion = manifest?.latest?.release
                ?: manifest?.versions?.firstOrNull()?.id
                ?: ""
        }
    }
    LaunchedEffect(gameVersion, loader) {
        loaderVersion = null
        if (gameVersion.isNotBlank()) vm.loadLoaderVersions(gameVersion, loader)
    }
    LaunchedEffect(loaderOptions) {
        if (loader != LoaderType.VANILLA &&
            loaderVersion == null &&
            loaderOptions.loader == loader &&
            loaderOptions.gameVersion == gameVersion &&
            loaderOptions.versions.isNotEmpty()
        ) {
            loaderVersion = loaderOptions.versions.first()
        }
    }

    val releases = remember(manifest, gameSearch) {
        manifest?.versions
            ?.filter { it.type == "release" && (gameSearch.isBlank() || it.id.contains(gameSearch, true)) }
            ?.take(100)
            .orEmpty()
    }
    val canInstall = gameVersion.isNotBlank() &&
        (loader == LoaderType.VANILLA || !loaderVersion.isNullOrBlank())

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("安装新版本", style = MaterialTheme.typography.headlineSmall)
            Text(
                "游戏文件将下载到 mc-hello-qdq/.minecraft",
                style = MaterialTheme.typography.bodySmall,
                color = MineTextDim
            )

            OutlinedTextField(
                value = gameSearch,
                onValueChange = { gameSearch = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("搜索游戏版本") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) }
            )

            when {
                manifestLoading -> {
                    Column(Modifier.fillMaxWidth().padding(vertical = 24.dp)) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        Spacer(Modifier.height(8.dp))
                        Text("正在加载 BMCLAPI 版本清单…", style = MaterialTheme.typography.bodySmall, color = MineTextDim)
                    }
                }
                manifestError != null -> {
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Column(Modifier.fillMaxWidth().padding(14.dp)) {
                            Text("版本清单加载失败", style = MaterialTheme.typography.titleMedium)
                            Text(manifestError, style = MaterialTheme.typography.bodySmall)
                            TextButton(onClick = vm::loadManifest) { Text("重试") }
                        }
                    }
                }
                else -> {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(190.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(releases, key = { it.id }) { version ->
                            GameVersionRow(
                                version = version,
                                selected = version.id == gameVersion,
                                onClick = { gameVersion = version.id }
                            )
                        }
                    }
                }
            }

            Text("加载器", style = MaterialTheme.typography.titleMedium)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LoaderType.entries.forEach { type ->
                    FilterChip(
                        selected = loader == type,
                        onClick = { loader = type },
                        label = { Text(type.label) }
                    )
                }
            }

            if (loader != LoaderType.VANILLA) {
                Text("${loader.label} 版本", style = MaterialTheme.typography.titleMedium)
                Box {
                    OutlinedButton(
                        onClick = { loaderMenu = true },
                        enabled = !loaderOptions.loading
                    ) {
                        Text(
                            when {
                                loaderOptions.loading -> "加载中…"
                                !loaderVersion.isNullOrBlank() -> loaderVersion!!
                                loaderOptions.error != null -> "加载失败，点此重试"
                                else -> "选择 ${loader.label} 版本"
                            }
                        )
                        Icon(Icons.Rounded.ArrowDropDown, contentDescription = null)
                    }
                    DropdownMenu(
                        expanded = loaderMenu,
                        onDismissRequest = { loaderMenu = false }
                    ) {
                        loaderOptions.versions.take(50).forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option) },
                                onClick = {
                                    loaderVersion = option
                                    loaderMenu = false
                                },
                                trailingIcon = {
                                    if (option == loaderVersion) {
                                        Icon(Icons.Rounded.KeyboardArrowRight, contentDescription = null)
                                    }
                                }
                            )
                        }
                    }
                }
                if (loaderOptions.error != null) {
                    Text(
                        loaderOptions.error,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                    TextButton(onClick = { vm.loadLoaderVersions(gameVersion, loader) }) {
                        Text("重新加载")
                    }
                } else if (!loaderOptions.loading && loaderOptions.versions.isEmpty()) {
                    Text(
                        "该游戏版本没有可用的 ${loader.label} 版本。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MineTextDim
                    )
                }
                if (loader == LoaderType.FORGE || loader == LoaderType.NEOFORGE) {
                    Text(
                        "提示：Forge / NeoForge 安装需要内置 Java 运行时执行安装处理器。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MineTextDim
                    )
                }
            }

            Spacer(Modifier.height(4.dp))
            Button(
                onClick = {
                    vm.install(
                        gameVersion = gameVersion,
                        loader = loader,
                        loaderVersion = if (loader == LoaderType.VANILLA) null else loaderVersion
                    )
                    onDismiss()
                },
                enabled = canInstall,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp)
            ) {
                Text("开始安装")
            }
            Text(
                "下载源：BMCLAPI · 加载器源：Fabric Meta / Forge Maven / NeoForge Maven",
                style = MaterialTheme.typography.labelSmall,
                color = MineTextDim
            )
        }
    }
}

@Composable
private fun GameVersionRow(
    version: ManifestVersion,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer else MineSurface
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                version.id,
                style = MaterialTheme.typography.titleMedium,
                color = if (selected) MineGreen else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            if (selected) {
                Text("已选择", style = MaterialTheme.typography.labelSmall, color = MineGreen)
            }
        }
    }
}
