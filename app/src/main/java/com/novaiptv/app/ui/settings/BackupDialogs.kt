package com.novaiptv.app.ui.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.novaiptv.app.R
import com.novaiptv.app.data.backup.BackupFileEntry
import com.novaiptv.app.data.backup.BackupSection
import com.novaiptv.app.data.backup.BackupSummary
import com.novaiptv.app.data.backup.ProjectBackupInfo
import com.novaiptv.app.ui.components.novaFocusSurface

/** دیالوگ انتخاب یکی از فایل‌های پشتیبان موجود در پوشه عمومی Download با ریموت تلویزیون. */
@Composable
internal fun DownloadFilePickerDialog(
    files: List<BackupFileEntry>,
    onSelect: (BackupFileEntry) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = BackupBgBottom,
        titleContentColor = Color.White,
        textContentColor = BackupTextSecondary,
        title = {
            Text(
                text = stringResource(R.string.backup_pick_file_title),
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp
            )
        },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(
                    items = files,
                    key = { "${it.name}_${it.lastModified}_${it.sizeBytes}" }
                ) { entry ->
                    val interaction = remember { MutableInteractionSource() }
                    val shape = RoundedCornerShape(10.dp)
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .novaFocusSurface(
                                interactionSource = interaction,
                                shape = shape,
                                unfocusedContainerColor = BackupCard,
                                unfocusedBorderColor = BackupCardBorder,
                                onClick = { onSelect(entry) }
                            )
                            .testTag("backup_file_item_${entry.name}"),
                        shape = shape,
                        color = Color.Transparent
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = entry.name,
                                color = Color.White,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${formatBackupDate(entry.lastModified)} · ${formatByteSize(entry.sizeBytes)}",
                                color = BackupTextSecondary,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("backup_file_picker_cancel")
            ) {
                Text(stringResource(R.string.action_cancel), color = BackupCyan)
            }
        }
    )
}

/** دیالوگ پیش‌نمایش پشتیبان و انتخاب بخش‌ها پیش از بازنویسی داده‌ها. */
@Composable
internal fun SelectiveRestoreDialog(
    summary: BackupSummary,
    onConfirm: (Set<BackupSection>) -> Unit,
    onDismiss: () -> Unit
) {
    val available = remember(summary) {
        BackupSection.entries.filter { it in summary.sections }
    }
    var selected by remember(summary) {
        mutableStateOf(available.toSet())
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = BackupBgBottom,
        titleContentColor = Color.White,
        textContentColor = BackupTextSecondary,
        title = {
            Text(
                text = stringResource(R.string.backup_restore_preview_title),
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BackupSummaryLines(summary)
                HorizontalDivider(color = BackupCardBorder, modifier = Modifier.padding(vertical = 4.dp))
                Text(
                    text = stringResource(R.string.backup_restore_select_sections),
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(
                        onClick = { selected = available.toSet() },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(stringResource(R.string.backup_select_all), color = BackupCyan)
                    }
                    TextButton(
                        onClick = { selected = emptySet() },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(stringResource(R.string.backup_select_none), color = BackupTextSecondary)
                    }
                }
                available.forEach { section ->
                    val checked = section in selected
                    val interaction = remember { MutableInteractionSource() }
                    val shape = RoundedCornerShape(8.dp)
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .novaFocusSurface(
                                interactionSource = interaction,
                                shape = shape,
                                unfocusedContainerColor = BackupCard,
                                unfocusedBorderColor = if (checked) BackupCyan.copy(alpha = 0.5f) else BackupCardBorder,
                                onClick = {
                                    selected = if (checked) selected - section else selected + section
                                }
                            )
                            .testTag("backup_section_toggle_${section.name.lowercase()}"),
                        shape = shape,
                        color = Color.Transparent
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = null,
                                colors = CheckboxDefaults.colors(
                                    checkedColor = BackupCyan,
                                    uncheckedColor = BackupTextSecondary,
                                    checkmarkColor = BackupBgTop
                                )
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = stringResource(backupSectionLabelRes(section)),
                                color = Color.White,
                                fontSize = 14.sp
                            )
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.backup_safety_backup_notice),
                    color = BackupWarning,
                    fontSize = 12.sp
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(selected) },
                enabled = selected.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = BackupCyan,
                    contentColor = BackupBgTop
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("backup_confirm_restore_button")
            ) {
                Text(
                    text = stringResource(R.string.backup_confirm_restore_action),
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("backup_restore_cancel_button")
            ) {
                Text(stringResource(R.string.action_cancel), color = BackupTextSecondary)
            }
        }
    )
}

/** دیالوگ نمایش اطلاعات و مشخصات یک فایل پشتیبان. */
@Composable
internal fun BackupInfoDialog(
    summary: BackupSummary,
    fileName: String,
    canUnlockWithPassword: Boolean,
    onUnlock: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = BackupBgBottom,
        titleContentColor = Color.White,
        textContentColor = BackupTextSecondary,
        title = {
            Text(
                text = stringResource(R.string.backup_info_dialog_title),
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (fileName.isNotBlank()) {
                    InfoRow(stringResource(R.string.backup_info_file), fileName)
                }
                BackupSummaryLines(summary)
                if (!summary.isUnlocked) {
                    Text(
                        text = stringResource(R.string.backup_info_locked_note),
                        color = BackupWarning,
                        fontSize = 12.sp
                    )
                }
            }
        },
        confirmButton = {
            if (canUnlockWithPassword && !summary.isUnlocked) {
                Button(
                    onClick = onUnlock,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = BackupCyan,
                        contentColor = BackupBgTop
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("backup_info_unlock_button")
                ) {
                    Text(stringResource(R.string.backup_info_unlock_action), fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("backup_info_close_button")
            ) {
                Text(stringResource(R.string.backup_close), color = BackupCyan)
            }
        }
    )
}

@Composable
private fun BackupSummaryLines(summary: BackupSummary) {
    InfoRow(stringResource(R.string.backup_info_format), "${summary.format} (v${summary.version})")
    if (summary.appVersion.isNotBlank()) {
        InfoRow(stringResource(R.string.backup_info_app_version), summary.appVersion)
    }
    InfoRow(stringResource(R.string.backup_info_date), formatBackupDate(summary.createdAt))
    InfoRow(stringResource(R.string.backup_info_size), formatByteSize(summary.sizeBytes))
    InfoRow(
        stringResource(R.string.backup_info_encryption),
        stringResource(if (summary.encrypted) R.string.backup_info_encrypted_yes else R.string.backup_info_encrypted_no)
    )
    if (summary.isUnlocked || summary.playlistCount > 0 || summary.favoriteCount > 0 || summary.historyCount > 0) {
        InfoRow(stringResource(R.string.backup_info_playlists), summary.playlistCount.toString())
        InfoRow(stringResource(R.string.backup_info_favorites), summary.favoriteCount.toString())
        InfoRow(stringResource(R.string.backup_info_history), summary.historyCount.toString())
        InfoRow(stringResource(R.string.backup_info_edits), summary.editsCount.toString())
    }
    if (summary.language.isNotBlank()) {
        InfoRow(stringResource(R.string.backup_info_language), summary.language.uppercase())
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, color = BackupTextSecondary, fontSize = 13.sp)
        Spacer(Modifier.width(12.dp))
        Text(value, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    }
}

/** توضیح مجوز دسترسی به همه فایل‌ها در اندروید ۱۱+ وقتی دستگاه انتخابگر فایل ندارد. */
@Composable
internal fun AllFilesPermissionDialog(
    hasLocalMediaStoreBackups: Boolean,
    onOpenSettings: () -> Unit,
    onContinueWithoutPermission: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = BackupBgBottom,
        titleContentColor = Color.White,
        textContentColor = BackupTextSecondary,
        title = {
            Text(
                text = stringResource(R.string.backup_all_files_title),
                fontWeight = FontWeight.Bold,
                fontSize = 19.sp
            )
        },
        text = {
            Text(
                text = stringResource(R.string.backup_all_files_message),
                fontSize = 14.sp,
                lineHeight = 20.sp
            )
        },
        confirmButton = {
            Button(
                onClick = onOpenSettings,
                colors = ButtonDefaults.buttonColors(
                    containerColor = BackupCyan,
                    contentColor = BackupBgTop
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("backup_all_files_open_settings")
            ) {
                Text(stringResource(R.string.backup_all_files_grant), fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (hasLocalMediaStoreBackups) {
                    OutlinedButton(
                        onClick = onContinueWithoutPermission,
                        border = BorderStroke(1.dp, BackupCardBorder),
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(stringResource(R.string.backup_all_files_skip), color = Color.White)
                    }
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text(stringResource(R.string.action_cancel), color = BackupTextSecondary)
                }
            }
        }
    )
}

/** دیالوگ پیش‌نمایش و تأیید بازنویسی هنگام بازیابی پروژه اندروید استودیو. */
@Composable
internal fun ProjectRestoreConfirmDialog(
    info: ProjectBackupInfo,
    createSafetyZip: Boolean,
    onToggleSafetyZip: (Boolean) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = BackupBgBottom,
        titleContentColor = Color.White,
        textContentColor = BackupTextSecondary,
        title = {
            Text(
                text = stringResource(R.string.project_restore_preview_title),
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                InfoRow(stringResource(R.string.project_info_files), info.fileCount.toString())
                InfoRow(stringResource(R.string.backup_info_size), formatByteSize(info.totalBytes))
                InfoRow(
                    stringResource(R.string.project_info_gradle),
                    stringResource(if (info.hasGradle) R.string.backup_yes else R.string.backup_no)
                )
                InfoRow(
                    stringResource(R.string.project_info_manifest),
                    stringResource(if (info.hasManifest) R.string.backup_yes else R.string.backup_no)
                )
                if (info.topLevelEntries.isNotEmpty()) {
                    HorizontalDivider(color = BackupCardBorder, modifier = Modifier.padding(vertical = 4.dp))
                    Text(
                        text = stringResource(R.string.project_info_top_level),
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = info.topLevelEntries.joinToString(", "),
                        color = BackupTextSecondary,
                        fontSize = 12.sp
                    )
                }
                Spacer(Modifier.height(4.dp))
                val interaction = remember { MutableInteractionSource() }
                val shape = RoundedCornerShape(8.dp)
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .novaFocusSurface(
                            interactionSource = interaction,
                            shape = shape,
                            unfocusedContainerColor = BackupCard,
                            unfocusedBorderColor = BackupCardBorder,
                            onClick = { onToggleSafetyZip(!createSafetyZip) }
                        )
                        .testTag("project_safety_zip_toggle"),
                    shape = shape,
                    color = Color.Transparent
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = createSafetyZip,
                            onCheckedChange = null,
                            colors = CheckboxDefaults.colors(
                                checkedColor = BackupCyan,
                                uncheckedColor = BackupTextSecondary,
                                checkmarkColor = BackupBgTop
                            )
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.project_safety_backup_option),
                            color = Color.White,
                            fontSize = 13.sp
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.project_restore_warning),
                    color = BackupWarning,
                    fontSize = 12.sp
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = BackupCyan,
                    contentColor = BackupBgTop
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("project_confirm_restore_button")
            ) {
                Text(
                    text = stringResource(R.string.project_choose_target_and_restore),
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(stringResource(R.string.action_cancel), color = BackupTextSecondary)
            }
        }
    )
}
