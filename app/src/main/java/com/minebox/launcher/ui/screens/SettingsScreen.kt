package com.minebox.launcher.ui.screens

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Gamepad
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.minebox.launcher.data.runtime.InstalledRuntime
import com.minebox.launcher.ui.AppViewModel
import com.minebox.launcher.ui.components.KeyValueRow
import com.minebox.launcher.ui.components.SectionCard
import com.minebox.launcher.ui.theme.MineGreen
import com.minebox.launcher.ui.theme.MineSurface
import com.minebox.launcher.ui.theme.MineTextDim
import com.minebox.launcher.util.StorageAccess
import kotlin.math.roundToInt

@Composable
fun SettingsScreen(vm: AppViewModel, onOpenControls: () -> Unit) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    val uriHandler = LocalUriHandler.current

    var username by remember(settings.username) { mutableStateOf(settings.username) }
    var memoryMb by remember(settings.memoryMb) { mutableStateOf(settings.memoryMb.toFloat()) }
    var jvmArgs by remember(settings.jvmArgs) { mutableStateOf(settings.jvmArgs) }
    var curseForgeKey by remember(settings.curseforgeApiKey) {
        mutableStateOf(settings.curseforgeApiKey)
    }
    val runtime by vm.runtime.collectAsStateWithLifecycle()
    var showAbout by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column {
                Text("设置", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "账户、性能、下载源与模组 API",
                    style = MaterialTheme.typography.bodySmall,
                    color = MineTextDim
                )
            }
        }

        item {
            SectionCard(title = "离线账户", icon = Icons.Rounded.Person) {
                OutlinedTextField(
                    value = username,
                    onValueChange = { if (it.length <= 16) username = it },
                    singleLine = true,
                    label = { Text("游戏内用户名") },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = { vm.saveUsername(username) },
                    enabled = username.trim().isNotEmpty() && username.trim() != settings.username,
                    shape = RoundedCornerShape(12.dp)
                ) { Text("保存用户名") }
            }
        }

        item {
            SectionCard(title = "性能与 JVM", icon = Icons.Rounded.Memory) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("分配内存", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                    Text("${memoryMb.roundToInt()} MB", color = MineGreen, style = MaterialTheme.typography.titleMedium)
                }
                Slider(
                    value = memoryMb,
                    onValueChange = { memoryMb = it },
                    valueRange = 512f..8192f,
                    steps = 14,
                    onValueChangeFinished = { vm.setMemory(memoryMb.roundToInt()) }
                )
                Text(
                    "建议 1024–4096 MB。内存越大，可安装的模组整合包越重。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MineTextDim
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = jvmArgs,
                    onValueChange = { jvmArgs = it },
                    label = { Text("附加 JVM 参数（可选）") },
                    placeholder = { Text("-XX:+UseG1GC -Dsun.rmi.dgc.server.gcInterval=2147483646") },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                    maxLines = 4
                )
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { vm.setJvmArgs(jvmArgs.trim()) },
                    enabled = jvmArgs.trim() != settings.jvmArgs,
                    shape = RoundedCornerShape(12.dp)
                ) { Text("保存 JVM 参数") }
            }
        }

        item {
            SectionCard(title = "游戏运行时", icon = Icons.Rounded.Code) {
                Text(
                    "启动 Minecraft 需要 Android 版 OpenJDK。APK 已内置安装包，点「安装」解压到应用私有目录。\n注意：当前就绪 JVM 运行时；要渲染出画面还需 Android OpenGL 桥接层（见「关于」说明）。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MineTextDim
                )
                Spacer(Modifier.height(10.dp))
                runtime.items.forEach { item ->
                    RuntimeRow(
                        item = item,
                        installing = runtime.installing && runtime.installingId == item.id,
                        stage = runtime.stage,
                        progress = runtime.progress,
                        onInstall = { vm.installRuntime(item.id) },
                        onUninstall = { vm.uninstallRuntime(item.id) }
                    )
                    Spacer(Modifier.height(8.dp))
                }
                runtime.error?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        item {
            SectionCard(title = "下载源", icon = Icons.Rounded.Cloud) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("使用 BMCLAPI 镜像", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "加速客户端、依赖库与资源文件下载。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MineTextDim
                        )
                    }
                    Switch(
                        checked = settings.useBmclapi,
                        onCheckedChange = vm::setUseBmclapi
                    )
                }
                Spacer(Modifier.height(10.dp))
                KeyValueRow("当前源", if (settings.useBmclapi) "BMCLAPI" else "Mojang 官方")
                Spacer(Modifier.height(4.dp))
                KeyValueRow("Fabric", "meta.fabricmc.net")
                KeyValueRow("Forge", "maven.minecraftforge.net")
                KeyValueRow("NeoForge", "maven.neoforged.net")
                Spacer(Modifier.height(6.dp))
                Text(
                    "切换下载源会重新加载版本清单。BMCLAPI 不可用时会自动回退到官方。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MineTextDim
                )
            }
        }

        item {
            SectionCard(title = "模组 API", icon = Icons.Rounded.Key) {
                Text(
                    "Modrinth 搜索无需配置。CurseForge 需要在官网申请 API Key。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MineTextDim
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = curseForgeKey,
                    onValueChange = { curseForgeKey = it },
                    singleLine = true,
                    label = { Text("CurseForge API Key") },
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Button(
                        onClick = { vm.setCurseForgeKey(curseForgeKey) },
                        enabled = curseForgeKey.trim() != settings.curseforgeApiKey,
                        shape = RoundedCornerShape(12.dp)
                    ) { Text("保存 Key") }
                    Spacer(Modifier.width(8.dp))
                    TextButton(
                        onClick = { uriHandler.openUri("https://console.curseforge.com/") }
                    ) {
                        Text("申请 Key")
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            Icons.AutoMirrored.Rounded.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }

        item {
            SectionCard(title = "游戏内控件", icon = Icons.Rounded.Gamepad) {
                Text(
                    "参考 Zalith Launcher 2 的触屏布局：虚拟摇杆、跳跃/潜行、攻击/使用、快捷栏与状态按钮。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MineTextDim
                )
                Spacer(Modifier.height(10.dp))
                OutlinedButton(onClick = onOpenControls, shape = RoundedCornerShape(12.dp)) {
                    Text("打开控件布局预览")
                }
            }
        }

        item {
            SectionCard(title = "存储", icon = Icons.Rounded.Folder) {
                Text(
                    StorageAccess.minecraftDir().absolutePath,
                    style = MaterialTheme.typography.bodySmall,
                    color = MineGreen,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "与 FCL 类似，版本、libraries、assets 和模组都集中在此目录。需要 Android「所有文件访问权限」。",
                    style = MaterialTheme.typography.labelSmall,
                    color = MineTextDim
                )
            }
        }

        item {
            Surface(shape = RoundedCornerShape(18.dp), color = MineSurface) {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("MineBox 启动器", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        Text("v1.0.0", style = MaterialTheme.typography.labelMedium, color = MineTextDim)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "开源项目致谢与运行时接入说明",
                        style = MaterialTheme.typography.bodySmall,
                        color = MineTextDim
                    )
                    Spacer(Modifier.height(8.dp))
                    TextButton(onClick = { showAbout = true }) {
                        Text("查看致谢")
                    }
                }
            }
        }
    }

    if (showAbout) {
        AboutDialog(onDismiss = { showAbout = false })
    }
}

@Composable
private fun RuntimeRow(
    item: InstalledRuntime,
    installing: Boolean,
    stage: String,
    progress: Float,
    onInstall: () -> Unit,
    onUninstall: () -> Unit
) {
    Surface(shape = RoundedCornerShape(12.dp), color = MineSurface, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("${item.label}  ·  ${item.id}", style = MaterialTheme.typography.titleMedium)
                    Text(
                        if (item.installed) "已安装 · ${item.version.take(10)}" else "未安装",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (item.installed) MineGreen else MineTextDim
                    )
                }
                if (item.installed) {
                    OutlinedButton(onClick = onUninstall, shape = RoundedCornerShape(10.dp)) { Text("卸载") }
                } else {
                    Button(onClick = onInstall, enabled = !installing, shape = RoundedCornerShape(10.dp)) {
                        Text(if (installing) "安装中" else "安装")
                    }
                }
            }
            if (installing) {
                Spacer(Modifier.height(8.dp))
                Text(stage, style = MaterialTheme.typography.labelSmall, color = MineTextDim)
                Spacer(Modifier.height(4.dp))
                LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
private fun AboutDialog(onDismiss: () -> Unit) {
    val uriHandler = LocalUriHandler.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("关于 MineBox") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("MineBox 1.0.0", style = MaterialTheme.typography.titleMedium)
                Text(
                    "移动端 Minecraft Java 版启动器客户端：版本安装、加载器、模组与触屏控件。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MineTextDim
                )
                Spacer(Modifier.height(4.dp))
                Text("界面参考（仅设计参考，未复制源码）", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Zalith Launcher 2 · GPL-3.0\nFCL / Fold Craft Launcher · GPL-3.0",
                    style = MaterialTheme.typography.bodySmall,
                    color = MineTextDim
                )
                Spacer(Modifier.height(4.dp))
                Text("数据与下载", style = MaterialTheme.typography.titleMedium)
                Text(
                    "BMCLAPI · 版本 / 依赖 / 资源镜像\nModrinth API · 模组搜索与文件\nCurseForge API · 模组搜索与文件\nFabric Meta / Forge Maven / NeoForge Maven",
                    style = MaterialTheme.typography.bodySmall,
                    color = MineTextDim
                )
                Spacer(Modifier.height(4.dp))
                Text("运行时", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Android OpenJDK（OpenJDK GPLv2 + Classpath exception，不传染）已内置，在「游戏运行时」中安装即可启动 JVM。\n要让游戏渲染出画面，还需 Android OpenGL 桥接层（Pojav 的 libpojavexec.so 为 GPL-3.0，或 clean-room 重写），当前构建未集成——JVM 会在初始化图形时退出。",
                    style = MaterialTheme.typography.bodySmall,
                    color = MineTextDim
                )
                Spacer(Modifier.height(6.dp))
                TextButton(
                    onClick = {
                        uriHandler.openUri("https://github.com/ZalithLauncher/ZalithLauncher2")
                    }
                ) { Text("Zalith Launcher 2") }
                TextButton(
                    onClick = {
                        uriHandler.openUri("https://github.com/PojavLauncherTeam/PojavLauncher")
                    }
                ) { Text("PojavLauncher") }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("关闭") }
        }
    )
}
