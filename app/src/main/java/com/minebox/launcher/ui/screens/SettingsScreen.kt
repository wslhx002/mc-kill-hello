package com.minebox.launcher.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardOptions
import com.minebox.launcher.ui.AppViewModel
import com.minebox.launcher.ui.components.SectionCard

@Composable
fun SettingsScreen(vm: AppViewModel, onOpenControls: () -> Unit) {
    val context = LocalContext.current
    val settings by vm.settings.collectAsState()

    var username by remember(settings.username) { mutableStateOf(settings.username) }
    var memory by remember(settings.memoryMb) { mutableStateOf(settings.memoryMb.toString()) }
    var jvmArgs by remember(settings.jvmArgs) { mutableStateOf(settings.jvmArgs) }
    var cfKey by remember(settings.curseforgeApiKey) { mutableStateOf(settings.curseforgeApiKey) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 8.dp)
    ) {
        SectionCard("通用") {
            OutlinedTextField(
                value = username,
                onValueChange = { username = it; vm.setUsername(it) },
                label = { Text("玩家名") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = memory,
                onValueChange = {
                    memory = it.filter { c -> c.isDigit() }
                    memory.toIntOrNull()?.let { m -> if (m in 256..16384) vm.setMemoryMb(m) }
                },
                label = { Text("分配内存 (MB)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = jvmArgs,
                onValueChange = { jvmArgs = it; vm.setJvmArgs(it) },
                label = { Text("额外 JVM 参数") },
                modifier = Modifier.fillMaxWidth()
            )
        }

        SectionCard("下载") {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("使用 BMCLAPI 镜像")
                    Text(
                        "加速国内下载（推荐开启）",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = settings.useBmclapi,
                    onCheckedChange = { vm.setUseBmclapi(it) }
                )
            }
        }

        SectionCard("模组源") {
            OutlinedTextField(
                value = cfKey,
                onValueChange = { cfKey = it; vm.setCurseforgeApiKey(it) },
                label = { Text("CurseForge API Key") },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            Text(
                "留空则只使用 Modrinth。CurseForge Key 可在 console.curseforge.com 申请。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = {
                runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://console.curseforge.com/")))
                }
            }) { Text("申请 CurseForge Key") }
        }

        SectionCard("游戏内控件") {
            Text("调整触控按键的大小与透明度（ZL2 风格）")
            Spacer(Modifier.height(8.dp))
            Button(onClick = onOpenControls) { Text("打开控件设置") }
        }

        SectionCard("关于") {
            Text("MineBox 1.0.0", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(6.dp))
            Text(
                "游戏目录: ${vm.minecraftPathHint()}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(6.dp))
            HorizontalDivider()
            Spacer(Modifier.height(6.dp))
            Text(
                "注意：当前版本尚未内置 Pojav 的 Android JRE 与 OpenGL 运行时，" +
                    "启动命令可以正常生成，但实际进入游戏需要将 Pojav 的 runtime 放到应用 files/runtime/ 目录。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(24.dp))
    }
}
