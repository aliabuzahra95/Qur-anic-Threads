package com.example.quranicthreads.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.quranicthreads.ui.theme.AppType
import com.example.quranicthreads.ui.theme.LocalAppColors

@Composable
fun Pill(
    label: String,
    modifier: Modifier = Modifier,
    color: Color? = null,
    bg: Color? = null,
    border: Color? = null,
) {
    val C = LocalAppColors.current
    val shape = RoundedCornerShape(6.dp)

    Text(
        text = label,
        style = AppType.pillLabel,
        color = color ?: C.textSecondary,
        modifier = modifier
            .background(color = bg ?: C.pillDefault, shape = shape)
            .border(width = 1.dp, color = border ?: C.pillBorderDef, shape = shape)
            .padding(vertical = 4.dp, horizontal = 10.dp),
        maxLines = 1,
    )
}
