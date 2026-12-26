package com.novaiptv.app.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.novaiptv.app.data.Channel
import com.novaiptv.app.data.PlaylistEdits
import com.novaiptv.app.player.QualityPrefs
import com.novaiptv.app.ui.components.novaFocusSurface
import com.novaiptv.app.ui.theme.nova
import kotlinx.coroutines.launch

internal val ManageCyan get() = nova(0xFF00D4F0)
internal val ManageBgTop get() = nova(0xFF050B14)
internal val ManageBgBottom get() = nova(0xFF0D1B2A)
internal val ManageCardNormal get() = nova(0xFF0E2236)
internal val ManageCardBorder get() = nova(0xFF1E3A55)
internal val ManageTextSecondary get() = nova(0xFFB0C4D8)
internal val ManageTagBackground get() = nova(0xFF2A4A66)

/** هر بار فشردن دکمه چپ/راست در لیست‌های ویرایش، این‌قدر ردیف می‌پرد. */
internal const val MANAGE_PAGE_JUMP = 8

internal data class UndoState(
    val message: String,
    val previous: PlaylistEdits,
    val playlistId: String,
)

internal class EditorAction(
    val label: (List<String>) -> String,
    val run: (List<String>) -> Unit,
)

internal class DialogOption(
    val label: String,
    val onSelect: () -> Unit,
)

// ───────────────────────── Menu ─────────────────────────

@Composable
internal fun ManageMenu(
    playlistName: String?,
    onProvider: () -> Unit,
    onCategories: () -> Unit,
    onTrash: () -> Unit,
    onLongPressMenu: () -> Unit,
) {
    val first = remember { FocusRequester() }
    val context = LocalContext.current
    var multiMode by remember { mutableStateOf(QualityPrefs.multiMode(context)) }
    LaunchedEffect(Unit) { runCatching { first.requestFocus() } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 64.dp, vertical = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.Tv, contentDescription = null, tint = ManageCyan, modifier = Modifier.size(44.dp))
            Spacer(Modifier.width(14.dp))
            Column {
                Text("مدیریت کانال‌ها", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
                Text(
                    text = if (playlistName.isNullOrBlank()) "Channel Management" else "پلی‌لیست فعال: $playlistName",
                    color = ManageTextSecondary,
                    fontSize = 16.sp,
                )
            }
        }
        Spacer(Modifier.height(8.dp))

        MenuCard(
            icon = Icons.AutoMirrored.Filled.PlaylistAdd,
            title = "ارائه‌دهنده سرویس و پلی‌لیست‌ها",
            subtitle = "افزودن، ویرایش و حذف پلی‌لیست",
            modifier = Modifier.focusRequester(first),
            onClick = onProvider,
        )
        MenuCard(
            icon = Icons.Filled.Edit,
            title = "ویرایش دسته‌ها و کانال‌ها",
            subtitle = "پنهان کردن، حذف، انتقال و ترتیب دسته‌ها",
            onClick = onCategories,
        )
        MenuCard(
            icon = Icons.Filled.Tv,
            title = "کانال‌های چندکیفیتی",
            subtitle = QualityPrefs.title(multiMode),
            onClick = {
                multiMode = QualityPrefs.next(multiMode)
                QualityPrefs.setMultiMode(context, multiMode)
            },
        )
        MenuCard(
            icon = Icons.Filled.Delete,
            title = "سطل بازیافت",
            subtitle = "بازیابی کانال‌های حذف‌شده",
            onClick = onTrash,
        )
        MenuCard(
            icon = Icons.Filled.Edit,
            title = "منوی فشار طولانی",
            subtitle = "ترتیب و نمایش گزینه‌های منوی کانال",
            onClick = onLongPressMenu,
        )
    }
}

@Composable
private fun MenuCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .novaFocusSurface(
                interactionSource = interactionSource,
                shape = RoundedCornerShape(16.dp),
                unfocusedContainerColor = ManageCardNormal,
                unfocusedBorderColor = ManageCardBorder,
                onClick = onClick,
            )
            .padding(horizontal = 24.dp, vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = ManageCyan, modifier = Modifier.size(40.dp))
        Spacer(Modifier.width(18.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            Spacer(Modifier.height(4.dp))
            Text(subtitle, color = ManageTextSecondary, fontSize = 14.sp, maxLines = 1)
        }
    }
}

// ───────────────────────── Lists ─────────────────────────

@Composable
internal fun ListScreen(
    title: String,
    subtitle: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 48.dp, vertical = 24.dp),
    ) {
        Text(title, color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        Text(subtitle, color = ManageTextSecondary, fontSize = 15.sp, maxLines = 1)
        Spacer(Modifier.height(12.dp))
        content()
        Spacer(Modifier.height(6.dp))
        Text(
            text = "◀ ${MANAGE_PAGE_JUMP} ردیف پایین   •   ▶ ${MANAGE_PAGE_JUMP} ردیف بالا   •   OK انتخاب   •   Back بازگشت",
            color = ManageTextSecondary,
            fontSize = 13.sp,
        )
    }
}

@Composable
internal fun ChannelEditor(
    title: String,
    subtitle: String,
    channels: List<Channel>,
    tagFor: (Channel) -> String?,
    actions: List<EditorAction>,
) {
    var selected by remember { mutableStateOf<List<String>>(emptyList()) }

    ListScreen(
        title = title,
        subtitle = "$subtitle  •  ${channels.size} کانال  •  ${selected.size} انتخاب‌شده",
    ) {
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ActionButton(label = "انتخاب همه", enabled = channels.isNotEmpty()) {
                selected = com.novaiptv.app.data.SelectionPriority.selectAllPreservingOrder(
                    current = selected,
                    allKeys = channels.map { it.url }
                )
            }
            ActionButton(label = "پاک کردن انتخاب", enabled = selected.isNotEmpty()) {
                selected = emptyList()
            }
            for (action in actions) {
                ActionButton(label = action.label(selected), enabled = selected.isNotEmpty()) {
                    action.run(selected)
                    selected = emptyList()
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        if (channels.isEmpty()) {
            Text("موردی برای نمایش نیست.", color = ManageTextSecondary, fontSize = 18.sp, modifier = Modifier.weight(1f))
        } else {
            PagedColumn(items = channels, modifier = Modifier.weight(1f)) { _, channel, rowModifier ->
                val orderIndex = selected.indexOf(channel.url)
                val checked = orderIndex >= 0
                ListRow(
                    label = channel.name,
                    tag = tagFor(channel),
                    checked = checked,
                    orderNumber = if (checked) orderIndex + 1 else null,
                    modifier = rowModifier,
                    onClick = {
                        selected = com.novaiptv.app.data.SelectionPriority.toggleOrdered(
                            current = selected,
                            key = channel.url
                        )
                    },
                )
            }
        }
    }
}

/**
 * لیست با پرش سریع: دکمه چپ ریموت چند ردیف به پایین و دکمه راست چند ردیف به بالا می‌رود.
 * سطر باید [rowModifier] را در ابتدای زنجیره‌ی modifier خودش بگذارد (قبل از novaFocusSurface).
 */
@Composable
internal fun <T> PagedColumn(
    items: List<T>,
    modifier: Modifier = Modifier,
    row: @Composable (index: Int, item: T, rowModifier: Modifier) -> Unit,
) {
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var focusedIndex by remember { mutableIntStateOf(0) }
    var pendingFocus by remember { mutableStateOf<Int?>(0) }

    val jump: (Int) -> Unit = { delta ->
        if (items.isNotEmpty()) {
            val target = (focusedIndex + delta).coerceIn(0, items.lastIndex)
            if (target != focusedIndex) {
                pendingFocus = target
                scope.launch { listState.scrollToItem(target) }
            }
        }
    }

    LazyColumn(
        state = listState,
        modifier = modifier,
        contentPadding = PaddingValues(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        itemsIndexed(items) { index, item ->
            val requester = remember { FocusRequester() }
            LaunchedEffect(pendingFocus) {
                if (pendingFocus == index) {
                    runCatching { requester.requestFocus() }
                    pendingFocus = null
                }
            }
            row(
                index,
                item,
                Modifier
                    .focusRequester(requester)
                    .onFocusChanged { if (it.isFocused) focusedIndex = index }
                    .onKeyEvent { event ->
                        if (event.type != KeyEventType.KeyDown) {
                            false
                        } else when (event.key) {
                            Key.DirectionLeft -> {
                                jump(MANAGE_PAGE_JUMP)
                                true
                            }
                            Key.DirectionRight -> {
                                jump(-MANAGE_PAGE_JUMP)
                                true
                            }
                            else -> false
                        }
                    },
            )
        }
    }
}

@Composable
internal fun ListRow(
    label: String,
    modifier: Modifier = Modifier,
    tag: String? = null,
    trailing: String? = null,
    checked: Boolean? = null,
    orderNumber: Int? = null,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .novaFocusSurface(
                interactionSource = interactionSource,
                shape = RoundedCornerShape(12.dp),
                unfocusedContainerColor = ManageCardNormal,
                unfocusedBorderColor = ManageCardBorder,
                onClick = onClick,
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (checked != null) {
            Icon(
                imageVector = if (checked) Icons.Filled.CheckBox else Icons.Filled.CheckBoxOutlineBlank,
                contentDescription = null,
                tint = if (checked) ManageCyan else ManageTextSecondary,
                modifier = Modifier.size(28.dp),
            )
            if (orderNumber != null) {
                Spacer(Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(ManageCyan)
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = orderNumber.toString(),
                        color = ManageBgTop,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            Spacer(Modifier.width(14.dp))
        }
        Text(
            text = label,
            color = Color.White,
            fontSize = 18.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (tag != null) {
            Spacer(Modifier.width(12.dp))
            Text(
                text = tag,
                color = Color.White,
                fontSize = 12.sp,
                maxLines = 1,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(ManageTagBackground)
                    .padding(horizontal = 8.dp, vertical = 2.dp),
            )
        }
        if (trailing != null) {
            Spacer(Modifier.width(12.dp))
            Text(text = trailing, color = ManageTextSecondary, fontSize = 15.sp, maxLines = 1)
        }
    }
}

@Composable
internal fun ActionButton(
    label: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .novaFocusSurface(
                interactionSource = interactionSource,
                shape = RoundedCornerShape(12.dp),
                enabled = enabled,
                unfocusedContainerColor = ManageCardNormal,
                unfocusedBorderColor = ManageCardBorder,
                onClick = { if (enabled) onClick() },
            )
            .padding(horizontal = 18.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
}

@Composable
internal fun CenterMessage(
    text: String,
    buttonLabel: String? = null,
    onButton: () -> Unit = {},
) {
    val requester = remember { FocusRequester() }
    LaunchedEffect(buttonLabel) {
        if (buttonLabel != null) runCatching { requester.requestFocus() }
    }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(text, color = Color.White, fontSize = 20.sp, textAlign = TextAlign.Center)
        if (buttonLabel != null) {
            Spacer(Modifier.height(20.dp))
            Box(modifier = Modifier.focusRequester(requester)) {
                ActionButton(label = buttonLabel, onClick = onButton)
            }
        }
    }
}

@Composable
internal fun UndoBar(
    state: UndoState,
    modifier: Modifier = Modifier,
    onUndo: () -> Unit,
) {
    Row(
        modifier = modifier
            .padding(bottom = 20.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(nova(0xFF123550))
            .border(1.dp, ManageCardBorder, RoundedCornerShape(16.dp))
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(state.message, color = Color.White, fontSize = 16.sp, maxLines = 1)
        Spacer(Modifier.width(16.dp))
        ActionButton(label = "بازگردانی", onClick = onUndo)
    }
}

@Composable
internal fun ChoiceDialog(
    title: String,
    options: List<DialogOption>,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .width(560.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(nova(0xFF0A1625))
                .border(1.dp, ManageCardBorder, RoundedCornerShape(20.dp))
                .padding(20.dp),
        ) {
            Text(title, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            Spacer(Modifier.height(12.dp))
            if (options.isEmpty()) {
                Text("گزینه‌ای وجود ندارد.", color = ManageTextSecondary, fontSize = 16.sp)
            } else {
                PagedColumn(items = options, modifier = Modifier.heightIn(max = 380.dp)) { _, option, rowModifier ->
                    ListRow(
                        label = option.label,
                        modifier = rowModifier,
                        onClick = {
                            option.onSelect()
                            onDismiss()
                        },
                    )
                }
            }
        }
    }
}
