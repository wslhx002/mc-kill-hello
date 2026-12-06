package com.minebox.launcher.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.PanTool
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.minebox.launcher.ui.AppViewModel
import com.minebox.launcher.ui.components.SectionCard
import com.minebox.launcher.ui.theme.MineGreen
import com.minebox.launcher.ui.theme.MineTextDim
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun ControlsScreen(vm: AppViewModel, onBack: () -> Unit) {
    val settings by vm.settings.collectAsStateWithLifecycle()
    var scale by remember(settings.controlScale) { mutableStateOf(settings.controlScale) }
    var alpha by remember(settings.controlAlpha) { mutableStateOf(settings.controlAlpha) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 28.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 8.dp, end = 16.dp, top = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回")
            }
            Column(Modifier.weight(1f)) {
                Text("游戏内控件", style = MaterialTheme.typography.headlineSmall)
                Text(
                    "Zalith Launcher 2 风格触屏布局",
                    style = MaterialTheme.typography.labelSmall,
                    color = MineTextDim
                )
            }
            IconButton(
                onClick = {
                    scale = 1f
                    alpha = 0.9f
                    vm.setControlScale(1f)
                    vm.setControlAlpha(0.9f)
                }
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = "恢复默认")
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 10.dp)
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(22.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF6FAEDF), Color(0xFF9CD0E8), Color(0xFF2F5A3B))
                    )
                )
        ) {
            Canvas(Modifier.fillMaxSize()) {
                drawCircle(
                    color = Color(0xFFFFF3C4).copy(alpha = 0.55f),
                    radius = size.minDimension * 0.12f,
                    center = Offset(size.width * 0.78f, size.height * 0.2f)
                )
                drawRect(
                    color = Color(0xFF3E7A45).copy(alpha = 0.85f),
                    topLeft = Offset(0f, size.height * 0.68f),
                    size = androidx.compose.ui.geometry.Size(size.width, size.height * 0.32f)
                )
                drawRect(
                    color = Color(0xFF2C5A32),
                    topLeft = Offset(0f, size.height * 0.84f),
                    size = androidx.compose.ui.geometry.Size(size.width, size.height * 0.16f)
                )
            }
            GameControlsOverlay(
                scale = scale,
                alpha = alpha,
                modifier = Modifier.fillMaxSize()
            )
            Text(
                "触屏布局预览",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.75f),
                modifier = Modifier.padding(10.dp)
            )
        }

        Column(
            modifier = Modifier.padding(horizontal = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            SectionCard(title = "控件大小", icon = Icons.Rounded.DirectionsRun) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "缩放 ${"%.2f".format(scale)}x",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        "默认 1.00x",
                        style = MaterialTheme.typography.labelSmall,
                        color = MineTextDim
                    )
                }
                Slider(
                    value = scale,
                    onValueChange = { scale = it },
                    valueRange = 0.7f..1.4f,
                    onValueChangeFinished = { vm.setControlScale(scale) }
                )
            }

            SectionCard(title = "控件透明度", icon = Icons.Rounded.PanTool) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "透明度 ${(alpha * 100).roundToInt()}%",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                }
                Slider(
                    value = alpha,
                    onValueChange = { alpha = it },
                    valueRange = 0.35f..1f,
                    onValueChangeFinished = { vm.setControlAlpha(alpha) }
                )
            }

            Surface(shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surface) {
                Column(Modifier.fillMaxWidth().padding(16.dp)) {
                    Text("说明", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "布局包含虚拟摇杆、跳跃 / 潜行、攻击 / 使用、疾跑、快捷栏、聊天与背包按钮。实际游戏中控件会覆盖在游戏画面之上；接入 PojavLauncher 的渲染运行时可启用触屏映射。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MineTextDim
                    )
                }
            }

            OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) {
                Text("返回设置")
            }
        }
    }
}

@Composable
private fun GameControlsOverlay(scale: Float, alpha: Float, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
    ) {
        val fade = alpha
        Crosshair(
            modifier = Modifier
                .align(Alignment.Center)
                .size(20.dp)
        )
        Hotbar(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 8.dp)
        )
        VirtualJoystick(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 14.dp, bottom = 48.dp),
            fade = fade
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 14.dp, bottom = 46.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ControlButton(Icons.Rounded.KeyboardArrowUp, fade = fade, size = 36.dp)
                ControlButton(Icons.Rounded.KeyboardArrowDown, fade = fade, size = 36.dp)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ControlButton(Icons.Rounded.FlashOn, fade = fade, size = 42.dp)
                ControlButton(Icons.Rounded.PanTool, fade = fade, size = 42.dp)
            }
        }
        Column(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 10.dp, end = 10.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            ControlButton(Icons.Rounded.Pause, fade = fade, size = 30.dp)
            ControlButton(Icons.Rounded.ChatBubble, fade = fade, size = 30.dp)
            ControlButton(Icons.Rounded.Inventory2, fade = fade, size = 30.dp)
        }
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(start = 10.dp, top = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                "HP 20",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = fade)
            )
            Text(
                "FOOD 20",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = fade)
            )
        }
    }
}

@Composable
private fun Crosshair(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val stroke = 1.5.dp.toPx()
        val color = Color.White.copy(alpha = 0.8f)
        drawLine(
            color = color,
            start = Offset(size.width / 2f, 0f),
            end = Offset(size.width / 2f, size.height),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
        drawLine(
            color = color,
            start = Offset(0f, size.height / 2f),
            end = Offset(size.width, size.height / 2f),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )
    }
}

@Composable
private fun Hotbar(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(4.dp))
            .background(Color.Black.copy(alpha = 0.28f))
            .padding(2.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        repeat(9) { index ->
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .border(
                        width = if (index == 0) 1.6.dp else 1.dp,
                        color = if (index == 0) MineGreen else Color.White.copy(alpha = 0.35f),
                        shape = RoundedCornerShape(3.dp)
                    )
                    .background(Color.White.copy(alpha = 0.05f))
            )
        }
    }
}

@Composable
private fun VirtualJoystick(modifier: Modifier = Modifier, fade: Float) {
    var knob by remember { mutableStateOf(Offset.Zero) }
    val maxRadius = with(androidx.compose.ui.platform.LocalDensity.current) { 34.dp.toPx() }

    Box(
        modifier = modifier
            .size(112.dp)
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragEnd = { knob = Offset.Zero },
                    onDragCancel = { knob = Offset.Zero },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        val next = knob + dragAmount
                        val distance = next.getDistance()
                        knob = if (distance > maxRadius && distance > 0f) {
                            next * (maxRadius / distance)
                        } else {
                            next
                        }
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(Color.Black.copy(alpha = 0.16f * fade))
            drawCircle(
                color = Color.White.copy(alpha = 0.35f * fade),
                radius = size.minDimension / 2f,
                style = Stroke(width = 1.5.dp.toPx())
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.12f * fade),
                radius = size.minDimension * 0.32f
            )
        }
        Box(
            modifier = Modifier
                .offset { IntOffset(knob.x.roundToInt(), knob.y.roundToInt()) }
                .size(46.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.38f * fade))
        )
    }
}

@Composable
private fun ControlButton(icon: ImageVector, fade: Float, size: Dp) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.32f * fade))
            .border(1.dp, Color.White.copy(alpha = 0.3f * fade), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = Color.White.copy(alpha = 0.9f * fade),
            modifier = Modifier.size(size * 0.5f)
        )
    }
}
