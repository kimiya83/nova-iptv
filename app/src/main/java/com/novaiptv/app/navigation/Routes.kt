package com.novaiptv.app.navigation

import com.novaiptv.app.data.Channel

internal enum class Screen {
    HOME,
    SETTINGS,
    ADD_PLAYLIST,
    EDIT_PLAYLIST,
    PLAYLISTS,
    CHANNELS,
    SEARCH,
    HISTORY,
    PLAYER,
    VOD,
    VOD_PLAYER,
    GUIDE,
    SPORTS
}

/** یک کانال در صف پخش، همراه با لیستی که از آن آمده (برای تاریخچه). */
internal data class QueueItem(val playlistId: String, val channel: Channel)
