package com.novaiptv.app.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.novaiptv.app.ui.theme.NovaCyanBright

/** Highlights this element while it, or a control inside it, has remote focus. */
fun Modifier.tvFocusHighlight(shape: Shape = RoundedCornerShape(14.dp)): Modifier = composed {
    var focused by remember { mutableStateOf(false) }
    this
        .onFocusChanged { focused = it.hasFocus }
        .background(if (focused) NovaCyanBright.copy(alpha = 0.22f) else Color.Transparent, shape)
        .border(3.dp, if (focused) NovaCyanBright else Color.Transparent, shape)
}
