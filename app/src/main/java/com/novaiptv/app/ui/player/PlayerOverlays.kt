package com.novaiptv.app.ui.player

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import com.novaiptv.app.R
import com.novaiptv.app.data.epg.EpgFormat
import com.novaiptv.app.player.ExoCallbacks
import com.novaiptv.app.player.ExoEngine
import com.novaiptv.app.player.PlayError
import com.novaiptv.app.player.PlayerBackend
import com.novaiptv.app.player.PlayerDiagnostics
import com.novaiptv.app.player.VlcEngine
import org.videolan.libvlc.MediaPlayer
import org.videolan.libvlc.util.VLCVideoLayout

@Composable
internal fun PlayerBufferingOverlay(
    context: Context,
    buffering: Int,
    percentKnown: Boolean,
    modifier: Modifier = Modifier
) {
    if (percentKnown) {
        Text(
            text = EpgFormat.digits(context, "$buffering%"),
            color = Color.White,
            fontSize = 22.sp,
            modifier = modifier
        )
    } else {
        CircularProgressIndicator(
            color = HudNeonCyan,
            modifier = modifier
        )
    }
}

@Composable
internal fun PlayerErrorOverlay(
    error: PlayError,
    retryFocus: FocusRequester,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    var retryFocused by remember { mutableStateOf(false) }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(20.dp),
        modifier = modifier
            .padding(48.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(Color.Black.copy(alpha = 0.8f))
            .border(1.dp, HudNeonCyan.copy(alpha = 0.5f), RoundedCornerShape(20.dp))
            .padding(32.dp)
    ) {
        Text(
            text = errorMessage(error),
            color = Color.White,
            fontSize = 20.sp,
            textAlign = TextAlign.Center
        )
        Button(
            onClick = onRetry,
            modifier = Modifier
                .focusRequester(retryFocus)
                .onFocusChanged { retryFocused = it.isFocused }
                .border(
                    width = if (retryFocused) 3.dp else 0.dp,
                    color = HudNeonCyan
                )
        ) {
            Text(stringResource(R.string.action_retry))
        }
    }
}

@Composable
internal fun PlayerVlcEffects(
    context: Context,
    isVlc: Boolean,
    layout: VLCVideoLayout?,
    backend: PlayerBackend,
    onBuffering: (Int) -> Unit,
    onStartedPlaying: () -> Unit,
    onFailure: (PlayError?) -> Unit,
    onFatalError: (PlayError) -> Unit
) {
    DisposableEffect(isVlc) {
        if (isVlc) {
            val vlc = try {
                VlcEngine.player(context)
            } catch (e: Throwable) {
                null
            }
            if (vlc == null) {
                onFatalError(PlayError.Unplayable)
            } else {
                vlc.setEventListener(object : MediaPlayer.EventListener {
                    override fun onEvent(event: MediaPlayer.Event) {
                        when (event.type) {
                            MediaPlayer.Event.Buffering -> onBuffering(event.buffering.toInt())
                            MediaPlayer.Event.Playing -> onStartedPlaying()
                            MediaPlayer.Event.EncounteredError -> onFailure(null)
                            MediaPlayer.Event.EndReached -> onFailure(null)
                            else -> Unit
                        }
                    }
                })
            }
            onDispose {
                try {
                    vlc?.setEventListener(null)
                } catch (e: Throwable) {
                }
                VlcEngine.stop()
            }
        } else {
            onDispose { }
        }
    }

    DisposableEffect(layout) {
        val l = layout
        val vlc = if (l != null) {
            try {
                VlcEngine.player(context)
            } catch (e: Throwable) {
                null
            }
        } else {
            null
        }
        if (l != null && vlc != null) {
            try {
                vlc.attachViews(l, null, false, backend.decode?.textureView ?: false)
            } catch (e: Throwable) {
                onFatalError(PlayError.Unplayable)
            }
        }
        onDispose {
            if (l != null && vlc != null) {
                try {
                    vlc.detachViews()
                } catch (e: Throwable) {
                }
            }
        }
    }
}

@Composable
internal fun PlayerExoEffects(
    context: Context,
    isVlc: Boolean,
    onStartedPlaying: () -> Unit,
    onBuffering: (Boolean) -> Unit,
    onFailure: (PlayError) -> Unit,
    onVideoAspect: (Float) -> Unit,
    onResolution: (String) -> Unit
) {
    DisposableEffect(isVlc) {
        if (!isVlc) {
            ExoEngine.setCallbacks(context, object : ExoCallbacks {
                override fun onPlaying() = onStartedPlaying()
                override fun onBuffering(active: Boolean) = onBuffering(active)
                override fun onFailure(reason: PlayError) = onFailure(reason)
                override fun onVideoAspect(aspect: Float) {
                    if (aspect > 0f) onVideoAspect(aspect)
                    runCatching {
                        val h = ExoEngine.player(context).videoSize.height
                        if (h > 0) onResolution(resolutionLabelFor(h))
                    }
                }
            })
            onDispose {
                ExoEngine.setCallbacks(context, null)
                ExoEngine.stop()
            }
        } else {
            onDispose { }
        }
    }

    DisposableEffect(Unit) {
        onDispose { ExoEngine.release() }
    }
}

@Composable
internal fun PlayerConnectivityEffect(
    context: Context,
    onOnlineChange: (Boolean) -> Unit,
    onReconnected: () -> Unit
) {
    DisposableEffect(Unit) {
        val cm = try {
            context.applicationContext
                .getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        } catch (e: Exception) {
            null
        }
        val main = Handler(Looper.getMainLooper())
        var wasOffline = !PlayerDiagnostics.isOnline(context)
        onOnlineChange(!wasOffline)
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onLost(network: Network) {
                main.post {
                    wasOffline = true
                    onOnlineChange(false)
                }
            }

            override fun onAvailable(network: Network) {
                main.post {
                    onOnlineChange(true)
                    if (wasOffline) {
                        wasOffline = false
                        onReconnected()
                    }
                }
            }
        }
        try {
            cm?.registerDefaultNetworkCallback(callback)
        } catch (e: Exception) {
        }
        onDispose {
            main.removeCallbacksAndMessages(null)
            try {
                cm?.unregisterNetworkCallback(callback)
            } catch (e: Exception) {
            }
        }
    }
}

@Composable
internal fun PlayerLifecycleStopEffect(
    lifecycleOwner: LifecycleOwner,
    onRestart: () -> Unit
) {
    DisposableEffect(lifecycleOwner) {
        var wasStopped = false
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                wasStopped = true
                VlcEngine.stop()
                ExoEngine.stop()
            } else if (event == Lifecycle.Event.ON_START && wasStopped) {
                wasStopped = false
                onRestart()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
}
