package com.novaiptv.app.ui.history

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.novaiptv.app.R
import com.novaiptv.app.ui.components.NovaPillButton
import com.novaiptv.app.ui.theme.NovaBackgroundElevated
import com.novaiptv.app.ui.theme.NovaTextPrimary
import com.novaiptv.app.ui.theme.NovaTextSecondary
import com.novaiptv.app.ui.theme.nova

private val NeonCyanAccent get() = nova(0xFF00E5FF)

@Composable
internal fun ClearHistoryDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val cancelFocus = remember { FocusRequester() }
    val confirmFocus = remember { FocusRequester() }
    val dialogShape = RoundedCornerShape(20.dp)

    LaunchedEffect(Unit) {
        runCatching { cancelFocus.requestFocus() }
    }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .clip(dialogShape)
                .background(NovaBackgroundElevated)
                .border(
                    width = 1.5.dp,
                    color = NeonCyanAccent.copy(alpha = 0.6f),
                    shape = dialogShape
                )
                .padding(horizontal = 28.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = stringResource(R.string.history_clear_title),
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.Bold
                ),
                color = NovaTextPrimary
            )

            Text(
                text = stringResource(R.string.history_clear_message),
                style = MaterialTheme.typography.bodyLarge,
                color = NovaTextSecondary
            )

            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically
            ) {
                NovaPillButton(
                    icon = Icons.Outlined.Close,
                    text = stringResource(R.string.action_cancel),
                    onClick = onDismiss,
                    modifier = Modifier
                        .focusRequester(cancelFocus)
                        .focusProperties {
                            up = cancelFocus
                            down = cancelFocus
                        }
                )

                NovaPillButton(
                    icon = Icons.Outlined.DeleteOutline,
                    text = stringResource(R.string.action_delete),
                    onClick = onConfirm,
                    modifier = Modifier
                        .focusRequester(confirmFocus)
                        .focusProperties {
                            up = confirmFocus
                            down = confirmFocus
                        }
                )
            }
        }
    }
}
