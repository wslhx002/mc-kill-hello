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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.minebox.launcher.data.download.DownloadStatus
import com.minebox.launcher.data.download.DownloadTask
import com.minebox.launcher.ui.AppViewModel
import com.minebox.launcher.ui.components.EmptyState
import com.minebox.launcher.ui.theme.MineGreen
import com.minebox.launcher.ui.theme.MineSurface
import com.minebox.launcher.ui.theme.MineTextDim
import com.minebox.launcher.ui.toSizeText

@Composable
fun DownloadsScreen(vm: AppViewModel) {
    val tasks by vm.downloadTasks.collectAsStateWithLifecycle()

    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 18.dp, end = 10.dp, top = 16.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("下载任务", style = MaterialTheme.typography.headlineMedium)
                Text(
                    if (tasks.isEmpty()) "暂无任务" else "${tasks.size} 个任务",
                    style = MaterialTheme.typography.bodySmall,
                    color = MineTextDim
                )
            }
            IconButton(onClick = vm::clearFinishedDownloads, enabled = tasks.isNotEmpty()) {
                Icon(Icons.Rounded.DeleteSweep, contentDescription = "清除已结束任务")
            }
        }

        if (tasks.isEmpty()) {
            EmptyState(
                icon = Icons.Rounded.Download,
                title = "还没有下载任务",
                subtitle = "安装版本或下载模组时，进度会显示在这里。"
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(tasks.reversed(), key = { it.id }) { task ->
                    DownloadRow(task)
                }
            }
        }
    }
}

@Composable
private fun DownloadRow(task: DownloadTask) {
    Surface(shape = RoundedCornerShape(18.dp), color = MineSurface) {
        Column(Modifier.fillMaxWidth().padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StatusIcon(task)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        task.title,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        task.subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MineTextDim,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    when (task.status) {
                        DownloadStatus.QUEUED -> "排队"
                        DownloadStatus.RUNNING -> "${(task.progress * 100).toInt()}%"
                        DownloadStatus.DONE -> "完成"
                        DownloadStatus.FAILED -> "失败"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = when (task.status) {
                        DownloadStatus.DONE -> MineGreen
                        DownloadStatus.FAILED -> MaterialTheme.colorScheme.error
                        else -> MineTextDim
                    }
                )
            }
            if (task.status == DownloadStatus.RUNNING || task.status == DownloadStatus.QUEUED) {
                Spacer(Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { task.progress },
                    modifier = Modifier.fillMaxWidth(),
                    color = MineGreen,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        if (task.totalBytes > 0) {
                            "${task.downloadedBytes.toSizeText()} / ${task.totalBytes.toSizeText()}"
                        } else {
                            task.downloadedBytes.toSizeText()
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MineTextDim
                    )
                    if (task.speed > 0) {
                        Text(
                            "${task.speed.toSizeText()}/s",
                            style = MaterialTheme.typography.labelSmall,
                            color = MineGreen
                        )
                    }
                }
            }
            if (task.error != null) {
                Spacer(Modifier.height(6.dp))
                Text(
                    task.error,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@Composable
private fun StatusIcon(task: DownloadTask) {
    when (task.status) {
        DownloadStatus.DONE -> Icon(
            Icons.Rounded.CheckCircle,
            contentDescription = null,
            tint = MineGreen,
            modifier = Modifier.size(26.dp)
        )
        DownloadStatus.FAILED -> Icon(
            Icons.Rounded.ErrorOutline,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.error,
            modifier = Modifier.size(26.dp)
        )
        DownloadStatus.QUEUED -> Icon(
            Icons.Rounded.HourglassEmpty,
            contentDescription = null,
            tint = MineTextDim,
            modifier = Modifier.size(26.dp)
        )
        DownloadStatus.RUNNING -> CircularProgressIndicator(
            modifier = Modifier.size(24.dp),
            strokeWidth = 2.5.dp,
            color = MineGreen,
            trackColor = Color.Transparent
        )
    }
}
