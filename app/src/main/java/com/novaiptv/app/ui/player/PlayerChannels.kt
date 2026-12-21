package com.novaiptv.app.ui.player

import com.novaiptv.app.player.PlaySource
import com.novaiptv.app.player.PlayerBackend

/**
 * تبدیل هر لیست کانال برنامه به لیست قابل‌پخش پلیر، بدون وابستگی به مدل Channel شما.
 *
 * مثال (نام فیلدها را با مدل خودتان عوض کنید):
 *
 *   val playerChannels = buildPlayerChannels(
 *       items = channels,
 *       title = { it.name },
 *       url = { it.url }
 *   )
 *   PlayerScreen(
 *       channels = playerChannels,
 *       startIndex = channels.indexOfFirst { it.url == selected.url }.coerceAtLeast(0),
 *       onChannelChanged = { i -> /* ذخیرهٔ آخرین کانال / تاریخچه در مرحلهٔ ۳ */ }
 *   )
 */
fun <T> buildPlayerChannels(
    items: List<T>,
    title: (T) -> String,
    url: (T) -> String,
    label: (T) -> String = { "" },
    engine: (T) -> PlayerBackend? = { null }
): List<PlayerChannel> =
    items.mapIndexed { i, item ->
        PlayerChannel(
            number = i + 1,
            title = title(item),
            sources = listOf(PlaySource(url = url(item), label = label(item))),
            engine = engine(item)
        )
    }
