package com.example.quranicthreads.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.quranicthreads.data.model.TafsirSourceUiModel
import com.example.quranicthreads.ui.theme.AppType
import com.example.quranicthreads.ui.theme.LocalAppColors

// ─── AyahCard ─────────────────────────────────────────────────────────────────
// Spec: NO left accent bar. 14dp radius. 10dp v / 14dp h padding. 6dp gap.
// Internal layout:
//   1. Top row: Bookmark icon | Spacer | MoreVert
//   2. Arabic text (right-aligned RTL) — 8dp margin bottom
//   3. Translation — 9dp margin bottom
//   4. Action pills row
@Composable
fun AyahCard(
    ayahNumber: Int,
    arabicText: AnnotatedString,
    arabicStyle: TextStyle,
    translation: String,
    showTranslation: Boolean,
    tafsir: String,
    isTafsirLoading: Boolean,
    isTafsirExpanded: Boolean,
    tafsirSources: List<TafsirSourceUiModel>,
    selectedTafsirSourceId: Int?,
    isTafsirTextExpanded: Boolean,
    reflectionPreview: String,
    isBookmarked: Boolean,
    isAudioPlaying: Boolean,
    isAudioLoading: Boolean,
    isAudioActive: Boolean,
    onToggleBookmark: () -> Unit,
    onPlayAudio: () -> Unit,
    onOpenActions: () -> Unit,
    onToggleTafsir: () -> Unit,
    onSelectTafsirSource: (Int) -> Unit,
    onToggleTafsirTextExpansion: () -> Unit,
    onAddReflection: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val C = LocalAppColors.current
    val cardShape = RoundedCornerShape(14.dp)
    val badgeShape = RoundedCornerShape(7.dp)
    val pillShape = RoundedCornerShape(9.dp)
    val transparentInteraction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val baseCardTone = if (C.isDark) lerp(C.bg, C.surface, 0.68f) else lerp(C.bg, C.surface, 0.90f)
    val cardTone = if (isAudioActive) {
        lerp(baseCardTone, C.primaryDim, if (C.isDark) 0.36f else 0.52f)
    } else {
        baseCardTone
    }
    val cardBorder = if (isAudioActive) androidx.compose.ui.graphics.Color.Transparent else cardTone
    val shouldShowTafsirExpansion = tafsir.length > 420

    Box(
        modifier = modifier
            .shadow(elevation = 3.dp, shape = cardShape, clip = false)
            .clip(cardShape)
            .background(cardTone)
            .border(if (isAudioActive) 0.dp else 1.dp, cardBorder, cardShape)
            .padding(vertical = 10.dp, horizontal = 14.dp),
    ) {
        Column {
            // 1. Top row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = if (isBookmarked) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                    contentDescription = "Bookmark",
                    tint = if (isBookmarked) C.primary else C.textMuted,
                    modifier = Modifier
                        .size(15.dp)
                        .clickable(
                            interactionSource = transparentInteraction,
                            indication = null,
                            onClick = onToggleBookmark,
                        ),
                )
                Spacer(Modifier.weight(1f))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(badgeShape)
                            .background(if (isAudioPlaying) C.primaryDim else C.surfaceRaised)
                            .border(
                                1.dp,
                                if (isAudioPlaying) C.primaryBorder else C.borderMid,
                                badgeShape,
                            )
                            .clickable(
                                interactionSource = transparentInteraction,
                                indication = null,
                                onClick = onPlayAudio,
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (isAudioLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(12.dp),
                                strokeWidth = 1.5.dp,
                                color = C.primary,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.PlayArrow,
                                contentDescription = "Play audio",
                                tint = if (isAudioPlaying) C.primaryText else C.textMuted,
                                modifier = Modifier.size(15.dp),
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.Filled.MoreVert,
                        contentDescription = "More",
                        tint = C.textMuted,
                        modifier = Modifier
                            .size(14.dp)
                            .clickable(
                                interactionSource = transparentInteraction,
                                indication = null,
                                onClick = onOpenActions,
                            ),
                    )
                    Box(
                        modifier = Modifier
                            .size(24.dp)
                            .clip(badgeShape)
                            .background(C.surfaceRaised)
                            .border(1.dp, C.borderMid, badgeShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = ayahNumber.toString(),
                            style = AppType.ayahNumber,
                            color = C.textMuted,
                        )
                    }
                }
            }

            // 2. Arabic text — right-aligned, RTL direction
            Box(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = arabicText,
                    style = arabicStyle.copy(textDirection = TextDirection.Rtl),
                    color = C.textPrimary,
                    textAlign = TextAlign.Right,
                    lineHeight = arabicStyle.fontSize * 1.95f,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = if (showTranslation) 8.dp else 2.dp),
                )
            }

            AnimatedVisibility(
                visible = showTranslation,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                Text(
                    text = translation,
                    style = AppType.bodyText,
                    color = C.textBody,
                    lineHeight = AppType.bodyText.fontSize * 1.58f,
                    modifier = Modifier.padding(bottom = 9.dp),
                )
            }

            // 4. Action pills
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    modifier = Modifier
                        .clip(pillShape)
                        .background(if (isTafsirExpanded) C.primaryDim else androidx.compose.ui.graphics.Color.Transparent)
                        .border(1.dp, if (isTafsirExpanded) C.primaryBorder else C.borderSoft, pillShape)
                        .clickable(interactionSource = transparentInteraction, indication = null, onClick = onToggleTafsir)
                        .padding(vertical = 6.dp, horizontal = 13.dp),
                ) {
                    Text(
                        text = "Tafsir",
                        style = AppType.actionPill.copy(fontSize = 11.sp),
                        color = if (isTafsirExpanded) C.primaryText else C.textSecondary,
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(pillShape)
                        .background(if (reflectionPreview.isNotBlank()) C.primaryDim else androidx.compose.ui.graphics.Color.Transparent)
                        .border(1.dp, if (reflectionPreview.isNotBlank()) C.primaryBorder else C.borderSoft, pillShape)
                        .clickable(interactionSource = transparentInteraction, indication = null, onClick = onAddReflection)
                        .padding(vertical = 6.dp, horizontal = 13.dp),
                ) {
                    Text(
                        text = if (reflectionPreview.isNotBlank()) "Edit reflection" else "Add reflection",
                        style = AppType.actionPill.copy(fontSize = 11.sp),
                        color = if (reflectionPreview.isNotBlank()) C.primaryText else C.textSecondary,
                    )
                }
            }

            AnimatedVisibility(
                visible = reflectionPreview.isNotBlank(),
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp)
                        .clip(cardShape)
                        .background(C.surfaceRaised)
                        .border(1.dp, C.borderSoft, cardShape)
                        .clickable(interactionSource = transparentInteraction, indication = null, onClick = onAddReflection)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "REFLECTION",
                            style = AppType.sectionHeader,
                            color = C.sectionLabel,
                        )
                        Text(
                            text = "Saved",
                            style = AppType.actionPill,
                            color = C.primary,
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = reflectionPreview,
                        style = AppType.bodyText,
                        color = C.textBody,
                        maxLines = 2,
                        lineHeight = AppType.bodyText.fontSize * 1.55f,
                    )
                }
            }

            AnimatedVisibility(
                visible = isTafsirExpanded,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 10.dp)
                        .clip(cardShape)
                        .background(C.surfaceRaised)
                        .border(1.dp, C.borderSoft, cardShape)
                        .padding(horizontal = 12.dp, vertical = 11.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "TAFSIR",
                            style = AppType.sectionHeader,
                            color = C.sectionLabel,
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            tafsirSources.forEach { source ->
                                val isSelected = source.id == selectedTafsirSourceId
                                Box(
                                    modifier = Modifier
                                        .clip(pillShape)
                                        .background(if (isSelected) C.primaryDim else androidx.compose.ui.graphics.Color.Transparent)
                                        .border(
                                            1.dp,
                                            if (isSelected) C.primaryBorder else C.borderSoft,
                                            pillShape,
                                        )
                                        .clickable(
                                            interactionSource = transparentInteraction,
                                            indication = null,
                                            onClick = { onSelectTafsirSource(source.id) },
                                        )
                                        .padding(vertical = 5.dp, horizontal = 10.dp),
                                ) {
                                    Text(
                                        text = source.name,
                                        style = AppType.actionPill.copy(fontSize = 10.sp),
                                        color = if (isSelected) C.primaryText else C.textSecondary,
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = when {
                            isTafsirLoading -> "Loading tafsir..."
                            tafsir.isNotBlank() -> tafsir
                            else -> "No tafsir is available for this ayah from the current online sources."
                        },
                        style = AppType.bodyText,
                        color = C.textBody,
                        lineHeight = AppType.bodyText.fontSize * 1.62f,
                        maxLines = if (isTafsirTextExpanded || !shouldShowTafsirExpansion || isTafsirLoading) Int.MAX_VALUE else 6,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (!isTafsirLoading && shouldShowTafsirExpansion) {
                        Spacer(Modifier.height(8.dp))
                        Box(
                            modifier = Modifier
                                .clip(pillShape)
                                .background(C.surface)
                                .border(1.dp, C.borderSoft, pillShape)
                                .clickable(
                                    interactionSource = transparentInteraction,
                                    indication = null,
                                    onClick = onToggleTafsirTextExpansion,
                                )
                                .padding(vertical = 5.dp, horizontal = 10.dp),
                        ) {
                            Text(
                                text = if (isTafsirTextExpanded) "Show less" else "Read more",
                                style = AppType.actionPill.copy(fontSize = 10.sp),
                                color = C.textSecondary,
                            )
                        }
                    }
                }
            }
        }
    }
}
