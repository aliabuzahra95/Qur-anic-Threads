package com.example.quranicthreads.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.quranicthreads.ui.theme.DmSansFamily
import com.example.quranicthreads.ui.theme.LocalAppColors

enum class BtnVariant { Ghost, Filled, Amber, Muted }

// ─── AppButton ────────────────────────────────────────────────────────────────
// Variants: ghost, filled, amber, muted
// Small:   5dp/11dp padding · 11sp
// Regular: 7dp/15dp padding · 12sp
// Border radius: 9dp
@Composable
fun AppButton(
    label: String,
    modifier: Modifier = Modifier,
    variant: BtnVariant = BtnVariant.Ghost,
    small: Boolean = false,
    verticalPadding: Dp? = null,
    horizontalPadding: Dp? = null,
    fontSize: TextUnit? = null,
    onClick: () -> Unit = {},
) {
    val C = LocalAppColors.current
    val shape = RoundedCornerShape(9.dp)

    val (baseBg, textColor, baseBorderColor) = when (variant) {
        BtnVariant.Ghost  -> Triple(Color.Transparent, C.primaryText, C.borderSoft)
        BtnVariant.Filled -> Triple(C.primaryDim,      C.primaryText, C.primaryBorder)
        BtnVariant.Amber  -> Triple(C.amberDim,        C.amber,       C.amberBorder)
        BtnVariant.Muted  -> Triple(Color.Transparent, C.textMuted,   Color.Transparent)
    }

    val vPad = verticalPadding ?: if (small) 5.dp else 7.dp
    val hPad = horizontalPadding ?: if (small) 11.dp else 15.dp
    val fSize = fontSize ?: if (small) 11.sp else 12.sp

    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val bg = if (isPressed) {
        when (variant) {
            BtnVariant.Ghost, BtnVariant.Muted -> lerp(C.surface, C.surfaceRaised, 0.55f)
            BtnVariant.Filled -> lerp(baseBg, C.primary, 0.12f)
            BtnVariant.Amber -> lerp(baseBg, C.amber, 0.1f)
        }
    } else {
        baseBg
    }
    val borderColor = if (isPressed && variant != BtnVariant.Muted) C.borderMid else baseBorderColor

    Text(
        text  = label,
        style = TextStyle(
            fontFamily   = DmSansFamily,
            fontWeight   = FontWeight.Medium,
            fontSize     = fSize,
            letterSpacing = 0.1.sp,
        ),
        color = textColor,
        modifier = modifier
            .clip(shape)
            .background(bg, shape)
            .border(1.dp, borderColor, shape)
            .clickable(interactionSource = interactionSource, indication = LocalIndication.current) { onClick() }
            .padding(vertical = vPad, horizontal = hPad),
    )
}
