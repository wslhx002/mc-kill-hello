package com.minebox.launcher.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.minebox.launcher.data.di.ServiceLocator
import com.minebox.launcher.data.download.DownloadStatus
import com.minebox.launcher.ui.AppViewModel
import com.minebox.launcher.ui.components.EmptyState
import com.minebox.launcher.ui.toSizeText

@Composable
fun DownloadsScreen(vm: AppViewModel) {
    val tasks by vm.downloadTasks.collectAsState()

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("下载任务", style = MaterialTheme.typography.titleLarge)
            OutlinedButton(onClick = { ServiceLocator.downloadManager.clearFinished() }) {
                Text("清理已完成")
            }
        }
        if (tasks.isEmpty()) {
            EmptyState("暂无下载任务")
        } else {
            LazyColumn(Modifier.fillMaxSize()) {
                items(tasks, key = { it.id }) { task ->
                    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                task.name,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Text(statusText(task.status), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Spacer(Modifier.height(4.dp))
                        if (task.totalBytes > 0) {
                            LinearProgressIndicator(
                                progress = { task.downloadedBytes.toFloat() / task.totalBytes },
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else {
                            LinearProgressIndicator(Modifier.fillMaxWidth())
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "${task.downloadedBytes.toSizeText()} / ${task.totalBytes.toSizeText()}" +
                                if (task.speedBps > 0) "  ·  ${task.speedBps.toSizeText()}/s" else "",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        task.error?.let {
                            Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
                item { Spacer(Modifier.height(16.dp)) }
            }
        }
    }
}

private fun statusText(s: DownloadStatus): String = when (s) {
    DownloadStatus.QUEUED -> "等待"
    DownloadStatus.DOWNLOADING -> "下载中"
    DownloadStatus.VERIFYING -> "校验"
    DownloadStatus.DONE -> "完成"
    DownloadStatus.FAILED -> "失败"
}
