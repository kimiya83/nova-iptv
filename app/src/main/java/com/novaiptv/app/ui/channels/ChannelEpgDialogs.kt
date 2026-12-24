package com.novaiptv.app.ui.channels

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import com.novaiptv.app.data.Channel
import com.novaiptv.app.data.epg.ChannelEpgPrefs
import com.novaiptv.app.data.epg.normalizeChannelName
import com.novaiptv.app.ui.components.ChoiceOption
import com.novaiptv.app.ui.components.NovaChoiceDialog

/** انتخاب دستی کانال EPG. شبیه‌ترین نام‌ها اول می‌آیند. */
@Composable
fun EpgMatchDialog(
    channel: Channel,
    loadChannels: suspend () -> List<Pair<String, String>>,
    onPicked: (String?) -> Unit,
    onDismiss: () -> Unit
) {
    var all by remember { mutableStateOf<List<Pair<String, String>>?>(null) }
    var query by remember { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { all = loadChannels() }

    val list = all
    when {
        list == null -> NovaChoiceDialog(
            title = "در حال دریافت EPG…",
            options = listOf(ChoiceOption("لغو") { onDismiss() }),
            onDismiss = onDismiss
        )

        searching -> {
            var text by remember { mutableStateOf(query) }
            AlertDialog(
                onDismissRequest = { searching = false },
                title = { Text("جست‌وجو در EPG") },
                text = { OutlinedTextField(value = text, onValueChange = { text = it }, singleLine = true) },
                confirmButton = {
                    Button(onClick = {
                        query = text.trim()
                        searching = false
                    }) { Text("جست‌وجو") }
                }
            )
        }

        else -> {
            val shown = remember(list, query) {
                if (query.isNotEmpty()) {
                    list.filter { it.second.contains(query, true) || it.first.contains(query, true) }
                } else {
                    val wanted = normalizeChannelName(channel.name)
                    list.sortedByDescending { (_, name) ->
                        val other = normalizeChannelName(name)
                        when {
                            other.isEmpty() -> 0
                            other == wanted -> 1000
                            other in wanted || wanted in other -> 500 + other.length
                            else -> other.commonPrefixWith(wanted).length
                        }
                    }
                }.take(100)
            }
            val options = listOf(
                ChoiceOption("🔍 جست‌وجو…") { searching = true },
                ChoiceOption("حذف تطبیق دستی") { onPicked(null) }
            ) + shown.map { (id, name) -> ChoiceOption(name) { onPicked(id) } }
            NovaChoiceDialog(
                title = if (list.isEmpty()) "EPG پیدا نشد" else "تطبیق EPG: ${channel.name}",
                options = options,
                onDismiss = { if (!searching) onDismiss() }
            )
        }
    }
}

@Composable
fun EpgOffsetDialog(urls: List<String>, onDismiss: () -> Unit) {
    var minutes by remember { mutableStateOf(ChannelEpgPrefs.offsetMinutes(urls.first())) }

    fun set(value: Int) {
        minutes = value.coerceIn(-12 * 60, 12 * 60)
        ChannelEpgPrefs.setOffset(urls, minutes)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("اختلاف ساعت EPG") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("$minutes دقیقه (مثبت = برنامه‌ها دیرتر)")
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Button(onClick = { set(minutes - 60) }) { Text("−60") }
                    Button(onClick = { set(minutes - 30) }) { Text("−30") }
                    Button(onClick = { set(minutes + 30) }) { Text("+30") }
                    Button(onClick = { set(minutes + 60) }) { Text("+60") }
                }
            }
        },
        confirmButton = { Button(onClick = onDismiss) { Text("تمام") } },
        dismissButton = { TextButton(onClick = { set(0) }) { Text("صفر") } }
    )
}
