package com.novaiptv.app.ui.settings

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Navigation
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.SettingsRemote
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.novaiptv.app.R
import com.novaiptv.app.data.remote.BackButtonAction
import com.novaiptv.app.data.remote.ChannelZapBehavior
import com.novaiptv.app.data.remote.ColorButtonAction
import com.novaiptv.app.data.remote.FocusSpeed
import com.novaiptv.app.data.remote.LongPressOkAction
import com.novaiptv.app.data.remote.LongPressSensitivity
import com.novaiptv.app.data.remote.OkButtonAction
import com.novaiptv.app.data.remote.cycleEnum
import com.novaiptv.app.ui.components.novaFocusSurface

/**
 * صفحه تنظیمات کامل «کنترل تلویزیون / Remote & Control».
 * تمامی متون از منابع strings.xml خوانده می‌شوند و با تغییر زبان فوراً به‌روز می‌شوند.
 */
@Composable
fun RemoteControlSettingsScreen(
    viewModel: RemoteControlViewModel = viewModel()
) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val resetCounter by viewModel.resetCompletedCounter.collectAsStateWithLifecycle()
    var showResetConfirm by remember { mutableStateOf(false) }

    val triggerFeedback = RemoteFeedbackTrigger(
        vibrateEnabled = settings.vibrateOnPress,
        soundEnabled = settings.clickSound
    )
    val firstItemFocus = remember { FocusRequester() }
    val resetDoneMessage = stringResource(R.string.remote_reset_done)
    val animMs = settings.focusSpeed.animationDurationMs

    LaunchedEffect(Unit) {
        runCatching { firstItemFocus.requestFocus() }
    }

    LaunchedEffect(resetCounter) {
        if (resetCounter > 0) {
            Toast.makeText(context, resetDoneMessage, Toast.LENGTH_SHORT).show()
        }
    }

    if (showResetConfirm) {
        ResetRemoteConfirmDialog(
            onConfirm = {
                showResetConfirm = false
                triggerFeedback()
                viewModel.resetToDefaults()
            },
            onDismiss = { showResetConfirm = false }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(RemoteBgTop, RemoteBgBottom)))
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 40.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 860.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // هدر صفحه
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(RemoteCyan.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.SettingsRemote,
                        contentDescription = stringResource(R.string.remote_settings_title),
                        tint = RemoteCyan,
                        modifier = Modifier.size(28.dp)
                    )
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.remote_settings_title),
                        color = Color.White,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = stringResource(R.string.remote_settings_subtitle),
                        color = RemoteTextSecondary,
                        fontSize = 14.sp
                    )
                }
            }

            // ─────────── ۱. رفتار دکمه‌ها ───────────
            RemoteSectionHeader(
                title = stringResource(R.string.remote_section_buttons_title),
                subtitle = stringResource(R.string.remote_section_buttons_desc),
                icon = Icons.Filled.SettingsRemote
            )

            RemoteCycleRow(
                title = stringResource(R.string.remote_ok_title),
                subtitle = stringResource(R.string.remote_ok_desc),
                value = stringResource(okActionLabelRes(settings.okButtonAction)),
                animationDurationMs = animMs,
                testTag = "remote_ok_action_row",
                onChange = { delta ->
                    triggerFeedback()
                    viewModel.updateOkButtonAction(
                        cycleEnum(OkButtonAction.entries, settings.okButtonAction, delta)
                    )
                },
                modifier = Modifier.focusRequester(firstItemFocus)
            )

            RemoteCycleRow(
                title = stringResource(R.string.remote_back_title),
                subtitle = stringResource(R.string.remote_back_desc),
                value = stringResource(backActionLabelRes(settings.backButtonAction)),
                animationDurationMs = animMs,
                testTag = "remote_back_action_row",
                onChange = { delta ->
                    triggerFeedback()
                    viewModel.updateBackButtonAction(
                        cycleEnum(BackButtonAction.entries, settings.backButtonAction, delta)
                    )
                }
            )

            RemoteCycleRow(
                title = stringResource(R.string.remote_zap_title),
                subtitle = stringResource(R.string.remote_zap_desc),
                value = stringResource(zapBehaviorLabelRes(settings.channelZapBehavior)),
                animationDurationMs = animMs,
                testTag = "remote_zap_behavior_row",
                onChange = { delta ->
                    triggerFeedback()
                    viewModel.updateChannelZapBehavior(
                        cycleEnum(ChannelZapBehavior.entries, settings.channelZapBehavior, delta)
                    )
                }
            )

            RemoteCycleRow(
                title = stringResource(R.string.remote_long_ok_title),
                subtitle = stringResource(R.string.remote_long_ok_desc),
                value = stringResource(longPressOkLabelRes(settings.longPressOkAction)),
                animationDurationMs = animMs,
                testTag = "remote_long_ok_action_row",
                onChange = { delta ->
                    triggerFeedback()
                    viewModel.updateLongPressOkAction(
                        cycleEnum(LongPressOkAction.entries, settings.longPressOkAction, delta)
                    )
                }
            )

            // دکمه‌های رنگی ریموت
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = RemoteBgTop.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, RemoteCardBorder)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Column(modifier = Modifier.padding(horizontal = 4.dp)) {
                        Text(
                            text = stringResource(R.string.remote_color_buttons_title),
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = stringResource(R.string.remote_color_buttons_desc),
                            color = RemoteTextSecondary,
                            fontSize = 12.sp
                        )
                    }

                    RemoteCycleRow(
                        title = stringResource(R.string.remote_color_red),
                        subtitle = stringResource(R.string.remote_color_button_hint),
                        value = stringResource(colorButtonLabelRes(settings.redButtonAction)),
                        animationDurationMs = animMs,
                        leadingDotColor = RemoteKeyRed,
                        testTag = "remote_color_red_row",
                        onChange = { delta ->
                            triggerFeedback()
                            viewModel.updateRedButtonAction(
                                cycleEnum(ColorButtonAction.entries, settings.redButtonAction, delta)
                            )
                        }
                    )

                    RemoteCycleRow(
                        title = stringResource(R.string.remote_color_green),
                        subtitle = stringResource(R.string.remote_color_button_hint),
                        value = stringResource(colorButtonLabelRes(settings.greenButtonAction)),
                        animationDurationMs = animMs,
                        leadingDotColor = RemoteKeyGreen,
                        testTag = "remote_color_green_row",
                        onChange = { delta ->
                            triggerFeedback()
                            viewModel.updateGreenButtonAction(
                                cycleEnum(ColorButtonAction.entries, settings.greenButtonAction, delta)
                            )
                        }
                    )

                    RemoteCycleRow(
                        title = stringResource(R.string.remote_color_yellow),
                        subtitle = stringResource(R.string.remote_color_button_hint),
                        value = stringResource(colorButtonLabelRes(settings.yellowButtonAction)),
                        animationDurationMs = animMs,
                        leadingDotColor = RemoteKeyYellow,
                        testTag = "remote_color_yellow_row",
                        onChange = { delta ->
                            triggerFeedback()
                            viewModel.updateYellowButtonAction(
                                cycleEnum(ColorButtonAction.entries, settings.yellowButtonAction, delta)
                            )
                        }
                    )

                    RemoteCycleRow(
                        title = stringResource(R.string.remote_color_blue),
                        subtitle = stringResource(R.string.remote_color_button_hint),
                        value = stringResource(colorButtonLabelRes(settings.blueButtonAction)),
                        animationDurationMs = animMs,
                        leadingDotColor = RemoteKeyBlue,
                        testTag = "remote_color_blue_row",
                        onChange = { delta ->
                            triggerFeedback()
                            viewModel.updateBlueButtonAction(
                                cycleEnum(ColorButtonAction.entries, settings.blueButtonAction, delta)
                            )
                        }
                    )
                }
            }

            // ─────────── ۲. رفتار ناوبری ───────────
            RemoteSectionHeader(
                title = stringResource(R.string.remote_section_navigation_title),
                subtitle = stringResource(R.string.remote_section_navigation_desc),
                icon = Icons.Filled.Navigation
            )

            RemoteCycleRow(
                title = stringResource(R.string.remote_focus_speed_title),
                subtitle = stringResource(R.string.remote_focus_speed_desc),
                value = stringResource(focusSpeedLabelRes(settings.focusSpeed)),
                animationDurationMs = animMs,
                testTag = "remote_focus_speed_row",
                onChange = { delta ->
                    triggerFeedback()
                    viewModel.updateFocusSpeed(
                        cycleEnum(FocusSpeed.entries, settings.focusSpeed, delta)
                    )
                }
            )

            RemoteSwitchRow(
                title = stringResource(R.string.remote_loop_channels_title),
                subtitle = stringResource(R.string.remote_loop_channels_desc),
                checked = settings.loopChannelList,
                testTag = "remote_loop_channels_switch",
                onCheckedChange = { enabled ->
                    triggerFeedback()
                    viewModel.setLoopChannelList(enabled)
                }
            )

            RemoteSwitchRow(
                title = stringResource(R.string.remote_fast_jump_title),
                subtitle = stringResource(R.string.remote_fast_jump_desc),
                checked = settings.fastJumpOnHold,
                testTag = "remote_fast_jump_switch",
                onCheckedChange = { enabled ->
                    triggerFeedback()
                    viewModel.setFastJumpOnHold(enabled)
                }
            )

            RemoteSwitchRow(
                title = stringResource(R.string.remote_side_key_back_title),
                subtitle = stringResource(R.string.remote_side_key_back_desc),
                checked = settings.sideKeyBack,
                testTag = "remote_side_key_back_switch",
                onCheckedChange = { enabled ->
                    triggerFeedback()
                    viewModel.setSideKeyBack(enabled)
                }
            )

            RemoteSwitchRow(
                title = stringResource(R.string.remote_reverse_zap_title),
                subtitle = stringResource(R.string.remote_reverse_zap_desc),
                checked = settings.reverseZap,
                testTag = "remote_reverse_zap_switch",
                onCheckedChange = { enabled ->
                    triggerFeedback()
                    viewModel.setReverseZap(enabled)
                }
            )

            // ─────────── ۳. سایر تنظیمات ───────────
            RemoteSectionHeader(
                title = stringResource(R.string.remote_section_other_title),
                subtitle = stringResource(R.string.remote_section_other_desc),
                icon = Icons.Filled.Tune
            )

            RemoteSwitchRow(
                title = stringResource(R.string.remote_vibrate_title),
                subtitle = stringResource(R.string.remote_vibrate_desc),
                checked = settings.vibrateOnPress,
                testTag = "remote_vibrate_switch",
                onCheckedChange = { enabled ->
                    viewModel.setVibrateOnPress(enabled)
                    if (enabled) triggerFeedback()
                }
            )

            RemoteSwitchRow(
                title = stringResource(R.string.remote_click_sound_title),
                subtitle = stringResource(R.string.remote_click_sound_desc),
                checked = settings.clickSound,
                testTag = "remote_click_sound_switch",
                onCheckedChange = { enabled ->
                    viewModel.setClickSound(enabled)
                    if (enabled) triggerFeedback()
                }
            )

            RemoteSwitchRow(
                title = stringResource(R.string.remote_show_hints_title),
                subtitle = stringResource(R.string.remote_show_hints_desc),
                checked = settings.showButtonHints,
                testTag = "remote_show_hints_switch",
                onCheckedChange = { enabled ->
                    triggerFeedback()
                    viewModel.setShowButtonHints(enabled)
                }
            )

            RemoteCycleRow(
                title = stringResource(R.string.remote_long_press_sensitivity_title),
                subtitle = stringResource(R.string.remote_long_press_sensitivity_desc),
                value = stringResource(longPressSensitivityLabelRes(settings.longPressSensitivity)),
                animationDurationMs = animMs,
                testTag = "remote_long_press_sensitivity_row",
                onChange = { delta ->
                    triggerFeedback()
                    viewModel.updateLongPressSensitivity(
                        cycleEnum(LongPressSensitivity.entries, settings.longPressSensitivity, delta)
                    )
                }
            )

            // پیش‌نمایش زنده راهنمای دکمه‌های رنگی روی صفحه
            RemoteHintBar(
                visible = settings.showButtonHints,
                redLabel = stringResource(colorButtonLabelRes(settings.redButtonAction)),
                greenLabel = stringResource(colorButtonLabelRes(settings.greenButtonAction)),
                yellowLabel = stringResource(colorButtonLabelRes(settings.yellowButtonAction)),
                blueLabel = stringResource(colorButtonLabelRes(settings.blueButtonAction))
            )

            Spacer(Modifier.height(6.dp))

            // دکمه بازنشانی به حالت پیش‌فرض
            val resetInteraction = remember { MutableInteractionSource() }
            val resetShape = RoundedCornerShape(14.dp)
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .novaFocusSurface(
                        interactionSource = resetInteraction,
                        shape = resetShape,
                        unfocusedContainerColor = RemoteDanger.copy(alpha = 0.14f),
                        unfocusedBorderColor = RemoteDanger.copy(alpha = 0.55f),
                        focusedContainerColor = RemoteDanger.copy(alpha = 0.28f),
                        onClick = {
                            triggerFeedback()
                            showResetConfirm = true
                        }
                    )
                    .testTag("remote_reset_defaults_button"),
                shape = resetShape,
                color = Color.Transparent
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.RestartAlt,
                        contentDescription = stringResource(R.string.remote_reset_defaults_button),
                        tint = RemoteDanger,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.remote_reset_defaults_button),
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}
