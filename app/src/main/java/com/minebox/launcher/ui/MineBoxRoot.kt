package com.minebox.launcher.ui

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Error
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.minebox.launcher.data.util.StorageAccess
import com.minebox.launcher.ui.screens.ControlsScreen
import com.minebox.launcher.ui.screens.DownloadsScreen
import com.minebox.launcher.ui.screens.HomeScreen
import com.minebox.launcher.ui.screens.ModsScreen
import com.minebox.launcher.ui.screens.SettingsScreen
import com.minebox.launcher.ui.screens.VersionsScreen

private data class BottomItem(val route: String, val label: String, val icon: ImageVector)

@Composable
fun MineBoxRoot() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val vm: AppViewModel = viewModel()
    var hasAccess by remember { mutableStateOf(StorageAccess.hasAccess(context)) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasAccess = StorageAccess.hasAccess(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        vm.messages.collect { msg -> Toast.makeText(context, msg, Toast.LENGTH_SHORT).show() }
    }

    if (!hasAccess) {
        StorageGate { hasAccess = StorageAccess.hasAccess(context) }
        return
    }

    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route

    val items = listOf(
        BottomItem("home", "首页", Icons.Rounded.Home),
        BottomItem("versions", "版本", Icons.Rounded.Apps),
        BottomItem("mods", "模组", Icons.Rounded.Extension),
        BottomItem("downloads", "下载", Icons.Rounded.Download),
        BottomItem("settings", "设置", Icons.Rounded.Settings),
    )

    Scaffold(bottomBar = {
        if (currentRoute != "controls") {
            NavigationBar {
                items.forEach { item ->
                    NavigationBarItem(
                        selected = currentRoute == item.route,
                        onClick = {
                            navController.navigate(item.route) {
                                popUpTo(navController.graph.startDestinationId) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(item.icon, item.label) },
                        label = { Text(item.label) }
                    )
                }
            }
        }
    }) { padding ->
        NavHost(
            navController = navController,
            startDestination = "home",
            modifier = Modifier.padding(padding)
        ) {
            composable("home") {
                HomeScreen(vm, onLaunch = { id -> vm.launch(id) }, onNav = { navController.navigate(it) })
            }
            composable("versions") { VersionsScreen(vm) }
            composable("mods") { ModsScreen(vm) }
            composable("downloads") { DownloadsScreen(vm) }
            composable("settings") { SettingsScreen(vm, onOpenControls = { navController.navigate("controls") }) }
            composable("controls") { ControlsScreen(vm, onBack = { navController.popBackStack() }) }
        }
    }

    InstallDialog(vm)
    LaunchDialog(vm)
}

@Composable
private fun StorageGate(onRefresh: () -> Unit) {
    val context = LocalContext.current
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { onRefresh() }

    Column(
        Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(Icons.Rounded.Folder, null, Modifier.size(72.dp), tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(16.dp))
        Text("需要存储权限", style = MaterialTheme.typography.headlineSmall)
        Spacer(Modifier.height(8.dp))
        Text(
            StorageAccess.permissionHint(),
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(20.dp))
        Button(onClick = {
            permissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        }) { Text("授予存储权限") }
        Spacer(Modifier.height(8.dp))
        TextButton(onClick = {
            val intent = StorageAccess.allFilesIntent(context)
            if (intent != null) context.startActivity(intent) else onRefresh()
        }) { Text("打开「所有文件访问」设置") }
        TextButton(onClick = onRefresh) { Text("我已授权，刷新") }
    }
}

@Composable
private fun InstallDialog(vm: AppViewModel) {
    val state by vm.install.collectAsState()
    if (!state.installing && state.error == null && state.doneId == null) return
    AlertDialog(
        onDismissRequest = {},
        confirmButton = {
            if (!state.installing) {
                TextButton(onClick = { vm.clearInstallDone() }) { Text("关闭") }
            }
        },
        title = { Text(if (state.installing) "正在安装" else "安装结果") },
        text = {
            Column {
                if (state.installing) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                }
                state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                state.doneId?.let { Text("完成: $it", color = MaterialTheme.colorScheme.primary) }
                if (state.progress.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(state.progress, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    )
}

@Composable
private fun LaunchDialog(vm: AppViewModel) {
    val context = LocalContext.current
    val state by vm.launch.collectAsState()
    if (!state.preparing && state.error == null && state.command.isEmpty() && !state.launched) return

    fun copy(text: String) {
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("minebox", text))
        Toast.makeText(context, "已复制", Toast.LENGTH_SHORT).show()
    }

    AlertDialog(
        onDismissRequest = { vm.dismissLaunch() },
        confirmButton = {
            TextButton(onClick = { vm.dismissLaunch() }) { Text("关闭") }
        },
        title = { Text(if (state.launched) "游戏进程已启动" else "启动检查") },
        text = {
            Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                if (state.preparing) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(20.dp))
                        Spacer(Modifier.size(12.dp))
                        Text("正在构建启动参数…")
                    }
                }

                if (state.preflight.isNotEmpty()) {
                    Text("环境检查", style = MaterialTheme.typography.labelLarge)
                    Spacer(Modifier.height(4.dp))
                    state.preflight.forEach { item ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                if (item.ok) Icons.Rounded.CheckCircle else Icons.Rounded.Error,
                                null,
                                Modifier.size(16.dp),
                                tint = if (item.ok) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.error
                            )
                            Spacer(Modifier.size(6.dp))
                            Text(
                                "${item.label} · ${item.detail}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }

                state.error?.let {
                    Text(it, color = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.height(6.dp))
                }

                if (state.command.isNotEmpty()) {
                    HorizontalDivider()
                    Spacer(Modifier.height(6.dp))
                    Text("启动命令", style = MaterialTheme.typography.labelLarge)
                    Text(
                        state.command.joinToString(" "),
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace, fontSize = 10.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TextButton(onClick = { copy(state.command.joinToString(" ")) }) { Text("复制命令") }
                }

                if (state.log.isNotBlank()) {
                    HorizontalDivider()
                    Spacer(Modifier.height(6.dp))
                    Text("进程日志（末尾）", style = MaterialTheme.typography.labelLarge)
                    Text(
                        state.log,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace, fontSize = 10.sp),
                        color = if (state.launched) Color(0xFF9ED9A8) else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    )
}
