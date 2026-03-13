package com.example.quranicthreads.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.quranicthreads.data.model.HomeDiscoveryPreview
import com.example.quranicthreads.data.model.TagUiModel
import com.example.quranicthreads.data.model.quranCatalog
import com.example.quranicthreads.data.settings.ReadingPositionStore
import com.example.quranicthreads.navigation.Routes
import com.example.quranicthreads.ui.components.*
import com.example.quranicthreads.ui.theme.AppType
import com.example.quranicthreads.ui.theme.LocalAppColors
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

private enum class RecentReflectionsLayout { List, Icon, Grid }
private enum class RecentReflectionsSort { Created, Modified }

// ─── HomeScreen ───────────────────────────────────────────────────────────────
@Composable
fun HomeScreen(
    isDark: Boolean,
    onToggleTheme: () -> Unit,
    onOpenSettings: () -> Unit,
    onNavigate: (String) -> Unit,
    readingPositionStore: ReadingPositionStore,
    reflectionsViewModel: ReflectionsViewModel,
    onOpenReflection: (Long) -> Unit,
    onOpenAyah: (Int, Int) -> Unit,
    threadsViewModel: ThreadsViewModel,
) {
    val C = LocalAppColors.current
    val homeDiscoveryPreview by threadsViewModel.homePreview.collectAsState()
    val readingPosition by readingPositionStore.readingPosition.collectAsState(
        initial = com.example.quranicthreads.data.model.ReadingPosition()
    )
    val recentReflections by reflectionsViewModel.recentReflections.collectAsState()
    val allReflections by reflectionsViewModel.allReflections.collectAsState()
    var recentLayout by rememberSaveable { mutableStateOf(RecentReflectionsLayout.List) }
    var recentSort by rememberSaveable { mutableStateOf(RecentReflectionsSort.Modified) }
    var showRecentReflectionsMenu by remember { mutableStateOf(false) }
    val lastReadSurah = quranCatalog.firstOrNull { it.num == readingPosition.surahNumber } ?: quranCatalog.first()
    val progress = (readingPosition.ayahNumber.toFloat() / lastReadSurah.ayat.toFloat()).coerceIn(0f, 1f)
    val progressPercent = (progress * 100).toInt()
    val displayedRecentReflections = remember(allReflections, recentReflections, recentSort) {
        val source = if (allReflections.isNotEmpty()) allReflections else recentReflections
        when (recentSort) {
            RecentReflectionsSort.Created -> source.sortedByDescending { it.createdAt }
            RecentReflectionsSort.Modified -> source.sortedByDescending { it.updatedAt }
        }.take(3)
    }
    val weeklyActivity = remember(readingPosition, allReflections) {
        buildWeeklyActivitySummary(
            readingPosition = readingPosition,
            reflections = allReflections,
        )
    }

    Column(modifier = Modifier
        .fillMaxSize()
        .background(C.bg)
    ) {
        // ── Top Bar ──────────────────────────────────────────────────────────
        HomeTopBar(
            isDark = isDark,
            onToggleTheme = onToggleTheme,
            onOpenSettings = onOpenSettings,
        )

        // ── Scrollable content ────────────────────────────────────────────────
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 15.dp),
        ) {
            Spacer(Modifier.height(4.dp))

            // ── 10.1 Continue Reading Hero Card ──────────────────────────────
            HeroCard(
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    onOpenAyah(lastReadSurah.num, readingPosition.ayahNumber)
                },
            ) {
                Text(
                    text  = "CONTINUE READING",
                    style = AppType.sectionHeader.copy(
                        fontSize      = 10.sp,
                        letterSpacing = 1.1.sp,
                        fontWeight    = FontWeight.Bold,
                    ),
                    color = C.primaryText,
                )
                Spacer(Modifier.height(7.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top,
                ) {
                    Column {
                        Text(lastReadSurah.name, style = AppType.heroName, color = C.textPrimary)
                        Spacer(Modifier.height(3.dp))
                        Text(
                            "Ayah ${readingPosition.ayahNumber} of ${lastReadSurah.ayat} · ${lastReadSurah.type}",
                            style = AppType.secondaryText,
                            color = C.textSecondary,
                        )
                    }
                    Text(
                        text  = lastReadSurah.arabic,
                        style = AppType.arabicDecorative,
                        color = C.arabicOpacity,
                    )
                }
                Spacer(Modifier.height(10.dp))
                // Progress bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.5.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(C.progressTrack),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(4.dp))
                            .background(C.primary),
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text("$progressPercent% complete", style = AppType.smallText, color = C.textMuted)
                Spacer(Modifier.height(9.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    AppButton(
                        label = "Resume →",
                        variant = BtnVariant.Ghost,
                        small = true,
                        onClick = { onOpenAyah(lastReadSurah.num, readingPosition.ayahNumber) },
                    )
                }
            }

            Spacer(Modifier.height(20.dp))

            // ── 10.2 Recent Reflections ───────────────────────────────────────
            SectionHeader(
                title = "Recent Reflections",
                trailing = {
                    Box {
                        AppIconButton(onClick = { showRecentReflectionsMenu = true }) {
                            Icon(
                                imageVector = Icons.Filled.FilterList,
                                contentDescription = "Filter recent reflections",
                                tint = C.textSecondary,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                        DropdownMenu(
                            expanded = showRecentReflectionsMenu,
                            onDismissRequest = { showRecentReflectionsMenu = false },
                            modifier = Modifier
                                .width(190.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .border(1.dp, C.borderSoft, RoundedCornerShape(16.dp)),
                            containerColor = C.surface,
                            tonalElevation = 0.dp,
                            shadowElevation = 0.dp,
                        ) {
                            HomeMenuSectionLabel("LAYOUT")
                            RecentReflectionMenuItem(
                                label = "List",
                                isSelected = recentLayout == RecentReflectionsLayout.List,
                                onClick = {
                                    recentLayout = RecentReflectionsLayout.List
                                    showRecentReflectionsMenu = false
                                },
                            )
                            RecentReflectionMenuItem(
                                label = "Icon",
                                isSelected = recentLayout == RecentReflectionsLayout.Icon,
                                onClick = {
                                    recentLayout = RecentReflectionsLayout.Icon
                                    showRecentReflectionsMenu = false
                                },
                            )
                            RecentReflectionMenuItem(
                                label = "Grid",
                                isSelected = recentLayout == RecentReflectionsLayout.Grid,
                                onClick = {
                                    recentLayout = RecentReflectionsLayout.Grid
                                    showRecentReflectionsMenu = false
                                },
                            )
                            HomeMenuSectionLabel("SORT")
                            RecentReflectionMenuItem(
                                label = "Created",
                                isSelected = recentSort == RecentReflectionsSort.Created,
                                onClick = {
                                    recentSort = RecentReflectionsSort.Created
                                    showRecentReflectionsMenu = false
                                },
                            )
                            RecentReflectionMenuItem(
                                label = "Modified",
                                isSelected = recentSort == RecentReflectionsSort.Modified,
                                onClick = {
                                    recentSort = RecentReflectionsSort.Modified
                                    showRecentReflectionsMenu = false
                                },
                            )
                        }
                    }
                },
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (displayedRecentReflections.isEmpty()) {
                    AppCard(accentColor = C.accentBar) {
                        Text(
                            text = "No reflections yet. Add one from an ayah to see it here.",
                            style = AppType.bodyText,
                            color = C.textBody,
                        )
                    }
                } else {
                    when (recentLayout) {
                        RecentReflectionsLayout.List -> {
                            displayedRecentReflections.forEach { reflection ->
                                ReflectionCard(
                                    ref = reflection.referenceLabel,
                                    metaLabel = "Ayah ${reflection.ayahNumber}",
                                    text = reflection.preview,
                                    onClick = { onOpenReflection(reflection.id) },
                                    maxLines = 2,
                                    showFooter = true,
                                    isExpanded = false,
                                    isPinned = reflection.isPinned,
                                    onLongPress = { reflectionsViewModel.openActions(reflection) },
                                    onOpenAyah = {
                                        onOpenAyah(reflection.surahNumber, reflection.ayahNumber)
                                    },
                                    onEdit = {
                                        val surah = quranCatalog.firstOrNull { it.num == reflection.surahNumber } ?: quranCatalog.first()
                                        reflectionsViewModel.openEditor(surah, reflection.ayahNumber)
                                    },
                                    footerLabel = "",
                                )
                            }
                        }

                        RecentReflectionsLayout.Icon -> {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                displayedRecentReflections.forEach { reflection ->
                                    CompactReflectionIconCard(
                                        reflection = reflection,
                                        modifier = Modifier.weight(1f),
                                        onOpenReflection = { onOpenReflection(reflection.id) },
                                        onLongPress = { reflectionsViewModel.openActions(reflection) },
                                    )
                                }
                            }
                        }

                        RecentReflectionsLayout.Grid -> {
                            displayedRecentReflections.chunked(2).forEach { rowItems ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    rowItems.forEach { reflection ->
                                        CompactReflectionGridCard(
                                            reflection = reflection,
                                            modifier = Modifier.weight(1f),
                                            onOpenReflection = { onOpenReflection(reflection.id) },
                                            onLongPress = { reflectionsViewModel.openActions(reflection) },
                                        )
                                    }
                                    if (rowItems.size == 1) {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(18.dp))

            // ── 10.3 Connections ──────────────────────────────────────────────
            SectionHeader(title = "Thread Discovery")
            ThreadDiscoveryCard(
                preview = homeDiscoveryPreview,
                onClick = { onNavigate(Routes.THREADS) },
            )

            Spacer(Modifier.height(18.dp))

            // ── 10.4 Weekly Activity ──────────────────────────────────────────
            SectionHeader(title = "Weekly Activity")
            AppCard(accentColor = C.violetBar) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(
                        "${weeklyActivity.activeDayCount} ${if (weeklyActivity.activeDayCount == 1) "day" else "days"} active",
                        "${weeklyActivity.reflectionsWrittenCount} ${if (weeklyActivity.reflectionsWrittenCount == 1) "reflection" else "reflections"} written",
                        "Last studied: ${weeklyActivity.lastStudiedLabel}",
                    ).forEach { stat ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(4.dp)
                                    .clip(CircleShape)
                                    .background(C.violet),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(stat, style = AppType.bodyText, color = C.textBody)
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(C.border),
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text  = "THIS WEEK",
                    style = AppType.sectionHeader.copy(fontSize = 10.sp, letterSpacing = 0.9.sp),
                    color = C.sectionLabel,
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    weeklyActivity.weekDays.forEach { weekDay ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape)
                                    .background(if (weekDay.isActive) C.primaryDim else Color.Transparent)
                                    .border(
                                        width = 1.5.dp,
                                        color = if (weekDay.isActive) C.primaryBorder else C.borderMid,
                                        shape = CircleShape,
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (weekDay.isActive) {
                                    Text("✓", style = AppType.secondaryText, color = C.primary)
                                }
                            }
                            Text(
                                text  = weekDay.label,
                                style = AppType.navLabel.copy(fontSize = 9.sp),
                                color = C.textMuted,
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun ThreadDiscoveryCard(
    preview: HomeDiscoveryPreview?,
    onClick: () -> Unit,
) {
    val C = LocalAppColors.current
    AppCard(
        accentColor = C.greenBar,
        onClick = onClick,
    ) {
        if (preview == null) {
            Text(
                text = "Threads will surface related ayahs, themes, roots, and repeated phrases once you save or reflect on a few verses.",
                style = AppType.bodyText,
                color = C.textBody,
                lineHeight = AppType.bodyText.fontSize * 1.55f,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Open Threads",
                style = AppType.secondaryText,
                color = C.primary,
            )
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = preview.title,
                    style = AppType.cardSubtitle,
                    color = C.primaryText,
                )
                Pill(
                    label = "Personal",
                    color = C.green,
                    bg = C.greenDim,
                    border = C.greenBorder,
                )
            }
            Spacer(Modifier.height(5.dp))
            Text(
                text = preview.summary,
                style = AppType.bodyText,
                color = C.textBody,
                lineHeight = AppType.bodyText.fontSize * 1.55f,
            )
            if (preview.dataPoints.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    preview.dataPoints.take(3).forEach { point ->
                        Pill(label = point)
                    }
                }
            }
        }
    }
}

private data class WeeklyActivityDay(
    val label: String,
    val isActive: Boolean,
)

private data class WeeklyActivitySummary(
    val activeDayCount: Int,
    val reflectionsWrittenCount: Int,
    val lastStudiedLabel: String,
    val weekDays: List<WeeklyActivityDay>,
)

private fun buildWeeklyActivitySummary(
    readingPosition: com.example.quranicthreads.data.model.ReadingPosition,
    reflections: List<com.example.quranicthreads.data.model.ReflectionListItemUi>,
): WeeklyActivitySummary {
    val zoneId = ZoneId.systemDefault()
    val today = LocalDate.now(zoneId)
    val weekStart = today.minusDays((today.dayOfWeek.value % 7).toLong())
    val weekDates = (0L..6L).map { offset -> weekStart.plusDays(offset) }
    val weekDateSet = weekDates.toSet()

    val readingActivityDays = readingPosition.studyDayKeys
        .mapNotNull { value -> runCatching { LocalDate.parse(value) }.getOrNull() }
        .filter { it in weekDateSet }
        .toSet()

    val reflectionActivityDays = reflections
        .map { reflection ->
            Instant.ofEpochMilli(reflection.updatedAt)
                .atZone(zoneId)
                .toLocalDate()
        }
        .filter { it in weekDateSet }
        .toSet()

    val activeDates = readingActivityDays + reflectionActivityDays
    val reflectionsWrittenCount = reflections.count { reflection ->
        val createdDate = Instant.ofEpochMilli(reflection.createdAt)
            .atZone(zoneId)
            .toLocalDate()
        createdDate in weekDateSet
    }

    val lastReadSurah = quranCatalog.firstOrNull { it.num == readingPosition.surahNumber } ?: quranCatalog.first()

    return WeeklyActivitySummary(
        activeDayCount = activeDates.size,
        reflectionsWrittenCount = reflectionsWrittenCount,
        lastStudiedLabel = "${lastReadSurah.name} ${readingPosition.surahNumber}:${readingPosition.ayahNumber}",
        weekDays = weekDates.mapIndexed { index, date ->
            WeeklyActivityDay(
                label = listOf("S", "M", "T", "W", "T", "F", "S")[index],
                isActive = date in activeDates,
            )
        },
    )
}

// ─── Home Top Bar ─────────────────────────────────────────────────────────────
@Composable
private fun HomeTopBar(
    isDark: Boolean,
    onToggleTheme: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val C = LocalAppColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(C.bg)
            .padding(horizontal = 15.dp, vertical = 7.dp)
            .padding(bottom = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text  = "Qur'an Study",
            style = AppType.screenTitle,
            color = C.textPrimary,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            // Theme toggle
            AppIconButton(active = true, onClick = onToggleTheme) {
                Icon(
                    imageVector        = if (isDark) Icons.Filled.WbSunny else Icons.Filled.DarkMode,
                    contentDescription = "Toggle theme",
                    tint               = C.textSecondary,
                    modifier           = Modifier.size(16.dp),
                )
            }
            AppIconButton(onClick = onOpenSettings) {
                Icon(
                    imageVector        = Icons.Filled.Settings,
                    contentDescription = "Settings",
                    tint               = C.textSecondary,
                    modifier           = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
private fun HomeMenuSectionLabel(text: String) {
    val C = LocalAppColors.current
    Text(
        text = text,
        style = AppType.sectionHeader,
        color = C.sectionLabel,
        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
    )
}

@Composable
private fun RecentReflectionMenuItem(
    label: String,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    val C = LocalAppColors.current
    val interactionSource = remember { MutableInteractionSource() }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 14.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = AppType.bodyText,
            color = if (isSelected) C.primaryText else C.textBody,
        )
        if (isSelected) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(C.primary),
            )
        }
    }
}

@Composable
@OptIn(ExperimentalFoundationApi::class)
private fun CompactReflectionIconCard(
    reflection: com.example.quranicthreads.data.model.ReflectionListItemUi,
    modifier: Modifier = Modifier,
    onOpenReflection: () -> Unit,
    onLongPress: () -> Unit,
) {
    val C = LocalAppColors.current
    val interactionSource = remember { MutableInteractionSource() }

    AppCard(
        modifier = modifier.combinedClickable(
            interactionSource = interactionSource,
            indication = null,
            onClick = onOpenReflection,
            onLongClick = onLongPress,
        ),
        accentColor = C.accentBar,
        interactionSource = interactionSource,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.Start,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (reflection.isPinned) C.primaryDim else C.surfaceRaised)
                    .border(
                        1.dp,
                        if (reflection.isPinned) C.primaryBorder else C.borderSoft,
                        RoundedCornerShape(10.dp),
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (reflection.isPinned) Icons.Filled.PushPin else Icons.Filled.Edit,
                    contentDescription = null,
                    tint = if (reflection.isPinned) C.primary else C.textSecondary,
                    modifier = Modifier.size(14.dp),
                )
            }
            Text(
                text = reflection.surahName,
                style = AppType.cardSubtitle,
                color = C.primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "Ayah ${reflection.ayahNumber}",
                style = AppType.secondaryText,
                color = C.textSecondary,
            )
        }
    }
}

@Composable
@OptIn(ExperimentalFoundationApi::class)
private fun CompactReflectionGridCard(
    reflection: com.example.quranicthreads.data.model.ReflectionListItemUi,
    modifier: Modifier = Modifier,
    onOpenReflection: () -> Unit,
    onLongPress: () -> Unit,
) {
    val C = LocalAppColors.current
    val interactionSource = remember { MutableInteractionSource() }

    AppCard(
        modifier = modifier.combinedClickable(
            interactionSource = interactionSource,
            indication = null,
            onClick = onOpenReflection,
            onLongClick = onLongPress,
        ),
        accentColor = C.accentBar,
        interactionSource = interactionSource,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = reflection.surahName,
                style = AppType.cardSubtitle,
                color = C.primaryText,
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (reflection.isPinned) {
                Icon(
                    imageVector = Icons.Filled.PushPin,
                    contentDescription = null,
                    tint = C.primary,
                    modifier = Modifier.size(12.dp),
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Pill(label = "Ayah ${reflection.ayahNumber}")
        Spacer(Modifier.height(8.dp))
        Text(
            text = reflection.preview,
            style = AppType.bodyText,
            color = C.textBody,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            lineHeight = AppType.bodyText.fontSize * 1.5f,
        )
    }
}

// ─── Reflection card (shared between Home and Reflections) ───────────────────
@Composable
@OptIn(ExperimentalFoundationApi::class)
fun ReflectionCard(
    ref: String,
    metaLabel: String,
    text: String,
    onClick: (() -> Unit)? = null,
    maxLines: Int = Int.MAX_VALUE,
    showFooter: Boolean = true,
    footerLabel: String = "Saved reflection",
    isExpanded: Boolean = false,
    onOpenAyah: (() -> Unit)? = null,
    onEdit: (() -> Unit)? = null,
    onLongPress: (() -> Unit)? = null,
    isPinned: Boolean = false,
    tags: List<TagUiModel> = emptyList(),
) {
    val C = LocalAppColors.current
    val interactionSource = remember { MutableInteractionSource() }
    AppCard(
        accentColor = C.accentBar,
        modifier = Modifier.combinedClickable(
            interactionSource = interactionSource,
            indication = null,
            onClick = { onClick?.invoke() },
            onLongClick = { onLongPress?.invoke() },
        ),
        interactionSource = interactionSource,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 5.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                modifier = Modifier.weight(1f),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(ref, style = AppType.cardSubtitle, color = C.primaryText)
                if (isPinned) {
                    Icon(
                        imageVector = Icons.Filled.PushPin,
                        contentDescription = "Pinned reflection",
                        tint = C.primary,
                        modifier = Modifier.size(12.dp),
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Pill(label = metaLabel)
        }
        Text(
            text       = text,
            style      = AppType.bodyText,
            color      = C.textBody,
            lineHeight = AppType.bodyText.fontSize * 1.55f,
            maxLines = if (isExpanded) Int.MAX_VALUE else maxLines,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(bottom = if (tags.isNotEmpty() || showFooter) 9.dp else 0.dp),
        )
        if (tags.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(bottom = if (showFooter) 9.dp else 0.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                tags.forEach { tag ->
                    Pill(label = tag.name)
                }
            }
        }
        if (showFooter) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(C.dividerLine),
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(
                    text = "Open ayah",
                    style = AppType.secondaryText,
                    color = C.textSecondary,
                    modifier = Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) { onOpenAyah?.invoke() },
                )
                Text(
                    text = "Edit",
                    style = AppType.secondaryText,
                    color = C.textSecondary,
                    modifier = Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) { onEdit?.invoke() },
                )
                Spacer(Modifier.weight(1f))
                if (footerLabel.isNotBlank()) {
                    Text(
                        text = footerLabel,
                        style = AppType.secondaryText,
                        color = C.textSecondary,
                    )
                }
            }
        }
    }
}
