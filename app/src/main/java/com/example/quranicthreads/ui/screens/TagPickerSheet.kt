package com.example.quranicthreads.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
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
import com.example.quranicthreads.data.model.TagUiModel
import com.example.quranicthreads.ui.components.AppButton
import com.example.quranicthreads.ui.components.AppIconButton
import com.example.quranicthreads.ui.components.BtnVariant
import com.example.quranicthreads.ui.components.Pill
import com.example.quranicthreads.ui.components.StudyConfirmDialog
import com.example.quranicthreads.ui.theme.AppType
import com.example.quranicthreads.ui.theme.LocalAppColors
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TagPickerSheet(
    visible: Boolean,
    attachedTags: List<TagUiModel>,
    availableTags: List<TagUiModel>,
    newTagName: String,
    pendingDeleteTag: TagUiModel?,
    onDismiss: () -> Unit,
    onNewTagNameChanged: (String) -> Unit,
    onCreateTag: () -> Unit,
    onToggleTag: (TagUiModel) -> Unit,
    onRequestDeleteTag: (TagUiModel) -> Unit,
    onCancelDeleteTag: () -> Unit,
    onConfirmDeleteTag: () -> Unit,
) {
    if (!visible) return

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
                .heightIn(max = 540.dp)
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
                Text("Tags", style = AppType.threadDetailTitle, color = C.textPrimary)
                AppIconButton(onClick = ::dismissSheet) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Close tags",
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
                Text("ATTACHED TAGS", style = AppType.sectionHeader, color = C.sectionLabel)
                Spacer(Modifier.height(8.dp))
                if (attachedTags.isEmpty()) {
                    Text(
                        text = "No tags attached yet.",
                        style = AppType.secondaryText,
                        color = C.textMuted,
                    )
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        attachedTags.forEach { tag ->
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(C.primaryDim)
                                    .border(1.dp, C.primaryBorder, RoundedCornerShape(8.dp))
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null,
                                    ) { onToggleTag(tag) }
                                    .padding(horizontal = 11.dp, vertical = 5.dp),
                            ) {
                                Text(
                                    text = "${tag.name}  ×",
                                    style = AppType.actionPill,
                                    color = C.primaryText,
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                Text("CREATE TAG", style = AppType.sectionHeader, color = C.sectionLabel)
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .background(C.surfaceRaised)
                            .border(1.dp, C.border, RoundedCornerShape(14.dp))
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                    ) {
                        BasicTextField(
                            value = newTagName,
                            onValueChange = onNewTagNameChanged,
                            textStyle = AppType.bodyText.copy(color = C.textBody),
                            cursorBrush = SolidColor(C.primary),
                            modifier = Modifier.fillMaxWidth(),
                            decorationBox = { innerTextField ->
                                if (newTagName.isBlank()) {
                                    Text(
                                        text = "Create a new tag",
                                        style = AppType.bodyText,
                                        color = C.textMuted,
                                    )
                                }
                                innerTextField()
                            },
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    AppButton(
                        label = "Create",
                        variant = BtnVariant.Filled,
                        small = true,
                        onClick = onCreateTag,
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            LazyColumn(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                item {
                    Text(
                        text = "EXISTING TAGS",
                        style = AppType.sectionHeader,
                        color = C.sectionLabel,
                        modifier = Modifier.padding(horizontal = 15.dp),
                    )
                }

                items(items = availableTags, key = { it.id }) { tag ->
                    val isAttached = attachedTags.any { it.id == tag.id }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 15.dp)
                            .clip(sectionShape)
                            .background(if (isAttached) C.primaryDim else C.surface)
                            .border(
                                width = 1.dp,
                                color = if (isAttached) C.primaryBorder else C.borderSoft,
                                shape = sectionShape,
                            )
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) { onToggleTag(tag) }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Pill(
                            label = tag.name,
                            color = if (isAttached) C.primaryText else C.textSecondary,
                            bg = if (isAttached) C.primaryDim else C.pillDefault,
                            border = if (isAttached) C.primaryBorder else C.pillBorderDef,
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = if (isAttached) "Selected" else "Use tag",
                                style = AppType.secondaryText,
                                color = if (isAttached) C.primary else C.textSecondary,
                            )
                            AppIconButton(onClick = { onRequestDeleteTag(tag) }) {
                                Icon(
                                    imageVector = Icons.Filled.DeleteOutline,
                                    contentDescription = "Delete tag",
                                    tint = C.textSecondary,
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                        }
                    }
                }

                item { Spacer(Modifier.height(8.dp)) }
            }
        }
    }

    if (pendingDeleteTag != null) {
        StudyConfirmDialog(
            title = "Delete Tag",
            message = "Delete \"${pendingDeleteTag.name}\" from the app? This removes it from all reflections.",
            confirmLabel = "Delete",
            onConfirm = onConfirmDeleteTag,
            onDismiss = onCancelDeleteTag,
        )
    }
}
