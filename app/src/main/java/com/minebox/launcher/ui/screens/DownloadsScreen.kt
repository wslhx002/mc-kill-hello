package com.minebox.launcher.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.minebox.launcher.data.di.ServiceLocator
import com.minebox.launcher.data.download.DownloadStatus
import com.minebox.launcher.data.download.DownloadTask
import com.minebox.launcher.ui.AppViewModel
import com.minebox.launcher.ui.components.EmptyState
import com.minebox.launcher.ui.components.PageHeader
import com.minebox.launcher.ui.toSizeText

@Composable
fun DownloadsScreen(vm: AppViewModel) {
    val tasks by vm.downloadTasks.collectAsState()

    Column(Modifier.fillMaxSize()) {
        PageHeader(
            "下载",
            "全部下载任务与实时速度",
            actions = {
                OutlinedButton(onClick = { ServiceLocator.downloadManager.clearFinished() }) {
                    Text("清理已完成")
                }
            }
        )
        if (tasks.isEmpty()) {
            EmptyState("暂无下载任务")
        } else {
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(tasks, key = { it.id }) { task -> DownloadRow(task) }
            }
        }
    }
}

@Composable
private fun DownloadRow(task: DownloadTask) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(
                task.name,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.width(10.dp))
            Text(statusText(task.status), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(6.dp))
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

private fun statusText(s: DownloadStatus): String = when (s) {
    DownloadStatus.QUEUED -> "等待"
    DownloadStatus.DOWNLOADING -> "下载中"
    DownloadStatus.VERIFYING -> "校验"
    DownloadStatus.DONE -> "完成"
    DownloadStatus.FAILED -> "失败"
}
