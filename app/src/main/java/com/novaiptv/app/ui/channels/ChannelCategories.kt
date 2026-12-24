package com.novaiptv.app.ui.channels

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.key
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novaiptv.app.localization.LocaleFormatter
import com.novaiptv.app.ui.components.longOkPress
import com.novaiptv.app.ui.theme.NovaTextSecondary

internal data class CategoryEntry(val key: String, val label: String, val count: Int = 0)

/** لیست دسته‌ها: همه کانال‌ها، منتخب‌ها و بعد بقیهٔ دسته‌ها؛ سمت شروع صفحه (در فارسی راست). */
@Composable
internal fun CategoryColumn(
    entries: List<CategoryEntry>,
    selectedKey: String,
    listState: LazyListState,
    selectedFocus: FocusRequester,
    startTarget: FocusRequester,
    onSelect: (String) -> Unit,
    onLongPress: (String) -> Unit,
    onRowFocused: () -> Unit,
    modifier: Modifier = Modifier
) {
    LazyColumn(
        state = listState,
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(4.dp),
        contentPadding = PaddingValues(vertical = 4.dp, horizontal = 4.dp)
    ) {
        items(items = entries, key = { "cat_${it.key}" }) { entry ->
            val selected = entry.key == selectedKey
            val isSpecial = entry.key == GROUP_ALL || entry.key == GROUP_FAVORITES
            CategoryRow(
                text = entry.label,
                count = entry.count,
                selected = selected,
                onClick = { onSelect(entry.key) },
                onLongClick = if (isSpecial) null else ({ onLongPress(entry.key) }),
                modifier = (if (selected) Modifier.focusRequester(selectedFocus) else Modifier)
                    .focusProperties { start = startTarget }
                    .onFocusChanged { if (it.isFocused) onRowFocused() }
            )
        }
    }
}

@Composable
private fun CategoryRow(
    text: String,
    count: Int?,
    selected: Boolean,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val interaction = remember { MutableInteractionSource() }
    val isFocused by interaction.collectIsFocusedAsState()

    Row(
        modifier = modifier
            .fillMaxWidth()
            .flatListRow(highlighted = isFocused, current = selected)
            .longOkPress(enabled = onLongClick != null) { onLongClick?.invoke() }
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Tab,
                onClick = onClick
            )
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleSmall.copy(
                fontSize = 17.sp,
                fontWeight = if (selected || isFocused) FontWeight.Bold else FontWeight.Medium,
                textDirection = TextDirection.Content
            ),
            color = if (selected && !isFocused) NeonCyan else Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (count != null) {
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = LocaleFormatter.formatNumber(context, count),
                color = NovaTextSecondary,
                fontSize = 13.sp
            )
        }
    }
}

/** عنوان دستهٔ باز شده بالای لیست کانال‌ها. */
@Composable
internal fun CategoryHeader(title: String, count: Int) {
    val context = LocalContext.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.Bold,
                textDirection = TextDirection.Content
            ),
            color = NeonCyan,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = LocaleFormatter.formatNumber(context, count),
            color = NovaTextSecondary,
            fontSize = 13.sp
        )
    }
}
