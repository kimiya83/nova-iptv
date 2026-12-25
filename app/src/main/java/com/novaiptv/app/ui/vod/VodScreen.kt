package com.novaiptv.app.ui.vod

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.novaiptv.app.R
import com.novaiptv.app.data.playlist.Playlist
import com.novaiptv.app.data.xtream.Movie
import com.novaiptv.app.data.xtream.Series
import com.novaiptv.app.data.xtream.VodCategory
import com.novaiptv.app.data.xtream.VodPlayItem
import com.novaiptv.app.data.xtream.VodProgressStore
import com.novaiptv.app.data.xtream.VodRepository
import com.novaiptv.app.data.xtream.VodResult
import com.novaiptv.app.ui.components.NovaPillButton
import com.novaiptv.app.ui.theme.NovaBackground
import com.novaiptv.app.ui.theme.NovaBackgroundElevated

enum class VodTab { MOVIES, SERIES }

/** وضعیت ناوبری فیلم/سریال؛ در MainActivity نگه داشته می‌شود تا بعد از برگشت از پلیر همان‌جا بماند. */
class VodNavState {
    var tab by mutableStateOf(VodTab.MOVIES)
    var movieCategoryId by mutableStateOf<String?>(null)
    var seriesCategoryId by mutableStateOf<String?>(null)
    var movie by mutableStateOf<Movie?>(null)
    var series by mutableStateOf<Series?>(null)
}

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
    var categories by remember { mutableStateOf<VodLoad<List<VodCategory>>>(VodLoad.Loading) }
    // برای کدام تب بارگذاری شده؛ تا هنگام عوض شدن تب، دستهٔ تب قبلی استفاده نشود
    var categoriesFor by remember { mutableStateOf<VodTab?>(null) }
    var posters by remember { mutableStateOf<VodLoad<List<PosterItem>>>(VodLoad.Loading) }
    val tabFocus = remember { FocusRequester() }

    LaunchedEffect(playlist.id, tab, reload) {
        categories = VodLoad.Loading
        categoriesFor = null
        val force = reload > 0
        val r = if (tab == VodTab.MOVIES) {
            repository.movieCategories(playlist, force)
        } else {
            repository.seriesCategories(playlist, force)
        }
        categories = when (r) {
            is VodResult.Success -> VodLoad.Ready(r.data)
            is VodResult.Error -> VodLoad.Failed(r.message)
        }
        categoriesFor = tab
    }

    val selectedId = if (tab == VodTab.MOVIES) navState.movieCategoryId else navState.seriesCategoryId
    val categoryList = if (categoriesFor == tab) {
        (categories as? VodLoad.Ready)?.data.orEmpty()
    } else {
        emptyList()
    }
    val effectiveId = categoryList.firstOrNull { it.id == selectedId }?.id
        ?: categoryList.firstOrNull()?.id

    LaunchedEffect(playlist.id, tab, effectiveId, reload) {
        val id = effectiveId
        if (id == null) {
            posters = if (categoriesFor == tab && categories is VodLoad.Ready) {
                VodLoad.Ready(emptyList())
            } else {
                VodLoad.Loading
            }
            return@LaunchedEffect
        }
        posters = VodLoad.Loading
        val force = reload > 0
        posters = if (tab == VodTab.MOVIES) {
            when (val r = repository.movies(playlist, id, force)) {
                is VodResult.Success -> VodLoad.Ready(r.data.map {
                    PosterItem("m${it.id}", it.name, it.poster, it.rating, movie = it)
                })
                is VodResult.Error -> VodLoad.Failed(r.message)
            }
        } else {
            when (val r = repository.series(playlist, id, force)) {
                is VodResult.Success -> VodLoad.Ready(r.data.map {
                    PosterItem("s${it.id}", it.name, it.cover, it.rating, series = it)
                })
                is VodResult.Error -> VodLoad.Failed(r.message)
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
            is VodLoad.Loading -> CenterLoading()
            is VodLoad.Failed -> CenterError(c.message) { reload += 1 }
            is VodLoad.Ready -> {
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
                                is VodLoad.Loading -> CenterLoading()
                                is VodLoad.Failed -> CenterError(p.message) { reload += 1 }
                                is VodLoad.Ready -> {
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
