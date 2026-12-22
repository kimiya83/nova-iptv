package com.novaiptv.app.ui.player

import com.novaiptv.app.player.PlaySource
import com.novaiptv.app.player.PlayerBackend

fun <T> buildPlayerChannels(
    items: List<T>,
    title: (T) -> String,
    url: (T) -> String,
    label: (T) -> String = { "" },
    engine: (T) -> PlayerBackend? = { null },
    logo: (T) -> String = { "" },
    group: (T) -> String = { "" },
    /** اگر خالی برگردد، فقط [url] به‌عنوان تنها منبع استفاده می‌شود. */
    sources: (T) -> List<PlaySource> = { emptyList() }
): List<PlayerChannel> =
    items.mapIndexed { i, item ->
        val multi = sources(item)
        PlayerChannel(
            number = i + 1,
            title = title(item),
            sources = multi.ifEmpty { listOf(PlaySource(url = url(item), label = label(item))) },
            engine = engine(item),
            logo = logo(item),
            group = group(item)
        )
    }
