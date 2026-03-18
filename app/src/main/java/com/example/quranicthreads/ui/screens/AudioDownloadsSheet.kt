package com.example.quranicthreads.ui.screens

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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.quranicthreads.data.audio.QuranAudioDownloadService
import com.example.quranicthreads.data.model.AudioReciterUiModel
import com.example.quranicthreads.data.model.SurahInfo
import com.example.quranicthreads.data.model.quranCatalog
import com.example.quranicthreads.data.repository.QuranAudioRepository
import com.example.quranicthreads.ui.components.AppButton
import com.example.quranicthreads.ui.components.AppIconButton
import com.example.quranicthreads.ui.components.BtnVariant
import com.example.quranicthreads.ui.theme.AppType
import com.example.quranicthreads.ui.theme.LocalAppColors
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudioDownloadsSheet(
    visible: Boolean,
    audioRepository: QuranAudioRepository,
    onDismiss: () -> Unit,
) {
    if (!visible) return

    val C = LocalAppColors.current
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { true },
    )
    var reciters by remember { mutableStateOf<List<AudioReciterUiModel>>(emptyList()) }
    var isLoadingReciters by remember { mutableStateOf(true) }
    var selectedReciter by remember { mutableStateOf<AudioReciterUiModel?>(null) }
    var isRefreshingStatuses by remember { mutableStateOf(false) }
    val downloadStates by audioRepository.surahDownloadStates.collectAsState()

    fun dismissSheet() {
        coroutineScope.launch {
            sheetState.hide()
            onDismiss()
        }
    }

    LaunchedEffect(Unit) {
        isLoadingReciters = true
        reciters = audioRepository.getSupportedReciters()
        isLoadingReciters = false
    }

    LaunchedEffect(selectedReciter?.id) {
        val reciter = selectedReciter ?: return@LaunchedEffect
        isRefreshingStatuses = true
        quranCatalog.forEach { surah ->
            audioRepository.refreshSurahDownloadState(reciter, surah.num)
        }
        isRefreshingStatuses = false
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
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .heightIn(max = 620.dp)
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
                Column {
                    Text(
                        text = "Audio Downloads",
                        style = AppType.threadDetailTitle,
                        color = C.textPrimary,
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = selectedReciter?.name ?: "Choose a reciter for offline surah downloads",
                        style = AppType.secondaryText,
                        color = C.textSecondary,
                    )
                }
                AppIconButton(onClick = ::dismissSheet) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Close audio downloads",
                        tint = C.textSecondary,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }

            if (selectedReciter == null) {
                if (isLoadingReciters) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 15.dp, vertical = 24.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CircularProgressIndicator(
                            color = C.primary,
                            strokeWidth = 2.4.dp,
                            modifier = Modifier.size(28.dp),
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        item {
                            Box(
                                modifier = Modifier
                                    .padding(horizontal = 15.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(C.surface)
                                    .border(1.dp, C.borderSoft, RoundedCornerShape(18.dp))
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                            ) {
                                Text(
                                    text = "Downloaded surahs stay separated by reciter, so Husary Surah 2 and Mishary Surah 2 are tracked independently.",
                                    style = AppType.bodyText,
                                    color = C.textBody,
                                    lineHeight = AppType.bodyText.fontSize * 1.5f,
                                )
                            }
                        }
                        items(reciters, key = { it.id }) { reciter ->
                            ReciterChoiceRow(
                                reciter = reciter,
                                onClick = { selectedReciter = reciter },
                            )
                        }
                        item { Spacer(Modifier.height(12.dp)) }
                    }
                }
            } else {
                val reciter = selectedReciter!!
                LazyColumn(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 15.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(C.surface)
                                .border(1.dp, C.borderSoft, RoundedCornerShape(18.dp))
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = reciter.name,
                                    style = AppType.cardSubtitle,
                                    color = C.textPrimary,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = if (isRefreshingStatuses) {
                                        "Checking existing downloads..."
                                    } else {
                                        "Tap any surah to download it for offline playback."
                                    },
                                    style = AppType.secondaryText,
                                    color = C.textSecondary,
                                )
                            }
                            AppButton(
                                label = "Change",
                                variant = BtnVariant.Ghost,
                                small = true,
                                onClick = { selectedReciter = null },
                            )
                        }
                    }

                    items(quranCatalog, key = { it.num }) { surah ->
                        val state = downloadStates["${reciter.id}:${surah.num}"]
                            ?: audioRepository.currentDownloadState(reciter.id, surah.num)
                        SurahDownloadRow(
                            surah = surah,
                            state = state,
                            onDownload = {
                                QuranAudioDownloadService.startDownload(
                                    context = context.applicationContext,
                                    reciter = reciter,
                                    surahNumber = surah.num,
                                )
                            },
                        )
                    }

                    item { Spacer(Modifier.height(12.dp)) }
                }
            }
        }
    }
}

@Composable
private fun ReciterChoiceRow(
    reciter: AudioReciterUiModel,
    onClick: () -> Unit,
) {
    val C = LocalAppColors.current
    val shape = RoundedCornerShape(18.dp)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 15.dp)
            .clip(shape)
            .background(C.surface)
            .border(1.dp, C.borderSoft, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 15.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = reciter.name,
                style = AppType.cardSubtitle,
                color = C.textPrimary,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Manage offline surah downloads for this reciter",
                style = AppType.secondaryText,
                color = C.textSecondary,
            )
        }
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(C.surfaceRaised)
                .border(1.dp, C.borderMid, RoundedCornerShape(10.dp))
                .padding(horizontal = 10.dp, vertical = 6.dp),
        ) {
            Text(
                text = "Select",
                style = AppType.actionPill,
                color = C.textSecondary,
            )
        }
    }
}

@Composable
private fun SurahDownloadRow(
    surah: SurahInfo,
    state: QuranAudioRepository.SurahDownloadState,
    onDownload: () -> Unit,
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
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(C.surfaceRaised)
                    .border(1.dp, C.borderMid, RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = surah.num.toString(),
                    style = AppType.ayahNumber,
                    color = C.textMuted,
                )
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text(
                    text = surah.name,
                    style = AppType.cardSubtitle,
                    color = C.textPrimary,
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = "${surah.ayat} ayahs",
                    style = AppType.secondaryText,
                    color = C.textSecondary,
                )
            }
        }

        when (state) {
            QuranAudioRepository.SurahDownloadState.NotDownloaded -> {
                StatusIconButton(
                    label = "Download surah",
                    onClick = onDownload,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Download,
                        contentDescription = "Download surah",
                        tint = C.textSecondary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }

            is QuranAudioRepository.SurahDownloadState.Queued -> {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(C.primaryDim)
                        .border(1.dp, C.primaryBorder, RoundedCornerShape(12.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "Queued ${state.position}",
                        style = AppType.actionPill,
                        color = C.primaryText,
                    )
                }
            }

            is QuranAudioRepository.SurahDownloadState.Downloading -> {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(
                            progress = { state.progressPercent.coerceIn(0, 100) / 100f },
                            color = C.primary,
                            trackColor = C.surfaceRaised,
                            strokeWidth = 2.6.dp,
                            modifier = Modifier.size(28.dp),
                        )
                        Text(
                            text = "${state.progressPercent.coerceIn(0, 100)}%",
                            style = AppType.navLabel,
                            color = C.primary,
                        )
                    }
                }
            }

            QuranAudioRepository.SurahDownloadState.Downloaded -> {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(26.dp)
                            .clip(CircleShape)
                            .background(C.primaryDim)
                            .border(1.dp, C.primaryBorder, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Check,
                            contentDescription = "Downloaded",
                            tint = C.primary,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                    Text(
                        text = "Downloaded",
                        style = AppType.actionPill,
                        color = C.primary,
                    )
                }
            }

            is QuranAudioRepository.SurahDownloadState.Failed -> {
                StatusIconButton(
                    label = "Retry download",
                    onClick = onDownload,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "Retry download",
                        tint = C.rose,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusIconButton(
    label: String,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    val C = LocalAppColors.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(C.surfaceRaised)
            .border(1.dp, C.borderMid, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}
