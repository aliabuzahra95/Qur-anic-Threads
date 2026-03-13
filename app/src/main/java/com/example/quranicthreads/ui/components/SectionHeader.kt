package com.example.quranicthreads.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.quranicthreads.ui.theme.AppType
import com.example.quranicthreads.ui.theme.LocalAppColors

// ─── SectionHeader ────────────────────────────────────────────────────────────
// 11sp · 700 · uppercase · letterSpacing 0.10em · sectionLabel color
// marginBottom 10dp — callers add Spacer(Modifier.height(10.dp)) after SH, or
// we include it in the layout. We add it here via paddingBottom.
@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    trailing: @Composable (() -> Unit)? = null,
) {
    val C = LocalAppColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title.uppercase(),
            style = AppType.sectionHeader,
            color = C.sectionLabel,
        )
        if (trailing != null) trailing()
    }
}
