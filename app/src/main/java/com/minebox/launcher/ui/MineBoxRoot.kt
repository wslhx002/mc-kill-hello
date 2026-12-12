package com.minebox.launcher.ui

import android.Manifest
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.minebox.launcher.data.util.StorageAccess
import com.minebox.launcher.game.GameActivity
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
                vm.refreshInstalled()
                vm.refreshRuntime()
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

    val startGame: (String) -> Unit = { id ->
        context.startActivity(Intent(context, GameActivity::class.java).putExtra(GameActivity.EXTRA_VERSION, id))
    }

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
        NavHost(navController = navController, startDestination = "home", modifier = Modifier.padding(padding)) {
            composable("home") { HomeScreen(vm, onLaunch = startGame, onNav = { navController.navigate(it) }) }
            composable("versions") { VersionsScreen(vm, onLaunch = startGame) }
            composable("mods") { ModsScreen(vm) }
            composable("downloads") { DownloadsScreen(vm) }
            composable("settings") { SettingsScreen(vm, onOpenControls = { navController.navigate("controls") }) }
            composable("controls") { ControlsScreen(vm, onBack = { navController.popBackStack() }) }
        }
    }

    InstallDialog(vm)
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
        Button(onClick = { permissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE) }) {
            Text("授予存储权限")
        }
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
            if (!state.installing) TextButton(onClick = { vm.clearInstallDone() }) { Text("关闭") }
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
