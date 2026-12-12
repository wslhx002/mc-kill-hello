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
import com.minebox.launcher.ui.components.PageHeader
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

    Column(Modifier.fillMaxSize()) {
        PageHeader("设置", "运行环境、启动参数与下载源")
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 20.dp)
            ) {
                RuntimeSection(vm, runtime, runtimeBusy, runtimeMsg, runtimeTest)
                CommonSection(vm, username, { username = it }, memory, { memory = it }, jvmArgs, { jvmArgs = it })
            }
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(bottom = 20.dp)
            ) {
                DownloadSection(vm, settings.useBmclapi)
                ModSection(vm, cfKey, { cfKey = it }, context)
                ControlsSection(onOpenControls)
                AboutSection(vm)
            }
        }
    }
}

@Composable
private fun RuntimeSection(
    vm: AppViewModel,
    runtime: com.minebox.launcher.data.runtime.RuntimeStatus,
    busy: Boolean,
    msg: String,
    test: String
) {
    SectionCard("运行环境（Java）") {
        if (runtime.installed) {
            Text("已安装", color = MaterialTheme.colorScheme.primary)
            Text(
                "版本: ${runtime.javaVersion ?: "未知"} · 架构: ${runtime.abi}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                "占用 ${runtime.sizeBytes.toSizeText()}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                runtime.javaPath ?: "",
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp, fontFamily = FontFamily.Monospace),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { vm.testRuntime() }, enabled = !busy) { Text("测试运行") }
                OutlinedButton(onClick = { vm.deleteRuntime() }, enabled = !busy) { Text("删除") }
            }
            if (test.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    test,
                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp, fontFamily = FontFamily.Monospace),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            Text("未安装，启动游戏前必须先装 Java 运行时", color = MaterialTheme.colorScheme.error)
            Text(
                "当前设备架构: ${runtime.abi}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            if (vm.runtimeBundles.isEmpty()) {
                Text("当前架构没有可用的运行时包", color = MaterialTheme.colorScheme.error)
            } else {
                vm.runtimeBundles.forEach { bundle ->
                    Button(
                        onClick = { vm.installRuntime(bundle) },
                        enabled = !busy,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)
                    ) { Text("安装 ${bundle.label}") }
                }
            }
            if (busy) {
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }
            if (msg.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    msg,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (!busy && msg.contains("失败")) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "下载走 GitHub，国内网络不稳定；失败会自动在 3 条加速线路间重试。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun CommonSection(
    vm: AppViewModel,
    username: String,
    onUsername: (String) -> Unit,
    memory: String,
    onMemory: (String) -> Unit,
    jvmArgs: String,
    onJvmArgs: (String) -> Unit
) {
    SectionCard("通用") {
        OutlinedTextField(
            value = username,
            onValueChange = { onUsername(it); vm.setUsername(it) },
            label = { Text("玩家名") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = memory,
            onValueChange = {
                val digits = it.filter { c -> c.isDigit() }
                onMemory(digits)
                digits.toIntOrNull()?.let { m -> if (m in 256..8192) vm.setMemoryMb(m) }
            },
            label = { Text("分配内存 (MB)") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = jvmArgs,
            onValueChange = { onJvmArgs(it); vm.setJvmArgs(it) },
            label = { Text("额外 JVM 参数") },
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun DownloadSection(vm: AppViewModel, useBmclapi: Boolean) {
    SectionCard("下载") {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("使用 BMCLAPI 镜像")
                Text(
                    "加速游戏文件；同时让 Java 运行时优先走加速线路",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(checked = useBmclapi, onCheckedChange = { vm.setUseBmclapi(it) })
        }
    }
}

@Composable
private fun ModSection(
    vm: AppViewModel,
    cfKey: String,
    onCfKey: (String) -> Unit,
    context: android.content.Context
) {
    SectionCard("模组源") {
        OutlinedTextField(
            value = cfKey,
            onValueChange = { onCfKey(it); vm.setCurseforgeApiKey(it) },
            label = { Text("CurseForge API Key") },
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "留空则只使用 Modrinth。Key 可在 console.curseforge.com 申请。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = {
            runCatching {
                context.startActivity(
                    Intent(Intent.ACTION_VIEW, Uri.parse("https://console.curseforge.com/"))
                )
            }
        }) { Text("申请 CurseForge Key") }
    }
}

@Composable
private fun ControlsSection(onOpenControls: () -> Unit) {
    SectionCard("游戏内控件") {
        Text("调整触控按键的大小与透明度（ZL2 风格）")
        Spacer(Modifier.height(8.dp))
        Button(onClick = onOpenControls) { Text("打开控件设置") }
    }
}

@Composable
private fun AboutSection(vm: AppViewModel) {
    SectionCard("关于") {
        Text("MineBox 1.2.1", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(6.dp))
        Text(
            "游戏目录: ${vm.minecraftPathHint()}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            "日志目录: ${vm.logsPath()}",
            style = MaterialTheme.typography.bodySmall.copy(fontSize = 10.sp),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(6.dp))
        HorizontalDivider()
        Spacer(Modifier.height(6.dp))
        Text(
            "渲染管线：进程内 JVM（libpojavexec）+ Surface/EGL 桥接 + GL4ES。" +
                "包含 PojavLauncher 的原生库（GPL-3.0），仅用于与 Minecraft 互操作。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
