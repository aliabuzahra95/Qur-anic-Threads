package com.example.quranicthreads.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
    val resolvedColor by animateColorAsState(
        targetValue = color ?: C.textSecondary,
        animationSpec = spring(stiffness = 720f, dampingRatio = 0.9f),
        label = "pillTextColor",
    )
    val resolvedBg by animateColorAsState(
        targetValue = bg ?: C.pillDefault,
        animationSpec = spring(stiffness = 720f, dampingRatio = 0.9f),
        label = "pillBgColor",
    )
    val resolvedBorder by animateColorAsState(
        targetValue = border ?: C.pillBorderDef,
        animationSpec = spring(stiffness = 720f, dampingRatio = 0.9f),
        label = "pillBorderColor",
    )

    Text(
        text = label,
        style = AppType.pillLabel,
        color = resolvedColor,
        modifier = modifier
            .background(color = resolvedBg, shape = shape)
            .border(width = 1.dp, color = resolvedBorder, shape = shape)
            .padding(vertical = 4.dp, horizontal = 10.dp),
        maxLines = 1,
    )
}
