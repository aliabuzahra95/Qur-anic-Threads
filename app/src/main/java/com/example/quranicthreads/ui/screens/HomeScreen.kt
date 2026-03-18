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
import com.example.quranicthreads.data.model.ReflectionListItemUi
import com.example.quranicthreads.data.model.RecentReadingPosition
import com.example.quranicthreads.data.model.StudyNoteUi
import com.example.quranicthreads.data.model.TagUiModel
import com.example.quranicthreads.data.model.quranCatalog
import com.example.quranicthreads.data.repository.StudyRepository
import com.example.quranicthreads.data.settings.ReadingPositionStore
import com.example.quranicthreads.ui.components.*
import com.example.quranicthreads.ui.theme.AppType
import com.example.quranicthreads.ui.theme.LocalAppColors
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

private enum class RecentReflectionsLayout { List, Icon, Grid }
private enum class RecentReflectionsSort { Created, Modified }
private enum class HomeStudyNotesLayout { List, Icon, Grid }
private enum class HomeStudyNotesSort { Created, Modified }

// ─── HomeScreen ───────────────────────────────────────────────────────────────
@Composable
fun HomeScreen(
    isDark: Boolean,
    onToggleTheme: () -> Unit,
    onOpenSettings: () -> Unit,
    readingPositionStore: ReadingPositionStore,
    reflectionsViewModel: ReflectionsViewModel,
    studyRepository: StudyRepository,
    onOpenReflection: (Long) -> Unit,
    onOpenAyah: (Int, Int) -> Unit,
    onOpenStudyNote: (Long, Long?, Long) -> Unit,
    onCreateGeneralNote: () -> Unit,
) {
    val C = LocalAppColors.current
    val readingPosition by readingPositionStore.readingPosition.collectAsState(
        initial = com.example.quranicthreads.data.model.ReadingPosition()
    )
    val recentReflections by reflectionsViewModel.recentReflections.collectAsState()
    val allReflections by reflectionsViewModel.allReflections.collectAsState()
    val studyWorkspace by studyRepository.workspace.collectAsState()
    var recentLayout by rememberSaveable { mutableStateOf(RecentReflectionsLayout.List) }
    var recentSort by rememberSaveable { mutableStateOf(RecentReflectionsSort.Modified) }
    var studyNotesLayout by rememberSaveable { mutableStateOf(HomeStudyNotesLayout.List) }
    var studyNotesSort by rememberSaveable { mutableStateOf(HomeStudyNotesSort.Modified) }
    var showRecentReflectionsMenu by remember { mutableStateOf(false) }
    var showStudyNotesMenu by remember { mutableStateOf(false) }
    var showCreateSheet by remember { mutableStateOf(false) }
    val lastReadSurah = quranCatalog.firstOrNull { it.num == readingPosition.surahNumber } ?: quranCatalog.first()
    val recentReadingPills = remember(readingPosition) {
        readingPosition.recentPositions
            .filterNot { it.surahNumber == readingPosition.surahNumber }
            .take(5)
    }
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
    val recentStudyNotes = remember(studyWorkspace, studyNotesSort) {
        studyWorkspace.collections
            .flatMap { collection ->
                collection.notes.map { note ->
                    HomeStudyNoteItem(note, collection.id, collection.title, null, null)
                } + collection.sections.flatMap { section ->
                    section.notes.map { note ->
                        HomeStudyNoteItem(note, collection.id, collection.title, section.id, section.title)
                    }
                }
            }
            .sortedWith(
                compareByDescending<HomeStudyNoteItem> { it.note.isPinned }.then(
                    when (studyNotesSort) {
                        HomeStudyNotesSort.Created -> compareByDescending { it.note.createdAt }
                        HomeStudyNotesSort.Modified -> compareByDescending { it.note.updatedAt }
                    },
                ),
            )
            .take(3)
    }

    Box(modifier = Modifier
        .fillMaxSize()
        .background(C.bg)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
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
                        .height(7.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(C.progressTrack),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(999.dp))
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

            if (recentReadingPills.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    recentReadingPills.forEach { item ->
                        RecentReadingPill(
                            item = item,
                            onClick = { onOpenAyah(item.surahNumber, item.ayahNumber) },
                        )
                    }
                }
            }

            Spacer(Modifier.height(20.dp))

            // ── 10.2 Recent Reflections ───────────────────────────────────────
            SectionHeader(
                title = "Recent Reflections",
                trailing = {
                    Box {
                        AppIconButton(modifier = Modifier.size(30.dp), onClick = { showRecentReflectionsMenu = true }) {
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
                                .background(C.surface, RoundedCornerShape(16.dp))
                                .border(1.dp, C.borderSoft, RoundedCornerShape(16.dp)),
                            containerColor = Color.Transparent,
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
                            text = "No reflections yet. Use the reflection button to write a standalone note or link one to an ayah.",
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
                                    metaLabel = reflection.typeLabel,
                                    text = reflection.preview,
                                    onClick = { onOpenReflection(reflection.id) },
                                    maxLines = 2,
                                    showFooter = true,
                                    isExpanded = false,
                                    isPinned = reflection.isPinned,
                                    onLongPress = { reflectionsViewModel.openActions(reflection) },
                                    onOpenAyah = reflection.ayahLink(onOpenAyah),
                                    onEdit = { reflectionsViewModel.openEditor(reflection) },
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

            SectionHeader(
                title = "Study Notes",
                trailing = {
                    Box {
                        AppIconButton(modifier = Modifier.size(30.dp), onClick = { showStudyNotesMenu = true }) {
                            Icon(
                                imageVector = Icons.Filled.FilterList,
                                contentDescription = "Filter study notes",
                                tint = C.textSecondary,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                        DropdownMenu(
                            expanded = showStudyNotesMenu,
                            onDismissRequest = { showStudyNotesMenu = false },
                            modifier = Modifier
                                .width(190.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(C.surface, RoundedCornerShape(16.dp))
                                .border(1.dp, C.borderSoft, RoundedCornerShape(16.dp)),
                            containerColor = Color.Transparent,
                            tonalElevation = 0.dp,
                            shadowElevation = 0.dp,
                        ) {
                            HomeMenuSectionLabel("LAYOUT")
                            RecentReflectionMenuItem(
                                label = "List",
                                isSelected = studyNotesLayout == HomeStudyNotesLayout.List,
                                onClick = {
                                    studyNotesLayout = HomeStudyNotesLayout.List
                                    showStudyNotesMenu = false
                                },
                            )
                            RecentReflectionMenuItem(
                                label = "Icon",
                                isSelected = studyNotesLayout == HomeStudyNotesLayout.Icon,
                                onClick = {
                                    studyNotesLayout = HomeStudyNotesLayout.Icon
                                    showStudyNotesMenu = false
                                },
                            )
                            RecentReflectionMenuItem(
                                label = "Grid",
                                isSelected = studyNotesLayout == HomeStudyNotesLayout.Grid,
                                onClick = {
                                    studyNotesLayout = HomeStudyNotesLayout.Grid
                                    showStudyNotesMenu = false
                                },
                            )
                            HomeMenuSectionLabel("SORT")
                            RecentReflectionMenuItem(
                                label = "Created",
                                isSelected = studyNotesSort == HomeStudyNotesSort.Created,
                                onClick = {
                                    studyNotesSort = HomeStudyNotesSort.Created
                                    showStudyNotesMenu = false
                                },
                            )
                            RecentReflectionMenuItem(
                                label = "Modified",
                                isSelected = studyNotesSort == HomeStudyNotesSort.Modified,
                                onClick = {
                                    studyNotesSort = HomeStudyNotesSort.Modified
                                    showStudyNotesMenu = false
                                },
                            )
                        }
                    }
                },
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (recentStudyNotes.isEmpty()) {
                    AppCard(accentColor = C.accentBar) {
                        Text(
                            text = "Your recent Study notes will appear here once you start writing.",
                            style = AppType.bodyText,
                            color = C.textBody,
                        )
                    }
                } else {
                    when (studyNotesLayout) {
                        HomeStudyNotesLayout.List -> {
                            recentStudyNotes.forEach { item ->
                                HomeStudyNoteCard(
                                    item = item,
                                    onClick = { onOpenStudyNote(item.collectionId, item.sectionId, item.note.id) },
                                )
                            }
                        }

                        HomeStudyNotesLayout.Icon -> {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                recentStudyNotes.forEach { item ->
                                    HomeStudyNoteIconCard(
                                        item = item,
                                        modifier = Modifier.weight(1f),
                                        onClick = { onOpenStudyNote(item.collectionId, item.sectionId, item.note.id) },
                                    )
                                }
                            }
                        }

                        HomeStudyNotesLayout.Grid -> {
                            recentStudyNotes.chunked(2).forEach { rowItems ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    rowItems.forEach { item ->
                                        HomeStudyNoteGridCard(
                                            item = item,
                                            modifier = Modifier.weight(1f),
                                            onClick = { onOpenStudyNote(item.collectionId, item.sectionId, item.note.id) },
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

            // ── 10.3 Weekly Activity ──────────────────────────────────────────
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
                                    .background(C.primary),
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
            Spacer(Modifier.height(86.dp))
            }
        }

        ReflectionFab(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 15.dp, bottom = 18.dp),
            onClick = { showCreateSheet = true },
        )

        ReflectionCreateSheet(
            visible = showCreateSheet,
            onDismiss = { showCreateSheet = false },
            onStandalone = { reflectionsViewModel.openStandaloneEditor() },
            onLinkToAyah = {},
            title = "Create",
            subtitle = "Start a reflection or open a new Study note.",
            secondaryIcon = Icons.Filled.Description,
            secondaryTitle = "New Note",
            secondarySubtitle = "Create a new note inside your General Study collection.",
            onSecondaryAction = onCreateGeneralNote,
        )
    }
}

@Composable
private fun RecentReadingPill(
    item: RecentReadingPosition,
    onClick: () -> Unit,
) {
    val C = LocalAppColors.current
    val surah = quranCatalog.firstOrNull { it.num == item.surahNumber } ?: return
    val shape = RoundedCornerShape(12.dp)

    Column(
        modifier = Modifier
            .clip(shape)
            .background(C.surface)
            .border(1.dp, C.borderSoft, shape)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = surah.name,
            style = AppType.secondaryText.copy(fontWeight = FontWeight.SemiBold),
            color = C.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = "${item.surahNumber}:${item.ayahNumber}",
            style = AppType.smallText,
            color = C.textSecondary,
        )
    }
}

private data class WeeklyActivityDay(
    val label: String,
    val isActive: Boolean,
)

private data class HomeStudyNoteItem(
    val note: StudyNoteUi,
    val collectionId: Long,
    val collectionTitle: String,
    val sectionId: Long?,
    val sectionTitle: String?,
) {
    val locationLabel: String
        get() = sectionTitle?.let { "$collectionTitle • $it" } ?: collectionTitle
}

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
            text  = "Qur'anic Threads",
            style = AppType.screenTitle.copy(fontSize = 24.sp),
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
private fun HomeStudyNoteCard(
    item: HomeStudyNoteItem,
    onClick: () -> Unit,
) {
    val C = LocalAppColors.current
    AppCard(
        accentColor = C.accentBar,
        onClick = onClick,
    ) {
        Text(
            text = item.note.title.ifBlank { "Untitled note" },
            style = AppType.cardSubtitle,
            color = C.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = item.locationLabel,
            style = AppType.secondaryText,
            color = C.textSecondary,
        )
        if (item.note.body.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = item.note.body,
                style = AppType.bodyText,
                color = C.textBody,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                lineHeight = AppType.bodyText.fontSize * 1.5f,
            )
        }
    }
}

@Composable
private fun HomeStudyNoteIconCard(
    item: HomeStudyNoteItem,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val C = LocalAppColors.current
    AppCard(
        modifier = modifier,
        accentColor = C.accentBar,
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Text(
                text = item.note.title.ifBlank { "Untitled note" },
                style = AppType.cardSubtitle,
                color = C.textPrimary,
                modifier = Modifier.weight(1f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Icon(
                imageVector = Icons.Filled.Description,
                contentDescription = null,
                tint = C.primary.copy(alpha = 0.85f),
                modifier = Modifier.size(16.dp),
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = item.locationLabel,
            style = AppType.secondaryText,
            color = C.textSecondary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (item.note.body.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = item.note.body,
                style = AppType.bodyText,
                color = C.textBody,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                lineHeight = AppType.bodyText.fontSize * 1.5f,
            )
        }
    }
}

@Composable
private fun HomeStudyNoteGridCard(
    item: HomeStudyNoteItem,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val C = LocalAppColors.current
    AppCard(
        modifier = modifier,
        accentColor = C.accentBar,
        onClick = onClick,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(C.primary.copy(alpha = 0.08f))
                    .border(1.dp, C.borderSoft, RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Filled.Description,
                    contentDescription = null,
                    tint = C.primary.copy(alpha = 0.85f),
                    modifier = Modifier.size(14.dp),
                )
            }
            Text(
                text = item.note.title.ifBlank { "Untitled note" },
                style = AppType.cardSubtitle,
                color = C.textPrimary,
                modifier = Modifier.weight(1f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = item.locationLabel,
            style = AppType.secondaryText,
            color = C.textSecondary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (item.note.body.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = item.note.body,
                style = AppType.bodyText,
                color = C.textBody,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                lineHeight = AppType.bodyText.fontSize * 1.5f,
            )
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
    reflection: ReflectionListItemUi,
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
                text = reflection.title.ifBlank { reflection.surahName ?: reflection.referenceLabel },
                style = AppType.cardSubtitle,
                color = C.primaryText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = reflection.typeLabel,
                style = AppType.secondaryText,
                color = C.textSecondary,
            )
        }
    }
}

@Composable
@OptIn(ExperimentalFoundationApi::class)
private fun CompactReflectionGridCard(
    reflection: ReflectionListItemUi,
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
                text = reflection.title.ifBlank { reflection.surahName ?: reflection.referenceLabel },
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
        Pill(label = reflection.typeLabel)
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
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                if (onOpenAyah != null) {
                    Text(
                        text = "Open ayah",
                        style = AppType.secondaryText,
                        color = C.textSecondary,
                        modifier = Modifier.clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) { onOpenAyah() },
                    )
                }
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

private fun ReflectionListItemUi.ayahLink(
    onOpenAyah: (Int, Int) -> Unit,
): (() -> Unit)? {
    val surah = surahNumber ?: return null
    val ayah = ayahNumber ?: return null
    return { onOpenAyah(surah, ayah) }
}
