package com.example.iptv.ui.history

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.iptv.player.MediaItemDescriptor
import com.example.iptv.ui.theme.TvPalette

@Composable
fun HistoryScreen(
    items: List<MediaItemDescriptor>,
    onSelectItem: (MediaItemDescriptor) -> Unit,
    onClear: () -> Unit,
    onBack: () -> Unit
) {
    var visible by remember(items) { mutableStateOf(items) }
    Column(Modifier.fillMaxSize().padding(28.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(onClick = onBack) { Text("Back") }
            Text(
                "History",
                color = TvPalette.TextPrimary,
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.weight(1f)
            )
            if (visible.isNotEmpty()) {
                OutlinedButton(onClick = {
                    onClear()
                    visible = emptyList()
                }) { Text("Clear") }
            }
        }
        if (visible.isEmpty()) {
            Text("No recent channels yet.", color = TvPalette.TextSecondary)
        } else {
            Text("${visible.size} recent", color = TvPalette.TextSecondary)
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                items(visible, key = { it.id + it.streamUrl }) { item ->
                    OutlinedButton(onClick = { onSelectItem(item) }, modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                            Text(item.title, color = TvPalette.TextPrimary)
                            Text(
                                "${item.category.name} · ${item.groupTitle.ifBlank { "-" }}",
                                color = TvPalette.TextSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}
