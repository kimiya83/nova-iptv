package com.example.iptv.ui.channels

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.iptv.data.XtreamClient
import com.example.iptv.player.MediaItemDescriptor

@Composable
fun EpisodePickerDialog(
    series: MediaItemDescriptor,
    onSelect: (MediaItemDescriptor) -> Unit,
    onDismiss: () -> Unit
) {
    val result by produceState<Result<List<MediaItemDescriptor>>?>(null, series.id) {
        value = XtreamClient.fetchEpisodes(series)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(series.title) },
        text = {
            val episodes = result?.getOrNull()
            when {
                result == null -> Text("Loading episodes...")
                episodes == null -> Text("Could not load episodes")
                episodes.isEmpty() -> Text("No episodes found")
                else -> LazyColumn(Modifier.heightIn(max = 360.dp)) {
                    items(episodes, key = { it.id }) { episode ->
                        OutlinedButton(onClick = { onSelect(episode) }, modifier = Modifier.fillMaxWidth()) {
                            Text(episode.title)
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}
