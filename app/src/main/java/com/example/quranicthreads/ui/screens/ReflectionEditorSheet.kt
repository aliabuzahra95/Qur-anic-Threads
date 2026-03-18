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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.quranicthreads.data.model.ReflectionEditorUiState
import com.example.quranicthreads.data.model.TagUiModel
import com.example.quranicthreads.ui.components.AppButton
import com.example.quranicthreads.ui.components.AppIconButton
import com.example.quranicthreads.ui.components.BtnVariant
import com.example.quranicthreads.ui.components.Pill
import com.example.quranicthreads.ui.theme.AppType
import com.example.quranicthreads.ui.theme.LocalAppColors
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReflectionEditorSheet(
    state: ReflectionEditorUiState,
    availableTags: List<TagUiModel>,
    onDismiss: () -> Unit,
    onTitleChanged: (String) -> Unit,
    onContentChanged: (String) -> Unit,
    onSave: () -> Unit,
    onOpenTagSheet: () -> Unit,
    onCloseTagSheet: () -> Unit,
    onNewTagNameChanged: (String) -> Unit,
    onCreateTag: () -> Unit,
    onToggleTag: (TagUiModel) -> Unit,
    onRequestDeleteTag: (TagUiModel) -> Unit,
    onCancelDeleteTag: () -> Unit,
    onConfirmDeleteTag: () -> Unit,
) {
    if (!state.isVisible) return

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
        val sectionShape = RoundedCornerShape(16.dp)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .heightIn(max = 500.dp)
                .verticalScroll(rememberScrollState())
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
                    text = "Reflection",
                    style = AppType.threadDetailTitle,
                    color = C.textPrimary,
                )
                AppIconButton(onClick = ::dismissSheet) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Close reflection editor",
                        tint = C.textSecondary,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }

            Column(
                modifier = Modifier
                    .padding(horizontal = 15.dp)
                    .clip(sectionShape)
                    .background(C.surface)
                    .border(1.dp, C.borderSoft, sectionShape)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (state.isStandalone) {
                            "Standalone reflection"
                        } else {
                            "${state.surahName} ${state.surahNumber}:${state.ayahNumber}"
                        },
                        style = AppType.cardSubtitle,
                        color = C.textPrimary,
                    )
                    Pill(label = state.typeLabel())
                }

                Spacer(Modifier.height(10.dp))

                if (state.isStandalone) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(C.surfaceRaised)
                            .border(1.dp, C.border, RoundedCornerShape(14.dp))
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                    ) {
                        BasicTextField(
                            value = state.title,
                            onValueChange = onTitleChanged,
                            textStyle = AppType.cardSubtitle.copy(color = C.textPrimary),
                            cursorBrush = SolidColor(C.primary),
                            modifier = Modifier.fillMaxWidth(),
                            decorationBox = { innerTextField ->
                                if (state.title.isBlank()) {
                                    Text(
                                        text = "Title",
                                        style = AppType.cardSubtitle,
                                        color = C.textMuted,
                                    )
                                }
                                innerTextField()
                            },
                        )
                    }

                    Spacer(Modifier.height(10.dp))
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 160.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(C.surfaceRaised)
                        .border(1.dp, C.border, RoundedCornerShape(14.dp))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                ) {
                    if (state.isLoading) {
                        Text(
                            text = "Loading reflection...",
                            style = AppType.bodyText,
                            color = C.textMuted,
                        )
                    } else {
                        BasicTextField(
                            value = state.content,
                            onValueChange = onContentChanged,
                            textStyle = AppType.bodyText.copy(color = C.textBody),
                            cursorBrush = SolidColor(C.primary),
                            modifier = Modifier.fillMaxWidth(),
                            decorationBox = { innerTextField ->
                                if (state.content.isBlank()) {
                                    Text(
                                        text = if (state.isStandalone) {
                                            "Write your standalone reflection..."
                                        } else {
                                            "Write your reflection for this ayah..."
                                        },
                                        style = AppType.bodyText,
                                        color = C.textMuted,
                                    )
                                }
                                innerTextField()
                            },
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                Text(
                    text = "TAGS",
                    style = AppType.sectionHeader,
                    color = C.sectionLabel,
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    state.attachedTags.forEach { tag ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(9.dp))
                                .background(C.surfaceRaised)
                                .border(1.dp, C.borderSoft, RoundedCornerShape(9.dp))
                                .padding(horizontal = 13.dp, vertical = 6.dp),
                        ) {
                            Text(
                                text = tag.name,
                                style = AppType.actionPill.copy(fontSize = 11.sp),
                                color = C.textSecondary,
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(9.dp))
                            .background(C.surfaceRaised)
                            .border(1.dp, C.borderSoft, RoundedCornerShape(9.dp))
                            .clickable(
                                interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                                indication = null,
                                onClick = onOpenTagSheet,
                            )
                            .padding(horizontal = 13.dp, vertical = 6.dp),
                    ) {
                        Text(
                            text = if (state.attachedTags.isEmpty()) "+ Add tags" else "+",
                            style = AppType.actionPill.copy(fontSize = 11.sp),
                            color = C.textSecondary,
                        )
                    }
                }

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    AppButton(
                        label = "Close",
                        variant = BtnVariant.Ghost,
                        small = true,
                        verticalPadding = 6.dp,
                        horizontalPadding = 13.dp,
                        fontSize = 11.sp,
                        onClick = ::dismissSheet,
                    )
                    Spacer(Modifier.width(8.dp))
                    AppButton(
                        label = if (state.isSaving) "Saving..." else "Save",
                        variant = BtnVariant.Ghost,
                        small = true,
                        verticalPadding = 6.dp,
                        horizontalPadding = 13.dp,
                        fontSize = 11.sp,
                        onClick = onSave,
                    )
                }
            }

            Spacer(Modifier.height(12.dp))
        }
    }

    TagPickerSheet(
        visible = state.isTagSheetVisible,
        attachedTags = state.attachedTags,
        availableTags = availableTags,
        newTagName = state.newTagName,
        pendingDeleteTag = state.pendingDeleteTag,
        onDismiss = onCloseTagSheet,
        onNewTagNameChanged = onNewTagNameChanged,
        onCreateTag = onCreateTag,
        onToggleTag = onToggleTag,
        onRequestDeleteTag = onRequestDeleteTag,
        onCancelDeleteTag = onCancelDeleteTag,
        onConfirmDeleteTag = onConfirmDeleteTag,
    )
}

private fun ReflectionEditorUiState.typeLabel(): String {
    val status = if (reflectionId == null) "New" else "Editing"
    return if (isStandalone) "$status · Standalone" else "$status · Ayah"
}
