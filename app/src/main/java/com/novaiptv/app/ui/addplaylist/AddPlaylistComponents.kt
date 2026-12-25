package com.novaiptv.app.ui.addplaylist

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.novaiptv.app.R
import com.novaiptv.app.data.playlist.Playlist
import com.novaiptv.app.data.playlist.PlaylistType
import com.novaiptv.app.ui.theme.NovaBackgroundElevated
import com.novaiptv.app.ui.theme.NovaError
import com.novaiptv.app.ui.theme.NovaIptvTheme
import com.novaiptv.app.ui.theme.NovaTextPrimary
import com.novaiptv.app.ui.theme.NovaTextSecondary
import com.novaiptv.app.ui.theme.nova

internal val AddPlaylistCyanAccent get() = nova(0xFF00D2EC)

@Composable
internal fun ModeChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isFocused by interactionSource.collectIsFocusedAsState()
    val shape = RoundedCornerShape(50)

    val scale by animateFloatAsState(
        targetValue = if (isFocused) 1.04f else 1f,
        label = "mode_chip_scale"
    )
    val borderColor by animateColorAsState(
        targetValue = when {
            isFocused || selected -> AddPlaylistCyanAccent
            else -> NovaTextSecondary.copy(alpha = 0.35f)
        },
        label = "mode_chip_border"
    )
    val containerColor by animateColorAsState(
        targetValue = when {
            selected && isFocused -> AddPlaylistCyanAccent.copy(alpha = 0.28f)
            selected -> AddPlaylistCyanAccent.copy(alpha = 0.18f)
            isFocused -> NovaBackgroundElevated
            else -> NovaBackgroundElevated.copy(alpha = 0.55f)
        },
        label = "mode_chip_container"
    )

    Box(
        modifier = modifier
            .scale(scale)
            .shadow(
                elevation = if (isFocused) 14.dp else 0.dp,
                shape = shape,
                ambientColor = AddPlaylistCyanAccent,
                spotColor = AddPlaylistCyanAccent
            )
            .clip(shape)
            .background(color = containerColor, shape = shape)
            .border(
                width = if (isFocused || selected) 2.dp else 1.dp,
                color = borderColor,
                shape = shape
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = Role.RadioButton,
                onClick = onClick
            )
            .padding(horizontal = 20.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = if (selected || isFocused) FontWeight.Bold else FontWeight.Medium
            ),
            color = if (selected || isFocused) AddPlaylistCyanAccent else NovaTextPrimary
        )
    }
}

@Composable
internal fun PlaylistInputField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    error: ValidationError?,
    forceLtrInput: Boolean,
    keyboardOptions: KeyboardOptions,
    keyboardActions: KeyboardActions,
    fieldModifier: Modifier = Modifier,
    isPassword: Boolean = false,
    passwordVisible: Boolean = false,
    onTogglePasswordVisibility: () -> Unit = {}
) {
    var isFocused by remember { mutableStateOf(false) }
    val fieldShape = RoundedCornerShape(14.dp)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.SemiBold
            ),
            color = if (isFocused) AddPlaylistCyanAccent else NovaTextSecondary,
            textAlign = TextAlign.Start,
            modifier = Modifier.fillMaxWidth()
        )

        val fieldContent: @Composable () -> Unit = {
            val textStyle = if (forceLtrInput) {
                MaterialTheme.typography.bodyLarge.copy(textDirection = TextDirection.Ltr)
            } else {
                MaterialTheme.typography.bodyLarge
            }

            OutlinedTextField(
                value = value,
                onValueChange = onValueChange,
                modifier = fieldModifier
                    .fillMaxWidth()
                    .shadow(
                        elevation = if (isFocused) 14.dp else 0.dp,
                        shape = fieldShape,
                        ambientColor = AddPlaylistCyanAccent,
                        spotColor = AddPlaylistCyanAccent
                    )
                    .onFocusChanged { isFocused = it.hasFocus },
                singleLine = true,
                isError = error != null,
                textStyle = textStyle,
                visualTransformation = if (isPassword && !passwordVisible) {
                    PasswordVisualTransformation()
                } else {
                    VisualTransformation.None
                },
                trailingIcon = if (isPassword) {
                    {
                        IconButton(onClick = onTogglePasswordVisibility) {
                            Icon(
                                imageVector = if (passwordVisible) {
                                    Icons.Outlined.VisibilityOff
                                } else {
                                    Icons.Outlined.Visibility
                                },
                                contentDescription = stringResource(
                                    if (passwordVisible) {
                                        R.string.password_hide
                                    } else {
                                        R.string.password_show
                                    }
                                ),
                                tint = if (isFocused) AddPlaylistCyanAccent else NovaTextSecondary
                            )
                        }
                    }
                } else {
                    null
                },
                keyboardOptions = keyboardOptions,
                keyboardActions = keyboardActions,
                shape = fieldShape,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = NovaTextPrimary,
                    unfocusedTextColor = NovaTextPrimary,
                    focusedContainerColor = NovaBackgroundElevated.copy(alpha = 0.85f),
                    unfocusedContainerColor = NovaBackgroundElevated.copy(alpha = 0.55f),
                    focusedBorderColor = AddPlaylistCyanAccent,
                    unfocusedBorderColor = NovaTextSecondary.copy(alpha = 0.35f),
                    errorBorderColor = NovaError,
                    errorContainerColor = NovaBackgroundElevated.copy(alpha = 0.65f),
                    errorTextColor = NovaTextPrimary,
                    errorCursorColor = AddPlaylistCyanAccent,
                    cursorColor = AddPlaylistCyanAccent
                )
            )
        }

        if (forceLtrInput) {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                fieldContent()
            }
        } else {
            fieldContent()
        }

        if (error != null) {
            Text(
                text = error.toErrorMessage(),
                style = MaterialTheme.typography.bodySmall.copy(
                    fontWeight = FontWeight.Medium
                ),
                color = NovaError,
                textAlign = TextAlign.Start,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
internal fun ValidationError.toErrorMessage(): String {
    return when (this) {
        ValidationError.EMPTY_FIELD -> stringResource(R.string.error_field_required)
        ValidationError.INVALID_URL -> stringResource(R.string.error_url_invalid)
    }
}

@Preview(
    name = "Add Playlist M3U - English (LTR)",
    locale = "en",
    widthDp = 960,
    heightDp = 540,
    showBackground = true
)
@Composable
private fun AddPlaylistM3uEnPreview() {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        NovaIptvTheme {
            AddPlaylistScreen(
                onBackClick = {},
                onSave = {},
                initialMode = PlaylistMode.M3U
            )
        }
    }
}

@Preview(
    name = "Add Playlist M3U - Persian (RTL)",
    locale = "fa",
    widthDp = 960,
    heightDp = 540,
    showBackground = true
)
@Composable
private fun AddPlaylistM3uFaPreview() {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        NovaIptvTheme {
            AddPlaylistScreen(
                onBackClick = {},
                onSave = {},
                initialMode = PlaylistMode.M3U
            )
        }
    }
}

@Preview(
    name = "Edit Playlist Xtream - English (LTR)",
    locale = "en",
    widthDp = 960,
    heightDp = 540,
    showBackground = true
)
@Composable
private fun EditPlaylistXtreamEnPreview() {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        NovaIptvTheme {
            AddPlaylistScreen(
                onBackClick = {},
                onSave = {},
                initialPlaylist = Playlist(
                    id = "1",
                    name = "Home Server",
                    type = PlaylistType.XTREAM,
                    serverUrl = "http://demo.example.com:8080",
                    username = "demo_user",
                    password = "secret"
                )
            )
        }
    }
}

@Preview(
    name = "Edit Playlist Xtream - Persian (RTL)",
    locale = "fa",
    widthDp = 960,
    heightDp = 540,
    showBackground = true
)
@Composable
private fun EditPlaylistXtreamFaPreview() {
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        NovaIptvTheme {
            AddPlaylistScreen(
                onBackClick = {},
                onSave = {},
                initialPlaylist = Playlist(
                    id = "1",
                    name = "سرور خانگی",
                    type = PlaylistType.XTREAM,
                    serverUrl = "http://demo.example.com:8080",
                    username = "demo_user",
                    password = "secret"
                )
            )
        }
    }
}
