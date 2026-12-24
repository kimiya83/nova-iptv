package com.novaiptv.app.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novaiptv.app.ui.channels.ChannelMenuPrefs

/** نمایش/پنهان کردن و جابه‌جایی گزینه‌های منوی فشار طولانی. */
@Composable
fun ChannelMenuSettings() {
    val context = LocalContext.current
    var order by remember { mutableStateOf(ChannelMenuPrefs.order(context)) }
    var hidden by remember { mutableStateOf(ChannelMenuPrefs.hidden(context)) }
    val first = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { first.requestFocus() } }

    fun move(index: Int, delta: Int) {
        val target = index + delta
        if (target !in order.indices) return
        order = order.toMutableList().apply { add(target, removeAt(index)) }
        ChannelMenuPrefs.save(context, order, hidden)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 64.dp, vertical = 24.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text("منوی فشار طولانی کانال", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        order.forEachIndexed { index, action ->
            androidx.compose.runtime.key(action) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val shown = action.name !in hidden
                    Text(
                        action.title,
                        color = if (shown) Color.White else Color.Gray,
                        fontSize = 17.sp,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            hidden = if (shown) hidden + action.name else hidden - action.name
                            ChannelMenuPrefs.save(context, order, hidden)
                        },
                        modifier = if (index == 0) Modifier.focusRequester(first) else Modifier
                    ) { Text(if (shown) "نمایش" else "پنهان") }
                    Button(onClick = { move(index, -1) }) { Text("▲") }
                    Button(onClick = { move(index, 1) }) { Text("▼") }
                }
            }
        }
        Button(onClick = {
            ChannelMenuPrefs.reset(context)
            order = ChannelMenuPrefs.order(context)
            hidden = emptySet()
        }) { Text("بازنشانی  Reset") }
    }
}
