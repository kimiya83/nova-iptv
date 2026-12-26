package com.novaiptv.app.ui.sports

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novaiptv.app.R
import com.novaiptv.app.data.Channel
import com.novaiptv.app.data.Match
import com.novaiptv.app.data.MatchFinder
import com.novaiptv.app.data.epg.ChannelEpgPrefs
import com.novaiptv.app.data.epg.EpgData
import com.novaiptv.app.data.epg.EpgFormat
import com.novaiptv.app.data.epg.EpgProgram
import com.novaiptv.app.data.epg.EpgState
import com.novaiptv.app.data.PlaylistEdits
import com.novaiptv.app.data.sports.SportsMatch
import com.novaiptv.app.localization.LocaleFormatter
import com.novaiptv.app.player.PlayerBackend
import com.novaiptv.app.ui.components.ChoiceOption
import com.novaiptv.app.ui.components.NovaChoiceDialog
import com.novaiptv.app.ui.components.parseBackend

private class SportScheduleEntry(
    val index: Int,
    val channel: Channel,
    val program: EpgProgram,
    val live: Boolean
)

/** صفحهٔ ورود اختصاصی Sports: بنر استادیوم، دسته‌های ورزشی، کانال‌ها، محبوب‌ها و اخیراً تماشا شده. */
@Composable
internal fun SportsOverviewView(
    allSportsChannels: List<Channel>,
    favoriteChannels: List<Channel>,
    recentChannels: List<Channel>,
    favoriteUrls: Set<String>,
    categorySummaries: List<SportsCategorySummary>,
    epgData: EpgData?,
    now: Long,
    onlineMatches: List<SportsMatch>,
    manageMode: Boolean = false,
    selectedCategoryIds: List<String> = emptyList(),
    selectedUrls: List<String> = emptyList(),
    edits: PlaylistEdits = PlaylistEdits(),
    sportsState: SportsManageState = SportsManageState(),
    onSelectCategory: (SportsCategory) -> Unit,
    onToggleCategorySelect: (SportsCategory) -> Unit = {},
    onToggleChannelSelect: (Channel) -> Unit = {},
    onOpenSection: (SportsNavSection) -> Unit,
    onChannelClick: (List<Channel>, Int) -> Unit
) {
    val liveNowCount = remember(allSportsChannels, epgData, now / 60_000L) {
        if (epgData == null) 0
        else allSportsChannels.count { SportsCategoryClassifier.findLiveProgram(epgData, it, now) != null }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 18.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        SportsHeroBanner(
            totalChannels = allSportsChannels.size,
            liveNowCount = liveNowCount,
            categoryCount = categorySummaries.count { it.channels.isNotEmpty() }
                .takeIf { it > 0 } ?: categorySummaries.size,
            onOpenChannels = { onOpenSection(SportsNavSection.CHANNELS) },
            onOpenScores = { onOpenSection(SportsNavSection.ONLINE) }
        )

        // کارت‌های بزرگ دسته‌های ورزشی (فوتبال، بسکتبال، تنیس، سایر رشته‌ها)
        SportsSectionHeader(
            title = stringResource(R.string.sports_ui_section_categories),
            actionLabel = stringResource(R.string.sports_ui_see_all),
            onAction = { onSelectCategory(SportsCategory.ALL) }
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            categorySummaries.forEach { summary ->
                val catSelIdx = selectedCategoryIds.indexOf(summary.category.id)
                val catEngine = parseBackend(sportsState.engineByCategory[summary.category.id])
                SportsCategoryCard(
                    summary = summary,
                    manageMode = manageMode,
                    checked = catSelIdx >= 0,
                    selectionOrder = if (catSelIdx >= 0) catSelIdx + 1 else null,
                    isHidden = summary.category.id in sportsState.hiddenCategories,
                    engineBadge = catEngine,
                    onClick = {
                        if (manageMode) onToggleCategorySelect(summary.category)
                        else onSelectCategory(summary.category)
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // کانال‌های ورزشی اصلی (شروع سریع تماشا)
        if (allSportsChannels.isNotEmpty()) {
            val featured = remember(allSportsChannels) { allSportsChannels.take(12) }
            SportsSectionHeader(
                title = stringResource(R.string.sports_ui_section_channels),
                actionLabel = stringResource(R.string.sports_ui_see_all),
                onAction = { onOpenSection(SportsNavSection.CHANNELS) }
            )
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(end = 6.dp)
            ) {
                itemsIndexed(
                    items = featured,
                    key = { idx, ch -> "feat_${ch.url}_$idx" }
                ) { idx, channel ->
                    val isLive = remember(epgData, channel, now / 60_000L) {
                        SportsCategoryClassifier.findLiveProgram(epgData, channel, now) != null
                    }
                    val selIdx = selectedUrls.indexOf(channel.url)
                    val chEngine = parseBackend(edits.engineByUrl[channel.url])
                    val catEngine = parseBackend(
                        sportsState.engineByCategory[SportsCategoryClassifier.classify(channel, sportsState).id]
                            ?: edits.engineByGroup[channel.group]
                    )
                    SportsChannelShelfCard(
                        channel = channel,
                        isLive = isLive,
                        isFavorite = channel.url in favoriteUrls,
                        manageMode = manageMode,
                        checked = selIdx >= 0,
                        selectionOrder = if (selIdx >= 0) selIdx + 1 else null,
                        engineBadge = chEngine ?: catEngine,
                        engineInherited = chEngine == null && catEngine != null,
                        onClick = {
                            if (manageMode) onToggleChannelSelect(channel)
                            else onChannelClick(featured, idx)
                        }
                    )
                }
            }
        }

        // کانال‌های محبوب ورزشی
        if (favoriteChannels.isNotEmpty()) {
            SportsSectionHeader(
                title = stringResource(R.string.sports_ui_section_favorites),
                actionLabel = stringResource(R.string.sports_ui_see_all),
                onAction = { onOpenSection(SportsNavSection.FAVORITES) }
            )
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(end = 6.dp)
            ) {
                itemsIndexed(
                    items = favoriteChannels,
                    key = { idx, ch -> "fav_${ch.url}_$idx" }
                ) { idx, channel ->
                    val isLive = remember(epgData, channel, now / 60_000L) {
                        SportsCategoryClassifier.findLiveProgram(epgData, channel, now) != null
                    }
                    val selIdx = selectedUrls.indexOf(channel.url)
                    val chEngine = parseBackend(edits.engineByUrl[channel.url])
                    val catEngine = parseBackend(
                        sportsState.engineByCategory[SportsCategoryClassifier.classify(channel, sportsState).id]
                            ?: edits.engineByGroup[channel.group]
                    )
                    SportsChannelShelfCard(
                        channel = channel,
                        isLive = isLive,
                        isFavorite = true,
                        manageMode = manageMode,
                        checked = selIdx >= 0,
                        selectionOrder = if (selIdx >= 0) selIdx + 1 else null,
                        engineBadge = chEngine ?: catEngine,
                        engineInherited = chEngine == null && catEngine != null,
                        onClick = {
                            if (manageMode) onToggleChannelSelect(channel)
                            else onChannelClick(favoriteChannels, idx)
                        }
                    )
                }
            }
        }

        // کانال‌های اخیراً تماشا شده
        if (recentChannels.isNotEmpty()) {
            SportsSectionHeader(
                title = stringResource(R.string.sports_ui_section_recent),
                actionLabel = stringResource(R.string.sports_ui_see_all),
                onAction = { onOpenSection(SportsNavSection.RECENT) }
            )
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(end = 6.dp)
            ) {
                itemsIndexed(
                    items = recentChannels,
                    key = { idx, ch -> "rec_${ch.url}_$idx" }
                ) { idx, channel ->
                    val isLive = remember(epgData, channel, now / 60_000L) {
                        SportsCategoryClassifier.findLiveProgram(epgData, channel, now) != null
                    }
                    val selIdx = selectedUrls.indexOf(channel.url)
                    val chEngine = parseBackend(edits.engineByUrl[channel.url])
                    val catEngine = parseBackend(
                        sportsState.engineByCategory[SportsCategoryClassifier.classify(channel, sportsState).id]
                            ?: edits.engineByGroup[channel.group]
                    )
                    SportsChannelShelfCard(
                        channel = channel,
                        isLive = isLive,
                        isFavorite = channel.url in favoriteUrls,
                        manageMode = manageMode,
                        checked = selIdx >= 0,
                        selectionOrder = if (selIdx >= 0) selIdx + 1 else null,
                        engineBadge = chEngine ?: catEngine,
                        engineInherited = chEngine == null && catEngine != null,
                        onClick = {
                            if (manageMode) onToggleChannelSelect(channel)
                            else onChannelClick(recentChannels, idx)
                        }
                    )
                }
            }
        }

        // خلاصه نتایج زنده/اخیر در صورت دریافت از منابع آنلاین
        if (onlineMatches.isNotEmpty()) {
            SportsSectionHeader(
                title = stringResource(R.string.sports_ui_section_scores),
                actionLabel = stringResource(R.string.sports_ui_see_all),
                onAction = { onOpenSection(SportsNavSection.ONLINE) }
            )
            onlineMatches.take(3).forEach { match ->
                SportsOnlineScoreRow(match = match)
            }
        }
    }
}

/** لیست کانال‌های ورزشی با فیلتر دسته‌ها، لوگو، نشان کیفیت و نشان سبز LIVE. */
@Composable
internal fun SportsChannelsView(
    channels: List<Channel>,
    favoriteUrls: Set<String>,
    selectedCategory: SportsCategory,
    showCategoryFilters: Boolean,
    emptyText: String,
    epgData: EpgData?,
    now: Long,
    manageMode: Boolean = false,
    selectedUrls: List<String> = emptyList(),
    edits: PlaylistEdits = PlaylistEdits(),
    sportsState: SportsManageState = SportsManageState(),
    onToggleChannelSelect: (Channel) -> Unit = {},
    onSelectCategory: (SportsCategory) -> Unit,
    onChannelClick: (List<Channel>, Int) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (showCategoryFilters) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SportsCategory.entries.forEach { cat ->
                    SportsFilterChip(
                        label = stringResource(sportsCategoryLabelRes(cat)),
                        selected = selectedCategory == cat,
                        testTag = "sports_filter_${cat.id}",
                        onClick = { onSelectCategory(cat) }
                    )
                }
            }
        }

        if (channels.isEmpty()) {
            SportsMessage(text = emptyText, isError = false)
            return
        }

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(top = 2.dp, bottom = 18.dp, start = 2.dp, end = 2.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            itemsIndexed(
                items = channels,
                key = { idx, ch -> "${ch.url}|${ch.name}|$idx" }
            ) { index, channel ->
                val liveProgram = remember(epgData, channel, now / 60_000L) {
                    SportsCategoryClassifier.findLiveProgram(epgData, channel, now)
                }
                val subtitle = liveProgram?.title ?: channel.group.takeIf { it.isNotBlank() }
                val selIdx = selectedUrls.indexOf(channel.url)
                val chEngine: PlayerBackend? = parseBackend(edits.engineByUrl[channel.url])
                val catEngine: PlayerBackend? = parseBackend(
                    sportsState.engineByCategory[SportsCategoryClassifier.classify(channel, sportsState).id]
                        ?: edits.engineByGroup[channel.group]
                )
                SportsChannelRow(
                    channel = channel,
                    subtitle = subtitle,
                    isLive = liveProgram != null,
                    isFavorite = channel.url in favoriteUrls,
                    manageMode = manageMode,
                    checked = selIdx >= 0,
                    selectionOrder = if (selIdx >= 0) selIdx + 1 else null,
                    isHidden = channel.url in edits.hiddenUrls,
                    engineBadge = chEngine ?: catEngine,
                    engineInherited = chEngine == null && catEngine != null,
                    onClick = {
                        if (manageMode) onToggleChannelSelect(channel)
                        else onChannelClick(channels, index)
                    }
                )
            }
        }
    }
}

@Composable
private fun SportsFilterChip(
    label: String,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    Text(
        text = label,
        color = if (selected) SportsPalette.BgMatte else SportsPalette.TextPrimary,
        fontSize = 12.sp,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        maxLines = 1,
        modifier = Modifier
            .heightIn(min = 48.dp)
            .sportsFocusCard(
                interactionSource = interaction,
                shape = RoundedCornerShape(50),
                selected = selected,
                unfocusedContainer = if (selected) SportsPalette.Turquoise else SportsPalette.Surface,
                focusedContainer = if (selected) SportsPalette.TurquoiseSoft else SportsPalette.SurfaceFocused,
                unfocusedBorder = if (selected) SportsPalette.Turquoise else SportsPalette.BorderSubtle,
                focusedBorderWidth = 1.5.dp,
                scaleOnFocus = 1.03f,
                onClick = onClick
            )
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag(testTag)
    )
}

/** برنامه پخش ورزشی (EPG) با نوار پیشرفت فیروزه‌ای و نشان سبز LIVE برای پخش زنده. */
@Composable
internal fun SportsScheduleView(
    channels: List<Channel>,
    epgState: EpgState,
    now: Long,
    onChannelClick: (List<Channel>, Int) -> Unit
) {
    when (epgState) {
        is EpgState.Failed -> SportsMessage(epgState.message, isError = true)
        is EpgState.Ready -> {
            val epgPrefsVersion = ChannelEpgPrefs.version
            val items = remember(epgState.data, channels, now / 60_000L, epgPrefsVersion) {
                buildSportsSchedule(epgState.data, channels, now)
            }
            if (items.isEmpty()) {
                SportsMessage(stringResource(R.string.sports_empty_schedule), isError = false)
                return
            }
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 4.dp, horizontal = 2.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                itemsIndexed(
                    items,
                    key = { idx, item -> "${item.channel.url}|${item.program.start}|${item.program.stop}|$idx" }
                ) { _, item ->
                    SportsScheduleRow(
                        item = item,
                        now = now,
                        onClick = { onChannelClick(channels, item.index) }
                    )
                }
            }
        }
        else -> SportsLoading()
    }
}

private fun buildSportsSchedule(
    data: EpgData,
    channels: List<Channel>,
    now: Long
): List<SportScheduleEntry> {
    val horizon = now + 12L * 3600_000L
    val live = ArrayList<SportScheduleEntry>()
    val upcoming = ArrayList<SportScheduleEntry>()
    channels.forEachIndexed { index, channel ->
        val programs = data.forChannel(channel) ?: return@forEachIndexed
        var upcomingCount = 0
        for (p in programs) {
            if (p.stop <= now) continue
            if (p.start <= now) {
                live.add(SportScheduleEntry(index, channel, p, true))
            } else if (p.start < horizon) {
                if (upcomingCount < 3) {
                    upcoming.add(SportScheduleEntry(index, channel, p, false))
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
private fun SportsScheduleRow(item: SportScheduleEntry, now: Long, onClick: () -> Unit) {
    val context = LocalContext.current
    val interaction = remember { MutableInteractionSource() }
    val program = item.program
    val quality = remember(item.channel.name, item.channel.variants) {
        SportsCategoryClassifier.qualityBadgeFor(item.channel)
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .sportsFocusCard(
                interactionSource = interaction,
                shape = RoundedCornerShape(13.dp),
                unfocusedContainer = SportsPalette.Surface,
                focusedBorderWidth = 1.5.dp,
                scaleOnFocus = 1.015f,
                onClick = onClick
            )
            .padding(horizontal = 14.dp, vertical = 10.dp)
    ) {
        SportsChannelLogo(item.channel, size = 44.dp)
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (item.live) SportsLiveBadge()
                Text(
                    text = program.title,
                    color = SportsPalette.TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = EpgFormat.range(context, program),
                    color = SportsPalette.TextSecondary,
                    fontSize = 12.sp
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = item.channel.name,
                    color = SportsPalette.TextMuted,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (quality != null) SportsQualityBadge(quality)
            }
            if (item.live) {
                val total = (program.stop - program.start).coerceAtLeast(1L).toFloat()
                val progress = ((now - program.start).toFloat() / total).coerceIn(0f, 1f)
                LinearProgressIndicator(
                    progress = { progress },
                    color = SportsPalette.Turquoise,
                    trackColor = SportsPalette.OceanBlue.copy(alpha = 0.25f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(RoundedCornerShape(50))
                )
            }
        }
    }
}

/** بازی‌های امروز استخراج‌شده از راهنمای EPG. */
@Composable
internal fun SportsMatchesView(
    channels: List<Channel>,
    epgState: EpgState,
    now: Long,
    onChannelClick: (List<Channel>, Int) -> Unit
) {
    if (epgState is EpgState.Failed) {
        SportsMessage(epgState.message, isError = true)
        return
    }
    if (epgState !is EpgState.Ready) {
        SportsLoading()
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
        SportsMessage(stringResource(R.string.sports_empty_matches), isError = false)
        return
    }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(vertical = 4.dp, horizontal = 2.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        itemsIndexed(
            matches,
            key = { idx, item -> "${item.program.start}|${item.program.stop}|${item.title}|$idx" }
        ) { _, item ->
            val interaction = remember { MutableInteractionSource() }
            val isLive = item.program.start <= now && item.program.stop > now
            Column(
                verticalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .sportsFocusCard(
                        interactionSource = interaction,
                        shape = RoundedCornerShape(13.dp),
                        unfocusedContainer = SportsPalette.Surface,
                        focusedBorderWidth = 1.5.dp,
                        scaleOnFocus = 1.015f,
                        onClick = { opened = item }
                    )
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (isLive) SportsLiveBadge()
                    Text(
                        text = item.title,
                        color = SportsPalette.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
                val time = EpgFormat.range(context, item.program)
                val countLabel = stringResource(
                    R.string.sports_channels_count,
                    LocaleFormatter.formatNumber(context, item.channels.size)
                )
                Text(
                    text = "$time   •   $countLabel",
                    color = if (isLive) SportsPalette.TurquoiseSoft else SportsPalette.TextSecondary,
                    fontSize = 12.sp
                )
            }
        }
    }
}

/** نتایج زنده و اینترنتی از منابع فعال ورزشی. */
@Composable
internal fun SportsOnlineView(
    matches: List<SportsMatch>,
    loading: Boolean,
    error: String?
) {
    val uriHandler = LocalUriHandler.current
    when {
        loading -> SportsLoading()
        error != null -> SportsMessage(error, isError = true)
        matches.isEmpty() -> SportsMessage(stringResource(R.string.sports_ui_empty_online), isError = false)
        else -> LazyColumn(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 4.dp, horizontal = 2.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            itemsIndexed(
                matches,
                key = { index, match -> "${match.providerId}:${match.providerMatchId}:$index" }
            ) { _, match ->
                SportsOnlineScoreRow(match = match)
            }
            if (matches.any { it.providerId == "sportscore" }) {
                item(key = "__sportscore_attribution__") {
                    Text(
                        text = "Powered by SportScore",
                        color = SportsPalette.TextMuted,
                        fontSize = 11.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { runCatching { uriHandler.openUri("https://sportscore.com") } }
                            .padding(10.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SportsOnlineScoreRow(match: SportsMatch) {
    val isLive = match.status.equals("live", true)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(13.dp))
            .background(SportsPalette.Surface)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (isLive) SportsLiveBadge()
                Text(
                    text = match.competition.ifBlank { match.sport.uppercase() },
                    color = SportsPalette.TextMuted,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = "${match.homeTeam}  –  ${match.awayTeam}",
                color = SportsPalette.TextPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        val scoreText = if (match.homeScore != null || match.awayScore != null) {
            "${match.homeScore ?: "–"} : ${match.awayScore ?: "–"}"
        } else {
            match.status
        }
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(
                    if (isLive) SportsPalette.LiveGreenBg else SportsPalette.SurfaceElevated
                )
                .padding(horizontal = 10.dp, vertical = 5.dp)
        ) {
            Text(
                text = scoreText,
                color = if (isLive) SportsPalette.LiveGreen else SportsPalette.TurquoiseSoft,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp
            )
        }
    }
}
