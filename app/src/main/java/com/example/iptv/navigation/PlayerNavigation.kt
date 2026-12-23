package com.example.iptv.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.example.iptv.R
import com.example.iptv.player.PlayerEngineType
import com.example.iptv.player.isVod
import com.example.iptv.ui.player.PlayerScreen
import kotlinx.coroutines.delay

@Composable
fun PlayerNavigation(state: AppNavState, onBack: () -> Unit) {
    val current = state.selectedItem
    val canRestart = current?.category?.isVod() == true &&
        state.watchProgressStore.getProgress(current) >= 5_000L
    val engineLabel = when (state.engineType) {
        PlayerEngineType.EXO_PLAYER -> stringResource(R.string.engine_exo)
        PlayerEngineType.VLC_FALLBACK -> stringResource(R.string.engine_vlc)
        PlayerEngineType.MPV -> stringResource(R.string.engine_mpv)
    }

    LaunchedEffect(current?.id, state.isPlaying, state.engineType) {
        while (state.isPlaying && current?.category?.isVod() == true) {
            delay(5_000L)
            state.persistCurrentVodProgress()
        }
    }

    BackHandler { onBack() }

    val view = LocalView.current
    DisposableEffect(view) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                state.persistCurrentVodProgress()
                state.pausePlayback()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    PlayerScreen(
        engineType = state.engineType,
        exoController = state.exoController,
        vlcController = state.vlcController,
        mpvController = state.mpvController,
        title = current?.title ?: stringResource(R.string.player_title),
        nowNext = current?.let { state.epgRepository.nowNextFor(it) }
            ?: com.example.iptv.data.NowNext(null, null),
        isPlaying = state.isPlaying,
        statusLine = when {
            state.playerError != null -> "Error: ${state.playerError}"
            state.isBuffering -> "Buffering..."
            state.isPlaying -> "$engineLabel · PLAYING"
            else -> "$engineLabel · PAUSED"
        },
        playerError = state.playerError,
        showRestartButton = canRestart,
        onRestartFromBeginning = {
            current?.let {
                state.watchProgressStore.clearProgress(it)
                state.selectedItem = it.copy(resumePositionMs = 0L)
                when (state.engineType) {
                    PlayerEngineType.EXO_PLAYER -> state.exoController.restartFromBeginning()
                    PlayerEngineType.VLC_FALLBACK -> state.vlcController.restartFromBeginning()
                    PlayerEngineType.MPV -> state.mpvController.restartFromBeginning()
                }
            }
        },
        onTogglePlayPause = { state.togglePlayback() },
        onSwitchEngine = { state.switchPlaybackEngine() },
        onRetry = { state.retryPlayback() },
        onBack = onBack
    )
}
