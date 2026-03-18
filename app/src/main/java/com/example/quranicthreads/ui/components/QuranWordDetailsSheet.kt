package com.example.quranicthreads.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.quranicthreads.data.model.QuranWordPopupUiState
import com.example.quranicthreads.ui.theme.AppType
import com.example.quranicthreads.ui.theme.LocalAppColors
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuranWordDetailsSheet(
    state: QuranWordPopupUiState?,
    onDismiss: () -> Unit,
    onPlayWordAudio: () -> Unit,
) {
    if (state == null) return

    val C = LocalAppColors.current
    val coroutineScope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    fun dismissSheet() {
        coroutineScope.launch {
            sheetState.hide()
            onDismiss()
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
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 15.dp, vertical = 8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Word Study",
                    style = AppType.threadDetailTitle,
                    color = C.textPrimary,
                )
                AppIconButton(onClick = ::dismissSheet) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Close word details",
                        tint = C.textSecondary,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }

            Column(
                modifier = Modifier
                    .padding(top = 12.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .background(C.surface)
                    .border(1.dp, C.borderSoft, RoundedCornerShape(18.dp))
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = state.arabicWord,
                        style = AppType.arabicAyah(28.sp).copy(textDirection = TextDirection.Rtl),
                        color = C.textPrimary,
                        textAlign = TextAlign.Right,
                        modifier = Modifier.weight(1f),
                    )
                    AppIconButton(
                        active = state.isAudioLoading || state.isAudioPlaying,
                        onClick = onPlayWordAudio,
                    ) {
                        when {
                            state.isAudioLoading -> {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 1.6.dp,
                                    color = C.textPrimary,
                                )
                            }
                            state.isAudioPlaying -> {
                                Icon(
                                    imageVector = Icons.Filled.Stop,
                                    contentDescription = "Stop word audio",
                                    tint = C.textPrimary,
                                    modifier = Modifier.size(15.dp),
                                )
                            }
                            else -> {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                    contentDescription = "Play word audio",
                                    tint = C.textPrimary,
                                    modifier = Modifier.size(15.dp),
                                )
                            }
                        }
                    }
                }

                if (state.hasMorphology) {
                    MorphologyRow(label = "Root", value = state.root.orEmpty())
                    MorphologyRow(label = "Lemma", value = state.lemma.orEmpty())
                } else {
                    Text(
                        text = "Morphology data is not available for this word.",
                        style = AppType.bodyText,
                        color = C.textSecondary,
                    )
                }

                state.translation
                    ?.takeIf { it.isNotBlank() }
                    ?.let { translation ->
                        MorphologyRow(label = "Translation", value = translation)
                    }
            }
        }
    }
}

@Composable
private fun MorphologyRow(
    label: String,
    value: String,
) {
    val C = LocalAppColors.current
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Text(
            text = label.uppercase(),
            style = AppType.sectionHeader.copy(fontSize = 10.sp, letterSpacing = 1.sp),
            color = C.sectionLabel,
        )
        Text(
            text = value,
            style = AppType.bodyText,
            color = C.textPrimary,
        )
    }
}
