package com.novaiptv.app.ui.components

import androidx.compose.ui.graphics.Color
import com.novaiptv.app.player.SpeedLevel

/** سبز = خوب، زرد = متوسط، قرمز = ضعیف. */
fun speedColor(level: SpeedLevel): Color = when (level) {
    SpeedLevel.GOOD -> Color(0xFF4ADE80)
    SpeedLevel.MEDIUM -> Color(0xFFFBBF24)
    SpeedLevel.WEAK -> Color(0xFFFF6B6B)
}
