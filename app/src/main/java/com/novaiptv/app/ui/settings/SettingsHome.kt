package com.novaiptv.app.ui.settings

import com.novaiptv.app.ui.theme.nova
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SettingsRemote
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novaiptv.app.ui.components.novaFocusSurface

// ───────────────────────── Colors ─────────────────────────
private val Cyan get() = nova(0xFF00D4F0)
private val BgTop get() = nova(0xFF050B14)
private val BgBottom get() = nova(0xFF0D1B2A)
private val CardNormal get() = nova(0xFF0E2236)
private val CardBorder get() = nova(0xFF1E3A55)
private val TextSecondary get() = nova(0xFFB0C4D8)
private val NewBadge get() = nova(0xFF22C55E)

// ───────────────────────── Data ─────────────────────────

/**
 * One tile on the settings screen.
 * To add / remove a tile later, just edit [settingsTiles] below.
 */
data class SettingsTile(
    val id: String,
    val titleFa: String,
    val titleEn: String,
    val icon: ImageVector,
    val isNew: Boolean = false,
    /** Whether the tile is still shown when "Simple mode" is on. */
    val inSimpleMode: Boolean = false,
)

val settingsTiles: List<SettingsTile> = listOf(
    SettingsTile("playback", "پخش و تصویر", "Playback & Video", Icons.Filled.PlayCircle, inSimpleMode = true),
    SettingsTile("appearance", "ظاهر برنامه", "Appearance", Icons.Filled.Palette, inSimpleMode = true),
    SettingsTile("language", "زبان و منطقه", "Language & Region", Icons.Filled.Language, inSimpleMode = true),
    SettingsTile("channels", "مدیریت کانال‌ها", "Channel Management", Icons.Filled.Tv),
    SettingsTile("channel_editor", "ویرایش کانال و دسته", "Edit Channels & Categories", Icons.Filled.Edit, isNew = true),
    SettingsTile("playlists", "مدیریت لیست‌ها", "Playlist Management", Icons.AutoMirrored.Filled.PlaylistAdd, inSimpleMode = true),
    SettingsTile("network", "اشتراک و شبکه", "Account & Network", Icons.Filled.Wifi, inSimpleMode = true),
    SettingsTile("performance", "عملکرد و سرعت", "Performance", Icons.Filled.Speed),
    SettingsTile("remote", "کنترل تلویزیون", "Remote & Control", Icons.Filled.SettingsRemote),
    SettingsTile("sports", "ورزش", "Sports", Icons.Filled.EmojiEvents, isNew = true),
    SettingsTile("epg", "راهنمای برنامه‌ها", "EPG & Guide", Icons.Filled.Schedule),
    SettingsTile("backup", "پشتیبان‌گیری", "Backup & Restore", Icons.Filled.Save, inSimpleMode = true),
    SettingsTile("privacy", "حریم خصوصی", "Privacy", Icons.Filled.VerifiedUser),
    SettingsTile("about", "درباره NovaIptv", "About", Icons.Filled.Info, inSimpleMode = true),
)

// ───────────────────────── Entry point ─────────────────────────

/**
 * Call this from MainActivity where Screen.SETTINGS is shown.
 * [onExit] is called when the user presses Back on the main settings grid.
 * [languageContent] shows the existing language screen when the "Language & Region" tile is opened.
 */
@Composable
fun SettingsHost(
    onExit: () -> Unit,
    languageContent: @Composable (onBack: () -> Unit) -> Unit,
    channelManagementContent: @Composable (onBack: () -> Unit) -> Unit,
    channelEditorContent: @Composable (onBack: () -> Unit) -> Unit = channelManagementContent,
    onOpenPlaylists: () -> Unit,
    onOpenGuide: () -> Unit,
    onOpenSports: () -> Unit,
    onClearHistory: () -> Unit,
) {
    var current by remember { mutableStateOf<SettingsTile?>(null) }
    val tile = current

    if (tile == null) {
        BackHandler(onBack = onExit)
        SettingsGridScreen(onTileClick = {
            when (it.id) {
                "playlists" -> onOpenPlaylists()
                "sports" -> { current = it }
                else -> { current = it }
            }
            Unit
        })
    } else if (tile.id == "language") {
        BackHandler { current = null }
        languageContent { current = null }
    } else if (tile.id == "channels") {
        BackHandler { current = null }
        channelManagementContent { current = null }
    } else if (tile.id == "channel_editor") {
        BackHandler { current = null }
        channelEditorContent { current = null }
    } else if (tile.id == "playback") {
        BackHandler { current = null }
        PlaybackSettingsScreen()
    } else if (tile.id == "remote") {
        BackHandler { current = null }
        RemoteControlSettingsScreen()
    } else if (tile.id == "network") {
        BackHandler { current = null }
        AccountInfoScreen()
    } else if (tile.id == "appearance") {
        BackHandler { current = null }
        AppearanceScreen()
    } else if (tile.id == "backup") {
        BackHandler { current = null }
        BackupScreen()
    } else if (tile.id == "privacy") {
        BackHandler { current = null }
        PrivacyScreen(onClearHistory)
    } else if (tile.id == "performance") {
        BackHandler { current = null }
        PerformanceScreen()
    } else if (tile.id == "sports") {
        BackHandler { current = null }
        SportsProvidersSettingsScreen(onBack = { current = null })
    } else if (tile.id == "epg") {
        BackHandler { current = null }
        EpgSettingsScreen(onOpenGuide = onOpenGuide)
    } else if (tile.id == "about") {
        BackHandler { current = null }
        AboutScreen()
    } else {
        BackHandler { current = null }
        SettingsPlaceholderScreen(tile = tile, onBack = { current = null })
    }
}

// ───────────────────────── Main grid ─────────────────────────

@Composable
fun SettingsGridScreen(onTileClick: (SettingsTile) -> Unit) {
    var simpleMode by remember { mutableStateOf(false) }
    val tiles = remember(simpleMode) {
        if (simpleMode) settingsTiles.filter { it.inSimpleMode } else settingsTiles
    }
    val firstTileFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        runCatching { firstTileFocus.requestFocus() }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(BgTop, BgBottom)))
            .padding(horizontal = 48.dp, vertical = 28.dp),
    ) {
        // Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = Icons.Filled.Settings,
                contentDescription = null,
                tint = Cyan,
                modifier = Modifier.size(44.dp),
            )
            Spacer(Modifier.width(14.dp))
            Column {
                Text("تنظیمات  Settings", color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.Bold)
                Text("Customize Your Experience", color = TextSecondary, fontSize = 16.sp)
            }
        }

        Spacer(Modifier.height(24.dp))

        // Tiles
        LazyVerticalGrid(
            columns = GridCells.Fixed(4),
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(10.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            itemsIndexed(tiles, key = { _, t -> t.id }) { index, tile ->
                SettingsTileCard(
                    tile = tile,
                    onClick = { onTileClick(tile) },
                    modifier = if (index == 0) Modifier.focusRequester(firstTileFocus) else Modifier,
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        // Bottom bar: tip + simple mode switch
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(CardNormal)
                .border(1.dp, CardBorder, RoundedCornerShape(14.dp))
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.Lightbulb, contentDescription = null, tint = Cyan, modifier = Modifier.size(28.dp))
            Spacer(Modifier.width(12.dp))
            Text(
                text = "پیشنهاد ما: برای بهترین تجربه، از تنظیمات پیشرفته استفاده کنید.",
                color = TextSecondary,
                fontSize = 15.sp,
                modifier = Modifier.weight(1f),
            )
            SimpleModeSwitch(checked = simpleMode, onCheckedChange = { simpleMode = it })
        }
    }
}

@Composable
private fun SimpleModeSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    val interactionSource = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .novaFocusSurface(
                interactionSource = interactionSource,
                shape = RoundedCornerShape(24.dp),
                unfocusedBorderColor = CardBorder,
                onClick = { onCheckedChange(!checked) },
            )
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("حالت ساده", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedTrackColor = Cyan,
                checkedThumbColor = Color.White,
            ),
        )
    }
}

// ───────────────────────── Tile ─────────────────────────

@Composable
private fun SettingsTileCard(
    tile: SettingsTile,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interactionSource = remember { MutableInteractionSource() }

    // Same focus look as the rest of the app (cyan border + glow + 1.08 scale), from NovaFocus.kt.
    Box(
        modifier = modifier
            .height(120.dp)
            .novaFocusSurface(
                interactionSource = interactionSource,
                shape = RoundedCornerShape(16.dp),
                unfocusedContainerColor = CardNormal,
                unfocusedBorderColor = CardBorder,
                onClick = onClick,
            )
            .padding(16.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = tile.icon,
                contentDescription = null,
                tint = Cyan,
                modifier = Modifier.size(44.dp),
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = tile.titleFa,
                    color = Color.White,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
                Text(
                    text = tile.titleEn,
                    color = TextSecondary,
                    fontSize = 14.sp,
                    maxLines = 1,
                )
            }
        }

        if (tile.isNew) {
            Text(
                text = "جدید",
                color = Color.Black,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .background(NewBadge, RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 2.dp),
            )
        }
    }
}

// ───────────────────────── Placeholder sub-page ─────────────────────────

/**
 * Temporary page for every tile whose real settings are not built yet.
 * Replace it per tile later, e.g. in SettingsHost: if (tile.id == "playback") PlaybackSettingsScreen(...)
 */
@Composable
fun SettingsPlaceholderScreen(tile: SettingsTile, onBack: () -> Unit) {
    val backFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        runCatching { backFocus.requestFocus() }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(BgTop, BgBottom)))
            .padding(48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(tile.icon, contentDescription = null, tint = Cyan, modifier = Modifier.size(72.dp))
        Spacer(Modifier.height(16.dp))
        Text(tile.titleFa, color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Text(tile.titleEn, color = TextSecondary, fontSize = 18.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(24.dp))
        Text("به‌زودی  •  Coming soon", color = TextSecondary, fontSize = 16.sp)
        Spacer(Modifier.height(32.dp))
        Button(
            onClick = onBack,
            modifier = Modifier.focusRequester(backFocus),
            colors = ButtonDefaults.buttonColors(containerColor = Cyan, contentColor = Color.Black),
        ) {
            Text("بازگشت  Back", fontWeight = FontWeight.Bold)
        }
    }
}
