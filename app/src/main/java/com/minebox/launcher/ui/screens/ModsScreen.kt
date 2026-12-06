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
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.minebox.launcher.data.model.InstalledVersion
import com.minebox.launcher.data.model.LoaderType
import com.minebox.launcher.data.model.ModFileInfo
import com.minebox.launcher.data.model.ModHit
import com.minebox.launcher.data.model.ModSource
import com.minebox.launcher.ui.AppViewModel
import com.minebox.launcher.ui.ModDetailUiState
import com.minebox.launcher.ui.components.EmptyState
import com.minebox.launcher.ui.components.LoaderBadge
import com.minebox.launcher.ui.components.SourceBadge
import com.minebox.launcher.ui.theme.MineGreen
import com.minebox.launcher.ui.theme.MineSurface
import com.minebox.launcher.ui.theme.MineSurfaceHigh
import com.minebox.launcher.ui.theme.MineTextDim
import com.minebox.launcher.ui.toCountText
import com.minebox.launcher.ui.toSizeText

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModsScreen(vm: AppViewModel, onOpenSettings: () -> Unit) {
    val mods by vm.mods.collectAsStateWithLifecycle()
    val installed by vm.installed.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val uriHandler = LocalUriHandler.current

    var targetId by remember { mutableStateOf("") }
    var targetMenu by remember { mutableStateOf(false) }
    val target = installed.firstOrNull { it.id == targetId }
        ?: installed.firstOrNull { it.id == settings.selectedVersionId }
        ?: installed.firstOrNull()

    LaunchedEffect(Unit) {
        vm.ensureInitialModSearch()
    }
    LaunchedEffect(target?.id) {
        val current = target ?: return@LaunchedEffect
        if (mods.gameVersion.isBlank() && current.gameVersion.isNotBlank()) {
            vm.setModGameVersion(current.gameVersion)
        }
        if (mods.gameVersion.isBlank()) {
            vm.ensureInitialModSearch()
        }
    }

    val gameVersions = remember(installed, mods.gameVersion) {
        (installed.map { it.gameVersion } + mods.gameVersion)
            .filter { it.isNotBlank() }
            .distinct()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column {
                Text("模组仓库", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "Modrinth 与 CurseForge",
                    style = MaterialTheme.typography.bodySmall,
                    color = MineTextDim
                )
            }
        }

        item {
            Surface(shape = RoundedCornerShape(18.dp), color = MineSurface) {
                Column(Modifier.fillMaxWidth().padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("安装到", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.width(10.dp))
                        Box {
                            OutlinedButton(onClick = { targetMenu = true }) {
                                Text(
                                    target?.displayName ?: "未选择版本",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Icon(Icons.Rounded.ArrowDropDown, contentDescription = null)
                            }
                            DropdownMenu(
                                expanded = targetMenu,
                                onDismissRequest = { targetMenu = false }
                            ) {
                                installed.forEach { version ->
                                    DropdownMenuItem(
                                        text = {
                                            Column {
                                                Text(version.gameVersion)
                                                Text(
                                                    version.displayName,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MineTextDim
                                                )
                                            }
                                        },
                                        onClick = {
                                            targetId = version.id
                                            vm.selectVersion(version.id)
                                            targetMenu = false
                                            vm.setModGameVersion(version.gameVersion)
                                            if (version.loader != LoaderType.VANILLA) {
                                                vm.setModLoader(version.loader.modrinthName ?: "fabric")
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        if (target == null) {
                            "还没有安装版本，模组无法写入 mods 目录。"
                        } else {
                            "文件将下载到 ${target.id}/mods/ · 加载器 ${target.loader.label}"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MineTextDim
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ModSource.entries.forEach { source ->
                    FilterChip(
                        selected = mods.source == source,
                        onClick = { vm.setModSource(source) },
                        label = { Text(source.label) }
                    )
                }
            }
        }

        item {
            OutlinedTextField(
                value = mods.query,
                onValueChange = vm::setModQuery,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                placeholder = { Text("搜索模组，例如 Sodium / JEI") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    IconButton(onClick = vm::searchMods) {
                        Icon(Icons.Rounded.Search, contentDescription = "搜索")
                    }
                }
            )
        }

        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    "fabric" to "Fabric",
                    "forge" to "Forge",
                    "neoforge" to "NeoForge",
                    "quilt" to "Quilt"
                ).forEach { (key, label) ->
                    FilterChip(
                        selected = mods.loader == key,
                        onClick = { vm.setModLoader(key) },
                        label = { Text(label) }
                    )
                }
            }
        }

        if (gameVersions.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "版本",
                        style = MaterialTheme.typography.labelMedium,
                        color = MineTextDim
                    )
                    gameVersions.forEach { version ->
                        FilterChip(
                            selected = mods.gameVersion == version,
                            onClick = { vm.setModGameVersion(version) },
                            label = { Text(version) }
                        )
                    }
                }
            }
        }

        if (mods.loading) {
            item {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
        }

        if (mods.missingApiKey) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(18.dp)
                ) {
                    Column(Modifier.fillMaxWidth().padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("CurseForge 需要 API Key", style = MaterialTheme.typography.titleMedium)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "在 CurseForge 控制台申请 key 后填入设置即可搜索。Modrinth 不需要 key。",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Spacer(Modifier.height(8.dp))
                        Row {
                            Button(onClick = onOpenSettings) { Text("去设置") }
                            Spacer(Modifier.width(8.dp))
                            TextButton(
                                onClick = {
                                    runCatching { uriHandler.openUri("https://console.curseforge.com/") }
                                }
                            ) { Text("申请 Key") }
                        }
                    }
                }
            }
        }

        if (mods.error != null && !mods.missingApiKey) {
            item {
                Surface(shape = RoundedCornerShape(16.dp), color = MineSurface) {
                    Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            mods.error ?: "",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = vm::searchMods) { Text("重试") }
                    }
                }
            }
        }

        items(mods.items, key = { it.source.name + it.id }) { hit ->
            ModCard(hit = hit, onOpen = { vm.openModDetail(hit) })
        }

        if (mods.items.isNotEmpty()) {
            item {
                OutlinedButton(
                    onClick = vm::loadMoreMods,
                    enabled = !mods.loadingMore,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (mods.loadingMore) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    Text("加载更多")
                }
            }
        }

        if (mods.searched && !mods.loading && mods.items.isEmpty() && mods.error == null && !mods.missingApiKey) {
            item {
                EmptyState(
                    icon = Icons.Rounded.Extension,
                    title = "没有找到模组",
                    subtitle = "换一个关键词，或检查加载器 / 游戏版本筛选。"
                )
            }
        }

        if (target == null) {
            item {
                Text(
                    "提示：先安装一个游戏版本，才能把模组写入对应的 mods 目录。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MineTextDim
                )
            }
        }
    }

    mods.detail?.let { detail ->
        ModalBottomSheet(
            onDismissRequest = vm::closeModDetail,
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            ModDetailContent(
                detail = detail,
                target = target,
                onInstall = { file ->
                    val version = target
                    if (version == null) {
                        vm.toast("请先安装一个游戏版本")
                    } else {
                        vm.installMod(file, version)
                    }
                }
            )
        }
    }
}

@Composable
private fun ModCard(hit: ModHit, onOpen: () -> Unit) {
    Surface(onClick = onOpen, shape = RoundedCornerShape(18.dp), color = MineSurface) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MineSurfaceHigh),
                contentAlignment = Alignment.Center
            ) {
                if (!hit.iconUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = hit.iconUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        Icons.Rounded.Extension,
                        contentDescription = null,
                        tint = MineGreen
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        hit.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(6.dp))
                    SourceBadge(hit.source)
                }
                Spacer(Modifier.height(2.dp))
                Text(
                    hit.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MineTextDim,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "↓ ${hit.downloads.toCountText()} · ${hit.author.ifBlank { "未知作者" }}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MineTextDim
                )
            }
        }
    }
}

@Composable
private fun ModDetailContent(
    detail: ModDetailUiState,
    target: InstalledVersion?,
    onInstall: (ModFileInfo) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(RoundedCornerShape(15.dp))
                    .background(MineSurfaceHigh),
                contentAlignment = Alignment.Center
            ) {
                if (!detail.hit.iconUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = detail.hit.iconUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(Icons.Rounded.Extension, contentDescription = null, tint = MineGreen)
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        detail.hit.title,
                        style = MaterialTheme.typography.headlineSmall,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    SourceBadge(detail.hit.source)
                }
                Text(
                    "${detail.hit.author.ifBlank { "未知作者" }} · ↓ ${detail.hit.downloads.toCountText()}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MineTextDim
                )
            }
        }

        Text(
            detail.hit.description,
            style = MaterialTheme.typography.bodyMedium,
            color = MineTextDim
        )

        if (detail.hit.categories.isNotEmpty()) {
            Text(
                detail.hit.categories.take(6).joinToString(" · "),
                style = MaterialTheme.typography.labelSmall,
                color = MineTextDim
            )
        }

        Text(
            if (target == null) "尚未选择安装目标" else "安装到 ${target.id}/mods/",
            style = MaterialTheme.typography.labelSmall,
            color = MineTextDim
        )

        Spacer(Modifier.height(2.dp))
        Text("可用文件", style = MaterialTheme.typography.titleMedium)

        when {
            detail.loading -> {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp),
                    horizontalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                }
            }
            detail.error != null -> {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(
                        detail.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
            detail.files.isEmpty() -> {
                Text(
                    "当前筛选条件下没有文件，试试切换游戏版本或加载器。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MineTextDim
                )
            }
            else -> {
                detail.files.take(30).forEach { file ->
                    ModFileRow(file = file, onInstall = { onInstall(file) })
                }
            }
        }
    }
}

@Composable
private fun ModFileRow(file: ModFileInfo, onInstall: () -> Unit) {
    Surface(shape = RoundedCornerShape(14.dp), color = MineSurfaceHigh) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    file.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    file.gameVersions.take(4).joinToString(" · ").ifBlank { "通用" },
                    style = MaterialTheme.typography.labelSmall,
                    color = MineTextDim,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ReleaseBadge(file.releaseType)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        file.fileSize.toSizeText(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MineTextDim
                    )
                }
            }
            if (file.downloadUrl.isBlank()) {
                Icon(
                    Icons.Rounded.OpenInNew,
                    contentDescription = "仅网页下载",
                    tint = MineTextDim,
                    modifier = Modifier.size(20.dp)
                )
            } else {
                IconButton(onClick = onInstall) {
                    Icon(Icons.Rounded.Download, contentDescription = "下载", tint = MineGreen)
                }
            }
        }
    }
}

@Composable
private fun ReleaseBadge(type: String) {
    val (label, color) = when (type.lowercase()) {
        "beta" -> "Beta" to MaterialTheme.colorScheme.tertiary
        "alpha" -> "Alpha" to MaterialTheme.colorScheme.error
        else -> "Release" to MineGreen
    }
    Surface(color = color.copy(alpha = 0.14f), shape = RoundedCornerShape(6.dp)) {
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = color,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
        )
    }
}
