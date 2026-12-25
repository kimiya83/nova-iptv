package com.novaiptv.app.ui.addplaylist

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.novaiptv.app.R
import com.novaiptv.app.data.playlist.Playlist
import com.novaiptv.app.data.playlist.PlaylistType
import com.novaiptv.app.ui.components.NovaPillButton
import com.novaiptv.app.ui.components.TvActionButton
import com.novaiptv.app.ui.theme.NovaBackground
import com.novaiptv.app.ui.theme.NovaBackgroundElevated
import com.novaiptv.app.ui.theme.NovaTextPrimary
import java.util.UUID

enum class PlaylistMode {
    M3U,
    XTREAM
}

enum class ValidationError {
    EMPTY_FIELD,
    INVALID_URL
}

@Composable
fun AddPlaylistScreen(
    onBackClick: () -> Unit,
    onSave: (Playlist) -> Unit,
    modifier: Modifier = Modifier,
    initialMode: PlaylistMode = PlaylistMode.M3U,
    initialPlaylist: Playlist? = null
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    val scrollState = rememberScrollState()
    val isEditMode = initialPlaylist != null
    val formKey = initialPlaylist?.id ?: "new"

    val resolvedInitialMode = when (initialPlaylist?.type) {
        PlaylistType.M3U -> PlaylistMode.M3U
        PlaylistType.XTREAM -> PlaylistMode.XTREAM
        null -> initialMode
    }

    var mode by rememberSaveable(formKey) { mutableStateOf(resolvedInitialMode) }
    var playlistName by rememberSaveable(formKey) { mutableStateOf(initialPlaylist?.name.orEmpty()) }
    var m3uUrl by rememberSaveable(formKey) { mutableStateOf(initialPlaylist?.m3uUrl.orEmpty()) }
    var serverUrl by rememberSaveable(formKey) { mutableStateOf(initialPlaylist?.serverUrl.orEmpty()) }
    var username by rememberSaveable(formKey) { mutableStateOf(initialPlaylist?.username.orEmpty()) }
    // Keep password in plain remember so it is never persisted in saved state.
    var password by remember(formKey) { mutableStateOf(initialPlaylist?.password.orEmpty()) }
    var epgUrl by rememberSaveable(formKey) { mutableStateOf(initialPlaylist?.epgUrl.orEmpty()) }
    var userAgent by rememberSaveable(formKey) { mutableStateOf(initialPlaylist?.userAgent.orEmpty()) }
    var passwordVisible by remember(formKey) { mutableStateOf(false) }

    var nameError by remember(formKey) { mutableStateOf<ValidationError?>(null) }
    var m3uUrlError by remember(formKey) { mutableStateOf<ValidationError?>(null) }
    var serverUrlError by remember(formKey) { mutableStateOf<ValidationError?>(null) }
    var usernameError by remember(formKey) { mutableStateOf<ValidationError?>(null) }
    var passwordError by remember(formKey) { mutableStateOf<ValidationError?>(null) }

    val backFocus = remember { FocusRequester() }
    val m3uChipFocus = remember { FocusRequester() }
    val xtreamChipFocus = remember { FocusRequester() }
    val nameFocus = remember { FocusRequester() }
    val m3uUrlFocus = remember { FocusRequester() }
    val serverUrlFocus = remember { FocusRequester() }
    val usernameFocus = remember { FocusRequester() }
    val passwordFocus = remember { FocusRequester() }
    val saveFocus = remember { FocusRequester() }
    val epgFocus = remember { FocusRequester() }
    val userAgentFocus = remember { FocusRequester() }
    val cancelFocus = remember { FocusRequester() }

    LaunchedEffect(formKey) {
        runCatching { nameFocus.requestFocus() }
    }

    fun clearErrors() {
        nameError = null
        m3uUrlError = null
        serverUrlError = null
        usernameError = null
        passwordError = null
    }

    fun handleSave() {
        keyboardController?.hide()
        val now = System.currentTimeMillis()
        val playlistId = initialPlaylist?.id ?: UUID.randomUUID().toString()
        val createdAt = initialPlaylist?.createdAt ?: now
        val lastUsedAt = initialPlaylist?.lastUsedAt ?: now

        when (mode) {
            PlaylistMode.M3U -> {
                val nextNameError = validateRequired(playlistName)
                val nextM3uUrlError = validateHttpUrl(m3uUrl)
                nameError = nextNameError
                m3uUrlError = nextM3uUrlError
                serverUrlError = null
                usernameError = null
                passwordError = null

                when {
                    nextNameError != null -> runCatching { nameFocus.requestFocus() }
                    nextM3uUrlError != null -> runCatching { m3uUrlFocus.requestFocus() }
                    else -> {
                        onSave(
                            Playlist(
                                id = playlistId,
                                name = playlistName.trim(),
                                type = PlaylistType.M3U,
                                m3uUrl = m3uUrl.trim(),
                                epgUrl = cleanEpgUrl(epgUrl),
                                userAgent = userAgent.trim(),
                                createdAt = createdAt,
                                lastUsedAt = lastUsedAt
                            )
                        )
                    }
                }
            }
            PlaylistMode.XTREAM -> {
                val nextNameError = validateRequired(playlistName)
                val nextServerUrlError = validateHttpUrl(serverUrl)
                val nextUsernameError = validateRequired(username)
                val nextPasswordError = validateRequired(password)
                nameError = nextNameError
                m3uUrlError = null
                serverUrlError = nextServerUrlError
                usernameError = nextUsernameError
                passwordError = nextPasswordError

                when {
                    nextNameError != null -> runCatching { nameFocus.requestFocus() }
                    nextServerUrlError != null -> runCatching { serverUrlFocus.requestFocus() }
                    nextUsernameError != null -> runCatching { usernameFocus.requestFocus() }
                    nextPasswordError != null -> runCatching { passwordFocus.requestFocus() }
                    else -> {
                        onSave(
                            Playlist(
                                id = playlistId,
                                name = playlistName.trim(),
                                type = PlaylistType.XTREAM,
                                serverUrl = serverUrl.trim().trimEnd('/'),
                                username = username.trim(),
                                password = password,
                                epgUrl = cleanEpgUrl(epgUrl),
                                userAgent = userAgent.trim(),
                                createdAt = createdAt,
                                lastUsedAt = lastUsedAt
                            )
                        )
                    }
                }
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        NovaBackground,
                        NovaBackgroundElevated,
                        NovaBackground
                    )
                )
            )
            .safeDrawingPadding()
            .padding(horizontal = 48.dp, vertical = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState),
            verticalArrangement = Arrangement.Top
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Start
            ) {
                NovaPillButton(
                    icon = Icons.AutoMirrored.Outlined.ArrowBack,
                    text = stringResource(R.string.settings_back),
                    onClick = onBackClick,
                    modifier = Modifier
                        .focusRequester(backFocus)
                        .focusProperties {
                            up = backFocus
                            down = m3uChipFocus
                        }
                )
                Spacer(modifier = Modifier.width(24.dp))
                Text(
                    text = stringResource(
                        if (isEditMode) R.string.playlist_edit_title else R.string.add_playlist_title
                    ),
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontWeight = FontWeight.Bold
                    ),
                    color = NovaTextPrimary,
                    textAlign = TextAlign.Start
                )
            }

            Spacer(modifier = Modifier.height(28.dp))

            Column(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Mode selection chips (Row mirrors Left/Right automatically in RTL)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ModeChip(
                        text = stringResource(R.string.add_playlist_mode_m3u),
                        selected = mode == PlaylistMode.M3U,
                        onClick = {
                            mode = PlaylistMode.M3U
                            clearErrors()
                        },
                        modifier = Modifier
                            .focusRequester(m3uChipFocus)
                            .focusProperties {
                                up = backFocus
                                down = nameFocus
                            }
                    )
                    ModeChip(
                        text = stringResource(R.string.add_playlist_mode_xtream),
                        selected = mode == PlaylistMode.XTREAM,
                        onClick = {
                            mode = PlaylistMode.XTREAM
                            clearErrors()
                        },
                        modifier = Modifier
                            .focusRequester(xtreamChipFocus)
                            .focusProperties {
                                up = backFocus
                                down = nameFocus
                            }
                    )
                }

                // Playlist name (follows layout direction)
                PlaylistInputField(
                    label = stringResource(R.string.field_playlist_name),
                    value = playlistName,
                    onValueChange = {
                        playlistName = it
                        nameError = null
                    },
                    error = nameError,
                    forceLtrInput = false,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Text,
                        imeAction = ImeAction.Next
                    ),
                    keyboardActions = KeyboardActions(
                        onNext = {
                            val target = if (mode == PlaylistMode.M3U) m3uUrlFocus else serverUrlFocus
                            runCatching { target.requestFocus() }
                        }
                    ),
                    fieldModifier = Modifier
                        .focusRequester(nameFocus)
                        .focusProperties {
                            up = if (mode == PlaylistMode.M3U) m3uChipFocus else xtreamChipFocus
                            down = if (mode == PlaylistMode.M3U) m3uUrlFocus else serverUrlFocus
                        }
                )

                if (mode == PlaylistMode.M3U) {
                    PlaylistInputField(
                        label = stringResource(R.string.field_m3u_url),
                        value = m3uUrl,
                        onValueChange = {
                            m3uUrl = it
                            m3uUrlError = null
                        },
                        error = m3uUrlError,
                        forceLtrInput = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Uri,
                            autoCorrectEnabled = false,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                keyboardController?.hide()
                                runCatching { epgFocus.requestFocus() }
                            }
                        ),
                        fieldModifier = Modifier
                            .focusRequester(m3uUrlFocus)
                            .focusProperties {
                                up = nameFocus
                                down = epgFocus
                            }
                    )
                } else {
                    PlaylistInputField(
                        label = stringResource(R.string.field_server_url),
                        value = serverUrl,
                        onValueChange = {
                            serverUrl = it
                            serverUrlError = null
                        },
                        error = serverUrlError,
                        forceLtrInput = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Uri,
                            autoCorrectEnabled = false,
                            imeAction = ImeAction.Next
                        ),
                        keyboardActions = KeyboardActions(
                            onNext = { runCatching { usernameFocus.requestFocus() } }
                        ),
                        fieldModifier = Modifier
                            .focusRequester(serverUrlFocus)
                            .focusProperties {
                                up = nameFocus
                                down = usernameFocus
                            }
                    )

                    PlaylistInputField(
                        label = stringResource(R.string.field_username),
                        value = username,
                        onValueChange = {
                            username = it
                            usernameError = null
                        },
                        error = usernameError,
                        forceLtrInput = true,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Text,
                            autoCorrectEnabled = false,
                            imeAction = ImeAction.Next
                        ),
                        keyboardActions = KeyboardActions(
                            onNext = { runCatching { passwordFocus.requestFocus() } }
                        ),
                        fieldModifier = Modifier
                            .focusRequester(usernameFocus)
                            .focusProperties {
                                up = serverUrlFocus
                                down = passwordFocus
                            }
                    )

                    PlaylistInputField(
                        label = stringResource(R.string.field_password),
                        value = password,
                        onValueChange = {
                            password = it
                            passwordError = null
                        },
                        error = passwordError,
                        forceLtrInput = true,
                        isPassword = true,
                        passwordVisible = passwordVisible,
                        onTogglePasswordVisibility = { passwordVisible = !passwordVisible },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            autoCorrectEnabled = false,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                keyboardController?.hide()
                                runCatching { epgFocus.requestFocus() }
                            }
                        ),
                        fieldModifier = Modifier
                            .focusRequester(passwordFocus)
                            .focusProperties {
                                up = usernameFocus
                                down = epgFocus
                            }
                    )
                }

                PlaylistInputField(
                    label = stringResource(R.string.field_epg_url),
                    value = epgUrl,
                    onValueChange = { epgUrl = it },
                    error = null,
                    forceLtrInput = true,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Uri,
                        autoCorrectEnabled = false,
                        imeAction = ImeAction.Next
                    ),
                    keyboardActions = KeyboardActions(
                        onNext = {
                            keyboardController?.hide()
                            runCatching { userAgentFocus.requestFocus() }
                        }
                    ),
                    fieldModifier = Modifier
                        .focusRequester(epgFocus)
                        .focusProperties {
                            up = if (mode == PlaylistMode.M3U) m3uUrlFocus else passwordFocus
                            down = userAgentFocus
                        }
                )

                PlaylistInputField(
                    label = "User-Agent (اختیاری)",
                    value = userAgent,
                    onValueChange = { userAgent = it },
                    error = null,
                    forceLtrInput = true,
                    keyboardOptions = KeyboardOptions(
                        autoCorrectEnabled = false,
                        imeAction = ImeAction.Done
                    ),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            keyboardController?.hide()
                            runCatching { saveFocus.requestFocus() }
                        }
                    ),
                    fieldModifier = Modifier
                        .focusRequester(userAgentFocus)
                        .focusProperties {
                            up = epgFocus
                            down = saveFocus
                        }
                )

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                                    TvActionButton(
                        text = stringResource(R.string.action_save),
                        isPrimary = true,
                        onClick = ::handleSave,
                        modifier = Modifier
                            .focusRequester(saveFocus)
                            .focusProperties {
                                up = userAgentFocus
                                down = saveFocus
                            }
                    )

                    TvActionButton(
                        text = stringResource(R.string.action_cancel),
                        isPrimary = false,
                        onClick = onBackClick,
                        modifier = Modifier
                            .focusRequester(cancelFocus)
                            .focusProperties {
                                up = userAgentFocus
                                down = cancelFocus
                            }
                    )
                }
            }
        }
    }
}


private fun validateRequired(value: String): ValidationError? {
    return if (value.trim().isEmpty()) ValidationError.EMPTY_FIELD else null
}

private fun validateHttpUrl(value: String): ValidationError? {
    val trimmed = value.trim()
    return when {
        trimmed.isEmpty() -> ValidationError.EMPTY_FIELD
        !trimmed.startsWith("http://", ignoreCase = true) &&
            !trimmed.startsWith("https://", ignoreCase = true) -> ValidationError.INVALID_URL
        else -> null
    }
}


/** آدرس EPG اختیاری است؛ فقط آدرس http/https معتبر ذخیره می‌شود. */
private fun cleanEpgUrl(raw: String): String {
    val t = raw.trim()
    return if (t.startsWith("http://", ignoreCase = true) || t.startsWith("https://", ignoreCase = true)) t else ""
}
