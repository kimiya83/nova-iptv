package com.example.iptv.ui.search

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.unit.dp
import com.example.iptv.player.MediaItemDescriptor
import com.example.iptv.ui.theme.TvPalette

@Composable
fun SearchScreen(
    allItems: List<MediaItemDescriptor>,
    onSelectItem: (MediaItemDescriptor) -> Unit,
    onBack: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val results = remember(query, allItems) {
        if (query.isBlank()) emptyList()
        else allItems.filter {
            it.title.contains(query, true) || it.groupTitle.contains(query, true)
        }.take(200)
    }

    Column(Modifier.fillMaxSize().padding(28.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(onClick = onBack) { Text("Back") }
            Text("Search", color = TvPalette.TextPrimary, style = MaterialTheme.typography.headlineSmall)
        }
        Surface(color = TvPalette.Surface, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
            BasicTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                textStyle = LocalTextStyle.current.copy(color = TvPalette.TextPrimary),
                cursorBrush = SolidColor(TvPalette.FocusAccent),
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                decorationBox = { inner ->
                    if (query.isEmpty()) Text("Type channel or movie name...", color = TvPalette.TextSecondary)
                    inner()
                }
            )
        }
        Text(
            if (query.isBlank()) "Start typing to search" else "${results.size} results",
            color = TvPalette.TextSecondary
        )
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
            items(results, key = { it.id + it.streamUrl }) { item ->
                OutlinedButton(onClick = { onSelectItem(item) }, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        Text(item.title, color = TvPalette.TextPrimary)
                        Text(
                            "${item.category.name} · ${item.groupTitle.ifBlank { "—" }}",
                            color = TvPalette.TextSecondary
                        )
                    }
                }
            }
        }
    }
}
