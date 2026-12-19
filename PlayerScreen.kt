package com.nova.iptv.ui

import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.nova.iptv.Engine
import com.nova.iptv.IptvChannel
import com.nova.iptv.MainViewModel
import com.nova.iptv.PlayerState
import kotlinx.coroutines.delay
import org.videolan.libvlc.util.VLCVideoLayout

@Composable
fun PlayerScreen(vm: MainViewModel) {
    val vlcState by vm.vlc.state.collectAsStateWithLifecycle()
    val exoState by vm.exo.state.collectAsStateWithLifecycle()
    val state = if (vm.engine == Engine.VLC) vlcState else exoState

    BackHandler(enabled = vm.overlayVisible && !vm.settingsVisible) {
        vm.overlayVisible = false
    }

    val (statusText, spinner) = when {
        vm.loading -> "در حال دریافت لیست کانال‌ها…" to true
        vm.message != null -> vm.message to false
        else -> when (val s = state) {
            PlayerState.Loading -> "در حال اتصال…" to true
            is PlayerState.Buffering -> "بافر ${s.percent}%" to true
            is PlayerState.Retrying -> "اتصال مجدد (${s.attempt})…" to true
            PlayerState.Failed -> "پخش نشد. کانال دیگری انتخاب کنید." to false
            PlayerState.Idle, PlayerState.Playing -> null to false
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(Unit) {
                detectTapGestures { vm.overlayVisible = !vm.overlayVisible }
            }
    ) {
        AndroidView(
            factory = { ctx ->
                val match = ViewGroup.LayoutParams.MATCH_PARENT
                FrameLayout(ctx).apply {
                    val vlcView = VLCVideoLayout(ctx)
                    val exoView = PlayerView(ctx).apply {
                        useController = false
                        isFocusable = false
                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                        setShutterBackgroundColor(android.graphics.Color.BLACK)
                    }
                    addView(vlcView, FrameLayout.LayoutParams(match, match))
                    addView(exoView, FrameLayout.LayoutParams(match, match))
                    vm.vlc.attach(vlcView)
                    vm.exo.attach(exoView)
                }
            },
            update = { root ->
                val vlcOn = vm.engine == Engine.VLC
                root.getChildAt(0).visibility = if (vlcOn) View.VISIBLE else View.GONE
                root.getChildAt(1).visibility = if (vlcOn) View.GONE else View.VISIBLE
            },
            onRelease = {
                vm.vlc.detach()
                vm.exo.detach()
            },
            modifier = Modifier.fillMaxSize(),
        )

        StatusIndicator(statusText, spinner)

        AnimatedVisibility(
            visible = vm.banner && !vm.overlayVisible,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(32.dp),
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            vm.current?.let { c ->
                Column(
                    Modifier
                        .background(Color(0xB3000000), RoundedCornerShape(12.dp))
                        .padding(16.dp)
                ) {
                    Text("${vm.currentIndex + 1}  ${c.name}", color = Color.White, fontSize = 22.sp)
                    if (c.group.isNotBlank()) {
                        Text(c.group, color = Color(0xFFB0B8C4), fontSize = 14.sp)
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = vm.overlayVisible,
            modifier = Modifier.align(Alignment.CenterStart),
            enter = slideInHorizontally { -it } + fadeIn(),
            exit = slideOutHorizontally { -it } + fadeOut(),
        ) {
            ChannelPanel(vm)
        }

        if (vm.settingsVisible) SettingsDialog(vm)
    }
}

@Composable
private fun BoxScope.StatusIndicator(text: String?, spinner: Boolean) {
    if (text == null) return
    Column(
        Modifier
            .align(Alignment.Center)
            .background(Color(0x99000000), RoundedCornerShape(16.dp))
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (spinner) {
            CircularProgressIndicator(color = Color.White)
            Spacer(Modifier.height(12.dp))
        }
        Text(text, color = Color.White, fontSize = 18.sp, textAlign = TextAlign.Center)
    }
}

@Composable
private fun ChannelPanel(vm: MainViewModel) {
    val listState = rememberLazyListState()
    val currentFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        if (vm.currentIndex >= 0) {
            listState.scrollToItem(vm.currentIndex)
            delay(120)
            runCatching { currentFocus.requestFocus() }
        }
    }

    Column(
        Modifier
            .fillMaxHeight()
            .width(420.dp)
            .background(Color(0xE6101418))
            .padding(16.dp)
    ) {
        Text(
            "کانال‌ها (${vm.channels.size})",
            color = Color.White,
            fontSize = 22.sp,
        )
        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(onClick = { vm.reload() }) { Text("بروزرسانی") }
            OutlinedButton(onClick = { vm.settingsVisible = true }) { Text("تنظیمات") }
        }
        Spacer(Modifier.height(4.dp))
        OutlinedButton(onClick = { vm.toggleEngine() }) {
            Text("موتور پخش: ${vm.engine.label} (تغییر)")
        }
        Spacer(Modifier.height(8.dp))

        LazyColumn(state = listState, modifier = Modifier.fillMaxSize()) {
            itemsIndexed(vm.channels) { index, ch ->
                val selected = index == vm.currentIndex
                ChannelRow(
                    index = index,
                    channel = ch,
                    selected = selected,
                    focusRequester = if (selected) currentFocus else null,
                    onClick = {
                        vm.select(index, immediate = true)
                        vm.overlayVisible = false
                    },
                )
            }
        }
    }
}

@Composable
private fun ChannelRow(
    index: Int,
    channel: IptvChannel,
    selected: Boolean,
    focusRequester: FocusRequester?,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(
                when {
                    focused -> Color(0xFF2D6CDF)
                    selected -> Color(0x33FFFFFF)
                    else -> Color.Transparent
                }
            )
            .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
            .onFocusChanged { focused = it.isFocused }
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("${index + 1}", color = Color(0xFFB0B8C4), fontSize = 16.sp, modifier = Modifier.width(48.dp))
        Column(Modifier.weight(1f)) {
            Text(
                channel.name,
                color = Color.White,
                fontSize = 18.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (channel.group.isNotBlank()) {
                Text(
                    channel.group,
                    color = Color(0xFF8A94A3),
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (selected) Text("▶", color = Color.White)
    }
}

@Composable
private fun SettingsDialog(vm: MainViewModel) {
    var url by remember { mutableStateOf(vm.playlistUrl) }
    val fieldFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { fieldFocus.requestFocus() } }

    AlertDialog(
        onDismissRequest = { vm.settingsVisible = false },
        title = { Text("آدرس لیست کانال (M3U)") },
        text = {
            Column {
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    singleLine = true,
                    placeholder = { Text("http://example.com/list.m3u") },
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Uri,
                        imeAction = ImeAction.Done,
                    ),
                    keyboardActions = KeyboardActions(onDone = { vm.saveUrl(url) }),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(fieldFocus),
                )
                Spacer(Modifier.height(8.dp))
                Text("خالی بگذارید تا لیست نمونه‌ی داخل برنامه استفاده شود.", fontSize = 13.sp)
                TextButton(onClick = { vm.saveUrl("") }) { Text("استفاده از لیست نمونه") }
            }
        },
        confirmButton = { TextButton(onClick = { vm.saveUrl(url) }) { Text("ذخیره و بارگذاری") } },
        dismissButton = { TextButton(onClick = { vm.settingsVisible = false }) { Text("انصراف") } },
    )
}
