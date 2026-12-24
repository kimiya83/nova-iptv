package com.novaiptv.app.ui.channels

import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.nativeKeyEvent
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.novaiptv.app.data.Channel
import com.novaiptv.app.ui.theme.nova

/**
 * حالت جابه‌جایی: بالا/پایین یک ردیف، چپ آخر دسته، راست اول دسته،
 * OK یا Back ذخیره و خروج.
 */
@Composable
fun ChannelMoveDialog(
    channel: Channel,
    channels: List<Channel>,
    onDone: (List<Channel>) -> Unit
) {
    var list by remember { mutableStateOf(channels) }
    // OK که منو را باز کرده نباید همین پنجره را فوری ببندد
    var okPressedHere by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }

    val position = list.indexOfFirst { it.url == channel.url }

    fun moveTo(target: Int) {
        val from = list.indexOfFirst { it.url == channel.url }
        if (from < 0) return
        val to = target.coerceIn(0, list.lastIndex)
        list = list.toMutableList().apply { add(to, removeAt(from)) }
    }

    fun index() = list.indexOfFirst { it.url == channel.url }

    Dialog(onDismissRequest = { onDone(list) }) {
        Column(
            modifier = Modifier
                .width(460.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(nova(0xFF0B1626))
                .focusRequester(focus)
                .onKeyEvent { event ->
                    val down = event.type == KeyEventType.KeyDown
                    when (event.key) {
                        Key.DirectionUp -> { if (down) moveTo(index() - 1); true }
                        Key.DirectionDown -> { if (down) moveTo(index() + 1); true }
                        Key.DirectionLeft -> { if (down) moveTo(list.lastIndex); true }
                        Key.DirectionRight -> { if (down) moveTo(0); true }
                        Key.DirectionCenter, Key.Enter, Key.NumPadEnter -> {
                            if (down) {
                                if (event.nativeKeyEvent.repeatCount == 0) okPressedHere = true
                            } else if (okPressedHere) {
                                onDone(list)
                            }
                            true
                        }
                        else -> false
                    }
                }
                .focusable()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text("جابه‌جایی  ${position + 1} / ${list.size}", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            for (i in (position - 2)..(position + 2)) {
                val item = list.getOrNull(i)
                Text(
                    text = if (item == null) " " else "${i + 1}.  ${item.name}",
                    color = if (i == position) Color.Black else Color.White,
                    fontSize = 17.sp,
                    maxLines = 1,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (i == position) nova(0xFF00D4F0) else Color.Transparent)
                        .padding(8.dp)
                )
            }
            Text("▲▼ یک ردیف   ◀ آخر دسته   ▶ اول دسته   OK ذخیره", color = Color.LightGray, fontSize = 14.sp)
            // برای صفحهٔ لمسی
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                TapLabel("◀ آخر") { moveTo(list.lastIndex) }
                TapLabel("▲") { moveTo(index() - 1) }
                TapLabel("▼") { moveTo(index() + 1) }
                TapLabel("اول ▶") { moveTo(0) }
                TapLabel("ذخیره") { onDone(list) }
            }
        }
    }
}

@Composable
private fun TapLabel(text: String, onTap: () -> Unit) {
    Text(
        text,
        color = Color.White,
        fontSize = 18.sp,
        modifier = Modifier
            .pointerInput(onTap) { detectTapGestures { onTap() } }
            .padding(6.dp)
    )
}
