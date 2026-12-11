package com.minebox.launcher.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.minebox.launcher.data.model.LoaderType
import com.minebox.launcher.data.model.ModSource

@Composable
fun SectionCard(
    title: String? = null,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Column(Modifier.padding(14.dp)) {
            if (title != null) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(bottom = 6.dp)
                )
            }
            content()
        }
    }
}

private fun loaderColor(loader: LoaderType): Color = when (loader) {
    LoaderType.VANILLA -> Color(0xFFB0BEC5)
    LoaderType.FABRIC -> Color(0xFFDDB13A)
    LoaderType.FORGE -> Color(0xFFE07B59)
    LoaderType.NEOFORGE -> Color(0xFFE84B4B)
}

@Composable
fun LoaderBadge(loader: LoaderType) {
    val color = loaderColor(loader)
    AssistChip(
        onClick = {},
        label = { Text(loader.displayName, fontWeight = FontWeight.Medium) },
        colors = AssistChipDefaults.assistChipColors(containerColor = color.copy(alpha = 0.22f))
    )
}

@Composable
fun SourceBadge(source: ModSource) {
    val color = when (source) {
        ModSource.MODRINTH -> Color(0xFF1BD96A)
        ModSource.CURSEFORGE -> Color(0xFFFF7A00)
    }
    AssistChip(
        onClick = {},
        label = { Text(source.displayName) },
        colors = AssistChipDefaults.assistChipColors(containerColor = color.copy(alpha = 0.22f))
    )
}

@Composable
fun StatTile(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun EmptyState(message: String, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(message, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun KeyValueRow(key: String, value: String) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(key, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontWeight = FontWeight.Medium)
    }
}
