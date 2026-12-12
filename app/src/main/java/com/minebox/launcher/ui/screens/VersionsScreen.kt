package com.minebox.launcher.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.minebox.launcher.data.model.LoaderType
import com.minebox.launcher.ui.AppViewModel
import com.minebox.launcher.ui.components.EmptyState
import com.minebox.launcher.ui.components.LoaderBadge
import com.minebox.launcher.ui.components.PageHeader
import com.minebox.launcher.ui.components.SectionCard
import kotlinx.coroutines.launch

@Composable
fun VersionsScreen(vm: AppViewModel, onLaunch: (String) -> Unit) {
    val installed by vm.installed.collectAsState()
    var showSheet by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        PageHeader(
            "版本",
            "已安装的 Minecraft 版本",
            actions = {
                Button(onClick = { showSheet = true }, shape = RoundedCornerShape(14.dp)) {
                    Icon(Icons.Rounded.Add, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("安装版本")
                }
            }
        )
        Box(Modifier.fillMaxSize()) {
            if (installed.isEmpty()) {
                EmptyState("还没有安装版本，点右上角「安装版本」")
            } else {
                LazyColumn(Modifier.fillMaxSize().padding(vertical = 6.dp)) {
                    items(installed, key = { it.id }) { v ->
                        SectionCard {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(v.id, fontWeight = FontWeight.Medium, style = MaterialTheme.typography.titleMedium)
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        LoaderBadge(v.loader)
                                        Spacer(Modifier.padding(4.dp))
                                        Text(
                                            "MC ${v.gameVersion}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                IconButton(onClick = { onLaunch(v.id) }) {
                                    Icon(Icons.Rounded.PlayArrow, "启动", tint = MaterialTheme.colorScheme.primary)
                                }
                                IconButton(onClick = { vm.deleteVersion(v.id) }) {
                                    Icon(Icons.Rounded.Delete, "删除", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                    item { Spacer(Modifier.height(16.dp)) }
                }
            }
        }
    }

    if (showSheet) InstallSheet(vm, onDismiss = { showSheet = false })
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun InstallSheet(vm: AppViewModel, onDismiss: () -> Unit) {
    val sheetState = rememberModalBottomSheetState()
    val scope = rememberCoroutineScope()
    val manifest by vm.manifestVersions.collectAsState()
    val loadingManifest by vm.manifestLoading.collectAsState()
    val loaderOptions by vm.loaderOptions.collectAsState()

    var gameFilter by remember { mutableStateOf("") }
    var selectedGame by remember { mutableStateOf<String?>(null) }
    var selectedLoader by remember { mutableStateOf(LoaderType.VANILLA) }
    var selectedLoaderVersion by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) { vm.loadManifest() }
    LaunchedEffect(selectedGame) {
        val g = selectedGame
        if (g != null) {
            selectedLoaderVersion = null
            vm.loadLoaderVersions(g)
        }
    }

    val loaderVersions = when (selectedLoader) {
        LoaderType.VANILLA -> emptyList()
        LoaderType.FABRIC -> loaderOptions.fabricVersions
        LoaderType.FORGE -> loaderOptions.forgeVersions
        LoaderType.NEOFORGE -> loaderOptions.neoForgeVersions
    }

    LaunchedEffect(loaderVersions, selectedLoader) {
        if (selectedLoader != LoaderType.VANILLA && selectedLoaderVersion == null && loaderVersions.isNotEmpty()) {
            selectedLoaderVersion = loaderVersions.first()
        }
        if (selectedLoader == LoaderType.VANILLA) selectedLoaderVersion = null
    }

    val filteredGames = remember(gameFilter, manifest) {
        if (gameFilter.isBlank()) manifest else manifest.filter { it.contains(gameFilter, ignoreCase = true) }
    }
    val canInstall = selectedGame != null &&
        (selectedLoader == LoaderType.VANILLA || selectedLoaderVersion != null)

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Text("安装新版本", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(12.dp))

            Text("游戏版本", style = MaterialTheme.typography.labelLarge)
            OutlinedTextField(
                value = gameFilter,
                onValueChange = { gameFilter = it },
                placeholder = { Text("搜索，如 1.20.1") },
                modifier = Modifier.fillMaxWidth()
            )
            if (loadingManifest) Text("加载版本列表中...", color = MaterialTheme.colorScheme.onSurfaceVariant)
            LazyColumn(Modifier.heightIn(max = 160.dp).fillMaxWidth()) {
                items(filteredGames) { id ->
                    val sel = id == selectedGame
                    Row(
                        Modifier.fillMaxWidth()
                            .clickable { selectedGame = id }
                            .background(if (sel) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                            .padding(horizontal = 8.dp, vertical = 10.dp)
                    ) {
                        Text(
                            id,
                            color = if (sel) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            Text("加载器", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LoaderType.entries.forEach { loader ->
                    FilterChip(
                        selected = selectedLoader == loader,
                        onClick = { selectedLoader = loader },
                        label = { Text(loader.displayName) }
                    )
                }
            }

            if (selectedLoader != LoaderType.VANILLA) {
                Spacer(Modifier.height(12.dp))
                Text("加载器版本", style = MaterialTheme.typography.labelLarge)
                when {
                    loaderOptions.loading -> Text("加载中...", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    loaderVersions.isEmpty() -> {
                        Text("没有可用的 ${selectedLoader.displayName} 版本", color = MaterialTheme.colorScheme.error)
                        loaderOptions.error?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                    }
                    else -> LazyColumn(Modifier.heightIn(max = 150.dp).fillMaxWidth()) {
                        items(loaderVersions.take(50)) { lv ->
                            val sel = lv == selectedLoaderVersion
                            Row(
                                Modifier.fillMaxWidth()
                                    .clickable { selectedLoaderVersion = lv }
                                    .background(if (sel) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                                    .padding(horizontal = 8.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    lv,
                                    color = if (sel) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) { Text("取消") }
                Button(
                    onClick = {
                        val g = selectedGame ?: return@Button
                        vm.doInstall(g, selectedLoader, selectedLoaderVersion)
                        scope.launch { sheetState.hide() }
                        onDismiss()
                    },
                    enabled = canInstall,
                    modifier = Modifier.weight(1f)
                ) { Text("安装") }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}
