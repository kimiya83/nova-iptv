package com.novaiptv.app.ui.channels

import com.novaiptv.app.ui.theme.nova
import android.net.TrafficStats
import android.os.Process
import android.view.SurfaceView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.Lifecycle
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.novaiptv.app.R
import com.novaiptv.app.data.Channel
import com.novaiptv.app.data.ChannelMerger
import com.novaiptv.app.data.epg.EpgFormat
import com.novaiptv.app.data.epg.NowNext
import com.novaiptv.app.localization.LocaleFormatter
import com.novaiptv.app.player.ExoCallbacks
import com.novaiptv.app.player.ExoEngine
import com.novaiptv.app.player.PlayError
import com.novaiptv.app.player.PlayerSettings
import com.novaiptv.app.player.SpeedRating
import com.novaiptv.app.ui.components.speedColor
import com.novaiptv.app.ui.theme.NovaSuccess
import com.novaiptv.app.ui.theme.NovaTextPrimary
import com.novaiptv.app.ui.theme.NovaTextSecondary
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
internal fun RightPreviewAndEpgPane(
    channel: Channel?,
    nowNext: NowNext,
    nowMs: Long,
    isPersian: Boolean,
    onOpenFullscreen: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val previewShape = RoundedCornerShape(18.dp)
    val surface = remember { SurfaceView(context).apply { keepScreenOn = true } }
    val previewMuted = remember { PlayerSettings.previewMuted(context) }

    var isBuffering by remember { mutableStateOf(false) }
    var isPlaying by remember { mutableStateOf(false) }
    var hasPreviewError by remember { mutableStateOf(false) }
    var bitrateMbps by remember { mutableFloatStateOf(0f) }

    // در پس‌زمینه پیش‌نمایش متوقف می‌شود تا استریم ادامه پیدا نکند.
    val lifecycleOwner = LocalLifecycleOwner.current
    var inForeground by remember { mutableStateOf(true) }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                inForeground = false
                isPlaying = false
                isBuffering = false
                ExoEngine.stop()
            } else if (event == Lifecycle.Event.ON_START) {
                inForeground = true
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    DisposableEffect(surface) {
        ExoEngine.setSurface(context, surface)
        ExoEngine.setCallbacks(context, object : ExoCallbacks {
            override fun onPlaying() {
                isPlaying = true
                isBuffering = false
                hasPreviewError = false
            }

            override fun onBuffering(active: Boolean) {
                isBuffering = active
            }

            override fun onFailure(reason: PlayError) {
                isPlaying = false
                isBuffering = false
                hasPreviewError = true
            }

            override fun onVideoAspect(aspect: Float) = Unit
        })
        onDispose {
            ExoEngine.setCallbacks(context, null)
            ExoEngine.clearSurface(surface)
            ExoEngine.stop()
            ExoEngine.setVolume(1f)
            ExoEngine.setAudioFocus(context, true)
        }
    }

    val previewVariant = remember(channel) { channel?.let { ChannelMerger.previewVariant(it) } }
    val previewUrl = previewVariant?.url ?: channel?.url
    LaunchedEffect(previewUrl, inForeground) {
        if (!inForeground) return@LaunchedEffect
        val url = previewUrl
        isPlaying = false
        hasPreviewError = false
        if (url.isNullOrBlank()) {
            ExoEngine.stop()
            return@LaunchedEffect
        }
        isBuffering = true
        delay(450L)
        ExoEngine.setVolume(if (previewMuted) 0f else 1f)
        ExoEngine.setAudioFocus(context, !previewMuted)
        val started = ExoEngine.play(context, url)
        if (!started) {
            isBuffering = false
            hasPreviewError = true
        }
    }

    LaunchedEffect(isPlaying, channel?.url) {
        if (!isPlaying) {
            bitrateMbps = 0f
            return@LaunchedEffect
        }
        val uid = Process.myUid()
        var lastBytes = TrafficStats.getUidRxBytes(uid)
        var lastTime = System.currentTimeMillis()
        while (true) {
            delay(1500L)
            val nowBytes = TrafficStats.getUidRxBytes(uid)
            val nowTime = System.currentTimeMillis()
            val dtSec = ((nowTime - lastTime).coerceAtLeast(1L)) / 1000f
            if (lastBytes >= 0L && nowBytes >= lastBytes) {
                val mbps = ((nowBytes - lastBytes) * 8f) / (dtSec * 1_000_000f)
                bitrateMbps = mbps.coerceAtLeast(0f)
            }
            lastBytes = nowBytes
            lastTime = nowTime
        }
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(previewShape)
                .background(nova(0xFF040D1A))
                .border(1.8.dp, NeonCyanSoft.copy(alpha = 0.85f), previewShape)
                .clickable(onClick = onOpenFullscreen)
        ) {
            if (channel != null && !hasPreviewError) {
                AndroidView(
                    factory = { surface },
                    modifier = Modifier.fillMaxSize()
                )
            }

            if (channel == null || hasPreviewError) {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LiveTv,
                        contentDescription = null,
                        tint = NeonCyanSoft,
                        modifier = Modifier.size(44.dp)
                    )
                    if (channel != null) {
                        Text(
                            text = channel.name,
                            color = NovaTextPrimary,
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }
            } else if (isBuffering && !isPlaying) {
                CircularProgressIndicator(
                    color = NeonCyan,
                    strokeWidth = 3.dp,
                    modifier = Modifier
                        .size(34.dp)
                        .align(Alignment.Center)
                )
            }

            if (isPlaying) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp)
                        .size(12.dp)
                        .shadow(8.dp, CircleShape, ambientColor = LiveGreen, spotColor = LiveGreen)
                        .clip(CircleShape)
                        .background(LiveGreen)
                )
            }
        }

        EpgInfoCard(
            channel = channel,
            qualityHint = previewVariant?.label.orEmpty(),
            showSpeed = remember { PlayerSettings.speedIndicator(context) },
            nowNext = nowNext,
            nowMs = nowMs,
            bitrateMbps = bitrateMbps,
            isPersian = isPersian,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        )
    }
}

@Composable
private fun EpgInfoCard(
    channel: Channel?,
    nowNext: NowNext,
    nowMs: Long,
    bitrateMbps: Float,
    isPersian: Boolean,
    modifier: Modifier = Modifier,
    qualityHint: String = "",
    showSpeed: Boolean = true
) {
    val context = LocalContext.current
    val shape = RoundedCornerShape(18.dp)
    val quality = remember(channel?.name, qualityHint) {
        detectQualityBadge(qualityHint.ifBlank { channel?.name.orEmpty() }) ?: "HD"
    }
    val cur = nowNext.now
    val nxt = nowNext.next

    Column(
        modifier = modifier
            .clip(shape)
            .background(GlassCardBg)
            .border(1.5.dp, GlassBorder, shape)
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = if (channel != null) "${channel.name}  •  $quality" else "—",
                color = Color.White,
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.titleMedium.copy(
                    textDirection = TextDirection.Content
                ),
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            if (showSpeed) Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                val speedLevel = if (bitrateMbps > 0.05f) {
                    SpeedRating.level(bitrateMbps, "${channel?.name.orEmpty()} $qualityHint")
                } else {
                    null
                }
                val speedTint = speedLevel?.let { speedColor(it) } ?: NeonCyan
                Icon(
                    imageVector = Icons.Outlined.Speed,
                    contentDescription = null,
                    tint = speedTint,
                    modifier = Modifier.size(20.dp)
                )
                val speedText = if (bitrateMbps > 0.05f) {
                    val num = String.format(Locale.US, "%.1f", bitrateMbps)
                    if (isPersian) "${EpgFormat.digits(context, num)} مگابیت" else "$num Mbps"
                } else {
                    if (isPersian) "پخش زنده" else "LIVE"
                }
                Text(
                    text = speedText,
                    color = if (speedLevel != null) speedTint else Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }

        Text(
            text = cur?.title ?: stringResource(R.string.guide_no_program),
            color = Color.White,
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.titleMedium.copy(
                textDirection = TextDirection.Content
            ),
            modifier = Modifier.fillMaxWidth()
        )

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            val totalMs = if (cur != null) (cur.stop - cur.start).coerceAtLeast(1L) else 1L
            val progress = if (cur != null) {
                ((nowMs - cur.start).toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)
            } else {
                0f
            }
            val remainMin = if (cur != null) {
                ((cur.stop - nowMs).coerceAtLeast(0L) / 60_000L).toInt()
            } else {
                0
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(CircleShape)
                    .background(nova(0xFF0E3958)),
                contentAlignment = Alignment.CenterStart
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(NeonCyan)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (cur != null) EpgFormat.clock(context, cur.start) else "--:--",
                    color = Color.White,
                    fontSize = 14.sp,
                    style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Ltr)
                )
                val remainText = if (cur != null) {
                    if (isPersian) "( ${LocaleFormatter.formatNumber(context, remainMin)} دقیقه )"
                    else "( $remainMin min )"
                } else {
                    ""
                }
                Text(
                    text = remainText,
                    color = NovaTextSecondary,
                    fontSize = 14.sp
                )
                Text(
                    text = if (cur != null) EpgFormat.clock(context, cur.stop) else "--:--",
                    color = Color.White,
                    fontSize = 14.sp,
                    style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Ltr)
                )
            }
        }

        HorizontalDivider(color = GlassBorder, thickness = 1.dp)

        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            val nextLabel = stringResource(R.string.guide_next)
            Text(
                text = if (nxt != null) "$nextLabel: ${nxt.title}" else "$nextLabel: —",
                color = Color.White,
                fontSize = 15.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodyLarge.copy(
                    textDirection = TextDirection.Content
                ),
                modifier = Modifier.fillMaxWidth()
            )
            if (nxt != null) {
                Text(
                    text = EpgFormat.range(context, nxt),
                    color = NovaTextSecondary,
                    fontSize = 13.sp,
                    style = MaterialTheme.typography.bodySmall.copy(textDirection = TextDirection.Ltr)
                )
            }
        }
    }
}

@Composable
internal fun BottomStatusFooter(
    ipAddress: String,
    isConnected: Boolean
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        HorizontalDivider(color = GlassBorder, thickness = 1.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Language,
                contentDescription = null,
                tint = NeonCyanSoft,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = ipAddress,
                color = Color.White,
                fontSize = 14.sp,
                style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Ltr)
            )
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(16.dp)
                    .background(NeonCyanSoft.copy(alpha = 0.6f))
            )
            val statusColor = if (isConnected) NovaSuccess else DisconnectedRed
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(statusColor)
            )
            Text(
                text = stringResource(
                    if (isConnected) R.string.status_connected else R.string.status_disconnected
                ),
                color = statusColor,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}
