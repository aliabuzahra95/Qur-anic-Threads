package com.example.quranicthreads.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.example.quranicthreads.ui.theme.LocalAppColors

// ─── AppIconButton ────────────────────────────────────────────────────────────
// 34×34dp · 10dp radius
// Default:  iconBtnBg bg · iconBtnBorder border
// Active:   primaryDim bg · primaryBorder border
@Composable
fun AppIconButton(
    modifier: Modifier = Modifier,
    active: Boolean = false,
    onClick: () -> Unit = {},
    content: @Composable () -> Unit,
) {
    val C = LocalAppColors.current
    val shape = RoundedCornerShape(10.dp)
    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .size(34.dp)
            .clip(shape)
            .background(if (active) C.primaryDim else C.iconBtnBg)
            .border(1.dp, if (active) C.primaryBorder else C.iconBtnBorder, shape)
            .clickable(interactionSource = interactionSource, indication = null) { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}
