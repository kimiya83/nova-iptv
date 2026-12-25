package com.novaiptv.app.ui.vod

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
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
import com.novaiptv.app.data.xtream.Episode
import com.novaiptv.app.data.xtream.Movie
import com.novaiptv.app.data.xtream.Series
import com.novaiptv.app.localization.LocaleFormatter
import com.novaiptv.app.ui.components.NovaPillButton
import com.novaiptv.app.ui.components.novaFocusSurface
import com.novaiptv.app.ui.theme.NovaBackgroundElevated
import com.novaiptv.app.ui.theme.NovaCyanBright
import com.novaiptv.app.ui.theme.NovaError
import com.novaiptv.app.ui.theme.NovaSurface
import com.novaiptv.app.ui.theme.NovaSurfaceFocused
import com.novaiptv.app.ui.theme.NovaSurfacePill
import com.novaiptv.app.ui.theme.NovaTextPrimary
import com.novaiptv.app.ui.theme.NovaTextSecondary
import java.util.Locale

internal sealed interface VodLoad<out T> {
    data object Loading : VodLoad<Nothing>
    data class Failed(val message: String) : VodLoad<Nothing>
    data class Ready<T>(val data: T) : VodLoad<T>
}

internal data class PosterItem(
    val key: String,
    val title: String,
    val image: String,
    val rating: String,
    val movie: Movie? = null,
    val series: Series? = null
)

@Composable
internal fun TabChip(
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
internal fun CategoryRow(text: String, selected: Boolean, onClick: () -> Unit) {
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
internal fun PosterCard(item: PosterItem, onClick: () -> Unit) {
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

@Composable
internal fun PosterImage(url: String, title: String, modifier: Modifier = Modifier) {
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
internal fun CenterLoading() {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = NovaCyanBright)
    }
}

@Composable
internal fun CenterText(text: String) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(text, color = NovaTextSecondary, fontSize = 18.sp, textAlign = TextAlign.Center)
    }
}

@Composable
internal fun CenterError(message: String, onRetry: () -> Unit) {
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

internal fun ratingText(context: Context, raw: String): String? {
    val v = raw.toDoubleOrNull() ?: return null
    if (v <= 0.0) return null
    return "★ " + localDigits(context, String.format(Locale.US, "%.1f", v))
}

internal fun clock(ms: Long): String {
    val total = ms.coerceAtLeast(0L) / 1000L
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) {
        String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    } else {
        String.format(Locale.US, "%02d:%02d", m, s)
    }
}

internal fun episodeLabel(context: Context, e: Episode): String {
    return context.getString(
        R.string.vod_episode_label,
        LocaleFormatter.formatNumber(context, e.season),
        LocaleFormatter.formatNumber(context, e.number),
        e.title
    )
}

/** ارقام لاتین را در زبان فارسی به ارقام فارسی تبدیل می‌کند. */
internal fun localDigits(context: Context, input: String): String {
    val lang = ConfigurationCompat.getLocales(context.resources.configuration).get(0)?.language
    return if (lang == "fa") toPersianDigits(input) else input
}

private fun toPersianDigits(input: String): String {
    val sb = StringBuilder(input.length)
    for (ch in input) sb.append(if (ch in '0'..'9') ('۰'.code + (ch - '0')).toChar() else ch)
    return sb.toString()
}
