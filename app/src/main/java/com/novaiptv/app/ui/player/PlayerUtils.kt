package com.novaiptv.app.ui.player

import android.app.Activity
import android.app.PictureInPictureParams
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import android.util.Rational
import android.view.SurfaceView
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.C
import androidx.media3.common.TrackSelectionOverride
import com.novaiptv.app.R
import com.novaiptv.app.localization.LocaleFormatter
import com.novaiptv.app.player.ExoEngine
import com.novaiptv.app.player.PlayError
import com.novaiptv.app.player.PlayerBackend
import com.novaiptv.app.player.QualityMode
import com.novaiptv.app.player.QualityPrefs
import com.novaiptv.app.ui.components.ChoiceOption
import java.util.Locale

/** Backoff delays for automatic playback retry after failure. */
internal val AUTO_RETRY_DELAYS_MS = longArrayOf(2000L, 4000L, 8000L, 15000L, 30000L)

internal fun buildTrackOptions(
    context: Context,
    backend: PlayerBackend,
    trackType: Int,
    isPersian: Boolean
): List<ChoiceOption> {
    if (backend != PlayerBackend.EXO) {
        return listOf(
            ChoiceOption(
                if (isPersian) "انتخاب مسیر در حالت ExoPlayer در دسترس است"
                else "Track selection is available with ExoPlayer"
            ) {}
        )
    }

    val player = ExoEngine.player(context)
    val groups = player.currentTracks.groups.filter { it.type == trackType }
    val options = ArrayList<ChoiceOption>()

    if (trackType == C.TRACK_TYPE_TEXT) {
        val disabled = player.trackSelectionParameters.disabledTrackTypes.contains(C.TRACK_TYPE_TEXT)
        val offLabel = if (isPersian) "خاموش" else "Off"
        options.add(
            ChoiceOption((if (disabled) "✓ " else "") + offLabel) {
                player.trackSelectionParameters = player.trackSelectionParameters
                    .buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                    .build()
            }
        )
    }

    groups.forEachIndexed { gIdx, group ->
        for (tIdx in 0 until group.length) {
            val format = group.getTrackFormat(tIdx)
            val lang = format.language?.takeIf { it.isNotBlank() && it != "und" }
            val label = format.label?.takeIf { it.isNotBlank() }
            val fallbackName = if (isPersian) {
                "مسیر ${LocaleFormatter.formatNumber(context, gIdx + 1)}"
            } else {
                "Track ${gIdx + 1}"
            }
            val title = listOfNotNull(label, lang?.uppercase(Locale.US))
                .joinToString(" • ")
                .ifBlank { fallbackName }
            val selected = group.isTrackSelected(tIdx)
            options.add(
                ChoiceOption((if (selected) "✓ " else "") + title) {
                    player.trackSelectionParameters = player.trackSelectionParameters
                        .buildUpon()
                        .setTrackTypeDisabled(trackType, false)
                        .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, tIdx))
                        .build()
                }
            )
        }
    }

    if (options.isEmpty()) {
        options.add(
            ChoiceOption(
                if (isPersian) "گزینه دیگری موجود نیست" else "No tracks available"
            ) {}
        )
    }
    return options
}

internal fun enterPipIfSupported(context: Context, aspect: Float): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return false
    val activity = context.findActivity() ?: return false
    return runCatching {
        val safeAspect = aspect.coerceIn(0.5f, 2.39f)
        val params = PictureInPictureParams.Builder()
            .setAspectRatio(Rational((safeAspect * 100).toInt(), 100))
            .build()
        activity.enterPictureInPictureMode(params)
        true
    }.getOrDefault(false)
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
internal fun ExoSurface(aspect: Float) {
    val context = LocalContext.current
    val surface = remember { SurfaceView(context).apply { keepScreenOn = true } }
    DisposableEffect(surface) {
        ExoEngine.setSurface(context, surface)
        onDispose { ExoEngine.clearSurface(surface) }
    }
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        AndroidView(
            factory = { surface },
            modifier = Modifier.aspectRatio(if (aspect > 0f) aspect else 16f / 9f)
        )
    }
}

@Composable
internal fun errorMessage(error: PlayError): String {
    return when (error) {
        is PlayError.Http -> stringResource(R.string.error_http_code, error.code)
        is PlayError.NoNetwork -> stringResource(R.string.error_no_internet_dns)
        is PlayError.Timeout -> stringResource(R.string.error_timeout)
        is PlayError.Unplayable -> stringResource(R.string.player_error_unplayable)
    }
}

internal fun resolutionLabelFor(height: Int): String = when {
    height >= 2100 -> "4K UHD"
    height >= 1000 -> "1080p"
    height >= 700 -> "720p"
    else -> "${height}p"
}

internal fun qualityKey(ch: PlayerChannel?): String = "${ch?.group.orEmpty()}|${ch?.title.orEmpty()}"

/** حالت دستی: با کیفیتی شروع می‌شود که کاربر آخرین بار برای این کانال انتخاب کرده؛ وگرنه بهترین. */
internal fun initialSourceIndex(context: Context, ch: PlayerChannel?, mode: QualityMode): Int {
    if (ch == null || ch.sources.size < 2 || mode != QualityMode.MANUAL) return 0
    val label = QualityPrefs.rememberedLabel(context, qualityKey(ch)) ?: return 0
    return ch.sources.indexOfFirst { it.label == label }.coerceAtLeast(0)
}
