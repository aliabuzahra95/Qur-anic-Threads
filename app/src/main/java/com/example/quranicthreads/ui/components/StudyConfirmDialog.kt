package com.example.quranicthreads.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.quranicthreads.ui.theme.AppType
import com.example.quranicthreads.ui.theme.LocalAppColors

@Composable
fun StudyConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    dismissLabel: String = "Cancel",
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    val C = LocalAppColors.current
    val shape = RoundedCornerShape(20.dp)

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(C.surface)
                .border(1.dp, C.borderSoft, shape)
                .padding(horizontal = 18.dp, vertical = 16.dp),
        ) {
            Text(
                text = title,
                style = AppType.cardSubtitle,
                color = C.textPrimary,
            )
            Spacer(Modifier.padding(top = 6.dp))
            Text(
                text = message,
                style = AppType.bodyText,
                color = C.textBody,
                lineHeight = AppType.bodyText.fontSize * 1.55f,
            )
            Spacer(Modifier.padding(top = 14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                AppButton(
                    label = dismissLabel,
                    variant = BtnVariant.Ghost,
                    small = true,
                    onClick = onDismiss,
                )
                Spacer(Modifier.padding(start = 8.dp))
                AppButton(
                    label = confirmLabel,
                    variant = BtnVariant.Filled,
                    small = true,
                    onClick = onConfirm,
                )
            }
        }
    }
}
