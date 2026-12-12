package com.minebox.launcher.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.minebox.launcher.data.model.InstalledVersion
import com.minebox.launcher.data.runtime.RuntimeStatus
import com.minebox.launcher.data.store.Settings
import com.minebox.launcher.ui.AppViewModel
import com.minebox.launcher.ui.components.InfoChip
import com.minebox.launcher.ui.components.KeyValueRow
import com.minebox.launcher.ui.components.LoaderBadge
import com.minebox.launcher.ui.components.SectionCard
import com.minebox.launcher.ui.theme.AccentGreen
import com.minebox.launcher.ui.theme.Surface2
import com.minebox.launcher.ui.theme.WarnAmber
import com.minebox.launcher.ui.toSizeText

@Composable
fun HomeScreen(vm: AppViewModel, onLaunch: (String) -> Unit, onNav: (String) -> Unit) {
    val installed by vm.installed.collectAsState()
    val settings by vm.settings.collectAsState()
    val runtime by vm.runtimeStatus.collectAsState()

    val current = installed.firstOrNull { it.id == settings.selectedVersionId }
        ?: installed.firstOrNull()

    Row(
        Modifier.fillMaxSize().padding(horizontal = 18.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        HeroPanel(
            current = current,
            settings = settings,
            runtime = runtime,
            hasVersions = installed.isNotEmpty(),
            onLaunch = current?.let { v -> { vm.setSelectedVersionId(v.id); onLaunch(v.id) } } ?: {},
            onNav = onNav,
            modifier = Modifier.weight(1.3f).fillMaxHeight()
        )
        LazyColumn(Modifier.weight(1f).fillMaxHeight()) {
            item {
                SectionCard("已安装版本") {
                    if (installed.isEmpty()) {
                        Text(
                            "还没有安装任何版本",
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(10.dp))
                        Button(onClick = { onNav("versions") }) { Text("去安装版本") }
                    } else {
                        installed.forEach { v ->
                            InstalledRow(
                                version = v,
                                selected = v.id == current?.id,
                                onLaunch = { vm.setSelectedVersionId(v.id); onLaunch(v.id) }
                            )
                        }
                    }
                }
            }
            item {
                SectionCard("运行环境") {
                    if (runtime.installed) {
                        KeyValueRow("Java", runtime.javaVersion ?: "已安装")
                        KeyValueRow("架构", runtime.abi)
                        KeyValueRow("占用", runtime.sizeBytes.toSizeText())
                    } else {
                        Text("尚未安装 Java 运行时，无法启动游戏", color = WarnAmber)
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(onClick = { onNav("settings") }) { Text("去安装运行时") }
                    }
                }
            }
            item {
                SectionCard("路径") {
                    KeyValueRow("游戏目录", vm.minecraftPathHint())
                    KeyValueRow("日志", vm.logsPath())
                    KeyValueRow("玩家名", settings.username.ifBlank { "Steve" })
                }
            }
            item { Spacer(Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun HeroPanel(
    current: InstalledVersion?,
    settings: Settings,
    runtime: RuntimeStatus,
    hasVersions: Boolean,
    onLaunch: () -> Unit,
    onNav: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier
            .clip(RoundedCornerShape(26.dp))
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF244C36), Color(0xFF16241B), Color(0xFF0E1611))
                )
            ),
        contentAlignment = Alignment.TopStart
    ) {
        // soft highlight in the corner
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .size(320.dp)
                .clip(RoundedCornerShape(160.dp))
                .background(
                    Brush.radialGradient(
                        listOf(AccentGreen.copy(alpha = 0.22f), Color.Transparent)
                    )
                )
        )
        Column(Modifier.fillMaxSize().padding(28.dp)) {
            Text(
                "MINECRAFT · JAVA EDITION",
                fontSize = 11.sp,
                letterSpacing = 2.sp,
                color = AccentGreen.copy(alpha = 0.85f),
                fontWeight = FontWeight.SemiBold
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "MineBox",
                fontSize = 34.sp,
                fontWeight = FontWeight.Black,
                color = Color.White
            )
            Text(
                "Android 上的 Java 版启动器 · 进程内 JVM 渲染",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.62f)
            )
            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                InfoChip(
                    if (runtime.installed) "Java 已就绪" else "Java 未安装",
                    if (runtime.installed) AccentGreen else WarnAmber
                )
                InfoChip("${settings.memoryMb} MB", Color(0xFF9FD8FF))
                InfoChip(if (settings.useBmclapi) "BMCLAPI" else "官方源", Color(0xFFCBB2FF))
            }

            Spacer(Modifier.weight(1f))

            if (current != null) {
                Text(
                    "当前版本",
                    fontSize = 11.sp,
                    color = Color.White.copy(alpha = 0.5f)
                )
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        current.id,
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Spacer(Modifier.width(10.dp))
                    LoaderBadge(current.loader)
                }
            } else {
                Text(
                    "还没有可启动的版本",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White.copy(alpha = 0.75f)
                )
            }

            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = { if (hasVersions) onLaunch() else onNav("versions") },
                    modifier = Modifier.height(52.dp).width(200.dp),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AccentGreen,
                        contentColor = Color(0xFF04180C)
                    )
                ) {
                    Icon(Icons.Rounded.PlayArrow, null, Modifier.size(22.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        if (hasVersions) "启动游戏" else "去安装版本",
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                }
                OutlinedButton(
                    onClick = { onNav("versions") },
                    modifier = Modifier.height(52.dp),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = Color.White.copy(alpha = 0.9f)
                    )
                ) { Text("版本管理") }
                OutlinedButton(
                    onClick = { onNav("controls") },
                    modifier = Modifier.height(52.dp),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = Color.White.copy(alpha = 0.9f)
                    )
                ) { Text("触控") }
            }
        }
    }
}

@Composable
private fun InstalledRow(version: InstalledVersion, selected: Boolean, onLaunch: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) Surface2 else Color.Transparent)
            .clickable { onLaunch() }
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                version.id,
                fontWeight = FontWeight.SemiBold,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                LoaderBadge(version.loader)
                Spacer(Modifier.width(6.dp))
                Text(
                    "MC ${version.gameVersion}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        IconButton(onClick = onLaunch) {
            Icon(
                Icons.Rounded.PlayArrow,
                "启动",
                tint = AccentGreen
            )
        }
    }
}

