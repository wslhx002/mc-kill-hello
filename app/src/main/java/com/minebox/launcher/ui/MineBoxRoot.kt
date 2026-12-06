package com.minebox.launcher.ui

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.minebox.launcher.ui.screens.ControlsScreen
import com.minebox.launcher.ui.screens.DownloadsScreen
import com.minebox.launcher.ui.screens.HomeScreen
import com.minebox.launcher.ui.screens.ModsScreen
import com.minebox.launcher.ui.screens.SettingsScreen
import com.minebox.launcher.ui.screens.VersionsScreen
import com.minebox.launcher.ui.theme.MineBg
import com.minebox.launcher.ui.theme.MineGreen
import com.minebox.launcher.ui.theme.MineSurface
import com.minebox.launcher.ui.theme.MineSurfaceHigh
import com.minebox.launcher.ui.theme.MineTextDim
import com.minebox.launcher.util.StorageAccess

private data class NavItem(val route: String, val label: String, val icon: ImageVector)

private val navItems = listOf(
    NavItem("home", "首页", Icons.Rounded.Home),
    NavItem("versions", "版本", Icons.Rounded.GridView),
    NavItem("mods", "模组", Icons.Rounded.Extension),
    NavItem("downloads", "下载", Icons.Rounded.Download),
    NavItem("settings", "设置", Icons.Rounded.Settings)
)

@Composable
fun MineBoxRoot() {
    val vm: AppViewModel = viewModel()
    val context = LocalContext.current
    var hasStorage by remember { mutableStateOf(StorageAccess.hasAccess(context)) }
    val lifecycleOwner = LocalLifecycleOwner.current

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        hasStorage = StorageAccess.hasAccess(context)
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasStorage = StorageAccess.hasAccess(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    if (!hasStorage) {
        StorageGate(
            onRequest = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    val intent = StorageAccess.allFilesIntent(context)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    runCatching { context.startActivity(intent) }.onFailure {
                        runCatching {
                            context.startActivity(
                                StorageAccess.allFilesFallbackIntent()
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            )
                        }
                    }
                } else {
                    permissionLauncher.launch(
                        arrayOf(
                            Manifest.permission.READ_EXTERNAL_STORAGE,
                            Manifest.permission.WRITE_EXTERNAL_STORAGE
                        )
                    )
                }
            },
            onRecheck = { hasStorage = StorageAccess.hasAccess(context) }
        )
        return
    }

    LaunchedEffect(Unit) { vm.onStorageReady() }

    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val install by vm.install.collectAsStateWithLifecycle()
    val launchState by vm.launch.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        vm.messages.collect { message -> snackbarHostState.showSnackbar(message) }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (currentRoute != "controls") {
                NavigationBar(containerColor = MineSurface) {
                    navItems.forEach { item ->
                        NavigationBarItem(
                            selected = currentRoute == item.route,
                            onClick = {
                                navController.navigate(item.route) {
                                    popUpTo(navController.graph.startDestinationId) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(item.icon, contentDescription = item.label) },
                            label = { Text(item.label) }
                        )
                    }
                }
            }
        }
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = "home",
            modifier = Modifier.padding(padding)
        ) {
            composable("home") {
                HomeScreen(
                    vm = vm,
                    onOpenVersions = { navController.navigate("versions") },
                    onOpenMods = { navController.navigate("mods") },
                    onOpenControls = { navController.navigate("controls") }
                )
            }
            composable("versions") { VersionsScreen(vm) }
            composable("mods") {
                ModsScreen(vm, onOpenSettings = { navController.navigate("settings") })
            }
            composable("downloads") { DownloadsScreen(vm) }
            composable("settings") {
                SettingsScreen(vm, onOpenControls = { navController.navigate("controls") })
            }
            composable("controls") {
                ControlsScreen(vm, onBack = { navController.popBackStack() })
            }
        }
    }

    if (install.visible) {
        InstallDialog(state = install, onDismiss = vm::dismissInstall)
    }
    launchState?.let { state ->
        LaunchDialog(state = state, onDismiss = vm::dismissLaunch)
    }
}

@Composable
private fun StorageGate(
    onRequest: () -> Unit,
    onRecheck: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MineBg)
            .padding(28.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(76.dp)
                    .background(MineSurface, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.Rounded.FolderOpen,
                    contentDescription = null,
                    tint = MineGreen,
                    modifier = Modifier.size(34.dp)
                )
            }
            Spacer(Modifier.height(20.dp))
            Text("需要文件访问权限", style = MaterialTheme.typography.headlineSmall)
            Spacer(Modifier.height(8.dp))
            Text(
                StorageAccess.permissionHint(),
                style = MaterialTheme.typography.bodyMedium,
                color = MineTextDim,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(14.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MineSurface
            ) {
                Text(
                    StorageAccess.minecraftDir().absolutePath,
                    style = MaterialTheme.typography.bodySmall,
                    color = MineGreen,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                )
            }
            Spacer(Modifier.height(22.dp))
            Button(
                onClick = onRequest,
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("授予所有文件访问权限")
            }
            TextButton(onClick = onRecheck) {
                Text("已授权，重新检测")
            }
            Spacer(Modifier.height(10.dp))
            Text(
                "与 FCL 一样，版本、依赖、资源与模组统一存放在公共目录。",
                style = MaterialTheme.typography.labelSmall,
                color = MineTextDim,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun InstallDialog(state: InstallUiState, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = { if (!state.running) onDismiss() }) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MineSurface
        ) {
            Column(Modifier.fillMaxWidth().padding(22.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        if (state.done) Icons.Rounded.CheckCircle else Icons.Rounded.Download,
                        contentDescription = null,
                        tint = MineGreen
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        state.title.ifBlank { "安装" },
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    state.stage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MineTextDim
                )
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { state.progress.coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                    color = MineGreen,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "${(state.progress.coerceIn(0f, 1f) * 100).toInt()}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = MineTextDim
                    )
                    Spacer(Modifier.weight(1f))
                    if (state.running) {
                        Text(
                            "请保持应用在前台",
                            style = MaterialTheme.typography.labelSmall,
                            color = MineTextDim
                        )
                    }
                }
                if (state.error != null) {
                    Spacer(Modifier.height(12.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            state.error,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
                if (!state.running) {
                    Spacer(Modifier.height(16.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        Button(onClick = onDismiss) { Text("关闭") }
                    }
                }
            }
        }
    }
}

@Composable
private fun LaunchDialog(state: LaunchUiState, onDismiss: () -> Unit) {
    val context = LocalContext.current
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MineSurface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(22.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        if (state.success) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = if (state.success) MineGreen else MaterialTheme.colorScheme.error
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(state.title, style = MaterialTheme.typography.titleLarge)
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    state.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MineTextDim
                )
                if (state.command != null) {
                    Spacer(Modifier.height(14.dp))
                    Text("启动命令", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    Surface(
                        color = MineSurfaceHigh,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            state.command,
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp,
                            modifier = Modifier
                                .horizontalScroll(rememberScrollState())
                                .padding(10.dp)
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    TextButton(
                        onClick = {
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            clipboard.setPrimaryClip(
                                ClipData.newPlainText("Minecraft launch command", state.command)
                            )
                            Toast.makeText(context, "已复制启动命令", Toast.LENGTH_SHORT).show()
                        }
                    ) { Text("复制命令") }
                }
                Spacer(Modifier.height(10.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    Button(onClick = onDismiss) { Text("关闭") }
                }
            }
        }
    }
}
