package com.minebox.launcher.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.minebox.launcher.ui.AppViewModel
import com.minebox.launcher.ui.components.KeyValueRow
import com.minebox.launcher.ui.components.LoaderBadge
import com.minebox.launcher.ui.components.SectionCard
import com.minebox.launcher.ui.components.StatTile
import com.minebox.launcher.ui.toSizeText

@Composable
fun HomeScreen(vm: AppViewModel, onLaunch: (String) -> Unit, onNav: (String) -> Unit) {
    val installed by vm.installed.collectAsState()
    val settings by vm.settings.collectAsState()
    val runtime by vm.runtimeStatus.collectAsState()

    LazyColumn(Modifier.fillMaxSize()) {
        item {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 20.dp)) {
                Text(
                    "MineBox",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "Android Minecraft Java 版启动器",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        item {
            SectionCard("已安装版本") {
                if (installed.isEmpty()) {
                    Text(
                        "还没有安装任何版本，去「版本」页安装一个吧",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(10.dp))
                    Button(onClick = { onNav("versions") }) { Text("去安装版本") }
                } else {
                    installed.forEach { v ->
                        Row(
                            Modifier.fillMaxWidth().padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(v.id, fontWeight = FontWeight.Medium)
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
                            Button(onClick = { onLaunch(v.id) }) { Text("启动") }
                        }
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
                    Text(
                        "尚未安装 Java 运行时，无法启动游戏",
                        color = MaterialTheme.colorScheme.error
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = { onNav("settings") }) { Text("去安装运行时") }
                }
            }
        }
        item {
            SectionCard("快速信息") {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    StatTile("已安装", installed.size.toString())
                    StatTile("内存", "${settings.memoryMb} MB")
                    StatTile("下载源", if (settings.useBmclapi) "BMCLAPI" else "官方")
                }
            }
        }
        item {
            SectionCard("路径") {
                KeyValueRow("游戏目录", vm.minecraftPathHint())
                KeyValueRow("玩家名", settings.username.ifBlank { "Steve" })
                KeyValueRow("启动日志", vm.launchLogPath())
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = { onNav("controls") }) { Text("自定义触控按键") }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}
