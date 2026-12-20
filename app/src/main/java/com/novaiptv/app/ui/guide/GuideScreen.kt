package com.novaiptv.app.ui.guide

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.novaiptv.app.R
import com.novaiptv.app.data.Channel
import com.novaiptv.app.data.ChannelRepository
import com.novaiptv.app.data.epg.EpgData
import com.novaiptv.app.data.epg.EpgFormat
import com.novaiptv.app.data.epg.EpgRepository
import com.novaiptv.app.data.epg.EpgState
import com.novaiptv.app.data.playlist.Playlist
import com.novaiptv.app.ui.components.NovaPillButton
import com.novaiptv.app.ui.components.novaFocusSurface
import com.novaiptv.app.ui.theme.NovaBackground
import com.novaiptv.app.ui.theme.NovaBackgroundElevated
import com.novaiptv.app.ui.theme.NovaCyanBright
import com.novaiptv.app.ui.theme.NovaError
import com.novaiptv.app.ui.theme.NovaSurface
import com.novaiptv.app.ui.theme.NovaTextPrimary
import com.novaiptv.app.ui.theme.NovaTextSecondary
import kotlinx.coroutines.delay

/** راهنمای تلویزیون: کانال‌هایی که برنامه دارند، با برنامهٔ «الان» و «بعدی». */
@Composable
fun GuideScreen(
    playlist: Playlist,
    channelRepository: ChannelRepository,
    epgRepository: EpgRepository,
    onBackClick: () -> Unit,
    onChannelClick: (List<Channel>, Int) -> Unit
) {
    val context = LocalContext.current
    val epgState by epgRepository.state.collectAsState()
    var reload by remember { mutableIntStateOf(0) }
    var channels by remember { mutableStateOf<List<Channel>?>(null) }
    var channelError by remember { mutableStateOf<String?>(null) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val backFocus = remember { FocusRequester() }

    LaunchedEffect(playlist.id, reload) {
        channelError = null
        val force = reload > 0
        when (val r = channelRepository.fetchChannels(playlist, forceRefresh = force)) {
            is ChannelRepository.Result.Error -> channelError = r.message
            is ChannelRepository.Result.Success -> {
                channels = r.channels
                epgRepository.load(playlist, r.channels, force)
            }
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            delay(30_000)
            now = System.currentTimeMillis()
        }
    }

    LaunchedEffect(Unit) {
        try {
            backFocus.requestFocus()
        } catch (e: Exception) {
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NovaBackground)
            .safeDrawingPadding()
            .padding(horizontal = 24.dp, vertical = 16.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            NovaPillButton(
                icon = Icons.AutoMirrored.Outlined.ArrowBack,
                text = stringResource(R.string.settings_back),
                onClick = onBackClick,
                modifier = Modifier.focusRequester(backFocus)
            )
            Text(
                text = stringResource(R.string.tile_tv_guide),
                color = NovaTextPrimary,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            if (epgState is EpgState.Loading) {
                CircularProgressIndicator(
                    color = NovaCyanBright,
                    strokeWidth = 3.dp,
                    modifier = Modifier.size(24.dp)
                )
                Text(
                    text = stringResource(R.string.guide_loading),
                    color = NovaTextSecondary,
                    fontSize = 14.sp
                )
            }
            NovaPillButton(
                icon = Icons.Outlined.Refresh,
                text = stringResource(R.string.guide_refresh),
                onClick = { reload += 1 }
            )
        }
        Spacer(Modifier.height(12.dp))

        val err = channelError
        val list = channels
        when {
            err != null -> Message(err, isError = true)
            list == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = NovaCyanBright)
            }
            else -> when (val s = epgState) {
                is EpgState.Failed -> Message(s.message, isError = true)
                is EpgState.Ready -> GuideList(
                    data = s.data,
                    channels = list,
                    now = now,
                    onChannelClick = onChannelClick
                )
                else -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = NovaCyanBright)
                }
            }
        }
    }
}

@Composable
private fun GuideList(
    data: EpgData,
    channels: List<Channel>,
    now: Long,
    onChannelClick: (List<Channel>, Int) -> Unit
) {
    val rows = remember(data, channels) { channels.filter { data.forChannel(it) != null } }
    if (rows.isEmpty()) {
        Message(stringResource(R.string.guide_empty), isError = false)
        return
    }
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(vertical = 6.dp, horizontal = 4.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        itemsIndexed(rows, key = { i, _ -> i }) { index, channel ->
            GuideRow(
                channel = channel,
                nowNext = data.nowNext(channel, now),
                now = now,
                onClick = { onChannelClick(rows, index) }
            )
        }
    }
}

@Composable
private fun GuideRow(
    channel: Channel,
    nowNext: com.novaiptv.app.data.epg.NowNext,
    now: Long,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val source = remember { MutableInteractionSource() }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .novaFocusSurface(
                interactionSource = source,
                shape = RoundedCornerShape(12.dp),
                unfocusedContainerColor = NovaSurface,
                onClick = onClick
            )
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(NovaBackgroundElevated),
            contentAlignment = Alignment.Center
        ) {
            if (channel.logo.isNotBlank()) {
                AsyncImage(
                    model = channel.logo,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Text(channel.name.take(1), color = NovaTextSecondary, fontSize = 20.sp)
            }
        }
        Text(
            text = channel.name,
            color = NovaTextPrimary,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.width(180.dp)
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            val cur = nowNext.now
            if (cur != null) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.guide_now),
                        color = NovaCyanBright,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = cur.title,
                        color = NovaTextPrimary,
                        fontSize = 15.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = EpgFormat.range(context, cur),
                        color = NovaTextSecondary,
                        fontSize = 13.sp
                    )
                }
                val total = (cur.stop - cur.start).coerceAtLeast(1L).toFloat()
                val progress = ((now - cur.start).toFloat() / total).coerceIn(0f, 1f)
                LinearProgressIndicator(
                    progress = { progress },
                    color = NovaCyanBright,
                    trackColor = NovaBackgroundElevated,
                    modifier = Modifier.fillMaxWidth().height(4.dp)
                )
            }
            val nxt = nowNext.next
            if (nxt != null) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.guide_next),
                        color = NovaTextSecondary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = nxt.title,
                        color = NovaTextSecondary,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = EpgFormat.range(context, nxt),
                        color = NovaTextSecondary,
                        fontSize = 13.sp
                    )
                }
            }
            if (cur == null && nxt == null) {
                Text(
                    text = stringResource(R.string.guide_no_program),
                    color = NovaTextSecondary,
                    fontSize = 14.sp
                )
            }
        }
    }
}

@Composable
private fun Message(text: String, isError: Boolean) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(
            text = text,
            color = if (isError) NovaError else NovaTextSecondary,
            fontSize = 18.sp,
            textAlign = TextAlign.Center
        )
    }
}
