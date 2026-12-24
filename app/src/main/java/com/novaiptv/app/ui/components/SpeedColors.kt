package com.novaiptv.app.ui.components

import com.novaiptv.app.ui.theme.nova
import androidx.compose.ui.graphics.Color
import com.novaiptv.app.player.SpeedLevel

/** سبز = خوب، زرد = متوسط، قرمز = ضعیف. */
fun speedColor(level: SpeedLevel): Color = when (level) {
    SpeedLevel.GOOD -> nova(0xFF4ADE80)
    SpeedLevel.MEDIUM -> nova(0xFFFBBF24)
    SpeedLevel.WEAK -> nova(0xFFFF6B6B)
}
