package com.novaiptv.app.ui.components

import com.novaiptv.app.ui.theme.nova
import com.novaiptv.app.player.RemotePrefs
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.novaiptv.app.player.PlayerBackend
import kotlinx.coroutines.launch

private val DialogBg get() = nova(0xFF0A1625)
private val RowNormal get() = nova(0xFF0E2236)
private val RowBorder get() = nova(0xFF1E3A55)
private val TextSoft get() = nova(0xFFB0C4D8)

private const val CHOICE_PAGE_JUMP = 8


// ───────────────────────── Long press ─────────────────────────

/**
 * با نگه‌داشتن OK (یا Enter) به مدت [thresholdMs] (و همچنین با فشردن یک‌باره‌ی دکمه Menu ریموت)
 * [onLongPress] را صدا می‌زند. بعد از نگه‌داشتن، رها کردن دکمه کلیک معمولی را اجرا نمی‌کند.
 * باید قبل از clickable در زنجیره‌ی modifier بیاید.
 */
@Composable
fun Modifier.longOkPress(
    enabled: Boolean = true,
    thresholdMs: Long? = null,
    onLongPress: () -> Unit,
): Modifier {
    var fired by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val holdMs = thresholdMs ?: remember { RemotePrefs.longPressMs(context) }
    val latest by rememberUpdatedState(onLongPress)
    if (!enabled) return this

    return this.onPreviewKeyEvent { event ->
        if (event.key == Key.Menu) {
            if (event.type == KeyEventType.KeyDown && event.nativeKeyEvent.repeatCount == 0) {
                latest()
                true
            } else {
                false
            }
        } else {
            val isOk = event.key == Key.DirectionCenter ||
                event.key == Key.Enter ||
                event.key == Key.NumPadEnter
            if (!isOk) {
                false
            } else when (event.type) {
                KeyEventType.KeyDown -> {
                    val native = event.nativeKeyEvent
                    if (native.repeatCount == 0) fired = false
                    if (!fired && native.repeatCount > 0 &&
                        native.eventTime - native.downTime >= holdMs
                    ) {
                        fired = true
                        latest()
                        true
                    } else {
                        fired
                    }
                }
                KeyEventType.KeyUp -> {
                    if (fired) {
                        fired = false
                        true
                    } else {
                        false
                    }
                }
                else -> false
            }
        }
    }
}

/**
 * OK که پنجره را باز کرده (هنوز پایین است) نباید گزینهٔ اول را انتخاب کند.
 * فقط فشاری پذیرفته می‌شود که داخل همین پنجره شروع شده باشد.
 */
@Composable
private fun Modifier.ignoreHeldOk(): Modifier {
    var armed by remember { mutableStateOf(false) }
    return this.onPreviewKeyEvent { event ->
        val isOk = event.key == Key.DirectionCenter ||
            event.key == Key.Enter ||
            event.key == Key.NumPadEnter
        if (!isOk) {
            false
        } else {
            if (event.type == KeyEventType.KeyDown && event.nativeKeyEvent.repeatCount == 0) armed = true
            !armed
        }
    }
}

// ───────────────────────── Engine helpers ─────────────────────────

fun parseBackend(name: String?): PlayerBackend? =
    if (name == null) null else PlayerBackend.values().firstOrNull { it.name == name }

fun engineLabel(backend: PlayerBackend): String = when (backend) {
    PlayerBackend.EXO -> "ExoPlayer"
    PlayerBackend.VLC_HW -> "VLC سخت‌افزاری"
    PlayerBackend.VLC_HW_TEXTURE -> "VLC سخت‌افزاری + Texture"
    PlayerBackend.VLC_SW -> "VLC نرم‌افزاری"
}

fun engineShortLabel(backend: PlayerBackend): String = when (backend) {
    PlayerBackend.EXO -> "Exo"
    PlayerBackend.VLC_HW -> "VLC HW"
    PlayerBackend.VLC_HW_TEXTURE -> "VLC HW+T"
    PlayerBackend.VLC_SW -> "VLC SW"
}

/** گزینه‌های انتخاب موتور پخش؛ null یعنی «پیش‌فرض» (برگشت به تنظیم کلی). */
fun engineOptions(current: PlayerBackend?, onPick: (PlayerBackend?) -> Unit): List<ChoiceOption> {
    val list = ArrayList<ChoiceOption>()
    val defaultLabel = (if (current == null) "✓ " else "") + "پیش‌فرض (تنظیم کلی پخش)"
    list.add(ChoiceOption(defaultLabel) { onPick(null) })
    for (backend in PlayerBackend.values()) {
        val label = (if (backend == current) "✓ " else "") + engineLabel(backend)
        list.add(ChoiceOption(label) { onPick(backend) })
    }
    return list
}

// ───────────────────────── Dialog ─────────────────────────

class ChoiceOption(
    val label: String,
    val onSelect: () -> Unit,
)

/** یک کادر در پنجرهٔ انتخاب کیفیت. */
data class QualityChoice(val label: String, val hint: String, val selected: Boolean)

/** کادرهای کنار هم برای انتخاب کیفیت؛ چپ و راست بین کادرها می‌رود و Back می‌بندد. */
@Composable
fun NovaQualityPickerDialog(
    title: String,
    choices: List<QualityChoice>,
    initialIndex: Int,
    onPick: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Column(
            modifier = Modifier
                .width((choices.size * 170 + 40).coerceIn(420, 820).dp)
                .clip(RoundedCornerShape(20.dp))
                .background(DialogBg)
                .border(1.dp, RowBorder, RoundedCornerShape(20.dp))
                .ignoreHeldOk()
                .padding(20.dp),
        ) {
            Text(
                title,
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(4.dp))
            Text("کیفیت پخش  Quality", color = TextSoft, fontSize = 14.sp)
            Spacer(Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                choices.forEachIndexed { index, choice ->
                    val requester = remember { FocusRequester() }
                    val interactionSource = remember { MutableInteractionSource() }
                    if (index == initialIndex) {
                        LaunchedEffect(Unit) { runCatching { requester.requestFocus() } }
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .height(112.dp)
                            .focusRequester(requester)
                            .novaFocusSurface(
                                interactionSource = interactionSource,
                                shape = RoundedCornerShape(14.dp),
                                unfocusedContainerColor = RowNormal,
                                unfocusedBorderColor = RowBorder,
                                onClick = { onPick(index) },
                            )
                            .padding(12.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            choice.label,
                            color = Color.White,
                            fontSize = 26.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(choice.hint, color = TextSoft, fontSize = 13.sp, maxLines = 1)
                        if (choice.selected) {
                            Spacer(Modifier.height(2.dp))
                            Text("✓", color = Color.White, fontSize = 14.sp)
                        }
                    }
                }
            }
        }
    }
}

/** پنجره‌ی انتخاب با فوکوس ریموت؛ دکمه چپ/راست چند ردیف می‌پرد و Back آن را می‌بندد. */
@Composable
fun NovaChoiceDialog(
    title: String,
    options: List<ChoiceOption>,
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
                .background(DialogBg)
                .border(1.dp, RowBorder, RoundedCornerShape(20.dp))
                .ignoreHeldOk()
                .padding(20.dp),
        ) {
            Text(title, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 1)
            Spacer(Modifier.height(12.dp))
            if (options.isEmpty()) {
                Text("گزینه‌ای وجود ندارد.", color = TextSoft, fontSize = 16.sp)
            } else {
                ChoiceList(options = options, onDismiss = onDismiss)
            }
        }
    }
}

@Composable
private fun ChoiceList(
    options: List<ChoiceOption>,
    onDismiss: () -> Unit,
) {
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var focusedIndex by remember { mutableIntStateOf(0) }
    var pendingFocus by remember { mutableStateOf<Int?>(0) }

    val jump: (Int) -> Unit = { delta ->
        if (options.isNotEmpty()) {
            val target = (focusedIndex + delta).coerceIn(0, options.lastIndex)
            if (target != focusedIndex) {
                pendingFocus = target
                scope.launch { listState.scrollToItem(target) }
            }
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.heightIn(max = 380.dp),
        contentPadding = PaddingValues(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        itemsIndexed(options) { index, option ->
            val requester = remember { FocusRequester() }
            val interactionSource = remember { MutableInteractionSource() }
            LaunchedEffect(pendingFocus) {
                if (pendingFocus == index) {
                    runCatching { requester.requestFocus() }
                    pendingFocus = null
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(requester)
                    .onFocusChanged { if (it.isFocused) focusedIndex = index }
                    .onKeyEvent { event ->
                        if (event.type != KeyEventType.KeyDown) {
                            false
                        } else when (event.key) {
                            Key.DirectionLeft -> {
                                jump(CHOICE_PAGE_JUMP)
                                true
                            }
                            Key.DirectionRight -> {
                                jump(-CHOICE_PAGE_JUMP)
                                true
                            }
                            else -> false
                        }
                    }
                    .novaFocusSurface(
                        interactionSource = interactionSource,
                        shape = RoundedCornerShape(12.dp),
                        unfocusedContainerColor = RowNormal,
                        unfocusedBorderColor = RowBorder,
                        onClick = {
                            option.onSelect()
                            onDismiss()
                        },
                    )
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Text(
                    text = option.label,
                    color = Color.White,
                    fontSize = 18.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
