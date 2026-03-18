package com.example.quranicthreads.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.LocalIndication
import androidx.compose.ui.graphics.lerp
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
    val isPressed by interactionSource.collectIsPressedAsState()
    val baseBg = if (active) C.primaryDim else C.iconBtnBg
    val pressedBg = if (active) lerp(baseBg, C.primary, 0.16f) else lerp(baseBg, C.surfaceRaised, 0.45f)
    val resolvedBg by animateColorAsState(
        targetValue = if (isPressed) pressedBg else baseBg,
        animationSpec = spring(stiffness = 700f, dampingRatio = 0.88f),
        label = "appIconButtonBg",
    )
    val resolvedBorder by animateColorAsState(
        targetValue = if (isPressed) C.borderMid else if (active) C.primaryBorder else C.iconBtnBorder,
        animationSpec = spring(stiffness = 700f, dampingRatio = 0.88f),
        label = "appIconButtonBorder",
    )

    Box(
        modifier = modifier
            .size(34.dp)
            .clip(shape)
            .background(resolvedBg)
            .border(1.dp, resolvedBorder, shape)
            .clickable(interactionSource = interactionSource, indication = LocalIndication.current) { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}
