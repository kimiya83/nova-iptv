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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.novaiptv.app.R
import com.novaiptv.app.data.Channel
import com.novaiptv.app.data.epg.ChannelEpgPrefs
import com.novaiptv.app.data.epg.EpgFormat
import com.novaiptv.app.data.epg.normalizeChannelName
import com.novaiptv.app.ui.components.ChoiceOption
import com.novaiptv.app.ui.components.NovaChoiceDialog

private const val EPG_MATCH_PAGE_SIZE = 50

/** انتخاب دستی کانال EPG با صفحه‌بندی، نمایش خطا و مرتب‌سازی بر اساس شباهت نام. */
@Composable
fun EpgMatchDialog(
    channel: Channel,
    loadChannels: suspend () -> List<Pair<String, String>>,
    loadError: () -> String? = { null },
    onPicked: (String?) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var all by remember { mutableStateOf<List<Pair<String, String>>?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var reloadCount by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }
    var page by remember { mutableIntStateOf(0) }

    LaunchedEffect(reloadCount) {
        all = null
        errorMsg = null
        val loaded = loadChannels()
        all = loaded
        if (loaded.isEmpty()) {
            errorMsg = loadError()
        }
    }

    val list = all
    when {
        list == null -> NovaChoiceDialog(
            title = stringResource(R.string.epg_match_loading),
            options = listOf(ChoiceOption(stringResource(R.string.action_cancel)) { onDismiss() }),
            onDismiss = onDismiss
        )

        searching -> {
            var text by remember(query) { mutableStateOf(query) }
            AlertDialog(
                onDismissRequest = { searching = false },
                title = { Text(stringResource(R.string.epg_match_search_title)) },
                text = { OutlinedTextField(value = text, onValueChange = { text = it }, singleLine = true) },
                confirmButton = {
                    Button(onClick = {
                        query = text.trim()
                        page = 0
                        searching = false
                    }) { Text(stringResource(R.string.epg_match_search_action)) }
                },
                dismissButton = {
                    TextButton(onClick = { searching = false }) {
                        Text(stringResource(R.string.action_cancel))
                    }
                }
            )
        }

        list.isEmpty() && errorMsg != null -> {
            NovaChoiceDialog(
                title = stringResource(R.string.epg_match_error_title),
                options = listOf(
                    ChoiceOption(errorMsg.orEmpty()) {},
                    ChoiceOption(stringResource(R.string.action_retry)) { reloadCount++ },
                    ChoiceOption(stringResource(R.string.action_cancel)) { onDismiss() }
                ),
                onDismiss = onDismiss
            )
        }

        else -> {
            val filtered = remember(list, query) {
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
                }
            }
            val total = filtered.size
            val totalPages = if (total == 0) 1 else (total + EPG_MATCH_PAGE_SIZE - 1) / EPG_MATCH_PAGE_SIZE
            val safePage = page.coerceIn(0, totalPages - 1)
            val fromIndex = safePage * EPG_MATCH_PAGE_SIZE
            val toIndex = (fromIndex + EPG_MATCH_PAGE_SIZE).coerceAtMost(total)
            val pageItems = if (fromIndex < toIndex) filtered.subList(fromIndex, toIndex) else emptyList()

            val options = buildList {
                add(ChoiceOption(context.getString(R.string.epg_match_search_btn)) { searching = true })
                add(ChoiceOption(context.getString(R.string.epg_match_clear)) { onPicked(null) })
                if (total > 0) {
                    val countLabel = context.getString(
                        R.string.epg_match_showing_count,
                        EpgFormat.digits(context, (fromIndex + 1).toString()),
                        EpgFormat.digits(context, toIndex.toString()),
                        EpgFormat.digits(context, total.toString())
                    )
                    add(ChoiceOption(countLabel) {})
                }
                if (safePage > 0) {
                    add(
                        ChoiceOption(
                            context.getString(
                                R.string.epg_match_page_prev,
                                EpgFormat.digits(context, safePage.toString()),
                                EpgFormat.digits(context, totalPages.toString())
                            )
                        ) { page = safePage - 1 }
                    )
                }
                pageItems.forEach { (id, name) ->
                    add(ChoiceOption(name) { onPicked(id) })
                }
                if (safePage + 1 < totalPages) {
                    add(
                        ChoiceOption(
                            context.getString(
                                R.string.epg_match_page_next,
                                EpgFormat.digits(context, (safePage + 2).toString()),
                                EpgFormat.digits(context, totalPages.toString())
                            )
                        ) { page = safePage + 1 }
                    )
                }
            }
            NovaChoiceDialog(
                title = if (list.isEmpty()) {
                    stringResource(R.string.epg_match_not_found)
                } else {
                    stringResource(R.string.epg_match_title, channel.name)
                },
                options = options,
                onDismiss = { if (!searching) onDismiss() }
            )
        }
    }
}

/** تنظیم اختلاف ساعت EPG با پیش‌نمایش موقت و دکمه‌های تأیید و لغو واقعی. */
@Composable
fun EpgOffsetDialog(urls: List<String>, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var draftMinutes by remember { mutableIntStateOf(ChannelEpgPrefs.offsetMinutes(urls.first())) }

    fun adjust(value: Int) {
        draftMinutes = value.coerceIn(-12 * 60, 12 * 60)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.epg_offset_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    stringResource(
                        R.string.epg_offset_value,
                        EpgFormat.digits(context, draftMinutes.toString())
                    )
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Button(onClick = { adjust(draftMinutes - 60) }) { Text(EpgFormat.digits(context, "−60")) }
                    Button(onClick = { adjust(draftMinutes - 30) }) { Text(EpgFormat.digits(context, "−30")) }
                    Button(onClick = { adjust(draftMinutes + 30) }) { Text(EpgFormat.digits(context, "+30")) }
                    Button(onClick = { adjust(draftMinutes + 60) }) { Text(EpgFormat.digits(context, "+60")) }
                }
                TextButton(onClick = { adjust(0) }) {
                    Text(stringResource(R.string.epg_offset_reset))
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                ChannelEpgPrefs.setOffset(urls, draftMinutes)
                onDismiss()
            }) { Text(stringResource(R.string.epg_offset_done)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        }
    )
}
