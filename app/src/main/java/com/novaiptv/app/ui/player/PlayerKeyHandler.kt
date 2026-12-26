package com.novaiptv.app.ui.player

import androidx.activity.OnBackPressedDispatcher
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import com.novaiptv.app.data.remote.ChannelZapBehavior
import com.novaiptv.app.player.PlayerBackend

/**
 * Handles D-pad / remote keys while the live player is focused.
 * Returns true when the event was consumed.
 */
internal fun handlePlayerKeyEvent(
    e: KeyEvent,
    showInfo: Boolean,
    sideKeyBack: Boolean,
    backSideKey: Key,
    backDispatcher: OnBackPressedDispatcher?,
    zapStep: Int,
    zapBehavior: ChannelZapBehavior = ChannelZapBehavior.INSTANT,
    preferredBackendOrdinal: Int,
    onChangeChannel: (Int) -> Unit,
    onChangeSource: (Int) -> Unit,
    onSelectBackend: (PlayerBackend) -> Unit,
    onPokeHud: () -> Unit
): Boolean {
    if (e.type != KeyEventType.KeyDown) return false

    if (!showInfo && sideKeyBack && e.key == backSideKey) {
        backDispatcher?.onBackPressed()
        return true
    }
    if (!showInfo && sideKeyBack && (e.key == Key.DirectionLeft || e.key == Key.DirectionRight)) {
        onChangeSource(+1)
        return true
    }

    if (!showInfo) {
        return when (e.key) {
            Key.DirectionUp, Key.ChannelUp -> {
                when (zapBehavior) {
                    ChannelZapBehavior.DISABLED -> true
                    ChannelZapBehavior.PREVIEW -> {
                        onPokeHud()
                        true
                    }
                    ChannelZapBehavior.INSTANT -> {
                        onChangeChannel(zapStep)
                        true
                    }
                }
            }
            Key.DirectionDown, Key.ChannelDown -> {
                when (zapBehavior) {
                    ChannelZapBehavior.DISABLED -> true
                    ChannelZapBehavior.PREVIEW -> {
                        onPokeHud()
                        true
                    }
                    ChannelZapBehavior.INSTANT -> {
                        onChangeChannel(-zapStep)
                        true
                    }
                }
            }
            Key.MediaNext -> {
                if (zapBehavior != ChannelZapBehavior.DISABLED) onChangeChannel(+1)
                true
            }
            Key.MediaPrevious -> {
                if (zapBehavior != ChannelZapBehavior.DISABLED) onChangeChannel(-1)
                true
            }
            Key.DirectionRight -> {
                onChangeSource(+1)
                true
            }
            Key.DirectionLeft -> {
                val all = PlayerBackend.values()
                onSelectBackend(all[(preferredBackendOrdinal + 1) % all.size])
                true
            }
            Key.DirectionCenter, Key.Enter, Key.Menu, Key.Info, Key.MediaPlayPause -> {
                onPokeHud()
                true
            }
            else -> false
        }
    }

    return when (e.key) {
        Key.ChannelUp, Key.DirectionUp -> {
            if (zapBehavior == ChannelZapBehavior.DISABLED) true else {
                onChangeChannel(+1)
                true
            }
        }
        Key.ChannelDown, Key.DirectionDown -> {
            if (zapBehavior == ChannelZapBehavior.DISABLED) true else {
                onChangeChannel(-1)
                true
            }
        }
        else -> false
    }
}
