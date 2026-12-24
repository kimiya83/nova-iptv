package com.novaiptv.app.ui.theme

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

enum class NovaAccent(val title: String, val hue: Float?) {
    CYAN("فیروزه‌ای  Cyan", null),
    GOLD("طلایی  Gold", 44f),
    GREEN("سبز  Green", 142f)
}

/** تنظیمات ظاهر. چون State هستند، تغییرشان بلافاصله روی صفحه اعمال می‌شود. */
object NovaPalette {
    private var prefs: SharedPreferences? = null

    var accent by mutableStateOf(NovaAccent.CYAN)
        private set
    var blackBackground by mutableStateOf(false)
        private set
    var largeText by mutableStateOf(false)
        private set

    fun load(context: Context) {
        val p = context.getSharedPreferences("appearance", Context.MODE_PRIVATE)
        prefs = p
        accent = NovaAccent.values().firstOrNull { it.name == p.getString("accent", null) } ?: NovaAccent.CYAN
        blackBackground = p.getBoolean("black", false)
        largeText = p.getBoolean("large_text", false)
    }

    fun nextAccent() {
        val all = NovaAccent.values()
        accent = all[(accent.ordinal + 1) % all.size]
        prefs?.edit()?.putString("accent", accent.name)?.apply()
    }

    fun toggleBackground() {
        blackBackground = !blackBackground
        prefs?.edit()?.putBoolean("black", blackBackground)?.apply()
    }

    fun toggleTextSize() {
        largeText = !largeText
        prefs?.edit()?.putBoolean("large_text", largeText)?.apply()
    }
}

/**
 * رنگ اصلی طراحی را طبق تم انتخابی برمی‌گرداند:
 * فیروزه‌ای‌ها رنگ تأکیدی می‌شوند و سرمه‌ای‌های تیره در حالت «مشکی» تیره‌تر.
 * بقیه (سفید، قرمز، سبز وضعیت و ...) بدون تغییر می‌مانند.
 */
fun nova(argb: Long): Color {
    val color = argb.toInt()
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(color, hsv)
    val alpha = android.graphics.Color.alpha(color)
    val targetHue = NovaPalette.accent.hue
    val isAccent = hsv[0] in 175f..200f && hsv[1] > 0.4f && hsv[2] > 0.5f
    val isDark = hsv[2] < 0.4f && hsv[1] > 0.2f
    return when {
        isAccent && targetHue != null -> {
            hsv[0] = targetHue
            Color(android.graphics.Color.HSVToColor(alpha, hsv))
        }
        isDark && NovaPalette.blackBackground -> {
            hsv[1] = 0f
            hsv[2] = hsv[2] * 0.45f
            Color(android.graphics.Color.HSVToColor(alpha, hsv))
        }
        else -> Color(color)
    }
}
