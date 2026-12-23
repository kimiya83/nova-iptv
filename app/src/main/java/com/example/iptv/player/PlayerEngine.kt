package com.example.iptv.player

enum class PlayerEngineType {
    EXO_PLAYER,
    VLC_FALLBACK,
    MPV
}

enum class ContentSection {
    LIVE_CHANNELS,
    MOVIES,
    SERIES,
    SPORTS
}

fun ContentSection.isVod(): Boolean =
    this == ContentSection.MOVIES || this == ContentSection.SERIES

data class MediaItemDescriptor(
    val id: String,
    val title: String,
    val streamUrl: String,
    val category: ContentSection,
    val groupTitle: String = "",
    val logoUrl: String = "",
    val tvgId: String = "",
    val resumePositionMs: Long = 0L
)

interface PlaybackController {
    val activeEngine: PlayerEngineType
    fun prepare(item: MediaItemDescriptor)
    fun togglePlayPause()
    fun switchEngine(nextEngine: PlayerEngineType)
    fun release()
}
