package com.novaiptv.app.ui.player

import android.app.Activity
import android.app.UiModeManager
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.provider.Settings
import android.view.WindowManager
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novaiptv.app.R
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private const val MIN_LEVEL = 0.05f
private const val MAX_DIM = 0.75f

/** مقدار انتخابی کاربر تا بستن برنامه یادش می‌ماند. */
private var sessionLevel: Float? = null

/**
 * گوشی/تبلت: نور پنجره‌ی همین برنامه (بدون مجوز).
 * تلویزیون: لایه‌ی تیره روی تصویر، چون نور پنل در اختیار برنامه نیست.
 */
class BrightnessState(private val activity: Activity?, val isTv: Boolean) {

    var level by mutableFloatStateOf(initialLevel())
        private set

    var changes by mutableIntStateOf(0)
        private set

    val dimAlpha: Float
        get() = if (isTv) (1f - level) * MAX_DIM else 0f

    private fun initialLevel(): Float {
        sessionLevel?.let { return it }
        if (isTv) return 1f
        val host = activity ?: return 1f
        val window = host.window.attributes.screenBrightness
        if (window >= 0f) return window
        return runCatching {
            Settings.System.getInt(host.contentResolver, Settings.System.SCREEN_BRIGHTNESS) / 255f
        }.getOrDefault(0.5f).coerceIn(MIN_LEVEL, 1f)
    }

    fun set(value: Float) {
        level = value.coerceIn(MIN_LEVEL, 1f)
        sessionLevel = level
        changes += 1
        apply(level)
    }

    fun adjust(delta: Float) = set(level + delta)

    fun apply(value: Float) {
        if (isTv) return
        val window = activity?.window ?: return
        window.attributes = window.attributes.apply { screenBrightness = value }
    }

    fun restore() = apply(WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE)
}

private tailrec fun Context.hostActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.hostActivity()
    else -> null
}

@Composable
fun rememberBrightnessState(): BrightnessState {
    val context = LocalContext.current
    val state = remember(context) {
        val uiMode = context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
        val isTv = uiMode?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION ||
            !context.packageManager.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN)
        BrightnessState(context.hostActivity(), isTv)
    }
    DisposableEffect(state) {
        sessionLevel?.let { state.apply(it) }
        onDispose { state.restore() }
    }
    return state
}

/** کشیدن انگشت بالا/پایین در نیمه‌ی چپ تصویر. */
fun Modifier.brightnessDrag(state: BrightnessState): Modifier = pointerInput(state) {
    var active = false
    detectVerticalDragGestures(
        onDragStart = { offset -> active = offset.x < size.width / 2 }
    ) { change, dragAmount ->
        if (active) {
            change.consume()
            state.adjust(-dragAmount / size.height)
        }
    }
}

@Composable
fun DimLayer(state: BrightnessState) {
    if (state.dimAlpha > 0f) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = state.dimAlpha)))
    }
}

@Composable
fun BoxScope.BrightnessIndicator(state: BrightnessState) {
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(state.changes) {
        if (state.changes > 0) {
            visible = true
            delay(1200)
            visible = false
        }
    }
    if (visible) {
        Text(
            text = stringResource(R.string.brightness_level, (state.level * 100).roundToInt()),
            color = Color.White,
            fontSize = 18.sp,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 32.dp)
                .background(Color.Black.copy(alpha = 0.75f), RoundedCornerShape(12.dp))
                .padding(horizontal = 18.dp, vertical = 10.dp)
        )
    }
}
