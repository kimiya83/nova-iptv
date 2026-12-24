package com.novaiptv.app.data.playlist

import android.net.Uri

enum class PlaylistType {
    M3U,
    XTREAM
}

data class Playlist(
    val id: String,
    val name: String,
    val type: PlaylistType,
    val m3uUrl: String = "",
    val serverUrl: String = "",
    val username: String = "",
    val password: String = "",
    /** آدرس XMLTV دلخواه؛ اگر خالی باشد از ارائه‌دهنده یا هدر M3U استفاده می‌شود. */
    val epgUrl: String = "",
    /** خالی = پیش‌فرض برنامه. */
    val userAgent: String = "",
    val createdAt: Long = 0L,
    val lastUsedAt: Long = 0L
) {
    fun resolvedUrl(): String {
        return when (type) {
            PlaylistType.M3U -> m3uUrl.trim()
            PlaylistType.XTREAM -> {
                val base = serverUrl.trim().trimEnd('/')
                val user = Uri.encode(username.trim())
                val pass = Uri.encode(password)
                "$base/get.php?username=$user&password=$pass&type=m3u_plus&output=ts"
            }
        }
    }

    fun sourceUrlForHost(): String {
        return when (type) {
            PlaylistType.M3U -> m3uUrl
            PlaylistType.XTREAM -> serverUrl
        }
    }
}
