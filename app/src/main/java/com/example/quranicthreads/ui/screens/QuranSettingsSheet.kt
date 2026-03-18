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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.quranicthreads.data.model.ReaderSettings
import com.example.quranicthreads.data.model.TajweedDownloadUiState
import com.example.quranicthreads.data.model.ThemePreference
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
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuranSettingsSheet(
    visible: Boolean,
    settings: ReaderSettings,
    currentTheme: ThemePreference,
    previewArabic: String,
    previewTranslation: String,
    audioRepository: QuranAudioRepository,
    onClose: () -> Unit,
    onThemeSelected: (ThemePreference) -> Unit,
    onArabicFontPercentChanged: (Int) -> Unit,
    onTranslationFontPercentChanged: (Int) -> Unit,
    onShowTranslationChanged: (Boolean) -> Unit,
    onTajweedChanged: (Boolean) -> Unit,
    tajweedDownloadState: TajweedDownloadUiState,
    onConfirmFullTajweedDownload: () -> Unit,
    onSkipFullTajweedDownload: () -> Unit,
    onDismissTajweedPrompt: () -> Unit,
    onExportBackup: suspend (android.net.Uri) -> Result<Unit>,
    onReadBackup: suspend (android.net.Uri) -> Result<AppBackup>,
    onRestoreBackup: suspend (AppBackup) -> Result<Unit>,
    onBackupRestored: () -> Unit,
    supabaseSyncViewModel: SupabaseSyncViewModel,
    onOpenSignIn: () -> Unit,
) {
    if (!visible) return

    val C = LocalAppColors.current
    val coroutineScope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { true },
    )
    var manualStatusMessage by remember { mutableStateOf<String?>(null) }
    var manualStatusIsError by remember { mutableStateOf(false) }
    var pendingRestore by remember { mutableStateOf<AppBackup?>(null) }
    var confirmCloudRestore by remember { mutableStateOf(false) }
    var busyAction by remember { mutableStateOf<String?>(null) }
    var alertMessage by remember { mutableStateOf<String?>(null) }
    var showAudioDownloads by remember { mutableStateOf(false) }
    val cloudSyncState by supabaseSyncViewModel.uiState.collectAsState()

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            coroutineScope.launch {
                busyAction = "export"
                val result = onExportBackup(uri)
                busyAction = null
                result.onSuccess {
                    manualStatusIsError = false
                    manualStatusMessage = "Backup exported successfully."
                }.onFailure { throwable ->
                    manualStatusIsError = true
                    manualStatusMessage = throwable.message ?: "Could not export backup."
                    alertMessage = manualStatusMessage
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
                    manualStatusIsError = true
                    manualStatusMessage = throwable.message ?: "Could not read that backup file."
                    alertMessage = manualStatusMessage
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
            currentTheme = currentTheme,
            previewArabic = previewArabic,
            previewTranslation = previewTranslation,
            onOpenAudioDownloads = { showAudioDownloads = true },
            onClose = ::dismissSheet,
            onThemeSelected = onThemeSelected,
            onArabicFontPercentChanged = onArabicFontPercentChanged,
            onTranslationFontPercentChanged = onTranslationFontPercentChanged,
            onShowTranslationChanged = onShowTranslationChanged,
            onTajweedChanged = onTajweedChanged,
            tajweedDownloadState = tajweedDownloadState,
            onExportBackup = {
                exportLauncher.launch(defaultBackupFileName())
            },
            onRestoreBackup = {
                restoreLauncher.launch(arrayOf("application/json", "text/plain"))
            },
            backupStatusMessage = manualStatusMessage,
            backupStatusIsError = manualStatusIsError,
            backupBusyAction = busyAction,
            cloudSyncState = cloudSyncState,
            onSignOut = supabaseSyncViewModel::signOut,
            onSyncNow = {
                if (cloudSyncState.session == null) {
                    onOpenSignIn()
                } else {
                    supabaseSyncViewModel.syncNow()
                }
            },
            onRestoreFromCloud = {
                if (cloudSyncState.session == null) {
                    onOpenSignIn()
                } else {
                    confirmCloudRestore = true
                }
            },
            onOpenSignIn = onOpenSignIn,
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
                        manualStatusIsError = false
                        manualStatusMessage = "Backup restored successfully."
                        onBackupRestored()
                    }.onFailure { throwable ->
                        manualStatusIsError = true
                        manualStatusMessage = throwable.message ?: "Could not restore that backup."
                        alertMessage = manualStatusMessage
                    }
                }
            },
            onDismiss = { pendingRestore = null },
        )
    }

    if (confirmCloudRestore) {
        StudyConfirmDialog(
            title = "Restore cloud backup?",
            message = "Restoring from cloud will replace current app data on this device with the latest cloud backup.",
            confirmLabel = "Restore",
            dismissLabel = "Cancel",
            onConfirm = {
                confirmCloudRestore = false
                supabaseSyncViewModel.restoreFromCloud(onBackupRestored)
            },
            onDismiss = { confirmCloudRestore = false },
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

    if (cloudSyncState.shouldPromptRestore) {
        StudyConfirmDialog(
            title = "Restore cloud backup?",
            message = "A cloud backup already exists for this account. Restoring will replace this device's current app data with the cloud copy. If you keep this device's data instead, auto-sync will stay paused until you explicitly confirm replacing the cloud backup.",
            confirmLabel = "Restore",
            dismissLabel = "Keep Local",
            onConfirm = {
                supabaseSyncViewModel.restoreFromCloud(onBackupRestored)
            },
            onDismiss = supabaseSyncViewModel::keepLocalDataForNow,
        )
    }

    if (cloudSyncState.shouldConfirmOverwriteCloud) {
        StudyConfirmDialog(
            title = "Replace cloud backup?",
            message = "Syncing now will replace the existing cloud backup for this account with this device's current local data. This should only be done if you're sure this device has the version you want to keep.",
            confirmLabel = "Replace Cloud",
            dismissLabel = "Cancel",
            onConfirm = supabaseSyncViewModel::confirmOverwriteCloudAndSync,
            onDismiss = supabaseSyncViewModel::dismissOverwriteCloudPrompt,
        )
    }

    if (tajweedDownloadState.shouldPromptDownload) {
        StudyConfirmDialog(
            title = "Download tajweed data?",
            message = "For the smoothest reading experience, download tajweed data once so future ayahs open much faster.",
            confirmLabel = "Download",
            dismissLabel = "Skip",
            onConfirm = onConfirmFullTajweedDownload,
            onDismiss = onSkipFullTajweedDownload,
        )
    }
}

@Composable
private fun QuranSettingsContent(
    settings: ReaderSettings,
    currentTheme: ThemePreference,
    previewArabic: String,
    previewTranslation: String,
    onOpenAudioDownloads: () -> Unit,
    onClose: () -> Unit,
    onThemeSelected: (ThemePreference) -> Unit,
    onArabicFontPercentChanged: (Int) -> Unit,
    onTranslationFontPercentChanged: (Int) -> Unit,
    onShowTranslationChanged: (Boolean) -> Unit,
    onTajweedChanged: (Boolean) -> Unit,
    tajweedDownloadState: TajweedDownloadUiState,
    onExportBackup: () -> Unit,
    onRestoreBackup: () -> Unit,
    backupStatusMessage: String?,
    backupStatusIsError: Boolean,
    backupBusyAction: String?,
    cloudSyncState: SupabaseSyncUiState,
    onSignOut: () -> Unit,
    onSyncNow: () -> Unit,
    onRestoreFromCloud: () -> Unit,
    onOpenSignIn: () -> Unit,
) {
    val C = LocalAppColors.current
    val sectionShape = RoundedCornerShape(16.dp)
    var arabicSliderValue by remember(settings.arabicFontPercent) {
        mutableFloatStateOf(settings.arabicFontPercent.toFloat())
    }
    var translationSliderValue by remember(settings.translationFontPercent) {
        mutableFloatStateOf(settings.translationFontPercent.toFloat())
    }
    val previewArabicSize = settings.arabicTextSize * (arabicSliderValue / settings.arabicFontPercent.toFloat().coerceAtLeast(1f))
    val previewTranslationSize = settings.translationTextSize * (translationSliderValue / settings.translationFontPercent.toFloat().coerceAtLeast(1f))

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight(0.88f)
            .navigationBarsPadding()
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
                                style = AppType.arabicAyah(previewArabicSize).copy(textDirection = TextDirection.ContentOrRtl),
                                color = C.textPrimary,
                                textAlign = TextAlign.Center,
                                lineHeight = previewArabicSize * 1.55f,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = previewTranslation,
                            style = AppType.bodyText.copy(fontSize = previewTranslationSize),
                            color = C.textBody,
                            textAlign = TextAlign.Center,
                            lineHeight = previewTranslationSize * 1.5f,
                        )
                    }
                }
            }

            item {
                ThemeSelectionCard(
                    currentTheme = currentTheme,
                    onThemeSelected = onThemeSelected,
                )
            }

            item {
                FontSizeSliderCard(
                    title = "ARABIC FONT SIZE",
                    subtitle = "Adjust the Arabic ayah text independently.",
                    value = arabicSliderValue,
                    onValueChange = { arabicSliderValue = it },
                    onValueChangeFinished = {
                        onArabicFontPercentChanged(arabicSliderValue.toInt())
                    },
                )
            }

            item {
                FontSizeSliderCard(
                    title = "TRANSLATION FONT SIZE",
                    subtitle = "Adjust the English translation size separately.",
                    value = translationSliderValue,
                    onValueChange = { translationSliderValue = it },
                    onValueChangeFinished = {
                        onTranslationFontPercentChanged(translationSliderValue.toInt())
                    },
                )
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

            if (tajweedDownloadState.isDownloading || tajweedDownloadState.isCacheReady) {
                item {
                    TajweedDownloadStatusCard(state = tajweedDownloadState)
                }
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

            item {
                CloudSyncCard(
                    state = cloudSyncState,
                    onSignOut = onSignOut,
                    onSyncNow = onSyncNow,
                    onRestoreFromCloud = onRestoreFromCloud,
                    onOpenSignIn = onOpenSignIn,
                )
            }

            item { Spacer(Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun ThemeSelectionCard(
    currentTheme: ThemePreference,
    onThemeSelected: (ThemePreference) -> Unit,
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
            text = "THEME",
            style = AppType.sectionHeader,
            color = C.sectionLabel,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Choose the app look you want to use across the workspace.",
            style = AppType.bodyText,
            color = C.textBody,
            lineHeight = AppType.bodyText.fontSize * 1.52f,
        )
        Spacer(Modifier.height(12.dp))

        ThemePreference.entries.forEachIndexed { index, themePreference ->
            ThemeOptionRow(
                themePreference = themePreference,
                isSelected = currentTheme == themePreference,
                onClick = { onThemeSelected(themePreference) },
            )
            if (index != ThemePreference.entries.lastIndex) {
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun ThemeOptionRow(
    themePreference: ThemePreference,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val C = LocalAppColors.current
    val shape = RoundedCornerShape(14.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(if (isSelected) C.primaryDim else C.surfaceRaised)
            .border(1.dp, if (isSelected) C.primaryBorder else C.borderSoft, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 13.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = themePreference.label,
                style = AppType.cardSubtitle,
                color = C.textPrimary,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = when (themePreference) {
                    ThemePreference.LIGHT -> "A bright reading workspace with white cards."
                    ThemePreference.DEEP_OCEAN -> "The original deep blue dark theme."
                    ThemePreference.TRUE_DARK -> "A neutral black dark theme with softer blue accents."
                },
                style = AppType.secondaryText,
                color = C.textSecondary,
            )
        }

        if (isSelected) {
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(C.primaryDim)
                    .border(1.dp, C.primaryBorder, RoundedCornerShape(99.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Check,
                    contentDescription = "Selected theme",
                    tint = C.primaryText,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
    }
}

@Composable
private fun FontSizeSliderCard(
    title: String,
    subtitle: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
) {
    val C = LocalAppColors.current
    val shape = RoundedCornerShape(16.dp)
    val percentLabel = "${value.roundToStep()}%"

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 15.dp)
            .clip(shape)
            .background(C.surface)
            .border(1.dp, C.borderSoft, shape)
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                style = AppType.sectionHeader,
                color = C.sectionLabel,
            )
            Text(
                text = percentLabel,
                style = AppType.cardSubtitle,
                color = C.textPrimary,
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = AppType.bodyText,
            color = C.textBody,
            lineHeight = AppType.bodyText.fontSize * 1.5f,
        )
        Spacer(Modifier.height(10.dp))
        Slider(
            value = value,
            onValueChange = { onValueChange(it.roundToStep().toFloat()) },
            valueRange = 70f..140f,
            steps = 13,
            onValueChangeFinished = onValueChangeFinished,
            colors = SliderDefaults.colors(
                thumbColor = C.primary,
                activeTrackColor = C.primary,
                inactiveTrackColor = C.borderMid,
                activeTickColor = C.primary,
                inactiveTickColor = C.borderSoft,
            ),
        )
    }
}

@Composable
private fun TajweedDownloadStatusCard(state: TajweedDownloadUiState) {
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
            text = "TAJWEED DATA",
            style = AppType.sectionHeader,
            color = C.sectionLabel,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = if (state.isCacheReady) {
                "Downloaded. Tajweed is ready for a smoother reading experience."
            } else {
                "Downloading tajweed data for the whole Quran."
            },
            style = AppType.bodyText,
            color = C.textBody,
            lineHeight = AppType.bodyText.fontSize * 1.5f,
        )
        Spacer(Modifier.height(12.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            CircularProgressIndicator(
                progress = {
                    if (state.isCacheReady) 1f else state.progressPercent.coerceIn(0, 100) / 100f
                },
                modifier = Modifier.size(28.dp),
                strokeWidth = 3.dp,
                color = C.primary,
                trackColor = C.progressTrack,
            )
            Column {
                Text(
                    text = if (state.isCacheReady) "100%" else "${state.progressPercent}%",
                    style = AppType.cardSubtitle,
                    color = C.textPrimary,
                )
                if (state.totalCount > 0) {
                    Text(
                        text = "${state.downloadedCount.coerceAtMost(state.totalCount)} of ${state.totalCount} ayahs",
                        style = AppType.smallText,
                        color = C.textMuted,
                    )
                }
            }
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
            text = "MANUAL BACKUP & RESTORE",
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
private fun CloudSyncCard(
    state: SupabaseSyncUiState,
    onSignOut: () -> Unit,
    onSyncNow: () -> Unit,
    onRestoreFromCloud: () -> Unit,
    onOpenSignIn: () -> Unit,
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
            text = "CLOUD SYNC",
            style = AppType.sectionHeader,
            color = C.sectionLabel,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = if (state.session == null) {
                "Sign in to back up your study data to Supabase and restore it on another device."
            } else {
                "Your study data can sync to your Supabase account automatically and be restored later."
            },
            style = AppType.bodyText,
            color = C.textBody,
            lineHeight = AppType.bodyText.fontSize * 1.52f,
        )
        Spacer(Modifier.height(12.dp))

        if (state.session != null) {
            Text(
                text = state.session.email,
                style = AppType.cardSubtitle,
                color = C.textPrimary,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = state.lastSyncAt?.let { "Last cloud sync completed." } ?: "Signed in. Ready to sync.",
                style = AppType.secondaryText,
                color = C.textSecondary,
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppButton(
                    label = if (state.isBusy) state.busyLabel ?: "Syncing..." else "Sync Now",
                    variant = BtnVariant.Filled,
                    small = true,
                    onClick = onSyncNow,
                )
                AppButton(
                    label = "Restore Cloud",
                    variant = BtnVariant.Ghost,
                    small = true,
                    onClick = onRestoreFromCloud,
                )
                AppButton(
                    label = "Sign Out",
                    variant = BtnVariant.Ghost,
                    small = true,
                    onClick = onSignOut,
                )
            }
        } else {
            Text(
                text = "Not signed in.",
                style = AppType.cardSubtitle,
                color = C.textPrimary,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Open the auth screen when you're ready, then come back here to sync or restore.",
                style = AppType.secondaryText,
                color = C.textSecondary,
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AppButton(
                    label = "Sync Now",
                    variant = BtnVariant.Filled,
                    small = true,
                    onClick = onSyncNow,
                )
                AppButton(
                    label = "Restore Cloud",
                    variant = BtnVariant.Ghost,
                    small = true,
                    onClick = onRestoreFromCloud,
                )
                AppButton(
                    label = "Sign In",
                    variant = BtnVariant.Ghost,
                    small = true,
                    onClick = onOpenSignIn,
                )
            }
        }

        state.statusMessage?.let { message ->
            Spacer(Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (state.statusIsError) C.roseDim else C.primaryDim)
                    .border(
                        1.dp,
                        if (state.statusIsError) C.rose.copy(alpha = 0.28f) else C.primaryBorder,
                        RoundedCornerShape(12.dp),
                    )
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Text(
                    text = message,
                    style = AppType.bodyText,
                    color = if (state.statusIsError) C.rose else C.primaryText,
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

private fun Float.roundToStep(step: Int = 5): Int {
    return ((this / step).roundToInt() * step).coerceIn(70, 140)
}
