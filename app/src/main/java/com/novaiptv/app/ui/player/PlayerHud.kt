package com.novaiptv.app.ui.player

import com.novaiptv.app.data.Channel
import com.novaiptv.app.ui.components.ChannelLogo
import com.novaiptv.app.ui.theme.nova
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.ClosedCaption
import androidx.compose.material.icons.outlined.Hd
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PictureInPictureAlt
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novaiptv.app.R
import com.novaiptv.app.data.epg.EpgFormat
import com.novaiptv.app.data.epg.NowNext
import com.novaiptv.app.player.SpeedRating
import com.novaiptv.app.ui.components.speedColor
import com.novaiptv.app.ui.theme.NovaTextSecondary
import java.util.Locale

@Composable
internal fun PlayerHudOverlay(
    channel: PlayerChannel,
    isPersian: Boolean,
    resolutionLabel: String,
    bitrateMbps: Float,
    qualityHint: String,
    showSpeed: Boolean,
    nowMs: Long,
    nowNext: NowNext?,
    fallbackEpgLine: String,
    isOnline: Boolean,
    isFavorite: Boolean,
    epgFocusRequester: FocusRequester,
    onToggleFavorite: () -> Unit,
    onOpenEpg: () -> Unit,
    onOpenAudio: () -> Unit,
    onOpenSubtitles: () -> Unit,
    onOpenQuality: () -> Unit,
    onOpenPiP: () -> Unit,
    onOpenDvr: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val context = LocalContext.current
    val cur = nowNext?.now
    val nxt = nowNext?.next

    Box(
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
    ) {
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(horizontal = 24.dp, vertical = 18.dp)
                .clip(RoundedCornerShape(50))
                .background(HudPillDark)
                .border(1.dp, HudPillBorder, RoundedCornerShape(50))
                .padding(horizontal = 14.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val dotColor = if (isOnline) HudLiveGreen else HudDisconnectedRed
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .shadow(6.dp, CircleShape, ambientColor = dotColor, spotColor = dotColor)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Text(
                text = stringResource(
                    if (isOnline) R.string.status_connected else R.string.status_disconnected
                ),
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            nova(0xA6030912),
                            nova(0xEB02060D)
                        )
                    )
                )
                .padding(horizontal = 28.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val chPrefix = if (isPersian) {
                    "کانال ${EpgFormat.digits(context, String.format(Locale.US, "%03d", channel.number))}"
                } else {
                    String.format(Locale.US, "CH %03d", channel.number)
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(HudPillDark)
                        .border(1.dp, HudPillBorder, RoundedCornerShape(50))
                        .padding(horizontal = 14.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = "$chPrefix  |  ${channel.title}",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(nova(0x660B4A27))
                        .border(1.dp, HudLiveGreen.copy(alpha = 0.7f), RoundedCornerShape(50))
                        .padding(horizontal = 12.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(HudLiveGreen)
                    )
                    Text(
                        text = if (isPersian) "پخش زنده" else "LIVE",
                        color = nova(0xFFA7FFCA),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                Row(
                    modifier = Modifier.weight(0.55f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    ChannelHudLogo(
                        title = channel.title,
                        logoUrl = channel.logo,
                        streamUrl = channel.sources.firstOrNull()?.url.orEmpty()
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = cur?.title ?: channel.title,
                                color = Color.White,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.titleLarge.copy(
                                    textDirection = TextDirection.Content
                                ),
                                modifier = Modifier.weight(1f, fill = false)
                            )

                            if (resolutionLabel.isNotEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(nova(0x99202B38))
                                        .border(1.dp, HudPillBorder, RoundedCornerShape(6.dp))
                                        .padding(horizontal = 8.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = EpgFormat.digits(context, resolutionLabel),
                                        color = Color.White,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }

                        val subText = when {
                            cur != null && cur.desc.isNotBlank() -> cur.desc
                            nxt != null -> "${stringResource(R.string.guide_next)}: ${nxt.title}"
                            fallbackEpgLine.isNotBlank() -> fallbackEpgLine
                            channel.group.isNotBlank() -> channel.group
                            else -> stringResource(R.string.guide_no_program)
                        }
                        Text(
                            text = subText,
                            color = NovaTextSecondary,
                            fontSize = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                textDirection = TextDirection.Content
                            )
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(0.45f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val totalMs = if (cur != null) (cur.stop - cur.start).coerceAtLeast(1L) else 1L
                    val progress = if (cur != null) {
                        ((nowMs - cur.start).toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)
                    } else {
                        1f
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (cur != null) EpgFormat.range(context, cur) else "--:--",
                            color = NovaTextSecondary,
                            fontSize = 13.sp,
                            style = MaterialTheme.typography.bodySmall.copy(textDirection = TextDirection.Ltr)
                        )
                        Text(
                            text = EpgFormat.clock(context, nowMs),
                            color = Color.White,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Ltr)
                        )
                        if (showSpeed) Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(HudPillDark)
                                .border(1.dp, HudPillBorder, RoundedCornerShape(50))
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            val speedLevel = if (bitrateMbps > 0.05f) {
                                SpeedRating.level(bitrateMbps, "${channel.title} $qualityHint")
                            } else {
                                null
                            }
                            val speedTint = speedLevel?.let { speedColor(it) } ?: HudNeonCyan
                            Icon(
                                imageVector = Icons.Outlined.Speed,
                                contentDescription = null,
                                tint = speedTint,
                                modifier = Modifier.size(16.dp)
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
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(6.dp)
                                .clip(CircleShape)
                                .background(nova(0x33FFFFFF)),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(progress)
                                    .fillMaxHeight()
                                    .clip(CircleShape)
                                    .background(HudNeonCyan)
                            )
                        }

                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(nova(0x66111F2E))
                                .border(1.dp, HudPillBorder, RoundedCornerShape(6.dp))
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = if (isPersian) "زنده" else "LIVE",
                                color = NovaTextSecondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                HudActionItem(
                    icon = if (isFavorite) Icons.Filled.Star else Icons.Outlined.StarBorder,
                    label = if (isPersian) "علاقه‌مندی" else "FAV",
                    iconTint = if (isFavorite) HudGoldStar else HudNeonCyan,
                    onClick = onToggleFavorite
                )

                HudActionItem(
                    icon = Icons.Outlined.Info,
                    label = stringResource(R.string.epg_hud_label),
                    iconTint = HudNeonCyan,
                    modifier = Modifier.focusRequester(epgFocusRequester),
                    onClick = onOpenEpg
                )

                HudSeparator()

                HudActionItem(
                    icon = Icons.AutoMirrored.Outlined.VolumeUp,
                    label = if (isPersian) "صدا" else "Audio",
                    iconTint = Color.White,
                    onClick = onOpenAudio
                )

                HudActionItem(
                    icon = Icons.Outlined.ClosedCaption,
                    label = if (isPersian) "زیرنویس" else "Subtitles",
                    iconTint = Color.White,
                    onClick = onOpenSubtitles
                )

                HudActionItem(
                    icon = Icons.Outlined.Hd,
                    label = if (isPersian) "کیفیت" else "Quality",
                    iconTint = Color.White,
                    onClick = onOpenQuality
                )

                HudActionItem(
                    icon = Icons.Outlined.PictureInPictureAlt,
                    label = if (isPersian) "تصویر در تصویر" else "PiP",
                    iconTint = Color.White,
                    onClick = onOpenPiP
                )

                HudSeparator()

                HudDvrItem(
                    label = if (isPersian) "ضبط" else "DVR",
                    onClick = onOpenDvr
                )

                HudActionItem(
                    icon = Icons.Outlined.Settings,
                    label = "",
                    iconTint = Color.White,
                    onClick = onOpenSettings
                )
            }
        }
    }
}

@Composable
private fun ChannelHudLogo(title: String, logoUrl: String, streamUrl: String) {
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(shape)
            .background(nova(0x9912243A))
            .border(1.dp, HudPillBorder, shape),
        contentAlignment = Alignment.Center
    ) {
        ChannelLogo(Channel(name = title, url = streamUrl, logo = logoUrl),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(4.dp)
            ) {
            val initials = title.trim().split(" ").filter { it.isNotBlank() }.let { parts ->
                when {
                    parts.size >= 2 -> "${parts[0].first()}${parts[1].first()}".uppercase(Locale.US)
                    title.length >= 2 -> title.take(2).uppercase(Locale.US)
                    else -> title.take(1).uppercase(Locale.US)
                }
            }
            Text(
                text = initials,
                color = HudNeonCyan,
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }
    }
}

@Composable
private fun HudSeparator() {
    Box(
        modifier = Modifier
            .width(1.dp)
            .height(24.dp)
            .background(HudPillBorder)
    )
}

@Composable
private fun HudActionItem(
    icon: ImageVector,
    label: String,
    iconTint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val scale by animateFloatAsState(if (isFocused) 1.07f else 1f, label = "hud_btn_scale")
    val borderColor by animateColorAsState(
        if (isFocused) HudNeonCyan else Color.Transparent,
        label = "hud_btn_border"
    )
    val shape = RoundedCornerShape(50)

    Row(
        modifier = modifier
            .scale(scale)
            .drawBehind {
                if (isFocused) {
                    val cr = CornerRadius(size.height / 2f, size.height / 2f)
                    val alphas = floatArrayOf(0.24f, 0.14f, 0.07f)
                    alphas.forEachIndexed { idx, a ->
                        drawRoundRect(
                            color = HudNeonCyan.copy(alpha = a),
                            cornerRadius = cr,
                            style = Stroke(width = ((idx + 1) * 5).dp.toPx())
                        )
                    }
                }
            }
            .clip(shape)
            .background(if (isFocused) nova(0x66062D3E) else Color.Transparent, shape)
            .border(if (isFocused) 2.dp else 0.dp, borderColor, shape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label.ifBlank { null },
            tint = if (isFocused) HudNeonCyan else iconTint,
            modifier = Modifier.size(22.dp)
        )
        if (label.isNotEmpty()) {
            Text(
                text = label,
                color = if (isFocused) Color.White else nova(0xFFE6EEF8),
                fontSize = 14.sp,
                fontWeight = if (isFocused) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun HudDvrItem(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val scale by animateFloatAsState(if (isFocused) 1.07f else 1f, label = "dvr_scale")
    val shape = RoundedCornerShape(50)

    Row(
        modifier = modifier
            .scale(scale)
            .clip(shape)
            .background(if (isFocused) nova(0x55E53935) else Color.Transparent, shape)
            .border(if (isFocused) 2.dp else 0.dp, if (isFocused) HudNeonCyan else Color.Transparent, shape)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick
            )
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(18.dp)
                .border(1.5.dp, HudDvrRed, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(HudDvrRed)
            )
        }
        Text(
            text = label,
            color = Color.White,
            fontSize = 14.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )
    }
}
