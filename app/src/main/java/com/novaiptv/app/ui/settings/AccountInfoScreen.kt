package com.novaiptv.app.ui.settings

import com.novaiptv.app.data.NovaUserAgent
import com.novaiptv.app.ui.theme.nova
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novaiptv.app.data.playlist.Playlist
import com.novaiptv.app.data.playlist.PlaylistRepository
import com.novaiptv.app.data.playlist.PlaylistType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import com.novaiptv.app.data.NovaHttpClient
import org.json.JSONObject
import java.net.Inet4Address
import java.net.NetworkInterface
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

private const val LOADING = "…"

// اشتراک‌گذاری pool و تردها با بقیه بخش‌ها
private val client by lazy {
    NovaHttpClient.withTimeouts(callSec = 20)
}

private typealias InfoRows = List<Pair<String, String>>

/** اطلاعات اشتراک (Xtream) و شبکه. */
@Composable
fun AccountInfoScreen() {
    val context = LocalContext.current
    var account by remember { mutableStateOf<InfoRows>(listOf("وضعیت" to LOADING)) }
    var network by remember { mutableStateOf<InfoRows>(emptyList()) }
    var publicIp by remember { mutableStateOf(LOADING) }
    var refresh by remember { mutableIntStateOf(0) }
    val focus = remember { FocusRequester() }

    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }

    LaunchedEffect(refresh) {
        account = listOf("وضعیت" to LOADING)
        publicIp = LOADING
        network = withContext(Dispatchers.IO) { networkRows(context) }

        val repo = PlaylistRepository(context.applicationContext)
        repo.load()
        val list = repo.playlists.value
        val active = list.firstOrNull { it.id == repo.activeId.value } ?: list.firstOrNull()
        account = withContext(Dispatchers.IO) { accountRows(active) }
        publicIp = withContext(Dispatchers.IO) {
            get("https://api.ipify.org")?.trim()?.takeIf { it.length in 7..45 } ?: "نامشخص"
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(nova(0xFF07111F))
            .padding(horizontal = 48.dp, vertical = 28.dp)
    ) {
        Text("اشتراک و شبکه  Account & Network", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(20.dp))
        Row(
            modifier = Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(32.dp)
        ) {
            InfoColumn("اشتراک", account, Modifier.weight(1f))
            InfoColumn("شبکه", network + ("IP عمومی" to publicIp), Modifier.weight(1f))
        }
        Button(onClick = { refresh++ }, modifier = Modifier.focusRequester(focus)) {
            Text("بروزرسانی  Refresh")
        }
    }
}

@Composable
private fun InfoColumn(title: String, rows: InfoRows, modifier: Modifier) {
    Column(modifier = modifier) {
        Text(title, color = nova(0xFF00D4F0), fontSize = 20.sp, fontWeight = FontWeight.Bold)
        rows.forEach { (label, value) ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(label, color = nova(0xFFB0C4D8), fontSize = 16.sp)
                Text(value, color = Color.White, fontSize = 16.sp, modifier = Modifier.padding(start = 12.dp))
            }
        }
    }
}

private fun get(url: String): String? = runCatching {
    val request = Request.Builder().url(url).header("User-Agent", NovaUserAgent.value).build()
    client.newCall(request).execute().use { if (it.isSuccessful) it.body?.string() else null }
}.getOrNull()

private fun accountRows(playlist: Playlist?): InfoRows {
    if (playlist == null) return listOf("وضعیت" to "لیستی اضافه نشده")
    val name = "لیست" to playlist.name
    if (playlist.type != PlaylistType.XTREAM) {
        return listOf(name, "انقضا" to "فقط برای Xtream")
    }
    val url = (playlist.serverUrl.trim().trimEnd('/') + "/player_api.php").toHttpUrlOrNull()
        ?.newBuilder()
        ?.addQueryParameter("username", playlist.username.trim())
        ?.addQueryParameter("password", playlist.password)
        ?.build()
        ?: return listOf(name, "وضعیت" to "آدرس سرور نامعتبر")
    val user = get(url.toString())
        ?.let { runCatching { JSONObject(it).optJSONObject("user_info") }.getOrNull() }
        ?: return listOf(name, "وضعیت" to "پاسخی از سرور نیامد")
    if (user.optString("auth") == "0") return listOf(name, "وضعیت" to "نام کاربری یا رمز نادرست")

    val expiry = user.optString("exp_date").toLongOrNull()
    val daysLeft = expiry?.let { (it * 1000 - System.currentTimeMillis()) / 86_400_000L }
    return listOf(
        name,
        "نام کاربری" to playlist.username,
        "وضعیت" to user.optString("status", "نامشخص"),
        "انقضا" to (expiry?.let { date(it) } ?: "نامحدود / نامشخص"),
        "روز باقی‌مانده" to (daysLeft?.let { if (it < 0) "منقضی شده" else it.toString() } ?: "—"),
        "تاریخ ساخت" to (user.optString("created_at").toLongOrNull()?.let { date(it) } ?: "—"),
        "اتصال فعال / مجاز" to "${user.optString("active_cons", "—")} / ${user.optString("max_connections", "—")}",
        "آزمایشی" to if (user.optString("is_trial") == "1") "بله" else "خیر",
        "سرور" to url.host
    )
}

private fun date(seconds: Long): String =
    SimpleDateFormat("yyyy/MM/dd", Locale.US).format(Date(seconds * 1000))

private fun networkRows(context: Context): InfoRows {
    val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    val caps = manager.getNetworkCapabilities(manager.activeNetwork)
    val type = when {
        caps == null -> "قطع"
        caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "کابلی"
        caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
        caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "موبایل"
        else -> "دیگر"
    }
    val vpn = caps?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
    val localIp = runCatching {
        NetworkInterface.getNetworkInterfaces().toList()
            .filter { it.isUp && !it.isLoopback }
            .flatMap { it.inetAddresses.toList() }
            .filterIsInstance<Inet4Address>()
            .joinToString("، ") { it.hostAddress.orEmpty() }
    }.getOrDefault("").ifEmpty { "نامشخص" }
    return listOf(
        "اتصال" to type,
        "VPN" to if (vpn) "روشن" else "خاموش",
        "IP داخلی" to localIp,
        "دستگاه" to "${Build.MANUFACTURER} ${Build.MODEL}",
        "Android" to Build.VERSION.RELEASE
    )
}
