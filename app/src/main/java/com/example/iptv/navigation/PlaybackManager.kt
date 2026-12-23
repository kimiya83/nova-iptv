package com.example.iptv.navigation

import androidx.navigation.NavHostController
import com.example.iptv.data.XtreamClient
import com.example.iptv.player.ContentSection
import com.example.iptv.player.MediaItemDescriptor
import com.example.iptv.player.PlayerEngineType
import com.example.iptv.player.isVod

fun AppNavState.playItem(item: MediaItemDescriptor, navController: NavHostController) {
    if (XtreamClient.isSeriesEntry(item)) {
        pendingSeries = item
        return
    }
    val position = if (item.category.isVod()) watchProgressStore.getProgress(item) else 0L
    val resumed = item.copy(resumePositionMs = position)
    selectedItem = resumed
    playerError = null
    historyStore.record(resumed)
    when (engineType) {
        PlayerEngineType.EXO_PLAYER -> {
            runCatching { vlcController.release() }
            runCatching { mpvController.release() }
            exoController.prepare(resumed)
        }
        PlayerEngineType.VLC_FALLBACK -> {
            runCatching { exoController.release() }
            runCatching { mpvController.release() }
            vlcController.prepare(resumed)
        }
        PlayerEngineType.MPV -> {
            runCatching { exoController.release() }
            runCatching { vlcController.release() }
            mpvController.prepare(resumed)
        }
    }
    navController.navigate(Routes.PLAYER)
}

fun AppNavState.togglePlayback() {
    if (isPlaying) persistCurrentVodProgress()
    when (engineType) {
        PlayerEngineType.EXO_PLAYER -> exoController.togglePlayPause()
        PlayerEngineType.VLC_FALLBACK -> vlcController.togglePlayPause()
        PlayerEngineType.MPV -> mpvController.togglePlayPause()
    }
}

fun AppNavState.pausePlayback() {
    exoController.pause()
    vlcController.pause()
    mpvController.pause()
}

fun AppNavState.switchPlaybackEngine() {
    persistCurrentVodProgress()
    val order = listOf(PlayerEngineType.EXO_PLAYER, PlayerEngineType.VLC_FALLBACK, PlayerEngineType.MPV)
    val idx = order.indexOf(engineType).let { if (it < 0) 0 else it }
    val next = order[(idx + 1) % order.size]
    setEngine(next)
    selectedItem?.let {
        val pos = if (it.category.isVod()) watchProgressStore.getProgress(it) else 0L
        val resumed = it.copy(resumePositionMs = pos)
        selectedItem = resumed
        playerError = null
        when (next) {
            PlayerEngineType.EXO_PLAYER -> {
                runCatching { vlcController.release() }; runCatching { mpvController.release() }
                exoController.prepare(resumed)
            }
            PlayerEngineType.VLC_FALLBACK -> {
                runCatching { exoController.release() }; runCatching { mpvController.release() }
                vlcController.prepare(resumed)
            }
            PlayerEngineType.MPV -> {
                runCatching { exoController.release() }; runCatching { vlcController.release() }
                mpvController.prepare(resumed)
            }
        }
    }
}

fun AppNavState.retryPlayback() {
    selectedItem?.let { item ->
        playerError = null
        when (engineType) {
            PlayerEngineType.EXO_PLAYER -> exoController.prepare(item)
            PlayerEngineType.VLC_FALLBACK -> vlcController.prepare(item)
            PlayerEngineType.MPV -> mpvController.prepare(item)
        }
    }
}

fun AppNavState.releasePlayers() {
    runCatching { exoController.release() }
    runCatching { vlcController.release() }
    runCatching { mpvController.release() }
    isPlaying = false
    isBuffering = false
}
