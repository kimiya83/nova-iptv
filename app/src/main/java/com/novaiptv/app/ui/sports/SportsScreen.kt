package com.novaiptv.app.ui.sports

import androidx.compose.foundation.background
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.focusable
import androidx.compose.foundation.clickable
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.novaiptv.app.R
import com.novaiptv.app.data.Channel
import com.novaiptv.app.data.ChannelEditsStore
import com.novaiptv.app.data.ChannelMerger
import com.novaiptv.app.data.Match
import com.novaiptv.app.data.MatchFinder
import com.novaiptv.app.ui.components.ChoiceOption
import com.novaiptv.app.ui.components.NovaChoiceDialog
import com.novaiptv.app.player.QualityPrefs
import com.novaiptv.app.data.ChannelRepository
import com.novaiptv.app.data.SportsFilter
import com.novaiptv.app.data.SportsProvidersPrefs
import com.novaiptv.app.data.sports.SportsDataRepository
import com.novaiptv.app.data.sports.SportsMatch
import com.novaiptv.app.data.epg.ChannelEpgPrefs
import com.novaiptv.app.data.epg.EpgData
import com.novaiptv.app.data.epg.EpgFormat
import com.novaiptv.app.data.epg.EpgProgram
import com.novaiptv.app.data.epg.EpgRepository
import com.novaiptv.app.data.epg.EpgState
import com.novaiptv.app.data.playlist.Playlist
import com.novaiptv.app.localization.LocaleFormatter
import com.novaiptv.app.ui.components.NovaPillButton
import com.novaiptv.app.ui.components.novaFocusSurface
import com.novaiptv.app.ui.theme.NovaBackground
import com.novaiptv.app.ui.theme.NovaBackgroundElevated
import com.novaiptv.app.ui.theme.NovaBorderSubtle
import com.novaiptv.app.ui.theme.NovaCyanBright
import com.novaiptv.app.ui.theme.NovaError
import com.novaiptv.app.ui.theme.NovaSurface
import com.novaiptv.app.ui.theme.NovaTextPrimary
import com.novaiptv.app.ui.theme.NovaTextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private const val TAB_OVERVIEW = 0
private const val TAB_CHANNELS = 1
private const val TAB_SCHEDULE = 2
private const val TAB_MATCHES = 3
private const val TAB_ONLINE = 4

private class SportItem(
    val index: Int,
    val channel: Channel,
    val program: EpgProgram,
    val live: Boolean
)

/**
 * صفحهٔ ورزش: تب «کانال‌ها» (کانال‌های ورزشی لیست فعال) و
 * تب «الان و بعداً» (برنامه‌های ورزشی از راهنمای EPG).
 */
@Composable
fun SportsScreen(
    playlist: Playlist,
    channelRepository: ChannelRepository,
    epgRepository: EpgRepository,
    onBackClick: () -> Unit,
    onChannelClick: (List<Channel>, Int) -> Unit
) {
    val context = LocalContext.current
    val epgState by epgRepository.state.collectAsState()
    var tab by rememberSaveable { mutableIntStateOf(TAB_OVERVIEW) }
    var reload by remember { mutableIntStateOf(0) }
    var sportsChannels by remember { mutableStateOf<List<Channel>?>(null) }
    var channelError by remember { mutableStateOf<String?>(null) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val sportsDataRepository = remember(context) { SportsDataRepository(context) }
    var onlineMatches by remember { mutableStateOf<List<SportsMatch>>(emptyList()) }
    var onlineLoading by remember { mutableStateOf(false) }
    var onlineError by remember { mutableStateOf<String?>(null) }
    val backFocus = remember { FocusRequester() }

    LaunchedEffect(playlist.id, reload) {
        channelError = null
        val force = reload > 0
        when (val r = channelRepository.fetchChannels(playlist, forceRefresh = force)) {
            is ChannelRepository.Result.Error -> channelError = r.message
            is ChannelRepository.Result.Success -> {
                // ویرایش‌ها قبلاً در fetchChannels اعمال شده‌اند
                val merge = QualityPrefs.mergeEnabled(context)
                sportsChannels = withContext(Dispatchers.Default) {
                    val sports = r.channels.filter { SportsFilter.isSports(it) }
                    // کیفیت‌های مختلف یک کانال مثل لیست اصلی یکی می‌شوند
                    if (merge) ChannelMerger.merge(sports) else sports
                }
                // همان بارگذاری راهنمای تلویزیون (کش مشترک)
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

    val lifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(tab, reload, lifecycleOwner) {
        if (tab != TAB_ONLINE && tab != TAB_OVERVIEW) return@LaunchedEffect
        // Refresh only while the screen is visible.
        lifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            var force = reload > 0
            while (true) {
                onlineLoading = onlineMatches.isEmpty()
                val collected = ArrayList<SportsMatch>()
                var firstError: String? = null
                for (sport in SportsProvidersPrefs.selectedSports(context)) {
                    val result = sportsDataRepository.matches(sport, forceRefresh = force)
                    result.onSuccess { collected.addAll(it) }
                        .onFailure { if (firstError == null) firstError = it.message }
                }
                // A failed refresh keeps the previous results on screen.
                if (collected.isNotEmpty() || firstError == null) onlineMatches = collected
                onlineError = if (onlineMatches.isEmpty()) firstError else null
                onlineLoading = false
                force = true
                delay(SportsProvidersPrefs.refreshSeconds(context) * 1_000L)
            }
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
                text = stringResource(R.string.tile_sports),
                color = NovaTextPrimary,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            val count = sportsChannels?.size
            if (count != null && tab == TAB_CHANNELS) {
                Text(
                    text = stringResource(
                        R.string.channels_count,
                        LocaleFormatter.formatNumber(context, count)
                    ),
                    color = NovaTextSecondary,
                    fontSize = 14.sp
                )
            }
            if (epgState is EpgState.Loading) {
                CircularProgressIndicator(
                    color = NovaCyanBright,
                    strokeWidth = 3.dp,
                    modifier = Modifier.size(24.dp)
                )
            }
            NovaPillButton(
                icon = Icons.Outlined.Refresh,
                text = stringResource(R.string.guide_refresh),
                onClick = { reload += 1 }
            )
        }

        Spacer(Modifier.height(10.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            TabChip(
                text = stringResource(R.string.sports_tab_overview),
                selected = tab == TAB_OVERVIEW,
                onClick = { tab = TAB_OVERVIEW }
            )
            TabChip(
                text = stringResource(R.string.sports_tab_channels),
                selected = tab == TAB_CHANNELS,
                onClick = { tab = TAB_CHANNELS }
            )
            TabChip(
                text = stringResource(R.string.sports_tab_schedule),
                selected = tab == TAB_SCHEDULE,
                onClick = { tab = TAB_SCHEDULE }
            )
            TabChip(
                text = stringResource(R.string.sports_tab_matches),
                selected = tab == TAB_MATCHES,
                onClick = { tab = TAB_MATCHES }
            )

            TabChip(
                text = stringResource(R.string.sports_tab_online),
                selected = tab == TAB_ONLINE,
                onClick = { tab = TAB_ONLINE }
            )
        }

        Spacer(Modifier.height(10.dp))

        val err = channelError
        val list = sportsChannels
        when {
            tab == TAB_OVERVIEW -> SportsOverview(
                channelCount = list?.size ?: 0,
                onlineMatches = onlineMatches,
                onlineLoading = onlineLoading,
                onChannels = { tab = TAB_CHANNELS },
                onLiveScores = { tab = TAB_ONLINE },
                onSchedule = { tab = TAB_SCHEDULE },
                onToday = { tab = TAB_MATCHES }
            )
            tab == TAB_ONLINE -> NetworkMatchesTab(onlineMatches, onlineLoading, onlineError)
            err != null -> Message(err, isError = true)
            list == null -> Loading()
            tab == TAB_CHANNELS -> ChannelsTab(list, onChannelClick)
            tab == TAB_MATCHES -> MatchesTab(list, epgState, now, onChannelClick)
            else -> ScheduleTab(
                channels = list,
                epgState = epgState,
                now = now,
                onChannelClick = onChannelClick
            )
        }
    }
}

@Composable
private fun SportsOverview(
    channelCount: Int,
    onlineMatches: List<SportsMatch>,
    onlineLoading: Boolean,
    onChannels: () -> Unit,
    onLiveScores: () -> Unit,
    onSchedule: () -> Unit,
    onToday: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(NovaBackgroundElevated)
                .padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(stringResource(R.string.sports_center_title), color = NovaCyanBright, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.sports_center_subtitle), color = NovaTextPrimary, fontSize = 23.sp, fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.sports_center_description), color = NovaTextSecondary, fontSize = 13.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OverviewMetric(stringResource(R.string.sports_metric_channels), channelCount.toString(), Modifier.weight(1f), onChannels)
                OverviewMetric(stringResource(R.string.sports_metric_scores), if (onlineLoading) "…" else onlineMatches.size.toString(), Modifier.weight(1f), onLiveScores)
            }
        }
        Text(stringResource(R.string.sports_center_sections), color = NovaTextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            OverviewAction("⚽", stringResource(R.string.sports_tab_online), stringResource(R.string.sports_action_scores_desc), Modifier.weight(1f), onLiveScores)
            OverviewAction("📅", stringResource(R.string.sports_tab_schedule), stringResource(R.string.sports_action_schedule_desc), Modifier.weight(1f), onSchedule)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            OverviewAction("🏆", stringResource(R.string.sports_tab_matches), stringResource(R.string.sports_action_today_desc), Modifier.weight(1f), onToday)
            OverviewAction("📺", stringResource(R.string.sports_tab_channels), stringResource(R.string.sports_action_channels_desc), Modifier.weight(1f), onChannels)
        }
        if (onlineMatches.isNotEmpty()) {
            Text(stringResource(R.string.sports_center_latest), color = NovaTextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            onlineMatches.take(3).forEach { match ->
                Row(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                        .background(NovaSurface).focusable().padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(match.competition.ifBlank { match.sport.uppercase() }, color = NovaTextSecondary, fontSize = 11.sp)
                        Text("${match.homeTeam}  –  ${match.awayTeam}", color = NovaTextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Text(if (match.homeScore != null || match.awayScore != null) "${match.homeScore ?: "–"} : ${match.awayScore ?: "–"}" else match.status, color = NovaCyanBright, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun OverviewMetric(label: String, value: String, modifier: Modifier, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    Column(modifier = modifier.novaFocusSurface(interactionSource = source, shape = RoundedCornerShape(14.dp), unfocusedContainerColor = NovaSurface, onClick = onClick).padding(13.dp)) {
        Text(value, color = NovaCyanBright, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text(label, color = NovaTextSecondary, fontSize = 12.sp)
    }
}

@Composable
private fun OverviewAction(icon: String, title: String, subtitle: String, modifier: Modifier, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    Column(modifier = modifier.novaFocusSurface(interactionSource = source, shape = RoundedCornerShape(16.dp), unfocusedContainerColor = NovaSurface, onClick = onClick).padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(icon, fontSize = 22.sp)
        Text(title, color = NovaTextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        Text(subtitle, color = NovaTextSecondary, fontSize = 11.sp, maxLines = 2)
    }
}

@Composable
private fun NetworkMatchesTab(matches: List<SportsMatch>, loading: Boolean, error: String?) {
    val uriHandler = LocalUriHandler.current
    when {
        loading -> Loading()
        error != null -> Message(error, isError = true)
        matches.isEmpty() -> Message("فعلاً نتیجه‌ای از منابع فعال دریافت نشد.", isError = false)
        else -> LazyColumn(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 6.dp, horizontal = 4.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            itemsIndexed(matches, key = { index, match -> "${match.providerId}:${match.providerMatchId}:$index" }) { _, match ->
                Row(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(NovaBackgroundElevated).focusable().padding(horizontal = 16.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(match.competition.ifBlank { match.sport.uppercase() }, color = NovaTextSecondary, fontSize = 11.sp)
                        Text(match.homeTeam, color = NovaTextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        Text(match.awayTeam, color = NovaTextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                    }
                    Text(
                        if (match.homeScore != null || match.awayScore != null) "${match.homeScore ?: "–"} : ${match.awayScore ?: "–"}" else match.status,
                        color = if (match.status.equals("live", true)) NovaCyanBright else NovaTextPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp
                    )
                }
            }
            if (matches.any { it.providerId == "sportscore" }) {
                item {
                    Text(
                        "Powered by SportScore",
                        color = NovaTextSecondary,
                        fontSize = 11.sp,
                        modifier = Modifier.fillMaxWidth().clickable { runCatching { uriHandler.openUri("https://sportscore.com") } }.padding(10.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ChannelsTab(
    channels: List<Channel>,
    onChannelClick: (List<Channel>, Int) -> Unit
) {
    if (channels.isEmpty()) {
        Message(stringResource(R.string.sports_empty_channels), isError = false)
        return
    }
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(vertical = 6.dp, horizontal = 4.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        itemsIndexed(channels, key = { idx, ch -> "${ch.url}|${ch.name}|$idx" }) { index, channel ->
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
                        onClick = { onChannelClick(channels, index) }
                    )
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Logo(channel)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = channel.name,
                        color = NovaTextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (channel.group.isNotBlank()) {
                        Text(
                            text = channel.group,
                            color = NovaTextSecondary,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MatchesTab(
    channels: List<Channel>,
    epgState: EpgState,
    now: Long,
    onChannelClick: (List<Channel>, Int) -> Unit
) {
    if (epgState is EpgState.Failed) {
        Message(epgState.message, isError = true)
        return
    }
    if (epgState !is EpgState.Ready) {
        Loading()
        return
    }
    val context = LocalContext.current
    val epgPrefsVersion = ChannelEpgPrefs.version
    val matches = remember(epgState.data, channels, now / 60_000L, epgPrefsVersion) {
        MatchFinder.today(epgState.data, channels, now)
    }
    var opened by remember { mutableStateOf<Match?>(null) }

    val match = opened
    if (match != null) {
        NovaChoiceDialog(
            title = match.title,
            options = match.channels.mapIndexed { index, channel ->
                ChoiceOption(channel.name) { onChannelClick(match.channels, index) }
            },
            onDismiss = { opened = null }
        )
    }

    if (matches.isEmpty()) {
        Message(stringResource(R.string.sports_empty_matches), isError = false)
        return
    }
    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(vertical = 6.dp, horizontal = 4.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        itemsIndexed(matches, key = { _, item -> "${item.program.start}|${item.program.stop}|${item.title}" }) { _, item ->
            val source = remember { MutableInteractionSource() }
            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .novaFocusSurface(
                        interactionSource = source,
                        shape = RoundedCornerShape(12.dp),
                        unfocusedContainerColor = NovaSurface,
                        onClick = { opened = item }
                    )
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Text(
                    text = item.title,
                    color = NovaTextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val time = EpgFormat.range(context, item.program)
                val liveBadge = stringResource(R.string.sports_live_badge)
                val live = if (item.program.start <= now) "$liveBadge   " else ""
                val countLabel = stringResource(
                    R.string.sports_channels_count,
                    LocaleFormatter.formatNumber(context, item.channels.size)
                )
                Text(
                    text = "$live$time   •   $countLabel",
                    color = if (item.program.start <= now) NovaCyanBright else NovaTextSecondary,
                    fontSize = 13.sp
                )
            }
        }
    }
}

@Composable
private fun ScheduleTab(
    channels: List<Channel>,
    epgState: EpgState,
    now: Long,
    onChannelClick: (List<Channel>, Int) -> Unit
) {
    when (epgState) {
        is EpgState.Failed -> Message(epgState.message, isError = true)
        is EpgState.Ready -> {
            val epgPrefsVersion = ChannelEpgPrefs.version
            val items = remember(epgState.data, channels, now / 60_000L, epgPrefsVersion) {
                buildSchedule(epgState.data, channels, now)
            }
            if (items.isEmpty()) {
                Message(stringResource(R.string.sports_empty_schedule), isError = false)
                return
            }
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 6.dp, horizontal = 4.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                itemsIndexed(
                    items,
                    key = { _, item -> "${item.channel.url}|${item.program.start}|${item.program.stop}|${item.program.title}" }
                ) { _, item ->
                    ScheduleRow(
                        item = item,
                        now = now,
                        onClick = { onChannelClick(channels, item.index) }
                    )
                }
            }
        }
        else -> Loading()
    }
}

/** برنامه‌های در حال پخش و ۱۲ ساعت آینده؛ اول «الان»ها، بعد به ترتیب زمان شروع. */
private fun buildSchedule(data: EpgData, channels: List<Channel>, now: Long): List<SportItem> {
    val horizon = now + 12L * 3600_000L
    val live = ArrayList<SportItem>()
    val upcoming = ArrayList<SportItem>()
    channels.forEachIndexed { index, channel ->
        val programs = data.forChannel(channel) ?: return@forEachIndexed
        var upcomingCount = 0
        for (p in programs) {
            if (p.stop <= now) continue
            if (p.start <= now) {
                live.add(SportItem(index, channel, p, true))
            } else if (p.start < horizon) {
                if (upcomingCount < 3) {
                    upcoming.add(SportItem(index, channel, p, false))
                    upcomingCount++
                }
            } else {
                break
            }
        }
    }
    upcoming.sortBy { it.program.start }
    return (live + upcoming).take(400)
}

@Composable
private fun ScheduleRow(item: SportItem, now: Long, onClick: () -> Unit) {
    val context = LocalContext.current
    val source = remember { MutableInteractionSource() }
    val program = item.program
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
        Logo(item.channel)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (item.live) {
                    Text(
                        text = stringResource(R.string.guide_now),
                        color = NovaCyanBright,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = program.title,
                    color = NovaTextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = EpgFormat.range(context, program),
                    color = NovaTextSecondary,
                    fontSize = 13.sp
                )
            }
            Text(
                text = item.channel.name,
                color = NovaTextSecondary,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (item.live) {
                val total = (program.stop - program.start).coerceAtLeast(1L).toFloat()
                val progress = ((now - program.start).toFloat() / total).coerceIn(0f, 1f)
                LinearProgressIndicator(
                    progress = { progress },
                    color = NovaCyanBright,
                    trackColor = NovaBackgroundElevated,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                )
            }
        }
    }
}

@Composable
private fun TabChip(text: String, selected: Boolean, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    Text(
        text = text,
        color = if (selected) NovaCyanBright else NovaTextPrimary,
        fontSize = 15.sp,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        modifier = Modifier
            .novaFocusSurface(
                interactionSource = source,
                shape = RoundedCornerShape(50),
                unfocusedContainerColor = if (selected) NovaSurface else Color.Transparent,
                unfocusedBorderColor = if (selected) NovaCyanBright else NovaBorderSubtle,
                onClick = onClick
            )
            .padding(horizontal = 20.dp, vertical = 8.dp)
    )
}

@Composable
private fun Logo(channel: Channel) {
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
}

@Composable
private fun Loading() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = NovaCyanBright)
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
