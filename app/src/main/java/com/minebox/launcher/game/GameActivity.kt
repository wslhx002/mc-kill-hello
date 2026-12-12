package com.minebox.launcher.game

import android.os.Bundle
import android.os.Process
import android.view.Surface
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.minebox.launcher.data.di.ServiceLocator
import com.minebox.launcher.ui.theme.MineBoxTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import net.kdt.pojavlaunch.utils.JREUtils
import org.lwjgl.glfw.CallbackBridge
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.math.roundToInt

class GameActivity : ComponentActivity() {

    private val surfaceReady = CountDownLatch(1)
    @Volatile private var gameSurface: Surface? = null
    @Volatile private var surfaceW = 0
    @Volatile private var surfaceH = 0
    private val status = MutableStateFlow("正在准备运行环境…")
    private val finished = MutableStateFlow(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.decorView.systemUiVisibility = (
            android.view.View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                or android.view.View.SYSTEM_UI_FLAG_FULLSCREEN
                or android.view.View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or android.view.View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                or android.view.View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                or android.view.View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
            )

        CallbackBridge.setClipboardManager(this)

        val versionId = intent.getStringExtra(EXTRA_VERSION) ?: run { finish(); return }

        setContent {
            MineBoxTheme {
                GameUi(
                    statusFlow = status,
                    finishedFlow = finished,
                    onExit = { hardExit() },
                    onSurfaceView = { sv ->
                        sv.holder.addCallback(object : SurfaceHolder.Callback {
                            override fun surfaceCreated(holder: SurfaceHolder) {
                                gameSurface = holder.surface
                                surfaceReady.countDown()
                            }

                            override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
                                surfaceW = width
                                surfaceH = height
                                CallbackBridge.physicalWidth = width
                                CallbackBridge.physicalHeight = height
                                if (width > 0 && height > 0) {
                                    runCatching { CallbackBridge.sendUpdateWindowSize(width, height) }
                                }
                            }

                            override fun surfaceDestroyed(holder: SurfaceHolder) {
                                gameSurface = null
                                try {
                                    JREUtils.releaseBridgeWindow()
                                } catch (t: Throwable) {
                                    // ignore: window may already be released
                                }
                            }
                        })
                    }
                )
            }
        }

        Thread({ prepareAndLaunch(versionId) }, "minebox-prepare").start()
    }

    private fun prepareAndLaunch(versionId: String) {
        try {
            val repo = ServiceLocator.gameRepository
            val settings = runBlocking { ServiceLocator.settingsStore.settings.first() }
            val java = repo.findJavaExecutable()
            if (java == null) {
                status.value = "未安装 Java 运行时，请返回后在「设置 → 运行环境」安装"
                return
            }
            status.value = "正在构建启动参数…"
            val plan = runBlocking { repo.buildLaunchPlan(versionId) }

            if (!surfaceReady.await(20, TimeUnit.SECONDS)) {
                status.value = "等待渲染表面超时"
                return
            }
            val surface = gameSurface ?: run {
                status.value = "渲染表面不可用"
                return
            }

            val cfg = JvmLauncher.Config(
                versionId = versionId,
                classpath = plan.classpath,
                jvmArgs = plan.jvmArgs,
                mainClass = plan.mainClass,
                gameArgs = plan.gameArgs,
                gameDir = plan.workingDir,
                jreHome = ServiceLocator.runtimeInstaller.runtimeDir,
                settings = settings
            )
            val prepared = JvmLauncher.prepare(this, cfg, surfaceW, surfaceH)
            status.value = "正在启动 JVM…"

            val thread = JvmLauncher.launch(
                activity = this,
                cfg = cfg,
                prepared = prepared,
                surface = surface,
                onLog = { line -> status.value = line },
                onExit = { code ->
                    finished.value = true
                    status.value = if (code == 0) "游戏已退出 (0)" else "游戏进程结束，代码 $code\n日志: ${prepared.logFile.absolutePath}"
                }
            )
            thread.start()
        } catch (e: Throwable) {
            status.value = "启动失败: ${e.javaClass.simpleName}: ${e.message}"
        }
    }

    private fun hardExit() {
        Process.killProcess(Process.myPid())
    }

    companion object {
        const val EXTRA_VERSION = "versionId"
    }
}

@Composable
private fun GameUi(
    statusFlow: MutableStateFlow<String>,
    finishedFlow: MutableStateFlow<Boolean>,
    onExit: () -> Unit,
    onSurfaceView: (SurfaceView) -> Unit
) {
    val status by statusFlow.collectAsState()
    val finished by finishedFlow.collectAsState()
    var showStatus by remember { mutableStateOf(true) }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            factory = { ctx ->
                SurfaceView(ctx).apply {
                    setZOrderMediaOverlay(false)
                    holder.setFormat(android.graphics.PixelFormat.RGBA_8888)
                    onSurfaceView(this)
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        // Mouse-look area (right part of the screen); controls are drawn above it.
        LookPad(
            modifier = Modifier
                .fillMaxSize()
                .padding(start = 180.dp)
        )

        Crosshair()

        VirtualJoystick(Modifier.align(Alignment.BottomStart).padding(start = 24.dp, bottom = 28.dp))

        Column(
            Modifier.align(Alignment.BottomEnd).padding(end = 20.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KeyButton("跳", 32)
                HoldButton("潜", 340)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MouseButton("攻", 0)
                MouseButton("用", 1)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                KeyButton("仓", 69)
                KeyButton("聊", 84)
            }
        }

        Row(
            Modifier.align(Alignment.TopEnd).padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                "隐藏提示",
                color = Color.White.copy(alpha = 0.85f),
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.Black.copy(alpha = 0.45f))
                    .padding(horizontal = 10.dp, vertical = 6.dp)
                    .pointerInput(Unit) { detectTapGestures(onTap = { showStatus = false }) }
            )
            Text(
                "退出",
                color = Color.White,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFFB71C1C).copy(alpha = 0.8f))
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .pointerInput(Unit) { detectTapGestures(onTap = { onExit() }) }
            )
        }

        if (showStatus && (status.isNotBlank())) {
            Text(
                status,
                color = Color.White,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 64.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color.Black.copy(alpha = 0.55f))
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            )
        }

        if (finished) {
            Box(
                Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.6f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    status,
                    color = Color.White,
                    modifier = Modifier
                        .padding(24.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFF14281C))
                        .padding(20.dp)
                )
            }
        }
    }
}

@Composable
private fun Crosshair() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Box(Modifier.size(20.dp)) {
            Box(
                Modifier.align(Alignment.Center)
                    .size(width = 16.dp, height = 2.dp)
                    .background(Color.White.copy(alpha = 0.85f))
            )
            Box(
                Modifier.align(Alignment.Center)
                    .size(width = 2.dp, height = 16.dp)
                    .background(Color.White.copy(alpha = 0.85f))
            )
        }
    }
}

@Composable
private fun LookPad(modifier: Modifier = Modifier) {
    var vx by remember { mutableFloatStateOf(-1f) }
    var vy by remember { mutableFloatStateOf(-1f) }
    Box(modifier.pointerInput(Unit) {
        detectDragGestures(
            onDragStart = {
                if (vx < 0f) {
                    vx = CallbackBridge.windowWidth / 2f
                    vy = CallbackBridge.windowHeight / 2f
                }
            },
            onDrag = { change, drag ->
                change.consume()
                if (vx < 0f) {
                    vx = CallbackBridge.windowWidth / 2f
                    vy = CallbackBridge.windowHeight / 2f
                }
                vx += drag.x
                vy += drag.y
                val w = CallbackBridge.windowWidth.toFloat().coerceAtLeast(1f)
                val h = CallbackBridge.windowHeight.toFloat().coerceAtLeast(1f)
                vx = ((vx % w) + w) % w
                vy = vy.coerceIn(0f, h)
                runCatching { CallbackBridge.sendCursorPos(vx, vy) }
            }
        )
    })
}

@Composable
private fun VirtualJoystick(modifier: Modifier = Modifier) {
    var knob by remember { mutableStateOf(Offset.Zero) }
    val pressed = remember { mutableSetOf<Int>() }
    val keys = remember { mutableSetOf<Int>() }

    fun sync(nx: Float, ny: Float) {
        val next = mutableSetOf<Int>()
        if (ny < -0.35f) next += 87   // W
        if (ny > 0.35f) next += 83    // S
        if (nx < -0.35f) next += 65   // A
        if (nx > 0.35f) next += 68    // D
        (pressed - next).forEach { runCatching { CallbackBridge.sendKeyPress(it, 0, false) } }
        (next - pressed).forEach { runCatching { CallbackBridge.sendKeyPress(it, 0, true) } }
        pressed.clear()
        pressed.addAll(next)
        keys.clear()
        keys.addAll(next)
    }

    Box(
        modifier.size(140.dp)
            .pointerInput(Unit) {
                val maxRadius = 46f * density
                detectDragGestures(
                    onDragStart = { knob = Offset.Zero },
                    onDragEnd = {
                        knob = Offset.Zero
                        sync(0f, 0f)
                    },
                    onDragCancel = {
                        knob = Offset.Zero
                        sync(0f, 0f)
                    },
                    onDrag = { change, drag ->
                        change.consume()
                        val raw = knob + drag
                        val len = kotlin.math.sqrt(raw.x * raw.x + raw.y * raw.y)
                        knob = if (len > maxRadius) {
                            Offset(raw.x / len * maxRadius, raw.y / len * maxRadius)
                        } else raw
                        sync(knob.x / maxRadius, knob.y / maxRadius)
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier.fillMaxSize().clip(CircleShape)
                .background(Color.White.copy(alpha = 0.10f))
                .border(2.dp, Color.White.copy(alpha = 0.30f), CircleShape)
        )
        Box(
            Modifier.size(56.dp)
                .offset { IntOffset(knob.x.roundToInt(), knob.y.roundToInt()) }
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.45f))
                .border(2.dp, Color(0xFF5FE07A), CircleShape)
        )
    }
}

@Composable
private fun KeyButton(label: String, key: Int) {
    Box(
        Modifier.size(58.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.45f))
            .border(2.dp, Color.White.copy(alpha = 0.4f), CircleShape)
            .pointerInput(key) {
                detectTapGestures(onPress = {
                    runCatching { CallbackBridge.sendKeyPress(key, 0, true) }
                    tryAwaitRelease()
                    runCatching { CallbackBridge.sendKeyPress(key, 0, false) }
                })
            },
        contentAlignment = Alignment.Center
    ) { Text(label, color = Color.White, fontWeight = FontWeight.Bold) }
}

@Composable
private fun HoldButton(label: String, key: Int) = KeyButton(label, key)

@Composable
private fun MouseButton(label: String, button: Int) {
    Box(
        Modifier.size(58.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.45f))
            .border(2.dp, Color.White.copy(alpha = 0.4f), CircleShape)
            .pointerInput(button) {
                detectTapGestures(onPress = {
                    runCatching { CallbackBridge.sendMouseButton(button, true) }
                    tryAwaitRelease()
                    runCatching { CallbackBridge.sendMouseButton(button, false) }
                })
            },
        contentAlignment = Alignment.Center
    ) { Text(label, color = Color.White, fontWeight = FontWeight.Bold) }
}
