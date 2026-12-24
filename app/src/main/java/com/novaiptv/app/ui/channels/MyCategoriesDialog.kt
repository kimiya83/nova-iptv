package com.novaiptv.app.ui.channels

import com.novaiptv.app.ui.theme.nova
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/** «دسته‌های من»: هر دسته را می‌شود نشان داد یا پنهان کرد. */
@Composable
fun MyCategoriesDialog(
    groups: List<String>,
    hidden: Set<String>,
    isPersian: Boolean,
    onToggle: (String) -> Unit,
    onShowAll: () -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(
            modifier = Modifier
                .width(560.dp)
                .background(nova(0xFF0A1625), RoundedCornerShape(20.dp))
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(if (isPersian) "دسته‌های من" else "My categories", color = Color.White, fontSize = 22.sp)
            Button(onClick = onShowAll) { Text(if (isPersian) "نمایش همه" else "Show all") }
            LazyColumn(modifier = Modifier.heightIn(max = 320.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(groups, key = { it }) { group ->
                    val shown = group !in hidden
                    Button(onClick = { onToggle(group) }, modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(group, maxLines = 1, modifier = Modifier.weight(1f))
                            Text(
                                if (shown) (if (isPersian) "✓ نمایش" else "✓ Shown")
                                else (if (isPersian) "پنهان" else "Hidden")
                            )
                        }
                    }
                }
            }
        }
    }
}
