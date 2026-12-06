package com.minebox.launcher.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.minebox.launcher.ui.AppViewModel
import kotlin.math.roundToInt

@Composable
fun ControlsScreen(vm: AppViewModel, onBack: () -> Unit = {}) {
    val settings by vm.settings.collectAsState()
    BackHandler(onBack = onBack)

    Box(
        Modifier.fillMaxSize().background(Color(0xFF0A1410))
    ) {
        // Top panel
        Column(
            Modifier.fillMaxWidth().padding(12.dp)
                .background(Color.Black.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                .padding(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Rounded.ArrowBack, "返回", tint = Color.White)
                }
                Text("触控按键设置", color = Color.White, fontWeight = FontWeight.Bold)
            }
            Text("按键大小: %.2f".format(settings.controlScale), color = Color.White)
            Slider(
                value = settings.controlScale,
                onValueChange = { vm.setControlScale(it) },
                valueRange = 0.5f..1.6f
            )
            Text("按键透明度: %.2f".format(settings.controlAlpha), color = Color.White)
            Slider(
                value = settings.controlAlpha,
                onValueChange = { vm.setControlAlpha(it) },
                valueRange = 0.3f..1.0f
            )
            Text(
                "此为预览布局，实际按键逻辑需配合游戏运行时（Pojav）注入",
                color = Color.White.copy(alpha = 0.7f),
                style = MaterialTheme.typography.bodySmall
            )
        }

        val alpha = settings.controlAlpha
        val scale = settings.controlScale

        // Crosshair (center)
        Box(Modifier.align(Alignment.Center)) {
            Crosshair(alpha)
        }

        // Hotbar (bottom center)
        Row(
            Modifier.align(Alignment.BottomCenter).padding(bottom = 30.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            repeat(9) { i ->
                Box(
                    Modifier
                        .size((36 * scale).dp)
                        .graphicsLayer(alpha = alpha)
                        .background(
                            if (i == 0) Color(0xFF5FE07A).copy(alpha = 0.5f) else Color.White.copy(alpha = 0.12f),
                            RoundedCornerShape(4.dp)
                        )
                        .border(1.dp, Color.White.copy(alpha = 0.3f), RoundedCornerShape(4.dp))
                )
            }
        }

        // Joystick (bottom-left)
        Box(Modifier.align(Alignment.BottomStart).padding(start = 24.dp, bottom = 28.dp)) {
            VirtualJoystick(scale, alpha)
        }

        // Action buttons (bottom-right)
        Column(
            Modifier.align(Alignment.BottomEnd).padding(end = 20.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ControlButton("跳", scale, alpha)
                ControlButton("潜", scale, alpha)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ControlButton("攻", scale, alpha)
                ControlButton("用", scale, alpha)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ControlButton("仓", scale, alpha)
                ControlButton("聊", scale, alpha)
            }
        }
    }
}

@Composable
private fun VirtualJoystick(scale: Float, alpha: Float) {
    var offset by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
    val density = LocalDensity.current
    val base = (120 * scale).dp
    val knob = (52 * scale).dp
    val maxPx = with(density) { (base - knob).toPx() / 2f }
    Box(
        Modifier
            .size(base)
            .graphicsLayer(alpha = alpha)
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { offset = androidx.compose.ui.geometry.Offset.Zero },
                    onDragEnd = { offset = androidx.compose.ui.geometry.Offset.Zero },
                    onDrag = { change, drag ->
                        change.consume()
                        val next = offset + drag
                        offset = androidx.compose.ui.geometry.Offset(
                            next.x.coerceIn(-maxPx, maxPx),
                            next.y.coerceIn(-maxPx, maxPx)
                        )
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier.fillMaxSize()
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.12f))
                .border(2.dp, Color.White.copy(alpha = 0.35f), CircleShape)
        )
        Box(
            Modifier
                .size(knob)
                .offset { IntOffset(offset.x.roundToInt(), offset.y.roundToInt()) }
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.55f))
                .border(2.dp, Color(0xFF5FE07A), CircleShape)
        )
    }
}

@Composable
private fun ControlButton(label: String, scale: Float, alpha: Float) {
    Box(
        Modifier
            .size((54 * scale).dp)
            .graphicsLayer(alpha = alpha)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.45f))
            .border(2.dp, Color.White.copy(alpha = 0.4f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Text(label, color = Color.White, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun Crosshair(alpha: Float) {
    Box(Modifier.size(24.dp).graphicsLayer(alpha = alpha)) {
        Box(
            Modifier.align(Alignment.Center)
                .size(width = 18.dp, height = 2.dp)
                .background(Color.White)
        )
        Box(
            Modifier.align(Alignment.Center)
                .size(width = 2.dp, height = 18.dp)
                .background(Color.White)
        )
    }
}
