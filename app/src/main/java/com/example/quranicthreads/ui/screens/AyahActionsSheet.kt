package com.example.quranicthreads.ui.screens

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.IosShare
import androidx.compose.material.icons.filled.Label
import androidx.compose.material.icons.filled.LabelOff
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.quranicthreads.ui.components.AppIconButton
import com.example.quranicthreads.ui.components.Pill
import com.example.quranicthreads.ui.theme.AppType
import com.example.quranicthreads.ui.theme.LocalAppColors
import kotlinx.coroutines.launch

data class AyahActionsUi(
    val surahNumber: Int,
    val ayahNumber: Int,
    val referenceLabel: String,
    val arabicText: String,
    val translation: String,
    val isBookmarked: Boolean,
    val hasReflection: Boolean,
    val hasTags: Boolean,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AyahActionsSheet(
    actions: AyahActionsUi?,
    onDismiss: () -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onToggleBookmark: () -> Unit,
    onEditReflection: () -> Unit,
    onManageTags: () -> Unit,
) {
    if (actions == null) return

    val C = LocalAppColors.current
    val coroutineScope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val sectionShape = RoundedCornerShape(16.dp)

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
                .heightIn(max = 560.dp)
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
                    text = "Ayah Actions",
                    style = AppType.threadDetailTitle,
                    color = C.textPrimary,
                )
                AppIconButton(onClick = ::dismissSheet) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Close ayah actions",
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
                        text = actions.referenceLabel,
                        style = AppType.cardSubtitle,
                        color = C.textPrimary,
                    )
                    if (actions.isBookmarked) {
                        Pill(
                            label = "Bookmarked",
                            color = C.primaryText,
                            bg = C.primaryDim,
                            border = C.primaryBorder,
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = actions.arabicText,
                    style = AppType.arabicAyah,
                    color = C.textPrimary,
                    textAlign = TextAlign.Right,
                    lineHeight = AppType.arabicAyah.fontSize * 1.65f,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (actions.translation.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = actions.translation,
                        style = AppType.secondaryText,
                        color = C.textBody,
                        lineHeight = AppType.secondaryText.fontSize * 1.55f,
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            Column(
                modifier = Modifier
                    .padding(horizontal = 15.dp)
                    .clip(sectionShape)
                    .background(C.surface)
                    .border(1.dp, C.borderSoft, sectionShape),
            ) {
                AyahActionRow(
                    label = "Copy",
                    icon = Icons.Filled.ContentCopy,
                    onClick = {
                        dismissSheet()
                        onCopy()
                    },
                )
                AyahActionRow(
                    label = "Share",
                    icon = Icons.Filled.IosShare,
                    onClick = {
                        dismissSheet()
                        onShare()
                    },
                )
                AyahActionRow(
                    label = if (actions.isBookmarked) "Remove bookmark" else "Bookmark",
                    icon = Icons.Filled.Bookmark,
                    onClick = {
                        dismissSheet()
                        onToggleBookmark()
                    },
                )
                AyahActionRow(
                    label = if (actions.hasReflection) "Edit reflection" else "Add reflection",
                    icon = Icons.Filled.Edit,
                    onClick = {
                        dismissSheet()
                        onEditReflection()
                    },
                )
                AyahActionRow(
                    label = if (actions.hasTags) "Remove tag" else "Add tag",
                    icon = if (actions.hasTags) Icons.Filled.LabelOff else Icons.Filled.Label,
                    onClick = {
                        dismissSheet()
                        onManageTags()
                    },
                    isLast = true,
                )
            }
        }
    }
}

@Composable
private fun AyahActionRow(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    isLast: Boolean = false,
) {
    val C = LocalAppColors.current
    val interactionSource = remember { MutableInteractionSource() }

    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onClick,
                )
                .padding(horizontal = 14.dp, vertical = 13.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = C.textSecondary,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = label,
                    style = AppType.bodyText,
                    color = C.textBody,
                )
            }
        }
        if (!isLast) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
                    .height(1.dp)
                    .background(C.dividerLine),
            )
        }
    }
}
