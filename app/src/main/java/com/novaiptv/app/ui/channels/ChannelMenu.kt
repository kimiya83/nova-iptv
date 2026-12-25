package com.novaiptv.app.ui.channels

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.novaiptv.app.R
import com.novaiptv.app.data.Channel
import com.novaiptv.app.data.ChannelEditsStore
import com.novaiptv.app.data.epg.ChannelEpgPrefs
import com.novaiptv.app.ui.components.ChoiceOption
import com.novaiptv.app.ui.components.NovaChoiceDialog

enum class ChannelAction(val title: String) {
    FAVORITE("افزودن/حذف علاقه‌مندی"),
    MOVE_CATEGORY("انتقال به دسته…"),
    RESTORE_CATEGORY("برگرداندن به دستهٔ اصلی"),
    MOVE("جابه‌جایی…"),
    RENAME("تغییر نام"),
    HIDE("پنهان کردن کانال"),
    REMOVE_HISTORY("حذف از تاریخچه"),
    EXTERNAL("پخش در پلیر دیگر"),
    EPG_MATCH("تطبیق EPG"),
    EPG_OFFSET("اختلاف ساعت EPG");

    // برگرداندن عنوان محلی‌شده برای گزینه‌های EPG
    fun displayTitle(context: Context): String = when (this) {
        EPG_MATCH -> context.getString(R.string.epg_action_match)
        EPG_OFFSET -> context.getString(R.string.epg_action_offset)
        else -> title
    }
}

/** ترتیب و نمایش گزینه‌های منوی فشار طولانی. */
object ChannelMenuPrefs {
    private fun prefs(context: Context) =
        context.getSharedPreferences("channel_menu", Context.MODE_PRIVATE)

    fun order(context: Context): List<ChannelAction> {
        val saved = prefs(context).getString("order", "").orEmpty()
            .split(",")
            .mapNotNull { name -> ChannelAction.values().firstOrNull { it.name == name } }
        return saved + ChannelAction.values().filter { it !in saved }
    }

    fun hidden(context: Context): Set<String> =
        prefs(context).getStringSet("hidden", emptySet()).orEmpty().toSet()

    fun save(context: Context, order: List<ChannelAction>, hidden: Set<String>) {
        prefs(context).edit()
            .putString("order", order.joinToString(",") { it.name })
            .putStringSet("hidden", hidden)
            .apply()
    }

    fun reset(context: Context) = prefs(context).edit().clear().apply()
}

private enum class Step { MENU, MOVE, NEW_CATEGORY, ORDER, RENAME, EPG_MATCH, EPG_OFFSET }

@Composable
fun ChannelLongPressMenu(
    channel: Channel,
    playlistId: String,
    groups: List<String>,
    inHistory: Boolean,
    canMove: Boolean,
    moveList: List<Channel>,
    onSaveOrder: (List<Channel>) -> Unit,
    onToggleFavorite: () -> Unit,
    onRemoveHistory: () -> Unit,
    onChanged: () -> Unit,
    loadEpgChannels: suspend () -> List<Pair<String, String>>,
    loadEpgError: () -> String? = { null },
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val store = remember { ChannelEditsStore.of(context) }
    var step by remember { mutableStateOf(Step.MENU) }
    // کانال چندکیفیتی: تغییر روی همهٔ کیفیت‌ها اعمال می‌شود
    val urls = (listOf(channel.url) + channel.variants.map { it.url }).toSet()
    val moved = urls.any { it in store.editsFor(playlistId).movedTo }

    fun finish() {
        onChanged()
        onDismiss()
    }

    when (step) {
        Step.MENU -> {
            val hidden = ChannelMenuPrefs.hidden(context)
            val options = ChannelMenuPrefs.order(context)
                .filter { it.name !in hidden }
                .filter { it != ChannelAction.RESTORE_CATEGORY || moved }
                .filter { it != ChannelAction.MOVE || canMove }
                .filter { it != ChannelAction.REMOVE_HISTORY || inHistory }
                .map { action ->
                    ChoiceOption(action.displayTitle(context)) {
                        when (action) {
                            ChannelAction.FAVORITE -> {
                                onToggleFavorite()
                                onDismiss()
                            }
                            ChannelAction.MOVE_CATEGORY -> step = Step.MOVE
                            ChannelAction.MOVE -> step = Step.ORDER
                            ChannelAction.EPG_MATCH -> step = Step.EPG_MATCH
                            ChannelAction.EPG_OFFSET -> step = Step.EPG_OFFSET
                            ChannelAction.RENAME -> step = Step.RENAME
                            ChannelAction.RESTORE_CATEGORY -> {
                                store.update(playlistId) { it.copy(movedTo = it.movedTo - urls) }
                                finish()
                            }
                            ChannelAction.HIDE -> {
                                store.update(playlistId) { it.copy(hiddenUrls = it.hiddenUrls + urls) }
                                finish()
                            }
                            ChannelAction.REMOVE_HISTORY -> {
                                onRemoveHistory()
                                onDismiss()
                            }
                            ChannelAction.EXTERNAL -> {
                                runCatching {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW)
                                            .setDataAndType(Uri.parse(channel.url), "video/*")
                                    )
                                }.onFailure {
                                    Toast.makeText(context, "پلیر دیگری پیدا نشد", Toast.LENGTH_SHORT).show()
                                }
                                onDismiss()
                            }
                        }
                        Unit
                    }
                }
            NovaChoiceDialog(
                title = channel.name,
                options = options,
                onDismiss = { if (step == Step.MENU) onDismiss() }
            )
        }

        Step.MOVE -> NovaChoiceDialog(
            title = "انتقال به دسته",
            options = listOf(ChoiceOption("➕ دستهٔ جدید…") { step = Step.NEW_CATEGORY }) +
                groups.filter { it != channel.group }.map { group ->
                ChoiceOption(group) {
                    store.update(playlistId) { edits ->
                        edits.copy(movedTo = edits.movedTo + urls.associateWith { group })
                    }
                    finish()
                }
            },
            onDismiss = { if (step == Step.MOVE) onDismiss() }
        )

        Step.NEW_CATEGORY -> NewCategoryDialog(
            onCreate = { group ->
                store.update(playlistId) { edits ->
                    edits.copy(movedTo = edits.movedTo + urls.associateWith { group })
                }
                finish()
            },
            onDismiss = onDismiss
        )

        Step.ORDER -> ChannelMoveDialog(
            channel = channel,
            channels = moveList,
            onDone = {
                onSaveOrder(it)
                onDismiss()
            }
        )

        Step.EPG_MATCH -> EpgMatchDialog(
            channel = channel,
            loadChannels = loadEpgChannels,
            loadError = loadEpgError,
            onPicked = { id ->
                ChannelEpgPrefs.setMatch(urls, id)
                finish()
            },
            onDismiss = onDismiss
        )

        Step.EPG_OFFSET -> EpgOffsetDialog(urls = urls.toList(), onDismiss = onDismiss)

        Step.RENAME -> {
            var name by remember { mutableStateOf(channel.name) }
            AlertDialog(
                onDismissRequest = onDismiss,
                title = { Text("تغییر نام") },
                text = { OutlinedTextField(value = name, onValueChange = { name = it }, singleLine = true) },
                confirmButton = {
                    Button(onClick = {
                        val clean = name.trim()
                        if (clean.isNotEmpty()) {
                            store.update(playlistId) { edits ->
                                edits.copy(renamed = edits.renamed + urls.associateWith { clean })
                            }
                        }
                        finish()
                    }) { Text("ذخیره") }
                },
                dismissButton = { TextButton(onClick = onDismiss) { Text("لغو") } }
            )
        }
    }
}

/** نام دستهٔ جدید را می‌گیرد. دسته با اولین کانالی که به آن منتقل شود ساخته می‌شود. */
@Composable
fun NewCategoryDialog(onCreate: (String) -> Unit, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("دستهٔ جدید") },
        text = { OutlinedTextField(value = name, onValueChange = { name = it }, singleLine = true) },
        confirmButton = {
            Button(onClick = { if (name.isNotBlank()) onCreate(name.trim()) }) { Text("ساختن و انتقال") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("لغو") } }
    )
}
