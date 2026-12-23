package com.example.iptv.ui.player

import android.view.SurfaceView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.ui.PlayerView
import com.example.iptv.data.NowNext
import com.example.iptv.player.ExoPlayerController
import com.example.iptv.player.PlayerEngineType
import com.example.iptv.player.VlcPlayerController
import com.example.iptv.player.MpvPlayerController
import com.example.iptv.ui.theme.TvPalette
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun PlayerScreen(
    engineType: PlayerEngineType,
    exoController: ExoPlayerController,
    vlcController: VlcPlayerController,
    mpvController: MpvPlayerController,
    title: String,
    statusLine: String,
    playerError: String? = null,
    showRestartButton: Boolean,
    nowNext: NowNext,
    isPlaying: Boolean,
    onRestartFromBeginning: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onSwitchEngine: () -> Unit,
    onRetry: () -> Unit = {},
    onBack: () -> Unit
) {
    DisposableEffect(Unit) { onDispose { vlcController.detachSurface(); mpvController.detachSurface() } }
    Column(
        Modifier.fillMaxSize().background(TvPalette.Background).padding(horizontal = 22.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            TextButton(onClick = onBack) { Text("←  Back") }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(title, color = TvPalette.TextPrimary, style = MaterialTheme.typography.titleLarge,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(statusLine, color = if (statusLine.startsWith("Error")) TvPalette.Danger else TvPalette.TextSecondary,
                    style = MaterialTheme.typography.labelMedium)
            }
            Surface(color = TvPalette.SurfaceFocused, shape = RoundedCornerShape(50)) {
                Text(when (engineType) { PlayerEngineType.EXO_PLAYER -> "EXO PLAYER"; PlayerEngineType.VLC_FALLBACK -> "VLC"; PlayerEngineType.MPV -> "MPV" },
                    color = TvPalette.FocusAccent, modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.labelMedium)
            }
        }

        Surface(
            color = Color.Black,
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier.fillMaxWidth().weight(1f)
        ) {
            if (engineType == PlayerEngineType.EXO_PLAYER) {
                AndroidView(factory = { context ->
                    PlayerView(context).apply {
                        useController = false
                        player = exoController.player
                        setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                    }
                }, update = { it.player = exoController.player }, modifier = Modifier.fillMaxSize())
            } else if (engineType == PlayerEngineType.VLC_FALLBACK) {
                AndroidView(factory = { context -> SurfaceView(context).also(vlcController::attachSurface) },
                    update = { vlcController.attachSurface(it) }, modifier = Modifier.fillMaxSize())
            } else {
                AndroidView(factory = { context -> SurfaceView(context).also(mpvController::attachSurface) },
                    update = { mpvController.attachSurface(it) }, modifier = Modifier.fillMaxSize())
            }
        }

        if (nowNext.now != null || nowNext.next != null) {
            Surface(color = TvPalette.Surface, shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("NOW PLAYING", color = TvPalette.FocusAccent, style = MaterialTheme.typography.labelMedium)
                        Text(nowNext.now?.title ?: "No current programme", color = TvPalette.TextPrimary,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                        nowNext.now?.let { ProgrammeTime(it.startMs, it.endMs) }
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("UP NEXT", color = TvPalette.TextSecondary, style = MaterialTheme.typography.labelMedium)
                        Text(nowNext.next?.title ?: "Schedule unavailable", color = TvPalette.TextPrimary,
                            maxLines = 1, overflow = TextOverflow.Ellipsis)
                        nowNext.next?.let { Text(formatTime(it.startMs), color = TvPalette.TextSecondary,
                            style = MaterialTheme.typography.labelMedium) }
                    }
                }
            }
        }

        if (!playerError.isNullOrBlank()) {
            Surface(color = TvPalette.Surface, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Playback error", color = TvPalette.FocusAccent)
                    Text(playerError ?: "", color = TvPalette.TextPrimary)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(onClick = onRetry) { Text("Retry") }
                        OutlinedButton(onClick = onSwitchEngine) { Text("Switch engine") }
                    }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Button(onClick = onTogglePlayPause) { Text(if (isPlaying) "Pause" else "Play") }
            OutlinedButton(onClick = onSwitchEngine) { Text("Switch engine") }
            if (showRestartButton) OutlinedButton(onClick = onRestartFromBeginning) { Text("Restart") }
        }
    }
}

@Composable
private fun ProgrammeTime(startMs: Long, endMs: Long) {
    val now = System.currentTimeMillis()
    val fraction = ((now - startMs).toFloat() / (endMs - startMs).coerceAtLeast(1L)).coerceIn(0f, 1f)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        LinearProgressIndicator(progress = { fraction }, modifier = Modifier.fillMaxWidth(), color = TvPalette.FocusAccent,
            trackColor = TvPalette.BorderIdle)
        Text("${formatTime(startMs)} – ${formatTime(endMs)}", color = TvPalette.TextSecondary,
            style = MaterialTheme.typography.labelMedium)
    }
}

private fun formatTime(value: Long): String = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(value))
