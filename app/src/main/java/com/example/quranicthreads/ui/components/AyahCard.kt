package com.example.quranicthreads.ui.components

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.text.ClickableText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.quranicthreads.data.model.TafsirSourceUiModel
import com.example.quranicthreads.ui.theme.AppType
import com.example.quranicthreads.ui.theme.LocalAppColors
import com.example.quranicthreads.ui.components.WORD_INDEX_TAG
import com.example.quranicthreads.ui.components.WORD_TEXT_TAG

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
    translationStyle: TextStyle,
    translation: String,
    showTranslation: Boolean,
    tafsir: String,
    isTafsirLoading: Boolean,
    isTafsirExpanded: Boolean,
    tafsirSources: List<TafsirSourceUiModel>,
    selectedTafsirSourceId: Int?,
    isTafsirTextExpanded: Boolean,
    reflectionPreview: String,
    linkedStudyNoteCount: Int,
    isBookmarked: Boolean,
    isAudioPlaying: Boolean,
    isAudioLoading: Boolean,
    isAudioActive: Boolean,
    onToggleBookmark: () -> Unit,
    onPlayAudio: () -> Unit,
    onOpenActions: () -> Unit,
    onOpenLinkedStudyNotes: () -> Unit,
    onToggleTafsir: () -> Unit,
    onSelectTafsirSource: (Int) -> Unit,
    onToggleTafsirTextExpansion: () -> Unit,
    onAddReflection: () -> Unit,
    onTapArabicWord: (Int, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val C = LocalAppColors.current
    val view = LocalView.current
    val cardShape = RoundedCornerShape(14.dp)
    val badgeShape = RoundedCornerShape(9.dp)
    val pillShape = RoundedCornerShape(9.dp)
    val bookmarkInteraction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val moreInteraction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val tafsirInteraction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val reflectionInteraction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val reflectionPreviewInteraction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val tafsirSourceInteraction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val tafsirExpansionInteraction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val playPillInteraction = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val morePressed by moreInteraction.collectIsPressedAsState()
    val tafsirPressed by tafsirInteraction.collectIsPressedAsState()
    val reflectionPressed by reflectionInteraction.collectIsPressedAsState()
    val previewPressed by reflectionPreviewInteraction.collectIsPressedAsState()
    val playPillPressed by playPillInteraction.collectIsPressedAsState()
    val baseCardTone = if (C.isDark) lerp(C.bg, C.surface, 0.56f) else lerp(C.bg, C.surface, 0.84f)
    val cardTone = if (isAudioActive) {
        lerp(baseCardTone, C.primaryDim, if (C.isDark) 0.24f else 0.34f)
    } else {
        baseCardTone
    }
    val cardBorder = cardTone
    val cardShadow = if (C.isDark) 3.dp else 1.dp
    val shouldShowTafsirExpansion = tafsir.length > 420
    val tafsirButtonBg = if (tafsirPressed) C.surfaceRaised else Color.Transparent
    val tafsirButtonBorder = when {
        (isTafsirExpanded || tafsirPressed) && C.usesNeutralTafsirStyling -> C.borderSoft
        isTafsirExpanded || tafsirPressed -> C.primaryBorder
        else -> C.borderSoft
    }
    val tafsirButtonText = if (isTafsirExpanded && C.usesNeutralTafsirStyling) C.textPrimary else if (isTafsirExpanded) C.primaryText else C.textSecondary

    Box(
        modifier = modifier
            .shadow(elevation = cardShadow, shape = cardShape, clip = false)
            .clip(cardShape)
            .background(cardTone)
            .border(1.dp, cardBorder, cardShape)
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
                Box(
                    modifier = Modifier
                        .defaultMinSize(minHeight = 28.dp)
                        .clip(badgeShape)
                        .background(Color.Transparent)
                        .border(1.dp, C.borderSoft, badgeShape)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = ayahNumber.toString(),
                        style = AppType.actionPill.copy(fontSize = 11.sp),
                        color = C.textSecondary,
                    )
                }
                Spacer(Modifier.weight(1f))
                if (linkedStudyNoteCount > 0) {
                    Row(
                        modifier = Modifier
                            .clip(badgeShape)
                            .background(Color.Transparent)
                            .border(1.dp, C.borderSoft, badgeShape)
                            .clickable(onClick = onOpenLinkedStudyNotes)
                            .padding(horizontal = 8.dp, vertical = 5.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Description,
                            contentDescription = "Open linked study notes",
                            tint = C.textSecondary,
                            modifier = Modifier.size(12.dp),
                        )
                        Text(
                            text = linkedStudyNoteCount.toString(),
                            style = AppType.actionPill.copy(fontSize = 10.sp),
                            color = C.textSecondary,
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                }
                Icon(
                    imageVector = Icons.Filled.MoreVert,
                    contentDescription = "More",
                    modifier = Modifier
                        .clickable(
                            interactionSource = moreInteraction,
                            indication = LocalIndication.current,
                            onClick = onOpenActions,
                        )
                        .padding(4.dp)
                        .size(18.dp),
                    tint = if (morePressed) C.textPrimary else C.textMuted,
                )
            }

            // 2. Arabic text — right-aligned, RTL direction
            Box(modifier = Modifier.fillMaxWidth()) {
                ClickableText(
                    text = arabicText,
                    style = arabicStyle.copy(
                        textDirection = TextDirection.Rtl,
                        color = C.textPrimary,
                        textAlign = TextAlign.Right,
                        lineHeight = arabicStyle.fontSize * 1.95f,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = if (showTranslation) 8.dp else 2.dp),
                    onClick = { offset ->
                        val wordIndex = arabicText.getStringAnnotations(
                            tag = WORD_INDEX_TAG,
                            start = offset,
                            end = offset,
                        ).firstOrNull()?.item?.toIntOrNull()
                        val wordText = arabicText.getStringAnnotations(
                            tag = WORD_TEXT_TAG,
                            start = offset,
                            end = offset,
                        ).firstOrNull()?.item
                        if (wordIndex != null && !wordText.isNullOrBlank()) {
                            onTapArabicWord(wordIndex, wordText)
                        }
                    },
                )
            }

            AnimatedVisibility(
                visible = showTranslation,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                Text(
                    text = translation,
                    style = translationStyle,
                    color = C.textBody,
                    lineHeight = translationStyle.fontSize * 1.58f,
                    modifier = Modifier.padding(bottom = 9.dp),
                )
            }

            // 4. Action pills
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .clip(pillShape)
                        .background(tafsirButtonBg)
                        .border(1.dp, tafsirButtonBorder, pillShape)
                        .clickable(interactionSource = tafsirInteraction, indication = LocalIndication.current, onClick = onToggleTafsir)
                        .padding(vertical = 6.dp, horizontal = 13.dp),
                ) {
                    Text(
                        text = "Tafsir",
                        style = AppType.actionPill.copy(fontSize = 11.sp),
                        color = tafsirButtonText,
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(pillShape)
                        .background(if (reflectionPressed) C.surfaceRaised else Color.Transparent)
                        .border(1.dp, if (reflectionPreview.isNotBlank() || reflectionPressed) C.primaryBorder else C.borderSoft, pillShape)
                        .clickable(interactionSource = reflectionInteraction, indication = LocalIndication.current, onClick = onAddReflection)
                        .padding(vertical = 6.dp, horizontal = 13.dp),
                ) {
                    Text(
                        text = if (reflectionPreview.isNotBlank()) "Edit reflection" else "Add reflection",
                        style = AppType.actionPill.copy(fontSize = 11.sp),
                        color = if (reflectionPreview.isNotBlank()) C.primaryText else C.textSecondary,
                    )
                }
                Box(
                    modifier = Modifier
                        .clickable(
                            interactionSource = playPillInteraction,
                            indication = LocalIndication.current,
                            onClick = {
                                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
                                onPlayAudio()
                            },
                        )
                        .padding(horizontal = 2.dp, vertical = 2.dp),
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
                            tint = if (isAudioPlaying || playPillPressed) C.textPrimary else C.textSecondary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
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
                        .background(if (previewPressed) lerp(cardTone, C.surfaceHigh, 0.18f) else cardTone)
                        .border(1.dp, if (previewPressed) C.borderMid else C.borderSoft, cardShape)
                        .clickable(interactionSource = reflectionPreviewInteraction, indication = LocalIndication.current, onClick = onAddReflection)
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
                                        .background(androidx.compose.ui.graphics.Color.Transparent)
                                        .border(
                                            1.dp,
                                            if (isSelected && C.usesNeutralTafsirStyling) {
                                                C.borderMid
                                            } else if (isSelected) {
                                                C.primaryBorder
                                            } else {
                                                C.borderSoft
                                            },
                                            pillShape,
                                        )
                                        .clickable(
                                            interactionSource = tafsirSourceInteraction,
                                            indication = LocalIndication.current,
                                            onClick = { onSelectTafsirSource(source.id) },
                                        )
                                        .padding(vertical = 5.dp, horizontal = 10.dp),
                                ) {
                                    Text(
                                        text = source.name,
                                        style = AppType.actionPill.copy(fontSize = 10.sp),
                                        color = if (isSelected && C.usesNeutralTafsirStyling) {
                                            C.textPrimary
                                        } else if (isSelected) {
                                            C.primaryText
                                        } else {
                                            C.textSecondary
                                        },
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    SelectionContainer {
                        Text(
                            text = when {
                                isTafsirLoading -> "Loading tafsir..."
                                tafsir.isNotBlank() -> tafsir
                                else -> "No tafsir is available for this ayah from the current online sources."
                            },
                            style = AppType.bodyText,
                            color = if (C.usesNeutralTafsirStyling) C.textPrimary else C.textBody,
                            lineHeight = AppType.bodyText.fontSize * 1.62f,
                            maxLines = if (isTafsirTextExpanded || !shouldShowTafsirExpansion || isTafsirLoading) Int.MAX_VALUE else 6,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (!isTafsirLoading && shouldShowTafsirExpansion) {
                        Spacer(Modifier.height(8.dp))
                        Box(
                            modifier = Modifier
                                .clip(pillShape)
                                .background(C.surface)
                                .border(1.dp, C.borderSoft, pillShape)
                                .clickable(
                                    interactionSource = tafsirExpansionInteraction,
                                    indication = LocalIndication.current,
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
