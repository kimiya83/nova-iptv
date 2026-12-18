package com.novaiptv.app.data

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
    // در زمان ذخیره‌سازی با SecretStore (AES-256-GCM در AndroidKeyStore) رمزنگاری می‌شود.
    val password: String = ""
) {
    /** آدرس نهایی لیست پخش را برای دانلود برمی‌گرداند. */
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
}

data class Channel(
    val name: String,
    val url: String,
    val logo: String = "",
    val group: String = "",
    val tvgId: String = ""
)
