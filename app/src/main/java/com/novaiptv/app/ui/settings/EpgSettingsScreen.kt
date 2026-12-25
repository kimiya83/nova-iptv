package com.novaiptv.app.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.CheckBoxOutlineBlank
import androidx.compose.ui.platform.LocalConfiguration
import java.util.Locale
import com.novaiptv.app.R
import com.novaiptv.app.data.epg.EpgSourcesPrefs
import com.novaiptv.app.localization.LocaleFormatter
import com.novaiptv.app.ui.components.NovaPillButton
import com.novaiptv.app.ui.theme.NovaBackground
import com.novaiptv.app.ui.theme.NovaBorderSubtle
import com.novaiptv.app.ui.theme.NovaCyanBright
import com.novaiptv.app.ui.theme.NovaError
import com.novaiptv.app.ui.theme.NovaSurface
import com.novaiptv.app.ui.theme.NovaTextPrimary
import com.novaiptv.app.ui.theme.NovaTextSecondary

/**
 * صفحه تنظیمات منابع EPG: امکان وارد کردن هم‌زمان چند نشانی XMLTV،
 * اولویت‌بندی و حذف آن‌ها و باز کردن مستقیم راهنمای برنامه‌ها.
 */
@Composable
fun EpgSettingsScreen(
    onOpenGuide: () -> Unit
) {
    val context = LocalContext.current
    val prefsVersion = EpgSourcesPrefs.version
    val sources = remember(prefsVersion) { EpgSourcesPrefs.getUrls(context) }
    val enabledPresets = remember(prefsVersion) { EpgSourcesPrefs.enabledPresets(context) }
    val locale = LocalConfiguration.current.locales[0]

    var input by remember { mutableStateOf("") }
    var feedback by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }
    val guideFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        runCatching { guideFocus.requestFocus() }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(NovaBackground)
            .safeDrawingPadding()
            .padding(horizontal = 40.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Schedule,
                contentDescription = null,
                tint = NovaCyanBright,
                modifier = Modifier.size(32.dp)
            )
            Text(
                text = stringResource(R.string.epg_sources_title),
                color = NovaTextPrimary,
                fontSize = 26.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.weight(1f)
            )
            NovaPillButton(
                icon = Icons.Outlined.Schedule,
                text = stringResource(R.string.epg_sources_open_guide),
                onClick = onOpenGuide,
                modifier = Modifier
                    .focusRequester(guideFocus)
                    .testTag("epg_open_guide_button")
            )
        }

        Text(
            text = stringResource(R.string.epg_sources_priority_note),
            color = NovaTextSecondary,
            fontSize = 14.sp
        )

        Text(
            text = stringResource(R.string.epg_presets_title),
            color = NovaTextPrimary,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold
        )
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp)
        ) {
            items(EpgSourcesPrefs.presets, key = { it }) { code ->
                // کد کشور بریتانیا در جاوا GB است
                val country = Locale("", if (code == "uk") "GB" else code.uppercase(Locale.US))
                NovaPillButton(
                    icon = if (code in enabledPresets) Icons.Outlined.CheckBox
                    else Icons.Outlined.CheckBoxOutlineBlank,
                    text = country.getDisplayCountry(locale),
                    onClick = { EpgSourcesPrefs.togglePreset(context, code) },
                    modifier = Modifier.testTag("epg_preset_$code")
                )
            }
        }

        // ورودی چندخطی تا کاربر بتواند یک یا چند آدرس EPG را با خط جدید یا کاما اضافه کند
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = {
                    input = it
                    feedback = null
                },
                label = {
                    Text(
                        text = stringResource(R.string.epg_sources_hint),
                        color = NovaTextSecondary,
                        fontSize = 13.sp
                    )
                },
                placeholder = {
                    Text(
                        text = stringResource(R.string.epg_sources_placeholder),
                        color = NovaTextSecondary.copy(alpha = 0.6f)
                    )
                },
                textStyle = TextStyle(
                    color = NovaTextPrimary,
                    fontSize = 15.sp,
                    textDirection = TextDirection.Ltr
                ),
                minLines = 2,
                maxLines = 4,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = NovaCyanBright,
                    unfocusedBorderColor = NovaBorderSubtle,
                    focusedContainerColor = NovaSurface,
                    unfocusedContainerColor = NovaSurface,
                    cursorColor = NovaCyanBright
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("epg_sources_input")
            )
            Button(
                onClick = {
                    val added = EpgSourcesPrefs.addUrls(context, input)
                    if (added > 0) {
                        input = ""
                        isError = false
                        feedback = context.getString(
                            R.string.epg_sources_added_count,
                            LocaleFormatter.formatNumber(context, added)
                        )
                    } else {
                        isError = true
                        feedback = context.getString(R.string.epg_sources_invalid)
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = NovaCyanBright,
                    contentColor = Color.Black
                ),
                modifier = Modifier
                    .height(52.dp)
                    .testTag("epg_sources_add_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Add,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.epg_sources_add),
                    fontWeight = FontWeight.Bold
                )
            }
        }

        feedback?.let { msg ->
            Text(
                text = msg,
                color = if (isError) NovaError else NovaCyanBright,
                fontSize = 14.sp
            )
        }

        if (sources.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(
                        R.string.epg_sources_count,
                        LocaleFormatter.formatNumber(context, sources.size)
                    ),
                    color = NovaTextSecondary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f)
                )
                NovaPillButton(
                    icon = Icons.Outlined.DeleteSweep,
                    text = stringResource(R.string.epg_sources_clear),
                    onClick = {
                        EpgSourcesPrefs.clear(context)
                        feedback = null
                    },
                    modifier = Modifier.testTag("epg_sources_clear_button")
                )
            }
        }

        if (sources.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(NovaSurface)
                    .border(1.dp, NovaBorderSubtle, RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.epg_sources_empty),
                    color = NovaTextSecondary,
                    fontSize = 16.sp
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 4.dp)
            ) {
                itemsIndexed(sources, key = { _, url -> url }) { index, url ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(NovaSurface)
                            .border(1.dp, NovaBorderSubtle, RoundedCornerShape(12.dp))
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = LocaleFormatter.formatNumber(context, index + 1),
                            color = NovaCyanBright,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.width(28.dp)
                        )
                        Text(
                            text = url,
                            color = NovaTextPrimary,
                            fontSize = 14.sp,
                            style = TextStyle(textDirection = TextDirection.Ltr),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (index > 0) {
                            IconButton(
                                onClick = { EpgSourcesPrefs.moveUp(context, index) },
                                modifier = Modifier.testTag("epg_source_up_$index")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ArrowUpward,
                                    contentDescription = stringResource(R.string.epg_sources_move_up),
                                    tint = NovaCyanBright
                                )
                            }
                        }
                        IconButton(
                            onClick = { EpgSourcesPrefs.removeUrl(context, url) },
                            modifier = Modifier.testTag("epg_source_remove_$index")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Delete,
                                contentDescription = stringResource(R.string.epg_sources_remove),
                                tint = NovaError
                            )
                        }
                    }
                }
            }
        }
    }
}
