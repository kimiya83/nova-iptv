package com.novaiptv.app

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.FormatListBulleted
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.OndemandVideo
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.novaiptv.app.ui.components.NovaIconButton
import com.novaiptv.app.ui.components.NovaPillButton
import com.novaiptv.app.ui.components.NovaTile
import com.novaiptv.app.ui.theme.NovaBackground
import com.novaiptv.app.ui.theme.NovaBackgroundElevated
import com.novaiptv.app.ui.theme.NovaCyan
import com.novaiptv.app.ui.theme.NovaIptvTheme
import com.novaiptv.app.ui.theme.NovaTextPrimary
import com.novaiptv.app.ui.theme.NovaTextSecondary

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            NovaIptvTheme {
                ComponentPreviewScreen()
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ComponentPreviewScreen() {
    val addPlaylistLabel = stringResource(R.string.action_add_playlist)
    val liveStreamLabel = stringResource(R.string.tile_live_stream)
    val tvGuideLabel = stringResource(R.string.nav_tv_guide)

    var lastSelectedLabel by remember { mutableStateOf<String?>(null) }
    val initialTileFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        initialTileFocus.requestFocus()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        NovaBackground,
                        NovaBackgroundElevated,
                        NovaBackground
                    )
                )
            )
            .safeDrawingPadding()
            .padding(horizontal = 32.dp, vertical = 24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = stringResource(R.string.preview_title),
                style = MaterialTheme.typography.headlineMedium,
                color = NovaTextPrimary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.preview_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = NovaTextSecondary
            )

            Spacer(modifier = Modifier.height(32.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(28.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterVertically),
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                NovaPillButton(
                    icon = Icons.Outlined.Add,
                    text = addPlaylistLabel,
                    onClick = { lastSelectedLabel = addPlaylistLabel }
                )

                NovaTile(
                    icon = Icons.Outlined.OndemandVideo,
                    label = liveStreamLabel,
                    onClick = { lastSelectedLabel = liveStreamLabel },
                    modifier = Modifier.focusRequester(initialTileFocus)
                )

                NovaIconButton(
                    icon = Icons.AutoMirrored.Outlined.FormatListBulleted,
                    label = tvGuideLabel,
                    onClick = { lastSelectedLabel = tvGuideLabel }
                )
            }

            Spacer(modifier = Modifier.height(32.dp))

            val statusText = lastSelectedLabel?.let { selected ->
                stringResource(R.string.preview_last_action, selected)
            } ?: stringResource(R.string.preview_none_selected)

            Text(
                text = statusText,
                style = MaterialTheme.typography.bodyLarge,
                color = if (lastSelectedLabel != null) NovaCyan else NovaTextSecondary
            )
        }
    }
}
