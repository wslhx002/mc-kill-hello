package com.minebox.launcher.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.minebox.launcher.ui.AppViewModel
import com.minebox.launcher.ui.components.SectionCard
import com.minebox.launcher.ui.toSizeText

@Composable
fun SettingsScreen(vm: AppViewModel, onOpenControls: () -> Unit) {
    val context = LocalContext.current
    val settings by vm.settings.collectAsState()
    val runtime by vm.runtimeStatus.collectAsState()
    val runtimeBusy by vm.runtimeBusy.collectAsState()
    val runtimeMsg by vm.runtimeMsg.collectAsState()
    val runtimeTest by vm.runtimeTest.collectAsState()

    var username by remember(settings.username) { mutableStateOf(settings.username) }
    var memory by remember(settings.memoryMb) { mutableStateOf(settings.memoryMb.toString()) }
    var jvmArgs by remember(settings.jvmArgs) { mutableStateOf(settings.jvmArgs) }
    var cfKey by remember(settings.curseforgeApiKey) { mutableStateOf(settings.curseforgeApiKey) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 8.dp)
    ) {
        // ---- 运行环境（Java） ----
        SectionCard("运行环境（Java）") {
            if (runtime.installed) {
                Text("已安装", color = MaterialTheme.colorScheme.primary)
                Text(
                    "版本: ${runtime.javaVersion ?: "未知"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    "架构: ${runtime.abi} · 占用 ${runtime.sizeBytes.toSizeText()}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    "路径: ${runtime.javaPath}",
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp, fontFamily = FontFamily.Monospace),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { vm.testRuntime() }, enabled = !runtimeBusy) {
                        Text("测试运行")
                    }
                    OutlinedButton(onClick = { vm.deleteRuntime() }, enabled = !runtimeBusy) {
                        Text("删除")
                    }
                }
                if (runtimeTest.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        runtimeTest,
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp, fontFamily = FontFamily.Monospace),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                Text(
                    "未安装。启动游戏需要 Java 运行时（Pojav JRE）。",
                    color = MaterialTheme.colorScheme.error
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "当前设备架构: ${runtime.abi}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                if (vm.runtimeBundles.isEmpty()) {
                    Text("当前架构没有可用的运行时包", color = MaterialTheme.colorScheme.error)
                } else {
                    vm.runtimeBundles.forEach { bundle ->
                        Button(
                            onClick = { vm.installRuntime(bundle) },
                            enabled = !runtimeBusy,
                            modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
                        ) { Text("安装 ${bundle.label}") }
                    }
                }
                if (runtimeBusy) {
                    Spacer(Modifier.height(8.dp))
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                    Spacer(Modifier.height(4.dp))
                    Text(runtimeMsg, style = MaterialTheme.typography.bodySmall)
                } else if (runtimeMsg.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(runtimeMsg, style = MaterialTheme.typography.bodySmall)
                }
            }
        }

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
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("使用 BMCLAPI 镜像")
                    Text(
                        "加速国内下载（推荐开启）",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = settings.useBmclapi, onCheckedChange = { vm.setUseBmclapi(it) })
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
            Text("MineBox 1.1.0", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(6.dp))
            Text(
                "游戏目录: ${vm.minecraftPathHint()}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                "启动日志: ${vm.launchLogPath()}",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(6.dp))
            HorizontalDivider()
            Spacer(Modifier.height(6.dp))
            Text(
                "说明：本版本已内置 JRE 下载/安装与启动参数生成，可实际拉起 JVM 子进程。" +
                    "游戏画面渲染需要 Pojav 的进程内 JNI + OpenGL(EGL/GLES) 桥接，当前尚未接入，" +
                    "因此 JVM 可能在 GLFW 初始化阶段退出，具体原因见启动日志。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.height(24.dp))
    }
}
