package com.minebox.launcher.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.minebox.launcher.data.model.LoaderType
import com.minebox.launcher.data.model.ModHit
import com.minebox.launcher.data.model.ModSource
import com.minebox.launcher.ui.AppViewModel
import com.minebox.launcher.ui.components.EmptyState
import com.minebox.launcher.ui.components.PageHeader
import com.minebox.launcher.ui.components.SourceBadge
import com.minebox.launcher.ui.toCountText
import com.minebox.launcher.ui.toDateText
import com.minebox.launcher.ui.toSizeText
import kotlinx.coroutines.launch

private val commonGameVersions = listOf(
    "1.21.1", "1.21", "1.20.4", "1.20.1", "1.20", "1.19.2", "1.18.2", "1.16.5", "1.12.2"
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ModsScreen(vm: AppViewModel) {
    val state by vm.mods.collectAsState()
    val installed by vm.installed.collectAsState()

    var selectedSource by remember { mutableStateOf(ModSource.MODRINTH) }
    var selectedLoader by remember { mutableStateOf<LoaderType?>(null) }
    var selectedGame by remember { mutableStateOf<String?>(null) }
    var query by remember { mutableStateOf("") }
    var detailHit by remember { mutableStateOf<ModHit?>(null) }

    fun doSearch(reset: Boolean = true) = vm.searchMods(query, selectedSource, selectedLoader, selectedGame, reset)

    LaunchedEffect(selectedSource, selectedLoader, selectedGame) { doSearch(true) }

    Column(Modifier.fillMaxSize()) {
        PageHeader("模组", "从 Modrinth 或 CurseForge 下载")
        TabRow(selectedTabIndex = ModSource.entries.indexOf(selectedSource)) {
            ModSource.entries.forEach { src ->
                Tab(selected = selectedSource == src, onClick = { selectedSource = src }, text = { Text(src.displayName) })
            }
        }

        Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("搜索模组") },
                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { doSearch(true) })
            )
            Spacer(Modifier.height(4.dp))
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("加载器", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FilterChip(selected = selectedLoader == null, onClick = { selectedLoader = null }, label = { Text("全部") })
                LoaderType.entries.filter { it != LoaderType.VANILLA }.forEach { l ->
                    FilterChip(selected = selectedLoader == l, onClick = { selectedLoader = l }, label = { Text(l.displayName) })
                }
            }
            Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("版本", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FilterChip(selected = selectedGame == null, onClick = { selectedGame = null }, label = { Text("全部") })
                commonGameVersions.forEach { g ->
                    FilterChip(selected = selectedGame == g, onClick = { selectedGame = g }, label = { Text(g) })
                }
            }
        }

        state.error?.let {
            Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 12.dp))
        }

        when {
            state.loading && state.hits.isEmpty() -> BoxCentered { CircularProgressIndicator() }
            state.hits.isEmpty() -> EmptyState("没有找到模组")
            else -> LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
                items(state.hits, key = { "${it.source}-${it.id}" }) { hit ->
                    ModCard(hit) { detailHit = hit }
                }
                if (state.loading) item { BoxCentered { CircularProgressIndicator(Modifier.size(28.dp)) } }
                item {
                    TextButton(
                        onClick = { vm.loadMoreMods() },
                        enabled = !state.loading && (state.total == 0 || state.offset < state.total),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("加载更多") }
                }
                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }

    detailHit?.let { hit ->
        ModDetailSheet(hit, vm, installed.map { it.id }, onDismiss = { detailHit = null })
    }
}

@Composable
private fun ModCard(hit: ModHit, onClick: () -> Unit) {
    Card(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp).clickable(onClick = onClick)) {
        Row(Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            AsyncImage(
                model = hit.iconUrl,
                contentDescription = null,
                modifier = Modifier.size(48.dp).clip(RoundedCornerShape(8.dp)),
                contentScale = ContentScale.Crop
            )
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(hit.title, fontWeight = FontWeight.Medium, maxLines = 1)
                Text(
                    hit.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SourceBadge(hit.source)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "${hit.author} · ${hit.downloads.toCountText()} 下载",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ModDetailSheet(
    hit: ModHit,
    vm: AppViewModel,
    targetOptions: List<String>,
    onDismiss: () -> Unit
) {
    val state by vm.mods.collectAsState()
    val sheetState = rememberModalBottomSheetState()
    val scope = rememberCoroutineScope()
    var targetId by remember { mutableStateOf(targetOptions.firstOrNull() ?: "") }

    LaunchedEffect(hit) { vm.openModDetail(hit) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(Modifier.fillMaxWidth().padding(16.dp)) {
            Text(hit.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(hit.author, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))

            if (targetOptions.isEmpty()) {
                Text("请先安装一个游戏版本，模组将下载到该版本的 mods 目录", color = MaterialTheme.colorScheme.error)
            } else {
                Text("安装到版本", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    targetOptions.forEach { id ->
                        FilterChip(selected = targetId == id, onClick = { targetId = id }, label = { Text(id) })
                    }
                }
            }
            Spacer(Modifier.height(8.dp))

            when {
                state.filesLoading -> BoxCentered { CircularProgressIndicator() }
                state.files.isEmpty() -> Text("没有可用文件（可能需要在 CurseForge 网页端下载）")
                else -> LazyColumn(Modifier.heightIn(max = 320.dp).fillMaxWidth()) {
                    items(state.files, key = { it.name + it.version }) { f ->
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(f.name, fontWeight = FontWeight.Medium, maxLines = 1)
                                Text(
                                    "${f.version} · ${f.size.toSizeText()} · ${f.date.toDateText()}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (f.url == null) {
                                Text("无直链", style = MaterialTheme.typography.bodySmall)
                            } else {
                                IconButton(
                                    onClick = {
                                        if (targetId.isNotBlank()) {
                                            vm.installMod(f, targetId)
                                            scope.launch { sheetState.hide() }
                                            onDismiss()
                                        }
                                    },
                                    enabled = targetId.isNotBlank()
                                ) { Icon(Icons.Rounded.Download, "下载") }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun BoxCentered(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) { content() }
}
