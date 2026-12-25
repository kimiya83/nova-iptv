package com.novaiptv.app.ui.history

import com.novaiptv.app.ui.theme.nova
import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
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
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.novaiptv.app.R
import com.novaiptv.app.data.Channel
import com.novaiptv.app.data.playlist.PlaylistRepository
import com.novaiptv.app.data.user.SavedChannel
import com.novaiptv.app.data.user.UserDataRepository
import com.novaiptv.app.ui.components.NovaPillButton
import com.novaiptv.app.ui.theme.NovaBackground
import com.novaiptv.app.ui.theme.NovaBackgroundElevated
import com.novaiptv.app.ui.theme.NovaIptvTheme
import com.novaiptv.app.ui.theme.NovaTextPrimary
import com.novaiptv.app.ui.theme.NovaTextSecondary
import kotlinx.coroutines.launch

private val NeonCyanAccent get() = nova(0xFF00E5FF)

@Composable
fun HistoryScreen(
    onBackClick: () -> Unit,
    onChannelClick: (SavedChannel) -> Unit,
    modifier: Modifier = Modifier,
    userDataRepository: UserDataRepository? = null,
    playlistRepository: PlaylistRepository? = null
) {
    val context = LocalContext.current
    val userRepo = userDataRepository ?: remember(context) {
        UserDataRepository(context.applicationContext)
    }
    val playlistsRepo = playlistRepository ?: remember(context) {
        PlaylistRepository(context.applicationContext)
    }
    val coroutineScope = rememberCoroutineScope()

    val history by userRepo.history.collectAsState()
    val favorites by userRepo.favorites.collectAsState()
    val isUserLoaded by userRepo.isLoaded.collectAsState()
    val playlists by playlistsRepo.playlists.collectAsState()

    val playlistNames = remember(playlists) {
        playlists.associate { it.id to it.name }
    }
    val favoriteKeys = remember(favorites) {
        favorites.asSequence().map { it.playlistId to it.url }.toSet()
    }

    var showClearDialog by remember { mutableStateOf(false) }

    LaunchedEffect(userRepo) {
        if (!userRepo.isLoaded.value) {
            userRepo.load()
        }
    }

    LaunchedEffect(playlistsRepo) {
        if (!playlistsRepo.isLoaded.value) {
            playlistsRepo.load()
        }
    }

    HistoryScreenContent(
        history = history,
        isLoaded = isUserLoaded,
        playlistNames = playlistNames,
        favoriteKeys = favoriteKeys,
        showClearDialog = showClearDialog,
        onBackClick = onBackClick,
        onChannelClick = onChannelClick,
        onToggleFavorite = { entry ->
            coroutineScope.launch {
                val added = userRepo.toggleFavorite(
                    entry.playlistId,
                    Channel(
                        name = entry.name,
                        url = entry.url,
                        group = entry.group
                    )
                )
                Toast.makeText(
                    context,
                    context.getString(
                        if (added) R.string.favorite_added else R.string.favorite_removed
                    ),
                    Toast.LENGTH_SHORT
                ).show()
            }
        },
        onClearClick = { showClearDialog = true },
        onDismissClearDialog = { showClearDialog = false },
        onConfirmClear = {
            showClearDialog = false
            coroutineScope.launch {
                userRepo.clearHistory()
                Toast.makeText(
                    context,
                    context.getString(R.string.history_cleared),
                    Toast.LENGTH_SHORT
                ).show()
            }
        },
        modifier = modifier
    )
}

@Composable
fun HistoryScreenContent(
    history: List<SavedChannel>,
    isLoaded: Boolean,
    playlistNames: Map<String, String>,
    favoriteKeys: Set<Pair<String, String>>,
    showClearDialog: Boolean,
    onBackClick: () -> Unit,
    onChannelClick: (SavedChannel) -> Unit,
    onToggleFavorite: (SavedChannel) -> Unit,
    onClearClick: () -> Unit,
    onDismissClearDialog: () -> Unit,
    onConfirmClear: () -> Unit,
    modifier: Modifier = Modifier
) {
    val backFocus = remember { FocusRequester() }
    val clearFocus = remember { FocusRequester() }
    val firstRowFocus = remember { FocusRequester() }
    var requestedInitialFocus by remember { mutableStateOf(false) }

    LaunchedEffect(isLoaded) {
        if (isLoaded && !requestedInitialFocus) {
            requestedInitialFocus = true
            if (history.isNotEmpty()) {
                runCatching { firstRowFocus.requestFocus() }
            } else {
                runCatching { backFocus.requestFocus() }
            }
        }
    }

    LaunchedEffect(history.isEmpty(), showClearDialog) {
        if (isLoaded && history.isEmpty() && !showClearDialog) {
            runCatching { backFocus.requestFocus() }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        NovaBackground,
                        NovaBackgroundElevated,
                        NovaBackground
                    )
                )
            )
            .safeDrawingPadding()
            .padding(horizontal = 40.dp, vertical = 24.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Header row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                NovaPillButton(
                    icon = Icons.AutoMirrored.Outlined.ArrowBack,
                    text = stringResource(R.string.settings_back),
                    onClick = onBackClick,
                    modifier = Modifier
                        .focusRequester(backFocus)
                        .focusProperties {
                            up = backFocus
                            if (history.isNotEmpty()) {
                                down = firstRowFocus
                            }
                        }
                )

                Spacer(modifier = Modifier.width(20.dp))

                Text(
                    text = stringResource(R.string.history_title),
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.Bold
                    ),
                    color = NovaTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                if (history.isNotEmpty()) {
                    NovaPillButton(
                        icon = Icons.Outlined.DeleteOutline,
                        text = stringResource(R.string.history_clear),
                        onClick = onClearClick,
                        modifier = Modifier
                            .focusRequester(clearFocus)
                            .focusProperties {
                                up = clearFocus
                                down = firstRowFocus
                            }
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            if (history.isEmpty()) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.History,
                            contentDescription = null,
                            tint = NeonCyanAccent,
                            modifier = Modifier.size(56.dp)
                        )
                        Text(
                            text = stringResource(R.string.history_empty),
                            style = MaterialTheme.typography.titleLarge,
                            color = NovaTextSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                // کلید پایدار و یکتا برای جلوگیری از پرش فوکوس و خطای کلید تکراری
                val historyRowKeys = remember(history) {
                    val seen = HashMap<String, Int>(history.size)
                    history.map { item ->
                        val base = "${item.playlistId}|${item.url}|${item.name}"
                        val occ = seen.getOrDefault(base, 0)
                        seen[base] = occ + 1
                        if (occ == 0) base else "$base#$occ"
                    }
                }
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(vertical = 6.dp)
                ) {
                    itemsIndexed(
                        items = history,
                        key = { index, _ -> historyRowKeys[index] }
                    ) { index, item ->
                        val isFav = (item.playlistId to item.url) in favoriteKeys
                        val playlistName = playlistNames[item.playlistId].orEmpty()
                        val subtitle = listOf(item.group, playlistName)
                            .filter { it.isNotBlank() }
                            .joinToString(" • ")

                        val rowModifier = if (index == 0) {
                            Modifier
                                .focusRequester(firstRowFocus)
                                .focusProperties { up = backFocus }
                        } else {
                            Modifier
                        }
                        val starModifier = if (index == 0) {
                            Modifier.focusProperties { up = clearFocus }
                        } else {
                            Modifier
                        }

                        HistoryRowItem(
                            name = item.name,
                            subtitle = subtitle,
                            isFavorite = isFav,
                            onClick = { onChannelClick(item) },
                            onToggleFavorite = { onToggleFavorite(item) },
                            rowModifier = rowModifier,
                            starModifier = starModifier
                        )
                    }
                }
            }
        }
    }

    if (showClearDialog) {
        ClearHistoryDialog(
            onConfirm = onConfirmClear,
            onDismiss = onDismissClearDialog
        )
    }
}

@Composable
private fun HistoryRowItem(
    name: String,
    subtitle: String,
    isFavorite: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    rowModifier: Modifier = Modifier,
    starModifier: Modifier = Modifier
) {
    val rowInteractionSource = remember { MutableInteractionSource() }
    val isRowFocused by rowInteractionSource.collectIsFocusedAsState()
    val rowShape = RoundedCornerShape(14.dp)

    val rowScale by animateFloatAsState(
        targetValue = if (isRowFocused) 1.015f else 1f,
        label = "history_row_scale"
    )
    val rowBorderColor by animateColorAsState(
        targetValue = if (isRowFocused) NeonCyanAccent else NovaTextSecondary.copy(alpha = 0.22f),
        label = "history_row_border"
    )
    val rowContainerColor by animateColorAsState(
        targetValue = if (isRowFocused) {
            NeonCyanAccent.copy(alpha = 0.14f)
        } else {
            NovaBackgroundElevated.copy(alpha = 0.60f)
        },
        label = "history_row_bg"
    )

    val starInteractionSource = remember { MutableInteractionSource() }
    val isStarFocused by starInteractionSource.collectIsFocusedAsState()
    val starShape = RoundedCornerShape(14.dp)

    val starScale by animateFloatAsState(
        targetValue = if (isStarFocused) 1.08f else 1f,
        label = "history_star_scale"
    )
    val starBorderColor by animateColorAsState(
        targetValue = when {
            isStarFocused -> NeonCyanAccent
            isFavorite -> NeonCyanAccent.copy(alpha = 0.45f)
            else -> NovaTextSecondary.copy(alpha = 0.22f)
        },
        label = "history_star_border"
    )
    val starContainerColor by animateColorAsState(
        targetValue = if (isStarFocused) {
            NeonCyanAccent.copy(alpha = 0.18f)
        } else {
            NovaBackgroundElevated.copy(alpha = 0.60f)
        },
        label = "history_star_bg"
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = rowModifier
                .weight(1f)
                .scale(rowScale)
                .shadow(
                    elevation = if (isRowFocused) 12.dp else 0.dp,
                    shape = rowShape,
                    ambientColor = NeonCyanAccent,
                    spotColor = NeonCyanAccent
                )
                .clip(rowShape)
                .background(color = rowContainerColor, shape = rowShape)
                .border(
                    width = if (isRowFocused) 2.dp else 1.dp,
                    color = rowBorderColor,
                    shape = rowShape
                )
                .clickable(
                    interactionSource = rowInteractionSource,
                    indication = null,
                    role = Role.Button,
                    onClick = onClick
                )
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = if (isRowFocused) FontWeight.Bold else FontWeight.SemiBold
                    ),
                    color = NovaTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (subtitle.isNotEmpty()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isRowFocused) {
                            NeonCyanAccent.copy(alpha = 0.9f)
                        } else {
                            NovaTextSecondary
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Icon(
                imageVector = Icons.Outlined.PlayArrow,
                contentDescription = null,
                tint = if (isRowFocused) NeonCyanAccent else NovaTextSecondary,
                modifier = Modifier.size(26.dp)
            )
        }

        Box(
            modifier = starModifier
                .size(54.dp)
                .scale(starScale)
                .shadow(
                    elevation = if (isStarFocused) 12.dp else 0.dp,
                    shape = starShape,
                    ambientColor = NeonCyanAccent,
                    spotColor = NeonCyanAccent
                )
                .clip(starShape)
                .background(color = starContainerColor, shape = starShape)
                .border(
                    width = if (isStarFocused) 2.dp else 1.dp,
                    color = starBorderColor,
                    shape = starShape
                )
                .clickable(
                    interactionSource = starInteractionSource,
                    indication = null,
                    role = Role.Button,
                    onClick = onToggleFavorite
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                contentDescription = stringResource(
                    if (isFavorite) R.string.favorite_remove else R.string.favorite_add
                ),
                tint = if (isFavorite || isStarFocused) NeonCyanAccent else NovaTextSecondary,
                modifier = Modifier.size(26.dp)
            )
        }
    }
}

@Composable
private fun ClearHistoryDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val cancelFocus = remember { FocusRequester() }
    val confirmFocus = remember { FocusRequester() }
    val dialogShape = RoundedCornerShape(20.dp)

    LaunchedEffect(Unit) {
        runCatching { cancelFocus.requestFocus() }
    }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .clip(dialogShape)
                .background(NovaBackgroundElevated)
                .border(
                    width = 1.5.dp,
                    color = NeonCyanAccent.copy(alpha = 0.6f),
                    shape = dialogShape
                )
                .padding(horizontal = 28.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = stringResource(R.string.history_clear_title),
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.Bold
                ),
                color = NovaTextPrimary
            )

            Text(
                text = stringResource(R.string.history_clear_message),
                style = MaterialTheme.typography.bodyLarge,
                color = NovaTextSecondary
            )

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically
            ) {
                NovaPillButton(
                    icon = Icons.Outlined.Close,
                    text = stringResource(R.string.action_cancel),
                    onClick = onDismiss,
                    modifier = Modifier
                        .focusRequester(cancelFocus)
                        .focusProperties {
                            up = cancelFocus
                            down = cancelFocus
                        }
                )

                NovaPillButton(
                    icon = Icons.Outlined.DeleteOutline,
                    text = stringResource(R.string.action_delete),
                    onClick = onConfirm,
                    modifier = Modifier
                        .focusRequester(confirmFocus)
                        .focusProperties {
                            up = confirmFocus
                            down = confirmFocus
                        }
                )
            }
        }
    }
}

@Preview(
    name = "History English",
    widthDp = 960,
    heightDp = 540,
    locale = "en",
    showBackground = true
)
@Composable
private fun HistoryScreenEnPreview() {
    val sampleHistory = listOf(
        SavedChannel(
            playlistId = "p1",
            name = "BeIN Sports 1 HD",
            url = "http://example.com/1",
            group = "Sports",
            savedAt = 2000L
        ),
        SavedChannel(
            playlistId = "p2",
            name = "BBC World News",
            url = "http://example.com/2",
            group = "News",
            savedAt = 1000L
        )
    )
    NovaIptvTheme {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            HistoryScreenContent(
                history = sampleHistory,
                isLoaded = true,
                playlistNames = mapOf("p1" to "Main IPTV", "p2" to "Backup"),
                favoriteKeys = setOf("p1" to "http://example.com/1"),
                showClearDialog = false,
                onBackClick = {},
                onChannelClick = {},
                onToggleFavorite = {},
                onClearClick = {},
                onDismissClearDialog = {},
                onConfirmClear = {}
            )
        }
    }
}

@Preview(
    name = "History Persian",
    widthDp = 960,
    heightDp = 540,
    locale = "fa",
    showBackground = true
)
@Composable
private fun HistoryScreenFaPreview() {
    val sampleHistory = listOf(
        SavedChannel(
            playlistId = "p1",
            name = "ورزش ۳ اچ‌دی",
            url = "http://example.com/1",
            group = "ورزشی",
            savedAt = 2000L
        ),
        SavedChannel(
            playlistId = "p1",
            name = "شبکه نسیم",
            url = "http://example.com/2",
            group = "سرگرمی",
            savedAt = 1000L
        )
    )
    NovaIptvTheme {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            HistoryScreenContent(
                history = sampleHistory,
                isLoaded = true,
                playlistNames = mapOf("p1" to "لیست اصلی"),
                favoriteKeys = setOf("p1" to "http://example.com/1"),
                showClearDialog = false,
                onBackClick = {},
                onChannelClick = {},
                onToggleFavorite = {},
                onClearClick = {},
                onDismissClearDialog = {},
                onConfirmClear = {}
            )
        }
    }
}
