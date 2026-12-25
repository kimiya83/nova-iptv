package com.novaiptv.app.ui.components

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import coil.compose.AsyncImage
import com.novaiptv.app.data.Channel
import com.novaiptv.app.data.epg.EpgRepository

/**
 * اول لوگوی لیست، اگر نبود یا باز نشد لوگوی EPG، و در آخر [placeholder].
 * باید داخل یک Box با اندازهٔ مشخص استفاده شود.
 */
@Composable
fun ChannelLogo(
    channel: Channel,
    modifier: Modifier = Modifier.fillMaxSize(),
    placeholder: @Composable () -> Unit
) {
    val context = LocalContext.current
    val epg = remember { EpgRepository(context) }
    val epgState by remember(epg) { epg.state }.collectAsState()
    val urls = remember(channel, epgState) {
        listOfNotNull(channel.logo, epg.logo(channel))
            .map { it.trim() }
            .map { if (it.startsWith("//")) "https:$it" else it }
            .filter { it.isNotEmpty() }
            .distinct()
    }
    var index by remember(urls) { mutableIntStateOf(0) }
    var loaded by remember(urls, index) { mutableStateOf(false) }

    if (!loaded) placeholder()
    if (index < urls.size) {
        AsyncImage(
            model = urls[index],
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = modifier,
            onSuccess = { loaded = true },
            onError = { index++ }
        )
    }
}
