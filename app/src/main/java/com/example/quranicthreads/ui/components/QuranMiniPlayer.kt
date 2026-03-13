package com.example.quranicthreads.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Forward10
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Replay10
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.unit.dp
import com.example.quranicthreads.data.model.AudioMiniPlayerUiState
import com.example.quranicthreads.ui.theme.AppType
import com.example.quranicthreads.ui.theme.LocalAppColors
import kotlin.math.roundToLong

@Composable
fun QuranMiniPlayer(
    surahName: String,
    player: AudioMiniPlayerUiState,
    currentReciterName: String?,
    onTogglePlayback: () -> Unit,
    onSkipBack: () -> Unit,
    onSkipForward: () -> Unit,
    onPreviousAyah: () -> Unit,
    onNextAyah: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSetSpeed: (Float) -> Unit,
    onChooseOtherReciter: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val C = LocalAppColors.current
    val shape = RoundedCornerShape(22.dp)
    val speedOptions = listOf(0.5f, 1f, 1.5f, 2f)
    var sliderPosition by remember(player.progressMs, player.durationMs) {
        mutableFloatStateOf(player.progressMs.toFloat())
    }

    Box(
        modifier = modifier
            .shadow(10.dp, shape)
            .clip(shape)
            .background(C.surface)
            .border(1.dp, C.borderSoft, shape)
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Text(
                    text = currentReciterName ?: player.reciterName,
                    style = AppType.sectionHeader,
                    color = C.sectionLabel,
                    modifier = Modifier.weight(1f),
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(C.surfaceRaised)
                            .border(1.dp, C.borderMid, RoundedCornerShape(10.dp))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) { onChooseOtherReciter() }
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                    ) {
                        Text(
                            text = "Reciters",
                            style = AppType.actionPill,
                            color = C.textSecondary,
                        )
                    }
                    speedOptions.forEach { speed ->
                        val isSelected = player.playbackSpeed == speed
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (isSelected) C.primaryDim else C.surfaceRaised)
                                .border(
                                    1.dp,
                                    if (isSelected) C.primaryBorder else C.borderMid,
                                    RoundedCornerShape(10.dp),
                                )
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                ) { onSetSpeed(speed) }
                                .padding(horizontal = 8.dp, vertical = 5.dp),
                        ) {
                            Text(
                                text = "${speed}x",
                                style = AppType.actionPill,
                                color = if (isSelected) C.primaryText else C.textSecondary,
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Close player",
                        tint = C.textMuted,
                        modifier = Modifier
                            .size(16.dp)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = onClose,
                            ),
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            Text(
                text = "$surahName  Ayah ${player.ayahNumber}",
                style = AppType.cardSubtitle,
                color = C.textPrimary,
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(10.dp))

            Slider(
                value = sliderPosition.coerceIn(0f, player.durationMs.toFloat().coerceAtLeast(1f)),
                onValueChange = { sliderPosition = it },
                onValueChangeFinished = {
                    onSeekTo(sliderPosition.roundToLong())
                },
                valueRange = 0f..player.durationMs.toFloat().coerceAtLeast(1f),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = formatMillis(sliderPosition.roundToLong()),
                    style = AppType.secondaryText,
                    color = C.textSecondary,
                )
                Text(
                    text = formatMillis(player.durationMs),
                    style = AppType.secondaryText,
                    color = C.textSecondary,
                )
            }

            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                PlayerButton(icon = Icons.Filled.SkipPrevious, onClick = onPreviousAyah)
                PlayerButton(icon = Icons.Filled.Replay10, onClick = onSkipBack)
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(C.primaryDim)
                        .border(1.dp, C.primaryBorder, RoundedCornerShape(18.dp))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = onTogglePlayback,
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (player.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = if (player.isPlaying) "Pause" else "Play",
                        tint = C.primaryText,
                        modifier = Modifier.size(24.dp),
                    )
                }
                PlayerButton(icon = Icons.Filled.Forward10, onClick = onSkipForward)
                PlayerButton(icon = Icons.Filled.SkipNext, onClick = onNextAyah)
            }
        }
    }
}

@Composable
private fun PlayerButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
) {
    val C = LocalAppColors.current
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(C.surfaceRaised)
            .border(1.dp, C.borderMid, RoundedCornerShape(14.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = C.textSecondary,
            modifier = Modifier.size(19.dp),
        )
    }
}

private fun formatMillis(ms: Long): String {
    val totalSeconds = (ms / 1000).coerceAtLeast(0)
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "%d:%02d".format(minutes, seconds)
}
