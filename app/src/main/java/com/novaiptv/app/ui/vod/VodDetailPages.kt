package com.novaiptv.app.ui.vod

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novaiptv.app.R
import com.novaiptv.app.data.playlist.Playlist
import com.novaiptv.app.data.xtream.Episode
import com.novaiptv.app.data.xtream.Movie
import com.novaiptv.app.data.xtream.MovieInfo
import com.novaiptv.app.data.xtream.Series
import com.novaiptv.app.data.xtream.SeriesDetail
import com.novaiptv.app.data.xtream.VodPlayItem
import com.novaiptv.app.data.xtream.VodProgressStore
import com.novaiptv.app.data.xtream.VodRepository
import com.novaiptv.app.data.xtream.VodResult
import com.novaiptv.app.localization.LocaleFormatter
import com.novaiptv.app.ui.components.NovaPillButton
import com.novaiptv.app.ui.components.novaFocusSurface
import com.novaiptv.app.ui.theme.NovaCyanBright
import com.novaiptv.app.ui.theme.NovaSurface
import com.novaiptv.app.ui.theme.NovaTextPrimary
import com.novaiptv.app.ui.theme.NovaTextSecondary

// ------------------------------------------------------------------ فیلم

@Composable
internal fun MovieDetailPage(
    playlist: Playlist,
    movie: Movie,
    repository: VodRepository,
    progressStore: VodProgressStore,
    onBack: () -> Unit,
    onPlay: (List<VodPlayItem>, Int) -> Unit
) {
    val context = LocalContext.current
    var info by remember(movie.id) { mutableStateOf<MovieInfo?>(null) }
    val playFocus = remember { FocusRequester() }
    val progressKey = "${playlist.id}|movie|${movie.id}"
    val saved = progressStore.get(progressKey)

    LaunchedEffect(movie.id) {
        val r = repository.movieInfo(playlist, movie)
        if (r is VodResult.Success) info = r.data
    }
    LaunchedEffect(movie.id) {
        try {
            playFocus.requestFocus()
        } catch (e: Exception) {
        }
    }

    val meta = listOfNotNull(
        info?.year?.takeIf { it.isNotBlank() }?.let { localDigits(context, it) },
        info?.duration?.takeIf { it.isNotBlank() }?.let { localDigits(context, it) },
        ratingText(context, movie.rating)
    ).joinToString("  •  ")

    fun play() {
        onPlay(
            listOf(
                VodPlayItem(
                    title = movie.name,
                    subtitle = meta,
                    url = repository.movieUrl(playlist, movie),
                    progressKey = progressKey
                )
            ),
            0
        )
    }

    Row(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        horizontalArrangement = Arrangement.spacedBy(32.dp)
    ) {
        PosterImage(
            url = info?.poster?.takeIf { it.isNotBlank() } ?: movie.poster,
            title = movie.name,
            modifier = Modifier.width(240.dp)
        )
        Column(
            modifier = Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = movie.name,
                color = NovaTextPrimary,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
            if (meta.isNotBlank()) Text(meta, color = NovaTextSecondary, fontSize = 16.sp)
            info?.genre?.takeIf { it.isNotBlank() }?.let {
                Text(it, color = NovaCyanBright, fontSize = 15.sp)
            }
            info?.plot?.takeIf { it.isNotBlank() }?.let {
                Text(it, color = NovaTextPrimary, fontSize = 16.sp, lineHeight = 24.sp)
            }
            info?.cast?.takeIf { it.isNotBlank() }?.let {
                Text(it, color = NovaTextSecondary, fontSize = 14.sp)
            }
            info?.director?.takeIf { it.isNotBlank() }?.let {
                Text(it, color = NovaTextSecondary, fontSize = 14.sp)
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                NovaPillButton(
                    icon = Icons.Outlined.PlayArrow,
                    text = if (saved > 0L) {
                        stringResource(R.string.vod_resume_from, localDigits(context, clock(saved)))
                    } else {
                        stringResource(R.string.action_play)
                    },
                    onClick = { play() },
                    modifier = Modifier.focusRequester(playFocus)
                )
                if (saved > 0L) {
                    NovaPillButton(
                        icon = Icons.Outlined.Replay,
                        text = stringResource(R.string.vod_play_from_start),
                        onClick = {
                            progressStore.clear(progressKey)
                            play()
                        }
                    )
                }
                NovaPillButton(
                    icon = Icons.AutoMirrored.Outlined.ArrowBack,
                    text = stringResource(R.string.settings_back),
                    onClick = onBack
                )
            }
        }
    }
}

// ------------------------------------------------------------------ سریال

@Composable
internal fun SeriesDetailPage(
    playlist: Playlist,
    series: Series,
    repository: VodRepository,
    progressStore: VodProgressStore,
    onBack: () -> Unit,
    onPlay: (List<VodPlayItem>, Int) -> Unit
) {
    val context = LocalContext.current
    var reload by remember { mutableIntStateOf(0) }
    var load by remember(series.id) { mutableStateOf<VodLoad<SeriesDetail>>(VodLoad.Loading) }
    var season by remember(series.id) { mutableIntStateOf(-1) }
    val backFocus = remember { FocusRequester() }

    LaunchedEffect(series.id, reload) {
        load = VodLoad.Loading
        load = when (val r = repository.seriesDetail(playlist, series)) {
            is VodResult.Success -> VodLoad.Ready(r.data)
            is VodResult.Error -> VodLoad.Failed(r.message)
        }
    }
    LaunchedEffect(series.id) {
        try {
            backFocus.requestFocus()
        } catch (e: Exception) {
        }
    }

    val detail = (load as? VodLoad.Ready)?.data
    val shown = detail?.series ?: series
    val activeSeason = detail?.let { d ->
        if (season in d.seasons) season else d.seasons.firstOrNull()
    }

    Row(
        modifier = Modifier.fillMaxSize().padding(28.dp),
        horizontalArrangement = Arrangement.spacedBy(28.dp)
    ) {
        Column(
            modifier = Modifier.width(280.dp).fillMaxHeight().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PosterImage(url = shown.cover, title = shown.name, modifier = Modifier.width(200.dp))
            Text(
                text = shown.name,
                color = NovaTextPrimary,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            val meta = listOf(localDigits(context, shown.year), ratingText(context, shown.rating).orEmpty())
                .filter { it.isNotBlank() }.joinToString("  •  ")
            if (meta.isNotBlank()) Text(meta, color = NovaTextSecondary, fontSize = 14.sp)
            if (shown.genre.isNotBlank()) Text(shown.genre, color = NovaCyanBright, fontSize = 14.sp)
            if (shown.plot.isNotBlank()) {
                Text(shown.plot, color = NovaTextPrimary, fontSize = 14.sp, lineHeight = 20.sp)
            }
            NovaPillButton(
                icon = Icons.AutoMirrored.Outlined.ArrowBack,
                text = stringResource(R.string.settings_back),
                onClick = onBack,
                modifier = Modifier.focusRequester(backFocus)
            )
        }

        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
            when (val l = load) {
                is VodLoad.Loading -> CenterLoading()
                is VodLoad.Failed -> CenterError(l.message) { reload += 1 }
                is VodLoad.Ready -> {
                    val d = l.data
                    if (d.episodes.isEmpty()) {
                        CenterText(stringResource(R.string.vod_empty))
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                contentPadding = PaddingValues(vertical = 6.dp, horizontal = 4.dp)
                            ) {
                                items(d.seasons, key = { it }) { s ->
                                    TabChip(
                                        text = stringResource(
                                            R.string.vod_season,
                                            LocaleFormatter.formatNumber(context, s)
                                        ),
                                        selected = s == activeSeason,
                                        onClick = { season = s }
                                    )
                                }
                            }
                            val episodes = if (activeSeason != null) d.episodesOf(activeSeason) else emptyList()
                            LazyColumn(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                contentPadding = PaddingValues(vertical = 6.dp, horizontal = 4.dp),
                                modifier = Modifier.fillMaxSize()
                            ) {
                                items(episodes, key = { it.id }) { ep ->
                                    val key = "${playlist.id}|ep|${ep.id}"
                                    EpisodeRow(
                                        episode = ep,
                                        savedMs = progressStore.get(key),
                                        onClick = {
                                            val all = d.episodes
                                            val queue = all.map { e ->
                                                VodPlayItem(
                                                    title = d.series.name,
                                                    subtitle = episodeLabel(context, e),
                                                    url = repository.episodeUrl(playlist, e),
                                                    progressKey = "${playlist.id}|ep|${e.id}"
                                                )
                                            }
                                            onPlay(queue, all.indexOfFirst { it.id == ep.id }.coerceAtLeast(0))
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EpisodeRow(episode: Episode, savedMs: Long, onClick: () -> Unit) {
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
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Text(
            text = LocaleFormatter.formatNumber(context, episode.number),
            color = NovaCyanBright,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.width(40.dp),
            textAlign = TextAlign.Center
        )
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = episode.title,
                color = NovaTextPrimary,
                fontSize = 16.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (episode.plot.isNotBlank()) {
                Text(
                    text = episode.plot,
                    color = NovaTextSecondary,
                    fontSize = 12.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (savedMs > 0L) {
            Text(
                text = localDigits(context, clock(savedMs)),
                color = NovaCyanBright,
                fontSize = 13.sp
            )
        } else if (episode.duration.isNotBlank()) {
            Text(
                text = localDigits(context, episode.duration),
                color = NovaTextSecondary,
                fontSize = 13.sp
            )
        }
    }
}
