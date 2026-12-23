package com.example.iptv.ui.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import com.example.iptv.R
import com.example.iptv.player.PlayerEngineType
import com.example.iptv.ui.theme.TvPalette

@Composable
fun SettingsScreen(
    brightness: Float,
    onBrightnessChange: (Float) -> Unit,
    autoQuality: Boolean,
    onAutoQualityChange: (Boolean) -> Unit,
    engine: PlayerEngineType,
    onEngineChange: (PlayerEngineType) -> Unit,
    miniMenuEnabled: Boolean,
    onMiniMenuEnabledChange: (Boolean) -> Unit,
    miniMenuMultiSelect: Boolean,
    onMiniMenuMultiSelectChange: (Boolean) -> Unit,
    miniMenuActions: Set<String>,
    onMiniMenuActionChange: (String, Boolean) -> Unit,
    onBack: () -> Unit
) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(28.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                stringResource(R.string.settings_title),
                style = MaterialTheme.typography.headlineLarge,
                color = TvPalette.TextPrimary
            )

            TextButton(onClick = onBack) {
                Text("← " + stringResource(R.string.common_back))
            }
        }

        SettingsSection(
            stringResource(R.string.settings_brightness),
            stringResource(R.string.settings_brightness_desc)
        ) {
            Text(
                if (brightness < 0f)
                    stringResource(R.string.settings_system_brightness)
                else "${(brightness * 100).toInt()}%",
                color = TvPalette.FocusAccent
            )

            Slider(
                value = if (brightness < 0f) 1f
                else brightness.coerceIn(0.1f, 1f),
                onValueChange = onBrightnessChange,
                valueRange = 0.1f..1f
            )

            OutlinedButton(
                onClick = { onBrightnessChange(-1f) }
            ) {
                Text(stringResource(R.string.settings_system_brightness))
            }
        }

        SettingsSection(
            stringResource(R.string.settings_quality),
            stringResource(R.string.settings_quality_desc)
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    stringResource(R.string.settings_auto_quality),
                    color = TvPalette.TextPrimary
                )

                Switch(
                    checked = autoQuality,
                    onCheckedChange = onAutoQualityChange
                )
            }

            Text(
                stringResource(R.string.settings_quality_hint),
                color = TvPalette.TextSecondary
            )
        }

        SettingsSection(
            stringResource(R.string.settings_engine),
            stringResource(R.string.settings_engine_desc)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                FilterChip(
                    selected = engine == PlayerEngineType.EXO_PLAYER,
                    onClick = {
                        onEngineChange(PlayerEngineType.EXO_PLAYER)
                    },
                    label = { Text("ExoPlayer") }
                )

                FilterChip(
                    selected = engine == PlayerEngineType.VLC_FALLBACK,
                    onClick = {
                        onEngineChange(PlayerEngineType.VLC_FALLBACK)
                    },
                    label = { Text("VLC") }
                )

                FilterChip(
                    selected = engine == PlayerEngineType.MPV,
                    onClick = {
                        onEngineChange(PlayerEngineType.MPV)
                    },
                    label = { Text("MPV") }
                )
            }
        }

        SettingsSection(
            "مینی‌منو (Mini Menu)",
            "عملیات دلخواه را برای نگه‌داشتن دکمه OK در فهرست کانال‌ها انتخاب کنید."
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("فعال‌سازی مینی‌منو", color = TvPalette.TextPrimary)

                Switch(
                    checked = miniMenuEnabled,
                    onCheckedChange = onMiniMenuEnabledChange
                )
            }

            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    "انتخاب چند عملیات هم‌زمان",
                    color = TvPalette.TextPrimary
                )

                Switch(
                    checked = miniMenuMultiSelect,
                    onCheckedChange = onMiniMenuMultiSelectChange,
                    enabled = miniMenuEnabled
                )
            }

            val actions = listOf(
                "favorite" to "افزودن / حذف علاقه‌مندی",
                "move" to "انتقال به دسته دیگر",
                "category" to "ایجاد دسته جدید",
                "reorder" to "جابجایی کانال",
                "quality" to "انتخاب کیفیت تصویر",
                "engine" to "انتخاب موتور پخش",
                "info" to "اطلاعات کانال"
            )

            actions.forEach { (key, label) ->
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(label, color = TvPalette.TextPrimary)

                    Checkbox(
                        checked = key in miniMenuActions,
                        onCheckedChange = {
                            onMiniMenuActionChange(key, it)
                        },
                        enabled = miniMenuEnabled
                    )
                }
            }

            Text(
                "برای جابه‌جایی: بالا/پایین یک خانه، چپ ابتدای فهرست و راست انتهای فهرست.",
                color = TvPalette.TextSecondary,
                style = MaterialTheme.typography.bodySmall
            )
        }

        SettingsSection(
            stringResource(R.string.settings_channel_management),
            stringResource(R.string.settings_channel_management_desc)
        ) { }

        SettingsSection(
            stringResource(R.string.settings_favorites_epg),
            stringResource(R.string.settings_favorites_epg_desc)
        ) { }

        SettingsSection(
            stringResource(R.string.settings_remote),
            stringResource(R.string.settings_remote_desc)
        ) { }
    }
}

@Composable
private fun SettingsSection(
    title: String,
    description: String,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        color = TvPalette.Surface,
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                color = TvPalette.TextPrimary
            )

            Text(
                description,
                color = TvPalette.TextSecondary,
                style = MaterialTheme.typography.bodyMedium
            )

            content()
        }
    }
}
