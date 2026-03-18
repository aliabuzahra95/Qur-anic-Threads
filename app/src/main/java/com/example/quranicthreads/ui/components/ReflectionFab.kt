package com.example.quranicthreads.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import com.example.quranicthreads.ui.theme.LocalAppColors

@Composable
fun ReflectionFab(
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val C = LocalAppColors.current
    val shape = RoundedCornerShape(14.dp)
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val baseBg = C.surfaceRaised
    val bg = if (isPressed) lerp(baseBg, C.surface, 0.5f) else baseBg

    Box(
        modifier = modifier
            .shadow(if (C.isDark) 5.dp else 1.dp, shape, clip = false)
            .clip(shape)
            .background(bg)
            .border(1.dp, if (isPressed) C.borderMid else C.borderSoft, shape)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick)
            .size(48.dp),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Filled.Edit,
            contentDescription = "Create reflection",
            tint = C.primaryText,
            modifier = Modifier.size(19.dp),
        )
    }
}
