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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import com.novaiptv.app.data.epg.ChannelEpgPrefs
import com.novaiptv.app.data.epg.EpgData
import com.novaiptv.app.data.epg.EpgFormat
import com.novaiptv.app.data.epg.EpgProgram
import com.novaiptv.app.data.epg.EpgRepository
import com.novaiptv.app.data.epg.EpgState
import com.novaiptv.app.data.epg.NowNext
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
import kotlinx.coroutines.delay
import java.util.Calendar

private const val DAY_MS = 24L * 3600_000L

private class GuideChannelEntry(
    val key: String,
    val channel: Channel,
    val programs: List<EpgProgram>
)

private class GuideRowItem(
    val key: String,
    val channel: Channel,
    val nowNext: NowNext
)

/** راهنمای تلویزیون: کانال‌هایی که برنامه دارند، همراه با جست‌وجو، دسته‌بندی، انتخاب روز و توضیحات برنامه. */
@Composable
fun GuideScreen(
    playlist: Playlist,
    channelRepository: ChannelRepository,
    epgRepository: EpgRepository,
    onBackClick: () -> Unit,
    onChannelClick: (List<Channel>, Int) -> Unit
) {
    val epgState by epgRepository.state.collectAsState()
    var reload by remember { mutableIntStateOf(0) }
    var channels by remember { mutableStateOf<List<Channel>?>(null) }
    var loadedPlaylistId by remember { mutableStateOf<String?>(null) }
    var channelError by remember { mutableStateOf<String?>(null) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedCategory by rememberSaveable { mutableStateOf("") }
    var selectedDayOffset by rememberSaveable { mutableIntStateOf(0) }
    val backFocus = remember { FocusRequester() }

    // فقط در بار اول، تغییر پلی‌لیست یا درخواست Refresh مجدداً دریافت می‌شود
    LaunchedEffect(playlist.id, reload) {
        val force = reload > 0
        if (!force && loadedPlaylistId == playlist.id && channels != null && epgState is EpgState.Ready) {
            return@LaunchedEffect
        }
        channelError = null
        when (val r = channelRepository.fetchChannels(playlist, forceRefresh = force)) {
            is ChannelRepository.Result.Error -> channelError = r.message
            is ChannelRepository.Result.Success -> {
                channels = r.channels
                loadedPlaylistId = playlist.id
                if (force) {
                    epgRepository.load(playlist, r.channels, force = true)
                } else {
                    epgRepository.ensureLoaded(playlist, r.channels)
                }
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
        runCatching { backFocus.requestFocus() }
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
        Spacer(Modifier.height(10.dp))

        val err = channelError
        val list = channels
        when {
            err != null -> Message(err, isError = true)
            list == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = NovaCyanBright)
            }
            else -> when (val s = epgState) {
                is EpgState.Failed -> Message(s.message, isError = true)
                is EpgState.Ready -> GuideContent(
                    data = s.data,
                    channels = list,
                    now = now,
                    searchQuery = searchQuery,
                    onSearchChange = { searchQuery = it },
                    selectedCategory = selectedCategory,
                    onCategoryChange = { selectedCategory = it },
                    selectedDayOffset = selectedDayOffset,
                    onDayChange = { selectedDayOffset = it },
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
private fun GuideContent(
    data: EpgData,
    channels: List<Channel>,
    now: Long,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    selectedCategory: String,
    onCategoryChange: (String) -> Unit,
    selectedDayOffset: Int,
    onDayChange: (Int) -> Unit,
    onChannelClick: (List<Channel>, Int) -> Unit
) {
    val context = LocalContext.current
    val epgPrefsVersion = ChannelEpgPrefs.version

    val nowMinute = now / 60_000L

    // شروع روز انتخاب‌شده بر اساس منطقه زمانی دستگاه
    val dayStartMs = remember(nowMinute, selectedDayOffset) {
        Calendar.getInstance().apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_YEAR, selectedDayOffset)
        }.timeInMillis
    }
    val dayEndMs = dayStartMs + DAY_MS

    // محاسبهٔ یک‌بارهٔ برنامه‌ها و کلید یکتای هر کانال (فقط با تغییر داده یا نسخه تنظیمات EPG)
    val epgEntries = remember(data, channels, epgPrefsVersion) {
        val seen = HashMap<String, Int>()
        channels.mapNotNull { channel ->
            val programs = data.forChannel(channel) ?: return@mapNotNull null
            val baseKey = "${channel.url}|${channel.tvgId}|${channel.name}"
            val occ = seen.getOrDefault(baseKey, 0)
            seen[baseKey] = occ + 1
            val uniqueKey = if (occ == 0) baseKey else "$baseKey#$occ"
            GuideChannelEntry(uniqueKey, channel, programs)
        }
    }

    val categories = remember(epgEntries) {
        epgEntries.map { it.channel.group.trim() }.filter { it.isNotEmpty() }.distinct().sorted()
    }

    // روزهای موجود در بازهٔ داده‌های EPG (حداقل امروز)
    val availableDays = remember(epgEntries, nowMinute) {
        val todayStart = Calendar.getInstance().apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val offsets = sortedSetOf(0)
        for (entry in epgEntries) {
            for (p in entry.programs) {
                if (p.stop <= todayStart) continue
                val diffDays = ((p.start - todayStart) / DAY_MS).toInt()
                if (diffDays in 0..6) offsets.add(diffDays)
            }
        }
        offsets.toList()
    }

    // ردیف‌های فیلترشده با کلید یکتای هر کانال
    val rowItems = remember(epgEntries, searchQuery, selectedCategory, selectedDayOffset, dayStartMs, nowMinute) {
        val q = searchQuery.trim().lowercase()
        epgEntries.mapNotNull { entry ->
            val channel = entry.channel
            if (selectedCategory.isNotEmpty() && channel.group.trim() != selectedCategory) {
                return@mapNotNull null
            }
            val programs = entry.programs
            if (selectedDayOffset == 0) {
                if (q.isNotEmpty()) {
                    val matchChannel = channel.name.lowercase().contains(q) || channel.group.lowercase().contains(q)
                    val matchProgram = programs.any {
                        it.stop > dayStartMs && it.start < dayEndMs &&
                            (it.title.lowercase().contains(q) || it.desc.lowercase().contains(q))
                    }
                    if (!matchChannel && !matchProgram) return@mapNotNull null
                }
                val idx = programs.indexOfFirst { it.stop > now }
                val nn = if (idx < 0) {
                    NowNext(null, null)
                } else {
                    val first = programs[idx]
                    if (first.start <= now) NowNext(first, programs.getOrNull(idx + 1)) else NowNext(null, first)
                }
                GuideRowItem(entry.key, channel, nn)
            } else {
                val dayPrograms = programs.filter { it.stop > dayStartMs && it.start < dayEndMs }
                if (dayPrograms.isEmpty()) return@mapNotNull null
                if (q.isNotEmpty()) {
                    val matchChannel = channel.name.lowercase().contains(q) || channel.group.lowercase().contains(q)
                    val matchProgram = dayPrograms.any {
                        it.title.lowercase().contains(q) || it.desc.lowercase().contains(q)
                    }
                    if (!matchChannel && !matchProgram) return@mapNotNull null
                }
                GuideRowItem(entry.key, channel, NowNext(dayPrograms.firstOrNull(), dayPrograms.getOrNull(1)))
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        // فیلد جست‌وجوی کانال یا برنامه
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchChange,
            singleLine = true,
            leadingIcon = {
                androidx.compose.material3.Icon(
                    imageVector = Icons.Outlined.Search,
                    contentDescription = null,
                    tint = NovaTextSecondary
                )
            },
            placeholder = {
                Text(
                    text = stringResource(R.string.epg_search_hint),
                    color = NovaTextSecondary,
                    fontSize = 14.sp
                )
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = NovaTextPrimary,
                unfocusedTextColor = NovaTextPrimary,
                focusedBorderColor = NovaCyanBright,
                unfocusedBorderColor = NovaBorderSubtle,
                focusedContainerColor = NovaSurface,
                unfocusedContainerColor = NovaSurface,
                cursorColor = NovaCyanBright
            ),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        )

        // انتخاب روز
        if (availableDays.size > 1) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(availableDays, key = { "day_$it" }) { offset ->
                    val label = when (offset) {
                        0 -> stringResource(R.string.epg_day_today)
                        1 -> stringResource(R.string.epg_day_tomorrow)
                        else -> stringResource(R.string.epg_day_offset, LocaleFormatter.formatNumber(context, offset))
                    }
                    FilterChipItem(
                        text = label,
                        selected = selectedDayOffset == offset,
                        onClick = { onDayChange(offset) }
                    )
                }
            }
        }

        // فیلتر دسته‌بندی
        if (categories.size > 1) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item(key = "cat_all") {
                    FilterChipItem(
                        text = stringResource(R.string.epg_all_categories),
                        selected = selectedCategory.isEmpty(),
                        onClick = { onCategoryChange("") }
                    )
                }
                items(categories, key = { "cat_$it" }) { category ->
                    FilterChipItem(
                        text = category,
                        selected = selectedCategory == category,
                        onClick = { onCategoryChange(category) }
                    )
                }
            }
        }

        if (rowItems.isEmpty()) {
            Message(stringResource(R.string.guide_empty), isError = false)
            return@Column
        }

        val shownChannels = remember(rowItems) { rowItems.map { it.channel } }
        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 6.dp, horizontal = 4.dp),
            modifier = Modifier.weight(1f).fillMaxWidth()
        ) {
            itemsIndexed(
                items = rowItems,
                key = { _, item -> item.key },
                contentType = { _, _ -> "guide_row" }
            ) { index, item ->
                GuideRow(
                    channel = item.channel,
                    nowNext = item.nowNext,
                    isToday = selectedDayOffset == 0,
                    now = now,
                    onClick = { onChannelClick(shownChannels, index) }
                )
            }
        }
    }
}

@Composable
private fun FilterChipItem(text: String, selected: Boolean, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    Text(
        text = text,
        color = if (selected) NovaCyanBright else NovaTextPrimary,
        fontSize = 13.sp,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        maxLines = 1,
        modifier = Modifier
            .novaFocusSurface(
                interactionSource = source,
                shape = RoundedCornerShape(50),
                unfocusedContainerColor = if (selected) NovaSurface else Color.Transparent,
                unfocusedBorderColor = if (selected) NovaCyanBright else NovaBorderSubtle,
                onClick = onClick
            )
            .padding(horizontal = 16.dp, vertical = 6.dp)
    )
}

@Composable
private fun GuideRow(
    channel: Channel,
    nowNext: NowNext,
    isToday: Boolean,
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
        // عرض انعطاف‌پذیر نام کانال برای سازگاری با صفحه‌های کوچک و بزرگ
        Text(
            text = channel.name,
            color = NovaTextPrimary,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(0.28f)
                .widthIn(min = 96.dp, max = 220.dp)
        )
        Column(
            modifier = Modifier.weight(0.72f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            val cur = nowNext.now
            if (cur != null) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isToday) {
                        Text(
                            text = stringResource(R.string.guide_now),
                            color = NovaCyanBright,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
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
                // نمایش توضیحات برنامه (desc) در صورت وجود
                if (cur.desc.isNotBlank()) {
                    Text(
                        text = cur.desc,
                        color = NovaTextSecondary,
                        fontSize = 12.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (isToday) {
                    val total = (cur.stop - cur.start).coerceAtLeast(1L).toFloat()
                    val progress = ((now - cur.start).toFloat() / total).coerceIn(0f, 1f)
                    LinearProgressIndicator(
                        progress = { progress },
                        color = NovaCyanBright,
                        trackColor = NovaBackgroundElevated,
                        modifier = Modifier.fillMaxWidth().height(4.dp)
                    )
                }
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
