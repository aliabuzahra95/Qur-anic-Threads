package com.example.quranicthreads.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.quranicthreads.data.model.SurahInfo
import com.example.quranicthreads.data.model.sampleSurahs
import com.example.quranicthreads.ui.components.AppIconButton
import com.example.quranicthreads.ui.theme.AppType
import com.example.quranicthreads.ui.theme.DmSansFamily
import com.example.quranicthreads.ui.theme.LocalAppColors
import kotlinx.coroutines.launch
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState

// ─── SurahSelectorSheet ───────────────────────────────────────────────────────
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SurahSelectorSheet(
    visible: Boolean,
    currentSurahNum: Int,
    onClose: () -> Unit,
    onSelect: (SurahInfo) -> Unit,
) {
    if (!visible) return

    val C = LocalAppColors.current
    val coroutineScope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { true },
    )

    fun dismissSheet() {
        coroutineScope.launch {
            sheetState.hide()
            onClose()
        }
    }

    ModalBottomSheet(
        onDismissRequest = ::dismissSheet,
        sheetState = sheetState,
        containerColor = C.bg,
        contentColor = C.textPrimary,
        scrimColor = C.bg.copy(alpha = 0.44f),
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        tonalElevation = 0.dp,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 8.dp, bottom = 2.dp)
                    .width(36.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(C.borderMid),
            )
        },
    ) {
        SurahSelectorContent(
            currentSurahNum = currentSurahNum,
            onClose = ::dismissSheet,
            onSelect = onSelect,
        )
    }
}

@Composable
private fun SurahSelectorContent(
    currentSurahNum: Int,
    onClose: () -> Unit,
    onSelect: (SurahInfo) -> Unit,
) {
    val C = LocalAppColors.current
    var search     by remember { mutableStateOf("") }
    var typeFilter by remember { mutableStateOf("All") }

    val filtered = sampleSurahs.filter { s ->
        val matchesType   = typeFilter == "All" || s.type == typeFilter
        val q             = search.lowercase()
        val matchesSearch = q.isEmpty() || s.name.lowercase().contains(q) || s.arabic.contains(search) || s.num.toString().contains(q)
        matchesType && matchesSearch
    }

    // Group by Juz
    val juzGroups = mutableListOf<Pair<Int, List<SurahInfo>>>()
    var lastJuz   = -1
    filtered.forEach { s ->
        if (s.juz != lastJuz) {
            juzGroups.add(Pair(s.juz, mutableListOf(s)))
            lastJuz = s.juz
        } else {
            val last = juzGroups.last()
            juzGroups[juzGroups.lastIndex] = last.copy(second = last.second + s)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .heightIn(max = 640.dp)
            .padding(bottom = 8.dp),
    ) {
        // Header row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 15.dp)
                .padding(top = 6.dp, bottom = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text  = "Select Surah",
                style = AppType.threadDetailTitle,
                color = C.textPrimary,
            )
            AppIconButton(onClick = onClose) {
                Icon(
                    imageVector        = Icons.Filled.Close,
                    contentDescription = "Close",
                    tint               = C.textSecondary,
                    modifier           = Modifier.size(14.dp),
                )
            }
        }

        // Search bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 15.dp)
                .padding(bottom = 10.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(C.surface)
                .border(1.dp, C.borderSoft, RoundedCornerShape(14.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector        = Icons.Filled.Search,
                contentDescription = "Search",
                tint               = C.textSecondary,
                modifier           = Modifier.size(14.dp),
            )
            BasicTextField(
                value         = search,
                onValueChange = { search = it },
                textStyle     = AppType.bodyText.copy(color = C.textPrimary),
                cursorBrush   = SolidColor(C.primary),
                singleLine    = true,
                modifier      = Modifier.weight(1f),
                decorationBox = { inner ->
                    if (search.isEmpty()) {
                        Text(
                            text  = "Search by name, Arabic, or number...",
                            style = AppType.bodyText,
                            color = C.textMuted,
                        )
                    }
                    inner()
                },
            )
        }

        // Type filter pills
        Row(
            modifier = Modifier
                .padding(horizontal = 15.dp)
                .padding(bottom = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            listOf("All 114", "Makki", "Madani").forEach { label ->
                val filterKey = if (label == "All 114") "All" else label
                val isActive  = typeFilter == filterKey
                val pillShape = RoundedCornerShape(20.dp)
                val interactionSource = remember { MutableInteractionSource() }

                Text(
                    text  = label,
                    style = AppType.secondaryText.copy(fontWeight = FontWeight.Medium),
                    color = if (isActive) C.primaryText else C.textSecondary,
                    modifier = Modifier
                        .clip(pillShape)
                        .background(if (isActive) C.primaryDim else Color.Transparent)
                        .border(
                            width = 1.5.dp,
                            color = if (isActive) C.primary else C.border,
                            shape = pillShape,
                        )
                        .clickable(interactionSource = interactionSource, indication = null) {
                            typeFilter = filterKey
                        }
                        .padding(vertical = 6.dp, horizontal = 14.dp),
                )
            }
        }

        // Surah list
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 15.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            juzGroups.forEach { (juz, surahs) ->
                item(key = "juz_$juz") {
                    JuzDivider(juzNumber = juz)
                    Spacer(Modifier.height(6.dp))
                }
                items(items = surahs, key = { it.num }) { surah ->
                    SurahRow(
                        surah       = surah,
                        isCurrent   = surah.num == currentSurahNum,
                        onClick     = { onSelect(surah); onClose() },
                    )
                }
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

// ─── Juz divider ──────────────────────────────────────────────────────────────
@Composable
private fun JuzDivider(juzNumber: Int) {
    val C = LocalAppColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(
            text  = "JUZ $juzNumber",
            style = AppType.sectionHeader.copy(fontSize = 10.sp, letterSpacing = 0.9.sp),
            color = C.sectionLabel,
        )
        HorizontalDivider(
            modifier  = Modifier.weight(1f),
            color     = C.primary.copy(alpha = 0.14f),
            thickness = 1.dp,
        )
    }
}

// ─── Surah row ────────────────────────────────────────────────────────────────
@Composable
private fun SurahRow(surah: SurahInfo, isCurrent: Boolean, onClick: () -> Unit) {
    val C     = LocalAppColors.current
    val shape = RoundedCornerShape(14.dp)
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressedScale by animateFloatAsState(
        targetValue = if (isPressed) 0.989f else 1f,
        label = "surahRowPressedScale",
    )
    val pressedAlpha by animateFloatAsState(
        targetValue = if (isPressed) 0.985f else 1f,
        label = "surahRowPressedAlpha",
    )

    Row(
        modifier = Modifier
            .graphicsLayer {
                scaleX = pressedScale
                scaleY = pressedScale
                alpha = pressedAlpha
            }
            .fillMaxWidth()
            .clip(shape)
            .background(if (isCurrent) C.surfaceRaised.copy(alpha = if (C.isDark) 0.42f else 0.55f) else Color.Transparent)
            .border(
                width = 1.dp,
                color = if (isCurrent) C.border.copy(alpha = if (C.isDark) 0.32f else 0.45f) else Color.Transparent,
                shape = shape,
            )
            .clickable(interactionSource = interactionSource, indication = null) { onClick() }
            .padding(horizontal = 13.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Number circle
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .border(1.5.dp, C.borderMid, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text  = surah.num.toString(),
                style = AppType.secondaryText.copy(fontWeight = FontWeight.SemiBold),
                color = C.textSecondary,
            )
        }

        // Info column
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(surah.name, style = AppType.cardSubtitle, color = C.textPrimary)
                Text(
                    text  = surah.type,
                    style = AppType.smallText.copy(fontWeight = FontWeight.Medium),
                    color = C.textMuted,
                )
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text  = "${surah.ayat} ayat",
                style = AppType.smallText,
                color = C.textMuted,
            )
        }

        // Arabic name
        Text(
            text  = surah.arabic,
            style = AppType.arabicSurahName,
            color = C.textSecondary,
        )

        // Chevron — only for current surah
        if (isCurrent) {
            Text("›", color = C.textMuted, fontSize = 18.sp, fontFamily = DmSansFamily)
        }
    }
}
