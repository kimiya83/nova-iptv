package com.novaiptv.app.ui.settings

import android.view.SoundEffectConstants
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novaiptv.app.R
import com.novaiptv.app.data.remote.BackButtonAction
import com.novaiptv.app.data.remote.ChannelZapBehavior
import com.novaiptv.app.data.remote.ColorButtonAction
import com.novaiptv.app.data.remote.FocusSpeed
import com.novaiptv.app.data.remote.LongPressOkAction
import com.novaiptv.app.data.remote.LongPressSensitivity
import com.novaiptv.app.data.remote.OkButtonAction
import com.novaiptv.app.ui.components.novaFocusSurface
import com.novaiptv.app.ui.theme.nova

internal val RemoteBgTop get() = nova(0xFF050B14)
internal val RemoteBgBottom get() = nova(0xFF0D1B2A)
internal val RemoteCard get() = nova(0xFF0E2236)
internal val RemoteCardBorder get() = nova(0xFF1E3A55)
internal val RemoteCyan get() = nova(0xFF00D4F0)
internal val RemoteTextSecondary get() = nova(0xFFB0C4D8)
internal val RemoteDanger get() = nova(0xFFEF4444)

internal val RemoteKeyRed = Color(0xFFEF4444)
internal val RemoteKeyGreen = Color(0xFF22C55E)
internal val RemoteKeyYellow = Color(0xFFEAB308)
internal val RemoteKeyBlue = Color(0xFF3B82F6)

@Composable
internal fun RemoteFeedbackTrigger(
    vibrateEnabled: Boolean,
    soundEnabled: Boolean
): () -> Unit {
    val haptics = LocalHapticFeedback.current
    val view = LocalView.current
    return remember(vibrateEnabled, soundEnabled, haptics, view) {
        {
            if (vibrateEnabled) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
            if (soundEnabled) {
                view.playSoundEffect(SoundEffectConstants.CLICK)
            }
        }
    }
}

@Composable
internal fun RemoteSectionHeader(
    title: String,
    subtitle: String,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 10.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(RemoteCyan.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = RemoteCyan,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column {
            Text(
                text = title,
                color = RemoteCyan,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = subtitle,
                color = RemoteTextSecondary,
                fontSize = 12.sp
            )
        }
    }
}

@Composable
internal fun RemoteCycleRow(
    title: String,
    subtitle: String,
    value: String,
    animationDurationMs: Int,
    testTag: String,
    onChange: (delta: Int) -> Unit,
    modifier: Modifier = Modifier,
    leadingDotColor: Color? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val shape = RoundedCornerShape(14.dp)
    val valueColor by animateColorAsState(
        targetValue = RemoteCyan,
        animationSpec = tween(durationMillis = animationDurationMs),
        label = "remoteCycleValueColor"
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .onKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) {
                    false
                } else when (event.key) {
                    Key.DirectionRight -> {
                        onChange(if (rtl) -1 else 1)
                        true
                    }
                    Key.DirectionLeft -> {
                        onChange(if (rtl) 1 else -1)
                        true
                    }
                    else -> false
                }
            }
            .novaFocusSurface(
                interactionSource = interactionSource,
                shape = shape,
                unfocusedContainerColor = RemoteCard,
                unfocusedBorderColor = RemoteCardBorder,
                onClick = { onChange(1) }
            )
            .testTag(testTag)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (leadingDotColor != null) {
            Box(
                modifier = Modifier
                    .size(16.dp)
                    .clip(CircleShape)
                    .background(leadingDotColor)
            )
            Spacer(Modifier.width(12.dp))
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = RemoteTextSecondary,
                fontSize = 12.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(12.dp))
        Text("‹", color = valueColor, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.width(8.dp))
        Text(
            text = value,
            color = valueColor,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.width(8.dp))
        Text("›", color = valueColor, fontSize = 24.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
internal fun RemoteSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(14.dp)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .novaFocusSurface(
                interactionSource = interactionSource,
                shape = shape,
                unfocusedContainerColor = RemoteCard,
                unfocusedBorderColor = if (checked) RemoteCyan.copy(alpha = 0.45f) else RemoteCardBorder,
                onClick = { onCheckedChange(!checked) }
            )
            .testTag(testTag)
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = RemoteTextSecondary,
                fontSize = 12.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = null,
            colors = SwitchDefaults.colors(
                checkedTrackColor = RemoteCyan,
                checkedThumbColor = RemoteBgTop,
                uncheckedTrackColor = RemoteCardBorder,
                uncheckedThumbColor = RemoteTextSecondary
            )
        )
    }
}

@Composable
internal fun RemoteHintBar(
    visible: Boolean,
    redLabel: String,
    greenLabel: String,
    yellowLabel: String,
    blueLabel: String,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(200)),
        exit = fadeOut(tween(150)),
        modifier = modifier
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("remote_hint_bar"),
            shape = RoundedCornerShape(14.dp),
            color = RemoteCard.copy(alpha = 0.92f),
            border = BorderStroke(1.dp, RemoteCardBorder)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = stringResource(R.string.remote_hint_bar_title),
                    color = RemoteTextSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ColorHintPill(RemoteKeyRed, redLabel, Modifier.weight(1f))
                    ColorHintPill(RemoteKeyGreen, greenLabel, Modifier.weight(1f))
                    ColorHintPill(RemoteKeyYellow, yellowLabel, Modifier.weight(1f))
                    ColorHintPill(RemoteKeyBlue, blueLabel, Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun ColorHintPill(color: Color, label: String, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = label,
            color = Color.White,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
internal fun ResetRemoteConfirmDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = RemoteBgBottom,
        titleContentColor = Color.White,
        textContentColor = RemoteTextSecondary,
        title = {
            Text(
                text = stringResource(R.string.remote_reset_dialog_title),
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp
            )
        },
        text = {
            Text(
                text = stringResource(R.string.remote_reset_dialog_message),
                fontSize = 14.sp
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = RemoteDanger,
                    contentColor = Color.White
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("remote_reset_confirm_button")
            ) {
                Text(
                    text = stringResource(R.string.remote_reset_confirm_action),
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("remote_reset_cancel_button")
            ) {
                Text(stringResource(R.string.action_cancel), color = RemoteCyan)
            }
        }
    )
}

@StringRes
internal fun okActionLabelRes(action: OkButtonAction): Int = when (action) {
    OkButtonAction.PLAY_PAUSE -> R.string.remote_ok_play_pause
    OkButtonAction.OPEN_DETAILS -> R.string.remote_ok_open_details
    OkButtonAction.QUICK_MENU -> R.string.remote_ok_quick_menu
}

@StringRes
internal fun backActionLabelRes(action: BackButtonAction): Int = when (action) {
    BackButtonAction.EXIT_SCREEN -> R.string.remote_back_exit_screen
    BackButtonAction.RETURN_TO_CHANNELS -> R.string.remote_back_return_channels
    BackButtonAction.EXIT_APP_CONFIRM -> R.string.remote_back_exit_app_confirm
}

@StringRes
internal fun zapBehaviorLabelRes(behavior: ChannelZapBehavior): Int = when (behavior) {
    ChannelZapBehavior.INSTANT -> R.string.remote_zap_instant
    ChannelZapBehavior.PREVIEW -> R.string.remote_zap_preview
    ChannelZapBehavior.DISABLED -> R.string.remote_zap_disabled
}

@StringRes
internal fun longPressOkLabelRes(action: LongPressOkAction): Int = when (action) {
    LongPressOkAction.TOGGLE_FAVORITE -> R.string.remote_long_ok_favorite
    LongPressOkAction.LOCK_CHANNEL -> R.string.remote_long_ok_lock
    LongPressOkAction.SHOW_CHANNEL_INFO -> R.string.remote_long_ok_info
    LongPressOkAction.QUICK_MENU -> R.string.remote_long_ok_menu
}

@StringRes
internal fun colorButtonLabelRes(action: ColorButtonAction): Int = when (action) {
    ColorButtonAction.NONE -> R.string.remote_color_action_none
    ColorButtonAction.FAVORITES -> R.string.remote_color_action_favorites
    ColorButtonAction.SEARCH -> R.string.remote_color_action_search
    ColorButtonAction.CATEGORIES -> R.string.remote_color_action_categories
    ColorButtonAction.SETTINGS -> R.string.remote_color_action_settings
    ColorButtonAction.EPG -> R.string.remote_color_action_epg
    ColorButtonAction.INFO -> R.string.remote_color_action_info
    ColorButtonAction.HISTORY -> R.string.remote_color_action_history
    ColorButtonAction.SPORTS -> R.string.remote_color_action_sports
}

@StringRes
internal fun focusSpeedLabelRes(speed: FocusSpeed): Int = when (speed) {
    FocusSpeed.SLOW -> R.string.remote_focus_speed_slow
    FocusSpeed.MEDIUM -> R.string.remote_focus_speed_medium
    FocusSpeed.FAST -> R.string.remote_focus_speed_fast
}

@StringRes
internal fun longPressSensitivityLabelRes(sensitivity: LongPressSensitivity): Int = when (sensitivity) {
    LongPressSensitivity.SHORT -> R.string.remote_long_press_short
    LongPressSensitivity.MEDIUM -> R.string.remote_long_press_medium
    LongPressSensitivity.LONG -> R.string.remote_long_press_long
}
