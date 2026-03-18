package com.example.quranicthreads.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalOverscrollConfiguration
import androidx.compose.foundation.OverscrollConfiguration
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.quranicthreads.data.model.BookmarkListItemUi
import com.example.quranicthreads.data.model.ReflectionListItemUi
import com.example.quranicthreads.data.model.ReflectionsFilterMode
import com.example.quranicthreads.ui.components.AppCard
import com.example.quranicthreads.ui.components.AppIconButton
import com.example.quranicthreads.ui.components.Pill
import com.example.quranicthreads.ui.components.ReflectionFab
import com.example.quranicthreads.ui.components.StudySearchSheet
import com.example.quranicthreads.ui.theme.AppType
import com.example.quranicthreads.ui.theme.LocalAppColors
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private sealed interface ReflectionListRow {
    data class Header(val title: String) : ReflectionListRow
    data class Item(val reflection: ReflectionListItemUi) : ReflectionListRow
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ReflectionsScreen(
    viewModel: ReflectionsViewModel,
    onOpenAyah: (surahNumber: Int, ayahNumber: Int) -> Unit,
    onLinkReflectionToAyah: () -> Unit,
) {
    val C = LocalAppColors.current
    val reflections by viewModel.allReflections.collectAsState()
    val bookmarks by viewModel.bookmarks.collectAsState()
    val tags by viewModel.allTags.collectAsState()
    val selectedFilterMode by viewModel.activeFilterMode.collectAsState()
    val selectedTagId by viewModel.activeFilterTagId.collectAsState()
    val focusState by viewModel.focusState.collectAsState()
    val listState = rememberLazyListState()
    var expandedReflectionIds by rememberSaveable { mutableStateOf(emptyList<Long>()) }
    var showSearch by remember { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var showCreateSheet by remember { mutableStateOf(false) }

    val rows = remember(reflections) { reflections.toReflectionRows() }
    val reflectionSearchResults = remember(reflections, searchQuery) {
        val query = searchQuery.trim().lowercase()
        if (query.isBlank()) {
            emptyList()
        } else {
            reflections.filter { reflection ->
                reflection.referenceLabel.lowercase().contains(query) ||
                    reflection.title.lowercase().contains(query) ||
                    reflection.content.lowercase().contains(query) ||
                    reflection.surahName.orEmpty().lowercase().contains(query) ||
                    reflection.tags.any { it.name.lowercase().contains(query) } ||
                    reflection.referenceSearchToken().contains(query)
            }
        }
    }
    val bookmarkSearchResults = remember(bookmarks, searchQuery) {
        val query = searchQuery.trim().lowercase()
        if (query.isBlank()) {
            emptyList()
        } else {
            bookmarks.filter { bookmark ->
                bookmark.referenceLabel.lowercase().contains(query) ||
                    bookmark.surahName.lowercase().contains(query) ||
                    bookmark.arabicText.contains(searchQuery.trim()) ||
                    "${bookmark.surahNumber}:${bookmark.ayahNumber}".contains(query)
            }
        }
    }

    LaunchedEffect(focusState.reflectionId, rows.size) {
        val targetId = focusState.reflectionId ?: return@LaunchedEffect
        val rowIndex = rows.indexOfFirst { row ->
            row is ReflectionListRow.Item && row.reflection.id == targetId
        }
        if (rowIndex >= 0) {
            listState.scrollToItem(rowIndex)
            expandedReflectionIds = (expandedReflectionIds + targetId).distinct()
            viewModel.consumeFocusReflection()
        }
    }

    LaunchedEffect(reflections) {
        val validIds = reflections.map { it.id }.toSet()
        expandedReflectionIds = expandedReflectionIds.filter { it in validIds }
    }

    CompositionLocalProvider(
        LocalOverscrollConfiguration provides OverscrollConfiguration(),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(C.bg),
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                StandardTopBar(title = "Reflections") {
                    AppIconButton(onClick = { showSearch = true }) {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = "Search",
                            tint = C.textSecondary,
                            modifier = Modifier.size(15.dp),
                        )
                    }
                }

                StudySearchSheet(
                    visible = showSearch,
                    title = if (selectedFilterMode == ReflectionsFilterMode.Bookmarks) "Search Bookmarks" else "Search Reflections",
                    query = searchQuery,
                    placeholder = if (selectedFilterMode == ReflectionsFilterMode.Bookmarks) {
                        "Search bookmarked ayahs..."
                    } else {
                        "Search titles, reflections, or tags..."
                    },
                    onQueryChange = { searchQuery = it },
                    onDismiss = {
                        showSearch = false
                        searchQuery = ""
                    },
                ) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 15.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        if (searchQuery.isBlank()) {
                            item {
                                AppCard(accentColor = C.accentBar) {
                                    Text(
                                        text = if (selectedFilterMode == ReflectionsFilterMode.Bookmarks) {
                                            "Search by surah name, ayah reference, or Arabic text."
                                        } else {
                                            "Search by title, surah reference, reflection text, or tag."
                                        },
                                        style = AppType.bodyText,
                                        color = C.textBody,
                                    )
                                }
                            }
                        } else if (selectedFilterMode == ReflectionsFilterMode.Bookmarks) {
                            if (bookmarkSearchResults.isEmpty()) {
                                item {
                                    AppCard(accentColor = C.accentBar) {
                                        Text(
                                            text = "No bookmark matches found for \"$searchQuery\".",
                                            style = AppType.bodyText,
                                            color = C.textBody,
                                        )
                                    }
                                }
                            } else {
                                itemsIndexed(bookmarkSearchResults, key = { _, bookmark -> bookmark.id }) { _, bookmark ->
                                    BookmarkCard(
                                        bookmark = bookmark,
                                        onOpenAyah = {
                                            showSearch = false
                                            searchQuery = ""
                                            onOpenAyah(bookmark.surahNumber, bookmark.ayahNumber)
                                        },
                                    )
                                }
                            }
                        } else {
                            if (reflectionSearchResults.isEmpty()) {
                                item {
                                    AppCard(accentColor = C.accentBar) {
                                        Text(
                                            text = "No reflection matches found for \"$searchQuery\".",
                                            style = AppType.bodyText,
                                            color = C.textBody,
                                        )
                                    }
                                }
                            } else {
                                itemsIndexed(reflectionSearchResults, key = { _, reflection -> reflection.id }) { _, reflection ->
                                    ReflectionCard(
                                        ref = reflection.referenceLabel,
                                        metaLabel = reflection.typeLabel,
                                        text = reflection.content,
                                        onClick = {
                                            showSearch = false
                                            searchQuery = ""
                                            viewModel.focusReflection(reflection.id)
                                        },
                                        isExpanded = false,
                                        maxLines = 3,
                                        isPinned = reflection.isPinned,
                                        onLongPress = { viewModel.openActions(reflection) },
                                        onOpenAyah = reflection.ayahLink(onOpenAyah),
                                        onEdit = {
                                            showSearch = false
                                            searchQuery = ""
                                            viewModel.openEditor(reflection)
                                        },
                                        tags = reflection.tags,
                                        footerLabel = "Updated ${formatReflectionTimestamp(reflection.updatedAt)}",
                                    )
                                }
                            }
                        }

                        item { Spacer(Modifier.height(8.dp)) }
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 15.dp),
                    state = listState,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item {
                        Spacer(Modifier.padding(top = 4.dp))
                    }

                    item {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(bottom = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                        ) {
                            FilterPill(
                                label = "All",
                                isActive = selectedFilterMode == ReflectionsFilterMode.All && selectedTagId == null,
                                onClick = viewModel::selectAllFilter,
                            )
                            FilterPill(
                                label = "Bookmarks",
                                isActive = selectedFilterMode == ReflectionsFilterMode.Bookmarks,
                                onClick = viewModel::selectBookmarksFilter,
                            )
                            tags.forEach { tag ->
                                FilterPill(
                                    label = tag.name,
                                    isActive = selectedFilterMode == ReflectionsFilterMode.All && selectedTagId == tag.id,
                                    onClick = { viewModel.selectFilterTag(tag.id) },
                                )
                            }
                        }
                    }

                    if (selectedFilterMode == ReflectionsFilterMode.Bookmarks) {
                        if (bookmarks.isEmpty()) {
                            item {
                                AppCard(accentColor = C.accentBar) {
                                    Text(
                                        text = "No bookmarked ayahs yet. Tap the bookmark icon on an ayah to save it here.",
                                        style = AppType.bodyText,
                                        color = C.textBody,
                                    )
                                }
                            }
                        } else {
                            itemsIndexed(bookmarks, key = { _, bookmark -> bookmark.id }) { _, bookmark ->
                                BookmarkCard(
                                    bookmark = bookmark,
                                    onOpenAyah = { onOpenAyah(bookmark.surahNumber, bookmark.ayahNumber) },
                                )
                            }
                        }
                    } else if (rows.isEmpty()) {
                        item {
                            AppCard(accentColor = C.accentBar) {
                                Text(
                                    text = "No reflections yet. Use the reflection button to write a standalone note or link one to an ayah.",
                                    style = AppType.bodyText,
                                    color = C.textBody,
                                )
                            }
                        }
                    } else {
                        itemsIndexed(rows) { _, row ->
                            when (row) {
                                is ReflectionListRow.Header -> {
                                    Text(
                                        text = row.title.uppercase(),
                                        style = AppType.sectionHeader.copy(fontSize = 10.sp, letterSpacing = 1.sp),
                                        color = C.sectionLabel,
                                        modifier = Modifier.padding(top = 6.dp, bottom = 1.dp),
                                    )
                                }

                                is ReflectionListRow.Item -> {
                                    val reflection = row.reflection
                                    val isExpanded = reflection.id in expandedReflectionIds
                                    ReflectionCard(
                                        ref = reflection.referenceLabel,
                                        metaLabel = reflection.typeLabel,
                                        text = reflection.content,
                                        onClick = {
                                            expandedReflectionIds =
                                                if (isExpanded) expandedReflectionIds - reflection.id
                                                else (expandedReflectionIds + reflection.id).distinct()
                                        },
                                        isExpanded = isExpanded,
                                        maxLines = 4,
                                        isPinned = reflection.isPinned,
                                        onLongPress = { viewModel.openActions(reflection) },
                                        onOpenAyah = reflection.ayahLink(onOpenAyah),
                                        onEdit = { viewModel.openEditor(reflection) },
                                        tags = reflection.tags,
                                        footerLabel = "Updated ${formatReflectionTimestamp(row.reflection.updatedAt)}",
                                    )
                                }
                            }
                        }
                    }

                    item {
                        Spacer(Modifier.height(92.dp))
                    }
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
                onStandalone = { viewModel.openStandaloneEditor() },
                onLinkToAyah = onLinkReflectionToAyah,
            )
        }
    }
}

@Composable
private fun BookmarkCard(
    bookmark: BookmarkListItemUi,
    onOpenAyah: () -> Unit,
) {
    val C = LocalAppColors.current

    AppCard(accentColor = C.accentBar) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 5.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = bookmark.referenceLabel,
                style = AppType.cardSubtitle,
                color = C.primaryText,
            )
            Pill(label = "Ayah ${bookmark.ayahNumber}")
        }
        Text(
            text = bookmark.arabicText,
            style = AppType.arabicAyah,
            color = C.textPrimary,
            textAlign = TextAlign.Right,
            lineHeight = AppType.arabicAyah.fontSize * 1.65f,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 9.dp),
        )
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
                    onClick = onOpenAyah,
                ),
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = "Saved ${formatReflectionTimestamp(bookmark.createdAt)}",
                style = AppType.secondaryText,
                color = C.textSecondary,
            )
        }
    }
}

private fun List<ReflectionListItemUi>.toReflectionRows(): List<ReflectionListRow> {
    val rows = mutableListOf<ReflectionListRow>()
    var currentBucket: String? = null

    for (reflection in this) {
        val bucket = reflection.updatedAt.toReflectionDateBucket()
        if (bucket != currentBucket) {
            currentBucket = bucket
            rows += ReflectionListRow.Header(bucket)
        }
        rows += ReflectionListRow.Item(reflection)
    }

    return rows
}

private fun Long.toReflectionDateBucket(): String {
    val calendar = Calendar.getInstance()
    val todayKey = calendar.run {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
        timeInMillis
    }
    val yesterdayKey = todayKey - 24L * 60L * 60L * 1000L

    return when {
        this >= todayKey -> "Today"
        this >= yesterdayKey -> "Yesterday"
        else -> SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date(this))
    }
}

private fun formatReflectionTimestamp(timestamp: Long): String {
    return SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date(timestamp))
}

@Composable
fun FilterPill(label: String, isActive: Boolean, onClick: () -> Unit) {
    val C = LocalAppColors.current
    val shape = RoundedCornerShape(20.dp)
    val interactionSource = remember { MutableInteractionSource() }

    Text(
        text = label,
        style = AppType.secondaryText.copy(fontWeight = FontWeight.Medium),
        color = if (isActive) C.primaryText else C.textSecondary,
        modifier = Modifier
            .clip(shape)
            .background(if (isActive) C.primaryDim else Color.Transparent)
            .border(
                width = 1.5.dp,
                color = if (isActive) C.primary else C.border,
                shape = shape,
            )
            .clickable(interactionSource = interactionSource, indication = null) { onClick() }
            .padding(vertical = 6.dp, horizontal = 14.dp),
    )
}

@Composable
fun StandardTopBar(
    title: String,
    actions: @Composable RowScope.() -> Unit = {},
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
        Text(text = title, style = AppType.screenTitle, color = C.textPrimary)
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            content = actions,
        )
    }
}

private fun ReflectionListItemUi.referenceSearchToken(): String {
    if (surahNumber == null || ayahNumber == null) return ""
    return "$surahNumber:$ayahNumber"
}

private fun ReflectionListItemUi.ayahLink(
    onOpenAyah: (Int, Int) -> Unit,
): (() -> Unit)? {
    val surah = surahNumber ?: return null
    val ayah = ayahNumber ?: return null
    return { onOpenAyah(surah, ayah) }
}
