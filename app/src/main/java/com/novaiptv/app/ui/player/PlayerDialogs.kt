package com.novaiptv.app.ui.player

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.media3.common.C
import com.novaiptv.app.R
import com.novaiptv.app.data.epg.EpgFormat
import com.novaiptv.app.data.epg.EpgProgram
import com.novaiptv.app.data.epg.NowNext
import com.novaiptv.app.localization.LocaleFormatter
import com.novaiptv.app.player.MultiQualityMode
import com.novaiptv.app.player.PlaySource
import com.novaiptv.app.player.PlayerBackend
import com.novaiptv.app.player.QualityMode
import com.novaiptv.app.ui.components.ChoiceOption
import com.novaiptv.app.ui.components.NovaChoiceDialog
import com.novaiptv.app.ui.components.engineLabel

internal enum class PlayerDialog {
    EPG,
    AUDIO,
    SUBTITLES,
    QUALITY,
    ENGINE
}

@Composable
internal fun PlayerActiveDialog(
    activeDialog: PlayerDialog?,
    context: Context,
    isPersian: Boolean,
    channel: PlayerChannel?,
    sources: List<PlaySource>,
    sourceIndex: Int,
    backend: PlayerBackend,
    resolutionLabel: String,
    qualityMode: QualityMode,
    multiMode: MultiQualityMode,
    currentNowNext: NowNext?,
    currentUpcomingPrograms: List<EpgProgram>,
    selectedEpgProgram: EpgProgram?,
    brightness: BrightnessState,
    onSelectEpgProgram: (EpgProgram?) -> Unit,
    onSelectAutoQuality: () -> Unit,
    onSelectSource: (Int) -> Unit,
    onSelectBackend: (PlayerBackend) -> Unit,
    onDismiss: () -> Unit
) {
    when (activeDialog) {
        PlayerDialog.EPG -> {
            if (selectedEpgProgram != null) {
                AlertDialog(
                    onDismissRequest = { onSelectEpgProgram(null) },
                    title = { Text(selectedEpgProgram.title) },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(EpgFormat.range(context, selectedEpgProgram))
                            Text(
                                selectedEpgProgram.desc.ifBlank {
                                    stringResource(R.string.epg_no_description)
                                }
                            )
                        }
                    },
                    confirmButton = {
                        TextButton(onClick = { onSelectEpgProgram(null) }) {
                            Text(stringResource(R.string.settings_back))
                        }
                    }
                )
            } else {
                val nowLabel = stringResource(R.string.guide_now)
                val nextLabel = stringResource(R.string.guide_next)
                val options = buildList {
                    if (currentNowNext?.now != null) {
                        add(
                            ChoiceOption(
                                "$nowLabel: ${currentNowNext.now.title} (${EpgFormat.range(context, currentNowNext.now)})"
                            ) { onSelectEpgProgram(currentNowNext.now) }
                        )
                    }
                    if (currentNowNext?.next != null) {
                        add(
                            ChoiceOption(
                                "$nextLabel: ${currentNowNext.next.title} (${EpgFormat.range(context, currentNowNext.next)})"
                            ) { onSelectEpgProgram(currentNowNext.next) }
                        )
                    }
                    // برنامه‌های آیندهٔ بیشتر (به جز مواردی که بالا نمایش داده شدند)
                    val shownKeys = setOfNotNull(
                        currentNowNext?.now?.let { "${it.start}|${it.title}" },
                        currentNowNext?.next?.let { "${it.start}|${it.title}" }
                    )
                    val rest = currentUpcomingPrograms.filter { "${it.start}|${it.title}" !in shownKeys }
                    if (rest.isNotEmpty()) {
                        rest.forEach { program ->
                            add(
                                ChoiceOption(
                                    "${program.title} (${EpgFormat.range(context, program)})"
                                ) { onSelectEpgProgram(program) }
                            )
                        }
                    }
                    if (isEmpty()) {
                        add(ChoiceOption(context.getString(R.string.guide_no_program)) {})
                    }
                }
                NovaChoiceDialog(
                    title = channel?.title ?: stringResource(R.string.epg_dialog_title),
                    options = options,
                    onDismiss = {
                        onSelectEpgProgram(null)
                        onDismiss()
                    }
                )
            }
        }

        PlayerDialog.AUDIO -> {
            val options = buildTrackOptions(context, backend, C.TRACK_TYPE_AUDIO, isPersian)
            NovaChoiceDialog(
                title = if (isPersian) "مسیر صدا" else "Audio Track",
                options = options,
                onDismiss = onDismiss
            )
        }

        PlayerDialog.SUBTITLES -> {
            val options = buildTrackOptions(context, backend, C.TRACK_TYPE_TEXT, isPersian)
            NovaChoiceDialog(
                title = if (isPersian) "زیرنویس" else "Subtitles",
                options = options,
                onDismiss = onDismiss
            )
        }

        PlayerDialog.QUALITY -> {
            val options = if (sources.size > 1) {
                val isAuto = qualityMode == QualityMode.AUTO
                val autoRow = ChoiceOption(
                    (if (isAuto) "✓ " else "") + (if (isPersian) "خودکار" else "Auto")
                ) { onSelectAutoQuality() }
                val rows = sources.mapIndexed { idx, src ->
                    val prefix = when {
                        idx == sourceIndex && !isAuto -> "✓ "
                        idx == sourceIndex -> "● "
                        else -> ""
                    }
                    val defaultLabel = if (isPersian) {
                        "منبع ${LocaleFormatter.formatNumber(context, idx + 1)}"
                    } else {
                        "Source ${idx + 1}"
                    }
                    val name = src.label.ifBlank { defaultLabel }
                    ChoiceOption("$prefix$name") { onSelectSource(idx) }
                }
                if (multiMode == MultiQualityMode.AUTO) listOf(autoRow) + rows else rows
            } else {
                val shown = if (resolutionLabel.isNotEmpty()) {
                    "$resolutionLabel (${backend.label})"
                } else {
                    backend.label
                }
                listOf(ChoiceOption("✓ $shown") {})
            }
            NovaChoiceDialog(
                title = if (isPersian) "کیفیت پخش" else "Quality",
                options = options,
                onDismiss = onDismiss
            )
        }

        PlayerDialog.ENGINE -> {
            val engines = PlayerBackend.values().map { option ->
                val prefix = if (option == backend) "✓ " else ""
                ChoiceOption("$prefix${engineLabel(option)}") {
                    onSelectBackend(option)
                }
            }
            val levels = listOf(100, 75, 50, 30).map { percent ->
                ChoiceOption(context.getString(R.string.brightness_level, percent)) {
                    brightness.set(percent / 100f)
                }
            }
            NovaChoiceDialog(
                title = stringResource(R.string.settings_player_engine_dialog_title),
                options = engines + levels,
                onDismiss = onDismiss
            )
        }

        null -> Unit
    }
}
