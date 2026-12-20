package com.novaiptv.app.ui.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.novaiptv.app.R
import com.novaiptv.app.localization.LanguageManager
import com.novaiptv.app.player.PlayerBackend
import com.novaiptv.app.ui.components.NovaPillButton
import com.novaiptv.app.ui.theme.NovaBackground
import com.novaiptv.app.ui.theme.NovaBackgroundElevated
import com.novaiptv.app.ui.theme.NovaIptvTheme
import com.novaiptv.app.ui.theme.NovaTextPrimary
import com.novaiptv.app.ui.theme.NovaTextSecondary

@Composable
fun SettingsScreen(
    currentLanguage: String,
    onSelectLanguage: (String) -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier,
    currentBackend: PlayerBackend = PlayerBackend.EXO,
    onSelectBackend: (PlayerBackend) -> Unit = {}
) {
    var showLanguageDialog by remember { mutableStateOf(false) }
    var showEngineDialog by remember { mutableStateOf(false) }
    val languageRowFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        runCatching { languageRowFocus.requestFocus() }
    }

    val normalizedLanguage = LanguageManager.normalizeLanguage(currentLanguage)
    val currentLanguageDisplay = languageDisplayName(normalizedLanguage)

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
            .padding(horizontal = 48.dp, vertical = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize(),
            verticalArrangement = Arrangement.Top
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Start
            ) {
                NovaPillButton(
                    icon = Icons.AutoMirrored.Outlined.ArrowBack,
                    text = stringResource(R.string.settings_back),
                    onClick = onBackClick
                )
                Spacer(modifier = Modifier.width(24.dp))
                Text(
                    text = stringResource(R.string.settings_title),
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.Bold
                    ),
                    color = NovaTextPrimary,
                    textAlign = TextAlign.Start
                )
            }

            Spacer(modifier = Modifier.height(40.dp))

            SettingsValueRow(
                icon = Icons.Outlined.Language,
                label = stringResource(R.string.settings_language_label),
                currentValue = currentLanguageDisplay,
                onClick = { showLanguageDialog = true },
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxWidth()
                    .focusRequester(languageRowFocus)
            )

            Spacer(modifier = Modifier.height(16.dp))

            SettingsValueRow(
                icon = Icons.Outlined.PlayArrow,
                label = stringResource(R.string.settings_player_engine),
                currentValue = currentBackend.label,
                onClick = { showEngineDialog = true },
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxWidth()
            )
        }

        if (showLanguageDialog) {
            LanguageSelectionDialog(
                currentLanguage = normalizedLanguage,
                onSelectLanguage = { selectedCode ->
                    showLanguageDialog = false
                    onSelectLanguage(selectedCode)
                },
                onDismiss = { showLanguageDialog = false }
            )
        }

        if (showEngineDialog) {
            EngineSelectionDialog(
                currentBackend = currentBackend,
                onSelect = { selected ->
                    showEngineDialog = false
                    onSelectBackend(selected)
                },
                onDismiss = { showEngineDialog = false }
            )
        }
    }
}

@Composable
private fun SettingsValueRow(
    icon: ImageVector,
    label: String,
    currentValue: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isFocused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(16.dp)
    val scale by animateFloatAsState(
        targetValue = if (isFocused) 1.02f else 1f,
        label = "settings_row_scale"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isFocused) {
            MaterialTheme.colorScheme.primary
        } else {
            NovaTextSecondary.copy(alpha = 0.28f)
        },
        label = "settings_row_border"
    )
    val containerColor by animateColorAsState(
        targetValue = if (isFocused) {
            NovaBackgroundElevated
        } else {
            NovaBackgroundElevated.copy(alpha = 0.65f)
        },
        label = "settings_row_container"
    )

    Row(
        modifier = modifier
            .scale(scale)
            .shadow(
                elevation = if (isFocused) 18.dp else 0.dp,
                shape = shape,
                ambientColor = MaterialTheme.colorScheme.primary,
                spotColor = MaterialTheme.colorScheme.primary
            )
            .clip(shape)
            .background(color = containerColor, shape = shape)
            .border(
                width = if (isFocused) 2.dp else 1.dp,
                color = borderColor,
                shape = shape
            )
            .onFocusChanged { isFocused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 20.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (isFocused) MaterialTheme.colorScheme.primary else NovaTextPrimary,
            modifier = Modifier.size(28.dp)
        )
        Spacer(modifier = Modifier.width(16.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
            color = NovaTextPrimary,
            textAlign = TextAlign.Start,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(16.dp))
        Text(
            text = currentValue,
            style = MaterialTheme.typography.titleMedium,
            color = if (isFocused) MaterialTheme.colorScheme.primary else NovaTextSecondary,
            textAlign = TextAlign.Start
        )
        Spacer(modifier = Modifier.width(8.dp))
        Icon(
            imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            contentDescription = null,
            tint = if (isFocused) MaterialTheme.colorScheme.primary else NovaTextSecondary,
            modifier = Modifier.size(24.dp)
        )
    }
}

@Composable
private fun LanguageSelectionDialog(
    currentLanguage: String,
    onSelectLanguage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val persianFocus = remember { FocusRequester() }
    val englishFocus = remember { FocusRequester() }

    LaunchedEffect(currentLanguage) {
        val target = if (currentLanguage == LanguageManager.LANGUAGE_PERSIAN) {
            persianFocus
        } else {
            englishFocus
        }
        runCatching { target.requestFocus() }
    }

    Dialog(onDismissRequest = onDismiss) {
        val dialogShape = RoundedCornerShape(20.dp)
        Surface(
            modifier = Modifier
                .widthIn(min = 320.dp, max = 460.dp)
                .fillMaxWidth()
                .border(
                    width = 1.dp,
                    color = NovaTextSecondary.copy(alpha = 0.35f),
                    shape = dialogShape
                ),
            shape = dialogShape,
            color = NovaBackgroundElevated
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = stringResource(R.string.settings_language_dialog_title),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = NovaTextPrimary,
                    textAlign = TextAlign.Start,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(4.dp))

                LanguageOptionRow(
                    title = stringResource(R.string.language_name_persian),
                    isSelected = currentLanguage == LanguageManager.LANGUAGE_PERSIAN,
                    onClick = { onSelectLanguage(LanguageManager.LANGUAGE_PERSIAN) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(persianFocus)
                )

                LanguageOptionRow(
                    title = stringResource(R.string.language_name_english),
                    isSelected = currentLanguage == LanguageManager.LANGUAGE_ENGLISH,
                    onClick = { onSelectLanguage(LanguageManager.LANGUAGE_ENGLISH) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(englishFocus)
                )
            }
        }
    }
}

@Composable
private fun EngineSelectionDialog(
    currentBackend: PlayerBackend,
    onSelect: (PlayerBackend) -> Unit,
    onDismiss: () -> Unit
) {
    val options = remember { PlayerBackend.values().toList() }
    val requesters = remember { options.map { FocusRequester() } }

    LaunchedEffect(currentBackend) {
        runCatching { requesters[options.indexOf(currentBackend)].requestFocus() }
    }

    Dialog(onDismissRequest = onDismiss) {
        val dialogShape = RoundedCornerShape(20.dp)
        Surface(
            modifier = Modifier
                .widthIn(min = 320.dp, max = 460.dp)
                .fillMaxWidth()
                .border(
                    width = 1.dp,
                    color = NovaTextSecondary.copy(alpha = 0.35f),
                    shape = dialogShape
                ),
            shape = dialogShape,
            color = NovaBackgroundElevated
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = stringResource(R.string.settings_player_engine_dialog_title),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = NovaTextPrimary,
                    textAlign = TextAlign.Start,
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(4.dp))

                options.forEachIndexed { index, option ->
                    LanguageOptionRow(
                        title = option.label,
                        isSelected = option == currentBackend,
                        onClick = { onSelect(option) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(requesters[index])
                    )
                }
            }
        }
    }
}

@Composable
private fun LanguageOptionRow(
    title: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isFocused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(14.dp)
    val scale by animateFloatAsState(
        targetValue = if (isFocused) 1.02f else 1f,
        label = "language_option_scale"
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            isFocused -> MaterialTheme.colorScheme.primary
            isSelected -> MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
            else -> NovaTextSecondary.copy(alpha = 0.25f)
        },
        label = "language_option_border"
    )
    val containerColor by animateColorAsState(
        targetValue = when {
            isFocused -> MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
            isSelected -> NovaBackground.copy(alpha = 0.75f)
            else -> NovaBackground.copy(alpha = 0.45f)
        },
        label = "language_option_container"
    )

    Row(
        modifier = modifier
            .scale(scale)
            .shadow(
                elevation = if (isFocused) 14.dp else 0.dp,
                shape = shape,
                ambientColor = MaterialTheme.colorScheme.primary,
                spotColor = MaterialTheme.colorScheme.primary
            )
            .clip(shape)
            .background(color = containerColor, shape = shape)
            .border(
                width = if (isFocused) 2.dp else 1.dp,
                color = borderColor,
                shape = shape
            )
            .onFocusChanged { isFocused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
            ),
            color = NovaTextPrimary,
            textAlign = TextAlign.Start,
            modifier = Modifier.weight(1f)
        )
        if (isSelected) {
            Spacer(modifier = Modifier.width(12.dp))
            Icon(
                imageVector = Icons.Outlined.Check,
                contentDescription = stringResource(R.string.language_selected),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

@Composable
private fun languageDisplayName(languageCode: String): String {
    return when (LanguageManager.normalizeLanguage(languageCode)) {
        LanguageManager.LANGUAGE_PERSIAN -> stringResource(R.string.language_name_persian)
        else -> stringResource(R.string.language_name_english)
    }
}

@Preview(
    name = "Settings - English (LTR)",
    locale = "en",
    widthDp = 960,
    heightDp = 540,
    showBackground = true
)
@Composable
private fun SettingsScreenEnglishPreview() {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        NovaIptvTheme {
            SettingsScreen(
                currentLanguage = LanguageManager.LANGUAGE_ENGLISH,
                onSelectLanguage = {},
                onBackClick = {}
            )
        }
    }
}

@Preview(
    name = "Settings - Persian (RTL)",
    locale = "fa",
    widthDp = 960,
    heightDp = 540,
    showBackground = true
)
@Composable
private fun SettingsScreenPersianPreview() {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        NovaIptvTheme {
            SettingsScreen(
                currentLanguage = LanguageManager.LANGUAGE_PERSIAN,
                onSelectLanguage = {},
                onBackClick = {}
            )
        }
    }
}
