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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.IosShare
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PushPin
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.example.quranicthreads.data.model.ReflectionListItemUi
import com.example.quranicthreads.ui.components.AppIconButton
import com.example.quranicthreads.ui.components.Pill
import com.example.quranicthreads.ui.theme.AppType
import com.example.quranicthreads.ui.theme.LocalAppColors
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReflectionActionsSheet(
    reflection: ReflectionListItemUi?,
    onDismiss: () -> Unit,
    onOpenAyah: (ReflectionListItemUi) -> Unit,
    onEdit: (ReflectionListItemUi) -> Unit,
    onCopy: (ReflectionListItemUi) -> Unit,
    onShare: (ReflectionListItemUi) -> Unit,
    onTogglePinned: (ReflectionListItemUi) -> Unit,
    onDelete: (ReflectionListItemUi) -> Unit,
) {
    if (reflection == null) return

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
                    text = "Reflection Actions",
                    style = AppType.threadDetailTitle,
                    color = C.textPrimary,
                )
                AppIconButton(onClick = ::dismissSheet) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Close actions",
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
                        text = reflection.referenceLabel,
                        style = AppType.cardSubtitle,
                        color = C.textPrimary,
                    )
                    if (reflection.isPinned) {
                        Pill(
                            label = "Pinned",
                            color = C.primaryText,
                            bg = C.primaryDim,
                            border = C.primaryBorder,
                        )
                    } else {
                        Pill(label = reflection.typeLabel)
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = reflection.preview,
                    style = AppType.bodyText,
                    color = C.textBody,
                    lineHeight = AppType.bodyText.fontSize * 1.55f,
                )
            }

            Spacer(Modifier.height(12.dp))

            Column(
                modifier = Modifier
                    .padding(horizontal = 15.dp)
                    .clip(sectionShape)
                    .background(C.surface)
                    .border(1.dp, C.borderSoft, sectionShape),
            ) {
                if (!reflection.isStandalone) {
                    ReflectionActionRow(
                        label = "Open Ayah",
                        icon = Icons.Filled.OpenInNew,
                        onClick = { onOpenAyah(reflection) },
                    )
                }
                ReflectionActionRow(
                    label = "Edit",
                    icon = Icons.Filled.Edit,
                    onClick = { onEdit(reflection) },
                )
                ReflectionActionRow(
                    label = "Copy",
                    icon = Icons.Filled.ContentCopy,
                    onClick = { onCopy(reflection) },
                )
                ReflectionActionRow(
                    label = "Share",
                    icon = Icons.Filled.IosShare,
                    onClick = { onShare(reflection) },
                )
                ReflectionActionRow(
                    label = if (reflection.isPinned) "Unpin" else "Pin",
                    icon = Icons.Filled.PushPin,
                    onClick = { onTogglePinned(reflection) },
                )
                ReflectionActionRow(
                    label = "Delete",
                    icon = Icons.Filled.DeleteOutline,
                    accentColor = C.rose,
                    onClick = { onDelete(reflection) },
                    isLast = true,
                )
            }
        }
    }
}

@Composable
private fun ReflectionActionRow(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    accentColor: Color? = null,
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
                    tint = accentColor ?: C.textSecondary,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = label,
                    style = AppType.bodyText,
                    color = accentColor ?: C.textBody,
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
