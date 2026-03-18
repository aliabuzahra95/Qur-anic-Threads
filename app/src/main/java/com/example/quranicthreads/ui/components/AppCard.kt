package com.example.quranicthreads.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import com.example.quranicthreads.ui.theme.LocalAppColors

// ─── AppCard ──────────────────────────────────────────────────────────────────
// Standard card surface used across the app.
// border-radius: 16dp | padding: 13dp v / 15dp h | shadow: default level
@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    accentColor: Color? = null,
    interactionSource: MutableInteractionSource? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val C = LocalAppColors.current
    val shape = RoundedCornerShape(16.dp)
    val resolvedInteractionSource = interactionSource ?: remember { MutableInteractionSource() }
    val isPressed by resolvedInteractionSource.collectIsPressedAsState()
    val cardShadow = if (C.isDark) 3.dp else 1.dp
    val pressedScale by animateFloatAsState(
        targetValue = if (isPressed) 0.988f else 1f,
        label = "appCardPressedScale",
    )
    val pressedAlpha by animateFloatAsState(
        targetValue = if (isPressed) 0.985f else 1f,
        label = "appCardPressedAlpha",
    )

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = pressedScale
                scaleY = pressedScale
                alpha = pressedAlpha
            }
            .shadow(elevation = cardShadow, shape = shape, clip = false)
            .clip(shape)
            .background(C.surface)
            .border(width = 1.dp, color = C.border, shape = shape)
            .then(
                if (onClick != null)
                    Modifier.clickable(interactionSource = resolvedInteractionSource, indication = null) { onClick() }
                else Modifier
            ),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 13.dp, horizontal = 15.dp),
            content = content,
        )
    }
}

// ─── Hero Card ────────────────────────────────────────────────────────────────
// Used only for the Continue Reading card on Home.
// border-radius: 20dp | surfaceRaised bg | heroShadow
@Composable
fun HeroCard(
    modifier: Modifier = Modifier,
    interactionSource: MutableInteractionSource? = null,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val C = LocalAppColors.current
    val shape = RoundedCornerShape(20.dp)
    val resolvedInteractionSource = interactionSource ?: remember { MutableInteractionSource() }
    val isPressed by resolvedInteractionSource.collectIsPressedAsState()
    val heroTone = if (C.isDark) lerp(C.bg, C.surfaceRaised, 0.72f) else lerp(C.bg, C.surfaceRaised, 0.9f)
    val heroShadow = if (C.isDark) 6.dp else 1.5.dp
    val pressedScale by animateFloatAsState(
        targetValue = if (isPressed) 0.99f else 1f,
        label = "heroCardPressedScale",
    )
    val pressedAlpha by animateFloatAsState(
        targetValue = if (isPressed) 0.99f else 1f,
        label = "heroCardPressedAlpha",
    )

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = pressedScale
                scaleY = pressedScale
                alpha = pressedAlpha
            }
            .shadow(elevation = heroShadow, shape = shape, clip = false)
            .clip(shape)
            .background(heroTone)
            .border(width = 1.dp, color = C.border, shape = shape)
            .then(
                if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = resolvedInteractionSource,
                        indication = null,
                        onClick = onClick,
                    )
                } else {
                    Modifier
                }
            ),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 13.dp, horizontal = 15.dp),
            content = content,
        )
    }
}
