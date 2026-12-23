package com.example.iptv.navigation

import com.example.iptv.player.PlayerEngineType
import com.example.iptv.player.isVod

fun AppNavState.persistCurrentVodProgress() {
    val item = selectedItem ?: return
    if (!item.category.isVod()) return
    val pos = when (engineType) {
        PlayerEngineType.EXO_PLAYER -> exoController.currentPositionMs
        PlayerEngineType.VLC_FALLBACK -> vlcController.currentPositionMs
        PlayerEngineType.MPV -> mpvController.currentPositionMs
    }
    val duration = when (engineType) {
        PlayerEngineType.EXO_PLAYER -> exoController.durationMs
        PlayerEngineType.VLC_FALLBACK -> vlcController.durationMs
        PlayerEngineType.MPV -> mpvController.durationMs
    }
    if (pos >= 5_000L) watchProgressStore.saveProgress(item, pos, duration)
}
