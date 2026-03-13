package com.example.quranicthreads.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.quranicthreads.data.model.ArabicFontSizeOption
import com.example.quranicthreads.data.model.ReaderSettings
import com.example.quranicthreads.data.backup.AppBackup
import com.example.quranicthreads.data.repository.QuranAudioRepository
import com.example.quranicthreads.ui.components.AppIconButton
import com.example.quranicthreads.ui.components.AppButton
import com.example.quranicthreads.ui.components.BtnVariant
import com.example.quranicthreads.ui.components.StudyConfirmDialog
import com.example.quranicthreads.ui.theme.AppType
import com.example.quranicthreads.ui.theme.LocalAppColors
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuranSettingsSheet(
    visible: Boolean,
    settings: ReaderSettings,
    previewArabic: String,
    previewTranslation: String,
    audioRepository: QuranAudioRepository,
    onClose: () -> Unit,
    onFontSizeSelected: (ArabicFontSizeOption) -> Unit,
    onShowTranslationChanged: (Boolean) -> Unit,
    onTajweedChanged: (Boolean) -> Unit,
    onExportBackup: suspend (android.net.Uri) -> Result<Unit>,
    onReadBackup: suspend (android.net.Uri) -> Result<AppBackup>,
    onRestoreBackup: suspend (AppBackup) -> Result<Unit>,
    onBackupRestored: () -> Unit,
) {
    if (!visible) return

    val C = LocalAppColors.current
    val coroutineScope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { true },
    )
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var statusIsError by remember { mutableStateOf(false) }
    var pendingRestore by remember { mutableStateOf<AppBackup?>(null) }
    var busyAction by remember { mutableStateOf<String?>(null) }
    var alertMessage by remember { mutableStateOf<String?>(null) }
    var showAudioDownloads by remember { mutableStateOf(false) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch {
                busyAction = "export"
                val result = onExportBackup(uri)
                busyAction = null
                result.onSuccess {
                    statusIsError = false
                    statusMessage = "Backup exported successfully."
                }.onFailure { throwable ->
                    statusIsError = true
                    statusMessage = throwable.message ?: "Could not export backup."
                    alertMessage = statusMessage
                }
            }
        }
    }

    val restoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch {
                busyAction = "read"
                val result = onReadBackup(uri)
                busyAction = null
                result.onSuccess { backup ->
                    pendingRestore = backup
                }.onFailure { throwable ->
                    statusIsError = true
                    statusMessage = throwable.message ?: "Could not read that backup file."
                    alertMessage = statusMessage
                }
            }
        }
    }

    fun dismissSheet() {
        coroutineScope.launch {
            sheetState.hide()
            onClose()
        }
    }

    ModalBottomSheet(
        onDismissRequest = ::dismissSheet,
        sheetState = sheetState,
        containerColor = C.bg,
        contentColor = C.textPrimary,
        scrimColor = C.bg.copy(alpha = 0.44f),
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        tonalElevation = 0.dp,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 8.dp, bottom = 2.dp)
                    .width(36.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(C.borderMid),
            )
        },
    ) {
        QuranSettingsContent(
            settings = settings,
            previewArabic = previewArabic,
            previewTranslation = previewTranslation,
            onOpenAudioDownloads = { showAudioDownloads = true },
            onClose = ::dismissSheet,
            onFontSizeSelected = onFontSizeSelected,
            onShowTranslationChanged = onShowTranslationChanged,
            onTajweedChanged = onTajweedChanged,
            onExportBackup = {
                exportLauncher.launch(defaultBackupFileName())
            },
            onRestoreBackup = {
                restoreLauncher.launch(arrayOf("application/json", "text/plain"))
            },
            backupStatusMessage = statusMessage,
            backupStatusIsError = statusIsError,
            backupBusyAction = busyAction,
        )
    }

    AudioDownloadsSheet(
        visible = showAudioDownloads,
        audioRepository = audioRepository,
        onDismiss = { showAudioDownloads = false },
    )

    pendingRestore?.let { backup ->
        StudyConfirmDialog(
            title = "Restore backup?",
            message = "Restoring this backup will replace current app data on this device.",
            confirmLabel = "Restore",
            onConfirm = {
                coroutineScope.launch {
                    busyAction = "restore"
                    val result = onRestoreBackup(backup)
                    busyAction = null
                    pendingRestore = null
                    result.onSuccess {
                        statusIsError = false
                        statusMessage = "Backup restored successfully."
                        onBackupRestored()
                    }.onFailure { throwable ->
                        statusIsError = true
                        statusMessage = throwable.message ?: "Could not restore that backup."
                        alertMessage = statusMessage
                    }
                }
            },
            onDismiss = { pendingRestore = null },
        )
    }

    alertMessage?.let { message ->
        StudyConfirmDialog(
            title = "Backup error",
            message = message,
            confirmLabel = "OK",
            dismissLabel = "Close",
            onConfirm = { alertMessage = null },
            onDismiss = { alertMessage = null },
        )
    }
}

@Composable
private fun QuranSettingsContent(
    settings: ReaderSettings,
    previewArabic: String,
    previewTranslation: String,
    onOpenAudioDownloads: () -> Unit,
    onClose: () -> Unit,
    onFontSizeSelected: (ArabicFontSizeOption) -> Unit,
    onShowTranslationChanged: (Boolean) -> Unit,
    onTajweedChanged: (Boolean) -> Unit,
    onExportBackup: () -> Unit,
    onRestoreBackup: () -> Unit,
    backupStatusMessage: String?,
    backupStatusIsError: Boolean,
    backupBusyAction: String?,
) {
    val C = LocalAppColors.current
    val sectionShape = RoundedCornerShape(16.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .heightIn(max = 520.dp)
            .padding(bottom = 8.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 15.dp)
                .padding(top = 6.dp, bottom = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Settings",
                style = AppType.threadDetailTitle,
                color = C.textPrimary,
            )
            AppIconButton(onClick = onClose) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "Close settings",
                    tint = C.textSecondary,
                    modifier = Modifier.size(14.dp),
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Box(
                    modifier = Modifier
                        .padding(horizontal = 15.dp)
                        .clip(sectionShape)
                        .background(C.surface)
                        .border(1.dp, C.borderSoft, sectionShape)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                            Text(
                                text = previewArabic,
                                style = AppType.arabicAyah(settings.fontSize).copy(textDirection = TextDirection.ContentOrRtl),
                                color = C.textPrimary,
                                textAlign = TextAlign.Center,
                                lineHeight = settings.fontSize.textSize * 1.55f,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = previewTranslation,
                            style = AppType.secondaryText,
                            color = C.textBody,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }

            item {
                Column(modifier = Modifier.padding(horizontal = 15.dp)) {
                    Text(
                        text = "ARABIC FONT SIZE",
                        style = AppType.sectionHeader,
                        color = C.sectionLabel,
                        modifier = Modifier.padding(bottom = 8.dp),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ArabicFontSizeOption.entries.forEach { option ->
                            val selected = option == settings.fontSize
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (selected) C.primary else C.surface)
                                    .border(
                                        width = 1.dp,
                                        color = if (selected) C.primary else C.borderSoft,
                                        shape = RoundedCornerShape(14.dp),
                                    )
                                    .clickable { onFontSizeSelected(option) }
                                    .padding(vertical = 14.dp),
                            ) {
                                Text(
                                    text = option.label,
                                    style = AppType.secondaryText,
                                    color = if (selected) C.bg else C.textSecondary,
                                    modifier = Modifier
                                        .align(Alignment.Center)
                                        .padding(horizontal = 4.dp),
                                )
                            }
                        }
                    }
                }
            }

            item {
                SettingsActionCard(
                    title = "Audio Downloads",
                    subtitle = "Choose a reciter and download surahs for offline playback",
                    actionLabel = "Open",
                    onClick = onOpenAudioDownloads,
                )
            }

            item {
                SettingsToggleCard(
                    title = "Show Translation",
                    subtitle = "Display translation under each ayah",
                    checked = settings.showTranslation,
                    onCheckedChange = onShowTranslationChanged,
                )
            }

            item {
                SettingsToggleCard(
                    title = "Tajweed",
                    subtitle = "Apply tajweed color overlay to Arabic text",
                    checked = settings.tajweedEnabled,
                    onCheckedChange = onTajweedChanged,
                )
            }

            item {
                BackupRestoreCard(
                    onExportBackup = onExportBackup,
                    onRestoreBackup = onRestoreBackup,
                    statusMessage = backupStatusMessage,
                    statusIsError = backupStatusIsError,
                    busyAction = backupBusyAction,
                )
            }

            item { Spacer(Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun BackupRestoreCard(
    onExportBackup: () -> Unit,
    onRestoreBackup: () -> Unit,
    statusMessage: String?,
    statusIsError: Boolean,
    busyAction: String?,
) {
    val C = LocalAppColors.current
    val shape = RoundedCornerShape(16.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 15.dp)
            .clip(shape)
            .background(C.surface)
            .border(1.dp, C.borderSoft, shape)
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Text(
            text = "BACKUP & RESTORE",
            style = AppType.sectionHeader,
            color = C.sectionLabel,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Export or restore all local reflections, bookmarks, tags, reading progress, and reader settings.",
            style = AppType.bodyText,
            color = C.textBody,
            lineHeight = AppType.bodyText.fontSize * 1.52f,
        )
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AppButton(
                label = if (busyAction == "export") "Exporting..." else "Export Backup",
                variant = BtnVariant.Ghost,
                small = true,
                onClick = onExportBackup,
            )
            AppButton(
                label = if (busyAction == "read" || busyAction == "restore") "Restoring..." else "Restore Backup",
                variant = BtnVariant.Filled,
                small = true,
                onClick = onRestoreBackup,
            )
        }
        if (statusMessage != null) {
            Spacer(Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (statusIsError) C.roseDim else C.primaryDim)
                    .border(
                        1.dp,
                        if (statusIsError) C.rose.copy(alpha = 0.28f) else C.primaryBorder,
                        RoundedCornerShape(12.dp),
                    )
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Text(
                    text = statusMessage,
                    style = AppType.bodyText,
                    color = if (statusIsError) C.rose else C.primaryText,
                    lineHeight = AppType.bodyText.fontSize * 1.45f,
                )
            }
        }
    }
}

@Composable
private fun SettingsToggleCard(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    val C = LocalAppColors.current
    val shape = RoundedCornerShape(16.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 15.dp)
            .clip(shape)
            .background(C.surface)
            .border(1.dp, C.borderSoft, shape)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = AppType.cardSubtitle,
                color = C.textPrimary,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = AppType.secondaryText,
                color = C.textSecondary,
            )
        }

        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = C.surface,
                checkedTrackColor = C.primary,
                uncheckedThumbColor = C.textMuted,
                uncheckedTrackColor = C.surfaceRaised,
                uncheckedBorderColor = C.borderSoft,
                checkedBorderColor = C.primary,
            ),
        )
    }
}

@Composable
private fun SettingsActionCard(
    title: String,
    subtitle: String,
    actionLabel: String,
    onClick: () -> Unit,
) {
    val C = LocalAppColors.current
    val shape = RoundedCornerShape(16.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 15.dp)
            .clip(shape)
            .background(C.surface)
            .border(1.dp, C.borderSoft, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = AppType.cardSubtitle,
                color = C.textPrimary,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = AppType.secondaryText,
                color = C.textSecondary,
            )
        }

        AppButton(
            label = actionLabel,
            variant = BtnVariant.Ghost,
            small = true,
            onClick = onClick,
        )
    }
}

private fun defaultBackupFileName(): String {
    val formatter = SimpleDateFormat("yyyy-MM-dd_HH-mm", Locale.US)
    return "quran_study_backup_${formatter.format(Date())}.json"
}
