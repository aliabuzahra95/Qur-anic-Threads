package com.example.quranicthreads.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.quranicthreads.ui.theme.DmSansFamily
import com.example.quranicthreads.ui.theme.LocalAppColors

// ─── RelationDivider ──────────────────────────────────────────────────────────
// Horizontal rule with centred label pill.
// amber = true → uses amberBorder line + amberDim pill + amber text
// amber = false → borderSoft line + primaryGlow pill + primaryBorder border
@Composable
fun RelationDivider(
    label: String,
    modifier: Modifier = Modifier,
    amber: Boolean = false,
) {
    val C = LocalAppColors.current
    val lineColor  = if (amber) C.amberBorder  else C.borderSoft
    val pillBg     = if (amber) C.amberDim     else C.primaryGlow
    val pillBorder = if (amber) C.amberBorder  else C.primaryBorder
    val textColor  = if (amber) C.amber        else C.textSecondary
    val pillShape  = RoundedCornerShape(20.dp)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 9.dp, horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        HorizontalDivider(modifier = Modifier.weight(1f), color = lineColor, thickness = 1.dp)

        Box(
            modifier = Modifier
                .padding(horizontal = 10.dp)
                .background(pillBg, pillShape)
                .border(1.dp, pillBorder, pillShape)
                .padding(vertical = 3.dp, horizontal = 12.dp),
        ) {
            Text(
                text      = label.uppercase(),
                color     = textColor,
                textAlign = TextAlign.Center,
                style     = androidx.compose.ui.text.TextStyle(
                    fontFamily    = DmSansFamily,
                    fontWeight    = FontWeight.SemiBold,
                    fontSize      = 10.sp,
                    letterSpacing = 0.8.sp,
                ),
            )
        }

        HorizontalDivider(modifier = Modifier.weight(1f), color = lineColor, thickness = 1.dp)
    }
}
