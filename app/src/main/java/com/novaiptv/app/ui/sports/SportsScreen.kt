package com.novaiptv.app.ui.sports

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.novaiptv.app.R
import com.novaiptv.app.data.Channel
import com.novaiptv.app.data.ChannelMerger
import com.novaiptv.app.data.ChannelRepository
import com.novaiptv.app.data.SportsFilter
import com.novaiptv.app.data.SportsProvidersPrefs
import com.novaiptv.app.data.epg.EpgRepository
import com.novaiptv.app.data.epg.EpgState
import com.novaiptv.app.data.playlist.Playlist
import com.novaiptv.app.data.sports.SportsDataRepository
import com.novaiptv.app.data.sports.SportsMatch
import com.novaiptv.app.data.user.UserDataRepository
import com.novaiptv.app.localization.LocaleFormatter
import com.novaiptv.app.player.QualityPrefs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * صفحهٔ اختصاصی Sports در Nova IPTV با هویت بصری Dark Premium Sports.
 * تمام داده‌ها، فیلترها، راهنمای EPG و قابلیت پخش موجود بدون تغییر حفظ شده‌اند.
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
    val userDataRepository = remember(context) { UserDataRepository(context) }
    val savedFavorites by userDataRepository.favorites.collectAsState()
    val savedHistory by userDataRepository.history.collectAsState()

    var sectionName by rememberSaveable { mutableStateOf(SportsNavSection.OVERVIEW.name) }
    val activeSection = remember(sectionName) {
        SportsNavSection.entries.firstOrNull { it.name == sectionName } ?: SportsNavSection.OVERVIEW
    }
    var selectedCategoryName by rememberSaveable { mutableStateOf(SportsCategory.ALL.name) }
    val selectedCategory = remember(selectedCategoryName) {
        SportsCategory.entries.firstOrNull { it.name == selectedCategoryName } ?: SportsCategory.ALL
    }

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
        userDataRepository.load()
        channelError = null
        val force = reload > 0
        when (val r = channelRepository.fetchChannels(playlist, forceRefresh = force)) {
            is ChannelRepository.Result.Error -> channelError = r.message
            is ChannelRepository.Result.Success -> {
                val merge = QualityPrefs.mergeEnabled(context)
                sportsChannels = withContext(Dispatchers.Default) {
                    val sports = r.channels.filter { SportsFilter.isSports(it) }
                    if (merge) ChannelMerger.merge(sports) else sports
                }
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
    LaunchedEffect(activeSection, reload, lifecycleOwner) {
        if (activeSection != SportsNavSection.ONLINE && activeSection != SportsNavSection.OVERVIEW) {
            return@LaunchedEffect
        }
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
                if (collected.isNotEmpty() || firstError == null) onlineMatches = collected
                onlineError = if (onlineMatches.isEmpty()) firstError else null
                onlineLoading = false
                force = true
                delay(SportsProvidersPrefs.refreshSeconds(context) * 1_000L)
            }
        }
    }

    LaunchedEffect(Unit) {
        runCatching { backFocus.requestFocus() }
    }

    val allChannels = sportsChannels ?: emptyList()
    val categorySummaries = remember(allChannels) {
        SportsCategoryClassifier.summarize(allChannels)
    }
    val favoriteChannels = remember(savedFavorites, allChannels, playlist.id) {
        SportsCategoryClassifier.filterMatchingSaved(savedFavorites, allChannels, playlist.id)
    }
    val recentChannels = remember(savedHistory, allChannels, playlist.id) {
        SportsCategoryClassifier.filterMatchingSaved(savedHistory, allChannels, playlist.id)
    }
    val favoriteUrls = remember(favoriteChannels) {
        favoriteChannels.mapTo(HashSet()) { it.url }
    }
    val filteredChannels = remember(allChannels, selectedCategory) {
        if (selectedCategory == SportsCategory.ALL) allChannels
        else allChannels.filter { SportsCategoryClassifier.classify(it) == selectedCategory }
    }
    val epgData = (epgState as? EpgState.Ready)?.data

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SportsPalette.ScreenGradient)
            .safeDrawingPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // نوار بالای صفحه با عنوان SPORTS و دکمه‌های بازگشت و تازه‌سازی
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                SportsHeaderButton(
                    icon = Icons.AutoMirrored.Outlined.ArrowBack,
                    label = stringResource(R.string.settings_back),
                    onClick = onBackClick,
                    testTag = "sports_back_button",
                    focusRequester = backFocus
                )
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.sports_ui_title),
                            color = SportsPalette.Turquoise,
                            fontSize = 21.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.6.sp,
                            maxLines = 1
                        )
                        if (sportsChannels != null) {
                            Text(
                                text = stringResource(
                                    R.string.channels_count,
                                    LocaleFormatter.formatNumber(context, allChannels.size)
                                ),
                                color = SportsPalette.TextMuted,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                if (epgState is EpgState.Loading) {
                    CircularProgressIndicator(
                        color = SportsPalette.Turquoise,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(20.dp)
                    )
                }
                SportsHeaderButton(
                    icon = Icons.Outlined.Refresh,
                    label = stringResource(R.string.guide_refresh),
                    onClick = { reload += 1 },
                    testTag = "sports_refresh_button"
                )
            }

            // ساختار اصلی: نوار کناری اختصاصی Sports + محتوای اصلی (پشتیبانی کامل RTL / LTR)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                SportsSidebar(
                    activeSection = activeSection,
                    selectedCategory = selectedCategory,
                    categorySummaries = categorySummaries,
                    totalChannels = allChannels.size,
                    favoritesCount = favoriteChannels.size,
                    recentCount = recentChannels.size,
                    onSelectSection = { sectionName = it.name },
                    onSelectCategory = { cat ->
                        selectedCategoryName = cat.name
                        sectionName = SportsNavSection.CHANNELS.name
                    }
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                ) {
                    val err = channelError
                    val list = sportsChannels
                    when {
                        activeSection == SportsNavSection.ONLINE -> SportsOnlineView(
                            matches = onlineMatches,
                            loading = onlineLoading,
                            error = onlineError
                        )
                        activeSection == SportsNavSection.OVERVIEW -> SportsOverviewView(
                            allSportsChannels = allChannels,
                            favoriteChannels = favoriteChannels,
                            recentChannels = recentChannels,
                            favoriteUrls = favoriteUrls,
                            categorySummaries = categorySummaries,
                            epgData = epgData,
                            now = now,
                            onlineMatches = onlineMatches,
                            onSelectCategory = { cat ->
                                selectedCategoryName = cat.name
                                sectionName = SportsNavSection.CHANNELS.name
                            },
                            onOpenSection = { sectionName = it.name },
                            onChannelClick = onChannelClick
                        )
                        err != null -> SportsMessage(err, isError = true)
                        list == null -> SportsLoading()
                        activeSection == SportsNavSection.CHANNELS -> SportsChannelsView(
                            channels = filteredChannels,
                            favoriteUrls = favoriteUrls,
                            selectedCategory = selectedCategory,
                            showCategoryFilters = true,
                            emptyText = stringResource(
                                if (selectedCategory == SportsCategory.ALL) R.string.sports_empty_channels
                                else R.string.sports_ui_empty_category
                            ),
                            epgData = epgData,
                            now = now,
                            onSelectCategory = { selectedCategoryName = it.name },
                            onChannelClick = onChannelClick
                        )
                        activeSection == SportsNavSection.FAVORITES -> SportsChannelsView(
                            channels = favoriteChannels,
                            favoriteUrls = favoriteUrls,
                            selectedCategory = SportsCategory.ALL,
                            showCategoryFilters = false,
                            emptyText = stringResource(R.string.sports_ui_empty_favorites),
                            epgData = epgData,
                            now = now,
                            onSelectCategory = { selectedCategoryName = it.name },
                            onChannelClick = onChannelClick
                        )
                        activeSection == SportsNavSection.RECENT -> SportsChannelsView(
                            channels = recentChannels,
                            favoriteUrls = favoriteUrls,
                            selectedCategory = SportsCategory.ALL,
                            showCategoryFilters = false,
                            emptyText = stringResource(R.string.sports_ui_empty_recent),
                            epgData = epgData,
                            now = now,
                            onSelectCategory = { selectedCategoryName = it.name },
                            onChannelClick = onChannelClick
                        )
                        activeSection == SportsNavSection.MATCHES -> SportsMatchesView(
                            channels = list,
                            epgState = epgState,
                            now = now,
                            onChannelClick = onChannelClick
                        )
                        activeSection == SportsNavSection.SCHEDULE -> SportsScheduleView(
                            channels = list,
                            epgState = epgState,
                            now = now,
                            onChannelClick = onChannelClick
                        )
                    }
                }
            }
        }
    }
}
