package com.nova.iptv

import kotlinx.coroutines.flow.StateFlow

data class IptvChannel(
    val name: String,
    val url: String,
    val group: String,
    val logo: String?,
)

sealed interface PlayerState {
    data object Idle : PlayerState
    data object Loading : PlayerState
    data class Buffering(val percent: Int) : PlayerState
    data object Playing : PlayerState
    data class Retrying(val attempt: Int) : PlayerState
    data object Failed : PlayerState
}

enum class Engine(val label: String) { VLC("VLC"), EXO("ExoPlayer") }

interface PlayerEngine {
    val state: StateFlow<PlayerState>
    fun play(streamUrl: String)
    fun stopPlayback()
    fun onHostStart()
    fun onHostStop()
    fun release()
}
