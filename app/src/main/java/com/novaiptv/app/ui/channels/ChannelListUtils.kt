package com.novaiptv.app.ui.channels

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.novaiptv.app.data.Channel
import java.net.Inet4Address
import java.net.NetworkInterface
import java.util.Locale

internal fun qualityHintFor(rank: Int): String = when (rank) {
    4 -> "Ultra HD · 2160p"
    3 -> "Full HD · 1080p"
    2 -> "HD · 720p"
    else -> "SD"
}

internal fun Channel.isIn(urls: Collection<String>): Boolean =
    url in urls || variants.any { it.url in urls }

internal fun detectQualityBadge(name: String): String? {
    val upper = name.uppercase(Locale.US)
    return when {
        upper.contains("4K") || upper.contains("UHD") -> "4K"
        upper.contains("FHD") || upper.contains("1080") -> "FHD"
        upper.contains("HD") || upper.contains("720") -> "HD"
        else -> null
    }
}

internal fun shortRegionOrGroup(group: String): String? {
    val trimmed = group.trim()
    if (trimmed.isEmpty()) return null
    return if (trimmed.length <= 4) trimmed.uppercase(Locale.US) else null
}

internal fun resolveLocalIpAddress(): String? {
    return runCatching {
        val interfaces = NetworkInterface.getNetworkInterfaces() ?: return null
        while (interfaces.hasMoreElements()) {
            val intf = interfaces.nextElement()
            if (!intf.isUp || intf.isLoopback) continue
            val addrs = intf.inetAddresses
            while (addrs.hasMoreElements()) {
                val addr = addrs.nextElement()
                if (!addr.isLoopbackAddress && addr is Inet4Address) {
                    return addr.hostAddress
                }
            }
        }
        null
    }.getOrNull()
}

@Composable
internal fun rememberNetworkConnected(context: Context): Boolean {
    val cm = remember(context) {
        runCatching {
            context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        }.getOrNull()
    }
    var connected by remember(cm) {
        mutableStateOf(
            runCatching {
                val caps = cm?.getNetworkCapabilities(cm.activeNetwork)
                caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
            }.getOrDefault(true)
        )
    }

    DisposableEffect(cm) {
        if (cm == null) {
            onDispose { }
        } else {
            val cb = object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    connected = true
                }

                override fun onLost(network: Network) {
                    connected = false
                }
            }
            val registered = runCatching {
                cm.registerDefaultNetworkCallback(cb)
                true
            }.getOrDefault(false)
            onDispose {
                if (registered) runCatching { cm.unregisterNetworkCallback(cb) }
            }
        }
    }
    return connected
}
