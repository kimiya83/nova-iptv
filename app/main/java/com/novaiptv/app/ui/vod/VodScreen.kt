package com.novaiptv.app.ui.vod

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Replay
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.core.os.ConfigurationCompat
import coil.compose.AsyncImage
import com.novaiptv.app.R
import com.novaiptv.app.data.playlist.Playlist
import com.novaiptv.app.data.xtream.Episode
import com.novaiptv.app.data.xtream.Movie
import com.novaiptv.app.data.xtream.MovieInfo
import com.novaiptv.app.data.xtream.Series
import com.novaiptv.app.data.xtream.SeriesDetail
import com.novaiptv.app.data.xtream.VodCategory
import com.novaiptv.app.data.xtream.VodPlayItem
import com.novaiptv.app.data.xtream.VodProgressStore
import com.novaiptv.app.data.xtream.VodRepository
import com.novaiptv.app.data.xtream.VodResult
import com.novaiptv.app.localization.LocaleFormatter
import com.novaiptv.app.ui.components.NovaPillButton
import com.novaiptv.app.ui.components.novaFocusSurface
import com.novaiptv.app.ui.theme.NovaBackground
import com.novaiptv.app.ui.theme.NovaBackgroundElevated
import com.novaiptv.app.ui.theme.NovaCyanBright
import com.novaiptv.app.ui.theme.NovaError
import com.novaiptv.app.ui.theme.NovaSurface
import com.novaiptv.app.ui.theme.NovaSurfaceFocused
import com.novaiptv.app.ui.theme.NovaSurfacePill
import com.novaiptv.app.ui.theme.NovaTextPrimary
import com.novaiptv.app.ui.theme.NovaTextSecondary

enum class VodTab { MOVIES, SERIES }

/** وضعیت ناوبری فیلم/سریال؛ در MainActivity نگه داشته می‌شود تا بعد از برگشت از پلیر همان‌جا بماند. */
class VodNavState {
    var tab by mutableStateOf(VodTab.MOVIES)
    var movieCategoryId by mutableStateOf<String?>(null)
    var seriesCategoryId by mutableStateOf<String?>(null)
    var movie by mutableStateOf<Movie?>(null)
    var series by mutableStateOf<Series?>(null)
}

private sealed interface Load<out T> {
    data object Loading : Load<Nothing>
    data class Failed(val message: String) : Load<Nothing>
    data class Ready<T>(val data: T) : Load<T>
}

private data class PosterItem(
    val key: String,
    val title: String,
    val image: String,
    val rating: String,
    val movie: Movie? = null,
    val series: Series? = null
)

@Composable
fun VodScreen(
    playlist: Playlist,
    repository: VodRepository,
    progressStore: VodProgressStore,
    navState: VodNavState,
    onBackClick: () -> Unit,
    onPlay: (List<VodPlayItem>, Int) -> Unit
) {
    val movie = navState.movie
    val series = navState.series

    BackHandler(enabled = movie != null || series != null) {
        navState.movie = null
        navState.series = null
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(NovaBackground)
            .safeDrawingPadding()
    ) {
        when {
            movie != null -> MovieDetailPage(
                playlist = playlist,
                movie = movie,
                repository = repository,
                progressStore = progressStore,
                onBack = { navState.movie = null },
                onPlay = onPlay
            )
            series != null -> SeriesDetailPage(
                playlist = playlist,
                series = series,
                repository = repository,
                progressStore = progressStore,
                onBack = { navState.series = null },
                onPlay = onPlay
            )
            else -> BrowserPage(
                playlist = playlist,
                repository = repository,
                navState = navState,
                onBackClick = onBackClick
            )
        }
    }
}

// ------------------------------------------------------------------ فهرست

@Composable
private fun BrowserPage(
    playlist: Playlist,
    repository: VodRepository,
    navState: VodNavState,
    onBackClick: () -> Unit
) {
    val tab = navState.tab
    var reload by remember { mutableIntStateOf(0) }
    var categories by remember { mutableStateOf<Load<List<VodCategory>>>(Load.Loading) }
    // برای کدام تب بارگذاری شده؛ تا هنگام عوض شدن تب، دستهٔ تب قبلی استفاده نشود
    var categoriesFor by remember { mutableStateOf<VodTab?>(null) }
    var posters by remember { mutableStateOf<Load<List<PosterItem>>>(Load.Loading) }
    val tabFocus = remember { FocusRequester() }

    LaunchedEffect(playlist.id, tab, reload) {
        categories = Load.Loading
        categoriesFor = null
        val force = reload > 0
        val r = if (tab == VodTab.MOVIES) {
            repository.movieCategories(playlist, force)
        } else {
            repository.seriesCategories(playlist, force)
        }
        categories = when (r) {
            is VodResult.Success -> Load.Ready(r.data)
            is VodResult.Error -> Load.Failed(r.message)
        }
        categoriesFor = tab
    }

    val selectedId = if (tab == VodTab.MOVIES) navState.movieCategoryId else navState.seriesCategoryId
    val categoryList = if (categoriesFor == tab) {
        (categories as? Load.Ready)?.data.orEmpty()
    } else {
        emptyList()
    }
    val effectiveId = categoryList.firstOrNull { it.id == selectedId }?.id
        ?: categoryList.firstOrNull()?.id

    LaunchedEffect(playlist.id, tab, effectiveId, reload) {
        val id = effectiveId
        if (id == null) {
            posters = if (categoriesFor == tab && categories is Load.Ready) {
                Load.Ready(emptyList())
            } else {
                Load.Loading
            }
            return@LaunchedEffect
        }
        posters = Load.Loading
        val force = reload > 0
        posters = if (tab == VodTab.MOVIES) {
            when (val r = repository.movies(playlist, id, force)) {
                is VodResult.Success -> Load.Ready(r.data.map {
                    PosterItem("m${it.id}", it.name, it.poster, it.rating, movie = it)
                })
                is VodResult.Error -> Load.Failed(r.message)
            }
        } else {
            when (val r = repository.series(playlist, id, force)) {
                is VodResult.Success -> Load.Ready(r.data.map {
                    PosterItem("s${it.id}", it.name, it.cover, it.rating, series = it)
                })
                is VodResult.Error -> Load.Failed(r.message)
            }
        }
    }

    LaunchedEffect(Unit) {
        try {
            tabFocus.requestFocus()
        } catch (e: Exception) {
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 24.dp, vertical = 16.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            NovaPillButton(
                icon = Icons.AutoMirrored.Outlined.ArrowBack,
                text = stringResource(R.string.settings_back),
                onClick = onBackClick
            )
            TabChip(
                text = stringResource(R.string.vod_tab_movies),
                selected = tab == VodTab.MOVIES,
                onClick = { navState.tab = VodTab.MOVIES },
                modifier = Modifier.focusRequester(tabFocus)
            )
            TabChip(
                text = stringResource(R.string.vod_tab_series),
                selected = tab == VodTab.SERIES,
                onClick = { navState.tab = VodTab.SERIES }
            )
        }
        Spacer(Modifier.height(12.dp))

        when (val c = categories) {
            is Load.Loading -> CenterLoading()
            is Load.Failed -> CenterError(c.message) { reload += 1 }
            is Load.Ready -> {
                if (c.data.isEmpty()) {
                    CenterText(stringResource(R.string.vod_empty))
                } else {
                    Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        LazyColumn(
                            modifier = Modifier
                                .width(230.dp)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(16.dp))
                                .background(NovaBackgroundElevated),
                            contentPadding = PaddingValues(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            items(c.data, key = { it.id }) { cat ->
                                CategoryRow(
                                    text = cat.name,
                                    selected = cat.id == effectiveId,
                                    onClick = {
                                        if (tab == VodTab.MOVIES) navState.movieCategoryId = cat.id
                                        else navState.seriesCategoryId = cat.id
                                    }
                                )
                            }
                        }
                        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                            when (val p = posters) {
                                is Load.Loading -> CenterLoading()
                                is Load.Failed -> CenterError(p.message) { reload += 1 }
                                is Load.Ready -> {
                                    if (p.data.isEmpty()) {
                                        CenterText(stringResource(R.string.vod_empty))
                                    } else {
                                        LazyVerticalGrid(
                                            columns = GridCells.Adaptive(150.dp),
                                            contentPadding = PaddingValues(12.dp),
                                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                                            verticalArrangement = Arrangement.spacedBy(14.dp),
                                            modifier = Modifier.fillMaxSize()
                                        ) {
                                            items(p.data, key = { it.key }) { item ->
                                                PosterCard(item) {
                                                    item.movie?.let { navState.movie = it }
                                                    item.series?.let { navState.series = it }
                                                }
                                            }
                                        }
                                    }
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
private fun TabChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val source = remember { MutableInteractionSource() }
    Text(
        text = text,
        color = if (selected) NovaCyanBright else NovaTextPrimary,
        fontSize = 17.sp,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
        modifier = modifier
            .novaFocusSurface(
                interactionSource = source,
                shape = RoundedCornerShape(50),
                unfocusedContainerColor = if (selected) NovaSurfaceFocused else NovaSurfacePill,
                onClick = onClick
            )
            .padding(horizontal = 22.dp, vertical = 10.dp)
    )
}

@Composable
private fun CategoryRow(text: String, selected: Boolean, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    Text(
        text = text,
        color = if (selected) NovaCyanBright else NovaTextPrimary,
        fontSize = 16.sp,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .fillMaxWidth()
            .novaFocusSurface(
                interactionSource = source,
                shape = RoundedCornerShape(12.dp),
                unfocusedContainerColor = if (selected) NovaSurfaceFocused else NovaSurface,
                onClick = onClick
            )
            .padding(horizontal = 14.dp, vertical = 10.dp)
    )
}

@Composable
private fun PosterCard(item: PosterItem, onClick: () -> Unit) {
    val context = LocalContext.current
    val source = remember { MutableInteractionSource() }
    Column(
        modifier = Modifier
            .novaFocusSurface(
                interactionSource = source,
                shape = RoundedCornerShape(12.dp),
                unfocusedContainerColor = NovaSurface,
                onClick = onClick
            )
            .padding(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(RoundedCornerShape(8.dp))
                .background(NovaBackgroundElevated),
            contentAlignment = Alignment.Center
        ) {
            if (item.image.isNotBlank()) {
                AsyncImage(
                    model = item.image,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Text(
                    text = item.title.take(1),
                    color = NovaTextSecondary,
                    fontSize = 34.sp
                )
            }
        }
        Text(
            text = item.title,
            color = NovaTextPrimary,
            fontSize = 14.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            minLines = 2
        )
        ratingText(context, item.rating)?.let {
            Text(text = it, color = NovaTextSecondary, fontSize = 12.sp)
        }
    }
}

// ------------------------------------------------------------------ فیلم

@Composable
private fun MovieDetailPage(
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
private fun SeriesDetailPage(
    playlist: Playlist,
    series: Series,
    repository: VodRepository,
    progressStore: VodProgressStore,
    onBack: () -> Unit,
    onPlay: (List<VodPlayItem>, Int) -> Unit
) {
    val context = LocalContext.current
    var reload by remember { mutableIntStateOf(0) }
    var load by remember(series.id) { mutableStateOf<Load<SeriesDetail>>(Load.Loading) }
    var season by remember(series.id) { mutableIntStateOf(-1) }
    val backFocus = remember { FocusRequester() }

    LaunchedEffect(series.id, reload) {
        load = Load.Loading
        load = when (val r = repository.seriesDetail(playlist, series)) {
            is VodResult.Success -> Load.Ready(r.data)
            is VodResult.Error -> Load.Failed(r.message)
        }
    }
    LaunchedEffect(series.id) {
        try {
            backFocus.requestFocus()
        } catch (e: Exception) {
        }
    }

    val detail = (load as? Load.Ready)?.data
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
                is Load.Loading -> CenterLoading()
                is Load.Failed -> CenterError(l.message) { reload += 1 }
                is Load.Ready -> {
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

// ------------------------------------------------------------------ کمکی‌ها

@Composable
private fun PosterImage(url: String, title: String, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .aspectRatio(2f / 3f)
            .clip(RoundedCornerShape(12.dp))
            .background(NovaBackgroundElevated),
        contentAlignment = Alignment.Center
    ) {
        if (url.isNotBlank()) {
            AsyncImage(
                model = url,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(title.take(1), color = NovaTextSecondary, fontSize = 40.sp)
        }
    }
}

@Composable
private fun CenterLoading() {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = NovaCyanBright)
    }
}

@Composable
private fun CenterText(text: String) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(text, color = NovaTextSecondary, fontSize = 18.sp, textAlign = TextAlign.Center)
    }
}

@Composable
private fun CenterError(message: String, onRetry: () -> Unit) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        try {
            focus.requestFocus()
        } catch (e: Exception) {
        }
    }
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(message, color = NovaError, fontSize = 18.sp, textAlign = TextAlign.Center)
            NovaPillButton(
                icon = Icons.Outlined.Refresh,
                text = stringResource(R.string.action_retry),
                onClick = onRetry,
                modifier = Modifier.focusRequester(focus)
            )
        }
    }
}

private fun ratingText(context: android.content.Context, raw: String): String? {
    val v = raw.toDoubleOrNull() ?: return null
    if (v <= 0.0) return null
    return "★ " + localDigits(context, String.format(java.util.Locale.US, "%.1f", v))
}

private fun clock(ms: Long): String {
    val total = ms.coerceAtLeast(0L) / 1000L
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) {
        String.format(java.util.Locale.US, "%d:%02d:%02d", h, m, s)
    } else {
        String.format(java.util.Locale.US, "%02d:%02d", m, s)
    }
}

private fun episodeLabel(context: android.content.Context, e: Episode): String {
    return context.getString(
        R.string.vod_episode_label,
        LocaleFormatter.formatNumber(context, e.season),
        LocaleFormatter.formatNumber(context, e.number),
        e.title
    )
}

/** ارقام لاتین را در زبان فارسی به ارقام فارسی تبدیل می‌کند. */
private fun localDigits(context: android.content.Context, input: String): String {
    val lang = ConfigurationCompat.getLocales(context.resources.configuration).get(0)?.language
    return if (lang == "fa") toPersianDigits(input) else input
}

private fun toPersianDigits(input: String): String {
    val sb = StringBuilder(input.length)
    for (ch in input) sb.append(if (ch in '0'..'9') ('۰'.code + (ch - '0')).toChar() else ch)
    return sb.toString()
}
