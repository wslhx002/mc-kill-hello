package com.minebox.launcher.ui

import android.Manifest
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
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
import com.minebox.launcher.game.GameActivity
import com.minebox.launcher.ui.screens.ControlsScreen
import com.minebox.launcher.ui.screens.DownloadsScreen
import com.minebox.launcher.ui.screens.HomeScreen
import com.minebox.launcher.ui.screens.ModsScreen
import com.minebox.launcher.ui.screens.SettingsScreen
import com.minebox.launcher.ui.screens.VersionsScreen
import com.minebox.launcher.ui.theme.BgBase
import com.minebox.launcher.ui.theme.BgDeep

private data class RailItem(val route: String, val label: String, val icon: ImageVector)

private val railItems = listOf(
    RailItem("home", "首页", Icons.Rounded.Home),
    RailItem("versions", "版本", Icons.Rounded.Apps),
    RailItem("mods", "模组", Icons.Rounded.Extension),
    RailItem("downloads", "下载", Icons.Rounded.Download),
    RailItem("settings", "设置", Icons.Rounded.Settings),
)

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

    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(BgDeep, BgBase, BgBase)))
    ) {
        if (!hasAccess) {
            StorageGate { hasAccess = StorageAccess.hasAccess(context) }
            return@Box
        }

        val navController = rememberNavController()
        val backStack by navController.currentBackStackEntryAsState()
        val currentRoute = backStack?.destination?.route

        val startGame: (String) -> Unit = { id ->
            context.startActivity(
                Intent(context, GameActivity::class.java).putExtra(GameActivity.EXTRA_VERSION, id)
            )
        }

        Row(Modifier.fillMaxSize()) {
            NavRail(
                current = currentRoute ?: "home",
                onSelect = { route ->
                    navController.navigate(route) {
                        popUpTo(navController.graph.startDestinationId) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                }
            )
            Box(Modifier.weight(1f).fillMaxHeight()) {
                NavHost(navController = navController, startDestination = "home") {
                    composable("home") {
                        HomeScreen(vm, onLaunch = startGame, onNav = { navController.navigate(it) })
                    }
                    composable("versions") { VersionsScreen(vm, onLaunch = startGame) }
                    composable("mods") { ModsScreen(vm) }
                    composable("downloads") { DownloadsScreen(vm) }
                    composable("settings") {
                        SettingsScreen(vm, onOpenControls = { navController.navigate("controls") })
                    }
                    composable("controls") {
                        ControlsScreen(vm, onBack = { navController.popBackStack() })
                    }
                }
            }
        }

        InstallDialog(vm)
    }
}

@Composable
private fun NavRail(current: String, onSelect: (String) -> Unit) {
    Column(
        Modifier
            .width(92.dp)
            .fillMaxHeight()
            .background(Color(0xFF0A0F0C))
            .padding(vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            Modifier
                .size(46.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(
                    Brush.linearGradient(
                        listOf(MaterialTheme.colorScheme.primary, Color(0xFF2C9E62))
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Text("MB", fontWeight = FontWeight.Black, color = Color(0xFF06170D), fontSize = 15.sp)
        }
        Spacer(Modifier.height(22.dp))
        railItems.forEach { item ->
            val selected = current == item.route || (current == "controls" && item.route == "settings")
            val pad by animateDpAsState(if (selected) 4.dp else 0.dp, label = "railPad")
            IconButton(
                onClick = { onSelect(item.route) },
                modifier = Modifier
                    .padding(vertical = pad)
                    .size(64.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(
                        if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                        else Color.Transparent
                    )
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        item.icon,
                        item.label,
                        Modifier.size(22.dp),
                        tint = if (selected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        item.label,
                        fontSize = 10.sp,
                        color = if (selected) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        Spacer(Modifier.weight(1f))
        Text("1.2.0", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun StorageGate(onRefresh: () -> Unit) {
    val context = LocalContext.current
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { onRefresh() }

    Row(
        Modifier.fillMaxSize().padding(horizontal = 40.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(32.dp)
    ) {
        Column(Modifier.weight(1f)) {
            Icon(
                Icons.Rounded.Folder, null, Modifier.size(56.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(14.dp))
            Text("需要存储权限", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Text(
                StorageAccess.permissionHint(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium
            )
        }
        Column(
            Modifier
                .width(280.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.surface)
                .padding(20.dp)
        ) {
            Button(
                onClick = { permissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE) },
                modifier = Modifier.fillMaxWidth().height(46.dp),
                shape = RoundedCornerShape(14.dp)
            ) { Text("授予存储权限") }
            Spacer(Modifier.height(6.dp))
            TextButton(
                onClick = {
                    val intent = StorageAccess.allFilesIntent(context)
                    if (intent != null) context.startActivity(intent) else onRefresh()
                },
                modifier = Modifier.fillMaxWidth()
            ) { Text("打开「所有文件访问」设置") }
            TextButton(onClick = onRefresh, modifier = Modifier.fillMaxWidth()) {
                Text("我已授权，刷新")
            }
        }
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
