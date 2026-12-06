package com.minebox.launcher.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Gamepad
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.minebox.launcher.data.model.InstalledVersion
import com.minebox.launcher.data.store.AppSettings
import com.minebox.launcher.ui.AppViewModel
import com.minebox.launcher.ui.components.EmptyState
import com.minebox.launcher.ui.components.LoaderBadge
import com.minebox.launcher.ui.components.StatTile
import com.minebox.launcher.ui.theme.MineGreen
import com.minebox.launcher.ui.theme.MineSurface
import com.minebox.launcher.ui.theme.MineSurfaceHigh
import com.minebox.launcher.ui.theme.MineTextDim

@Composable
fun HomeScreen(
    vm: AppViewModel,
    onOpenVersions: () -> Unit,
    onOpenMods: () -> Unit,
    onOpenControls: () -> Unit
) {
    val installed by vm.installed.collectAsStateWithLifecycle()
    val settings by vm.settings.collectAsStateWithLifecycle()
    val selected = installed.firstOrNull { it.id == settings.selectedVersionId }
        ?: installed.firstOrNull()
    var showAccountDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp)
            .padding(top = 14.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    "MineBox",
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "我的世界 · 手机启动器",
                    style = MaterialTheme.typography.bodySmall,
                    color = MineTextDim
                )
            }
            AccountChip(settings.username) { showAccountDialog = true }
        }

        HeroCard(
            version = selected,
            memoryMb = settings.memoryMb,
            onLaunch = { selected?.let(vm::launch) },
            onManage = onOpenVersions
        )

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile(
                icon = Icons.Rounded.Inventory2,
                value = "${installed.size}",
                label = "已安装版本",
                modifier = Modifier.weight(1f)
            )
            StatTile(
                icon = Icons.Rounded.Extension,
                value = "${installed.sumOf { it.modCount }}",
                label = "模组文件",
                modifier = Modifier.weight(1f)
            )
            StatTile(
                icon = Icons.Rounded.Memory,
                value = "${settings.memoryMb}",
                label = "内存 MB",
                modifier = Modifier.weight(1f)
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            QuickAction("版本", "安装 / 管理", Icons.Rounded.GridView, onOpenVersions, Modifier.weight(1f))
            QuickAction("模组", "Modrinth / CF", Icons.Rounded.Extension, onOpenMods, Modifier.weight(1f))
            QuickAction("控件", "触屏布局", Icons.Rounded.Gamepad, onOpenControls, Modifier.weight(1f))
        }

        if (installed.isNotEmpty()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "最近版本",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    "共 ${installed.size} 个",
                    style = MaterialTheme.typography.bodySmall,
                    color = MineTextDim
                )
            }
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                installed.take(8).forEach { version ->
                    VersionMiniCard(
                        version = version,
                        isSelected = version.id == selected?.id,
                        onSelect = { vm.selectVersion(version.id) },
                        onLaunch = { vm.launch(version) }
                    )
                }
            }
        } else {
            EmptyState(
                icon = Icons.Rounded.Inventory2,
                title = "还没有安装游戏版本",
                subtitle = "从 BMCLAPI 下载原版，或安装 Fabric / Forge / NeoForge。",
                actionText = "去安装版本",
                onAction = onOpenVersions
            )
        }

        Text(
            "下载源 BMCLAPI · 模组 Modrinth / CurseForge · 加载器 Fabric / Forge / NeoForge",
            style = MaterialTheme.typography.labelSmall,
            color = MineTextDim,
            modifier = Modifier.fillMaxWidth(),
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
    }

    if (showAccountDialog) {
        AccountDialog(
            username = settings.username,
            onDismiss = { showAccountDialog = false },
            onSave = {
                vm.saveUsername(it)
                showAccountDialog = false
            }
        )
    }
}

@Composable
private fun AccountChip(username: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = MineSurface
    ) {
        Row(
            modifier = Modifier.padding(start = 6.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .background(Brush.linearGradient(listOf(MineGreen, Color(0xFF2FA85A))), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    username.take(1).uppercase(),
                    color = Color(0xFF04250F),
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
            }
            Spacer(Modifier.width(8.dp))
            Text(username, style = MaterialTheme.typography.labelLarge, maxLines = 1)
            Spacer(Modifier.width(4.dp))
            Icon(
                Icons.Rounded.Edit,
                contentDescription = "修改用户名",
                tint = MineTextDim,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

@Composable
private fun HeroCard(
    version: InstalledVersion?,
    memoryMb: Int,
    onLaunch: () -> Unit,
    onManage: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF1E4A33), Color(0xFF0F241B))
                ),
                RoundedCornerShape(28.dp)
            )
            .padding(20.dp)
    ) {
        Icon(
            Icons.Rounded.ViewInAr,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .size(86.dp)
                .alpha(0.10f)
        )
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "当前版本",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color(0xFF9FD8B3)
                )
                Spacer(Modifier.weight(1f))
                LoaderBadge(version?.loader ?: com.minebox.launcher.data.model.LoaderType.VANILLA)
            }
            Spacer(Modifier.height(10.dp))
            Text(
                version?.gameVersion ?: "未安装版本",
                style = MaterialTheme.typography.displaySmall,
                color = Color.White
            )
            Text(
                version?.displayName ?: "先去安装一个游戏版本",
                style = MaterialTheme.typography.bodyMedium,
                color = Color(0xFFB7D8C4),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(18.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Button(
                    onClick = onLaunch,
                    enabled = version != null,
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(if (version != null) "启动游戏" else "暂无版本")
                }
                Spacer(Modifier.width(10.dp))
                OutlinedButton(
                    onClick = onManage,
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text("管理版本")
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                "分配内存 $memoryMb MB · 离线账户",
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFF8FB9A1)
            )
        }
    }
}

@Composable
private fun QuickAction(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = MineSurface
    ) {
        Column(Modifier.padding(14.dp)) {
            Icon(icon, contentDescription = null, tint = MineGreen, modifier = Modifier.size(20.dp))
            Spacer(Modifier.height(10.dp))
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(
                subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MineTextDim,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun VersionMiniCard(
    version: InstalledVersion,
    isSelected: Boolean,
    onSelect: () -> Unit,
    onLaunch: () -> Unit
) {
    Surface(
        onClick = onSelect,
        shape = RoundedCornerShape(18.dp),
        color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MineSurface
    ) {
        Column(Modifier.width(190.dp).padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                LoaderBadge(version.loader)
                Spacer(Modifier.weight(1f))
                if (isSelected) {
                    Text(
                        "当前",
                        style = MaterialTheme.typography.labelSmall,
                        color = MineGreen
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                version.gameVersion,
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                version.id,
                style = MaterialTheme.typography.labelSmall,
                color = MineTextDim,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${version.modCount} 个模组",
                    style = MaterialTheme.typography.labelSmall,
                    color = MineTextDim,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onLaunch, modifier = Modifier.size(30.dp)) {
                    Icon(
                        Icons.Rounded.PlayArrow,
                        contentDescription = "启动",
                        tint = MineGreen,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun AccountDialog(
    username: String,
    onDismiss: () -> Unit,
    onSave: (String) -> Unit
) {
    var value by remember(username) { mutableStateOf(username) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("离线账户") },
        text = {
            Column {
                Text(
                    "Minecraft 离线登录用户名，最多 16 个字符。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MineTextDim
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = value,
                    onValueChange = { if (it.length <= 16) value = it },
                    singleLine = true,
                    label = { Text("用户名") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(value) }) { Text("保存") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        }
    )
}
