package com.novaiptv.app.ui.player

import android.view.SurfaceView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.novaiptv.app.player.ExoEngine
import com.novaiptv.app.ui.theme.nova

internal const val VOD_CONTROLS_HIDE_MS = 4000L
internal const val VOD_SAVE_EVERY_MS = 10_000L
internal val VOD_AUTO_RETRY_MS = longArrayOf(3000L, 6000L, 12000L)

@Composable
internal fun SeekBar(position: Long, duration: Long) {
    val fraction = if (duration > 0L) {
        (position.toFloat() / duration.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(14.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.25f))
        )
        Box(
            modifier = Modifier
                .fillMaxWidth(fraction)
                .height(6.dp)
                .clip(CircleShape)
                .background(nova(0xFF4DDDE6))
        )
    }
}

@Composable
internal fun VodExoSurface(aspect: Float) {
    val context = LocalContext.current
    val surface = remember { SurfaceView(context).apply { keepScreenOn = true } }
    DisposableEffect(surface) {
        ExoEngine.setSurface(context, surface)
        onDispose { ExoEngine.clearSurface(surface) }
    }
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        AndroidView(
            factory = { surface },
            modifier = Modifier.aspectRatio(if (aspect > 0f) aspect else 16f / 9f)
        )
    }
}

internal fun formatClock(ms: Long): String {
    val total = (ms.coerceAtLeast(0L) / 1000L)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) {
        String.format(java.util.Locale.US, "%d:%02d:%02d", h, m, s)
    } else {
        String.format(java.util.Locale.US, "%02d:%02d", m, s)
    }
}
