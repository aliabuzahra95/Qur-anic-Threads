package com.example.quranicthreads.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.quranicthreads.data.model.MutashabihatDiscovery
import com.example.quranicthreads.data.model.RootDiscovery
import com.example.quranicthreads.data.model.SimilarAyahDiscovery
import com.example.quranicthreads.data.model.StudyActivityAyah
import com.example.quranicthreads.data.model.ThemeDiscovery
import com.example.quranicthreads.data.model.ThreadDetailContent
import com.example.quranicthreads.ui.components.AppCard
import com.example.quranicthreads.ui.components.Pill
import com.example.quranicthreads.ui.components.SectionHeader
import com.example.quranicthreads.ui.theme.AppType
import com.example.quranicthreads.ui.theme.LocalAppColors

@Composable
fun ThreadsScreen(
    viewModel: ThreadsViewModel,
    onOpenAyah: (Int, Int) -> Unit,
) {
    val C = LocalAppColors.current
    val uiState by viewModel.dashboardState.collectAsState()
    var selectedDetail by remember { mutableStateOf<ThreadDetailContent?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(C.bg),
    ) {
        StandardTopBar(title = "Threads")

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 15.dp),
        ) {
            Spacer(Modifier.height(4.dp))

            AppCard(accentColor = C.accentBar) {
                Text(
                    text = "A calm discovery space built from the ayahs you saved, reflected on, and bookmarked.",
                    style = AppType.bodyText,
                    color = C.textBody,
                    lineHeight = AppType.bodyText.fontSize * 1.55f,
                )
            }

            if (uiState.isLoading) {
                Spacer(Modifier.height(18.dp))
                EmptyThreadsCard(
                    title = "Preparing your discoveries",
                    description = "Loading only the connections needed for your saved ayahs.",
                )
            } else if (!uiState.hasStudyContent) {
                Spacer(Modifier.height(18.dp))
                EmptyThreadsCard(
                    title = "Start with a saved ayah",
                    description = "Threads will come alive once you bookmark an ayah or write a reflection.",
                )
            } else {
                Spacer(Modifier.height(18.dp))
                SectionHeader(title = "Similar Ayahs")
                DiscoverySectionCard(
                    title = "Related in meaning",
                    subtitle = "Revisit ayahs that echo the ideas already appearing in your study.",
                    isEmpty = uiState.similarAyahs.isEmpty(),
                ) {
                    uiState.similarAyahs.take(3).forEach { discovery ->
                        DiscoveryRow(
                            title = discovery.sourceAyah.referenceLabel(),
                            subtitle = discovery.label,
                            points = discovery.relatedAyahs.take(3).map { it.referenceLabel() },
                            onClick = { selectedDetail = ThreadDetailContent.SimilarAyahs(discovery) },
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                }

                Spacer(Modifier.height(18.dp))
                SectionHeader(title = "Themes In Your Study")
                DiscoverySectionCard(
                    title = "Themes surfacing in your saved ayahs",
                    subtitle = "Personal themes grounded in the exact verses you keep returning to.",
                    isEmpty = uiState.themes.isEmpty(),
                ) {
                    uiState.themes.take(4).forEach { discovery ->
                        DiscoveryRow(
                            title = discovery.theme,
                            subtitle = "${discovery.ayahs.size} ayahs in your study",
                            points = discovery.ayahs.take(3).map { it.referenceLabel() },
                            onClick = { selectedDetail = ThreadDetailContent.Theme(discovery) },
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                }

                Spacer(Modifier.height(18.dp))
                SectionHeader(title = "Root Discoveries")
                DiscoverySectionCard(
                    title = "Arabic roots you keep encountering",
                    subtitle = "See the roots linking different ayahs across your own notes and bookmarks.",
                    isEmpty = uiState.roots.isEmpty(),
                ) {
                    uiState.roots.take(4).forEach { discovery ->
                        DiscoveryRow(
                            title = discovery.rootArabic,
                            subtitle = "${discovery.ayahs.size} ayahs in your study",
                            points = listOf(discovery.rootTransliteration, discovery.rootEnglish).plus(discovery.ayahs.take(1).flatMap { it.matchedWords.take(1) }),
                            onClick = { selectedDetail = ThreadDetailContent.Root(discovery) },
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                }

                Spacer(Modifier.height(18.dp))
                SectionHeader(title = "Mutashabihat")
                DiscoverySectionCard(
                    title = "Repeated wording in your study",
                    subtitle = "Notice phrases that recur across the ayahs you have already saved.",
                    isEmpty = uiState.mutashabihat.isEmpty(),
                ) {
                    uiState.mutashabihat.take(4).forEach { discovery ->
                        DiscoveryRow(
                            title = discovery.phraseText,
                            subtitle = "${discovery.relatedAyahs.size} ayahs you saved · ${discovery.totalAyahCount} total matches",
                            points = discovery.relatedAyahs.take(3).map { it.referenceLabel() },
                            onClick = { selectedDetail = ThreadDetailContent.Mutashabihat(discovery) },
                        )
                        Spacer(Modifier.height(8.dp))
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
        }
    }

    selectedDetail?.let { detail ->
        ThreadDetailSheet(
            detail = detail,
            onDismiss = { selectedDetail = null },
            onOpenAyah = onOpenAyah,
        )
    }
}

@Composable
private fun DiscoverySectionCard(
    title: String,
    subtitle: String,
    isEmpty: Boolean,
    content: @Composable ColumnScope.() -> Unit,
) {
    val C = LocalAppColors.current
    AppCard(accentColor = C.accentBar) {
        Text(text = title, style = AppType.cardSubtitle, color = C.primaryText)
        Spacer(Modifier.height(4.dp))
        Text(
            text = subtitle,
            style = AppType.secondaryText,
            color = C.textSecondary,
            lineHeight = AppType.secondaryText.fontSize * 1.45f,
        )
        Spacer(Modifier.height(12.dp))
        if (isEmpty) {
            Text(
                text = "Nothing here yet from your current saved ayahs.",
                style = AppType.bodyText,
                color = C.textBody,
            )
        } else {
            content()
        }
    }
}

@Composable
private fun DiscoveryRow(
    title: String,
    subtitle: String,
    points: List<String>,
    onClick: () -> Unit,
) {
    val C = LocalAppColors.current
    val shape = RoundedCornerShape(14.dp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(C.surfaceRaised)
            .border(1.dp, C.borderSoft, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 12.dp),
    ) {
        Text(text = title, style = AppType.cardSubtitle, color = C.textPrimary)
        Spacer(Modifier.height(3.dp))
        Text(
            text = subtitle,
            style = AppType.secondaryText,
            color = C.textSecondary,
        )
        if (points.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                points.take(3).forEach { point ->
                    Pill(label = point)
                }
            }
        }
    }
}

@Composable
private fun EmptyThreadsCard(
    title: String,
    description: String,
) {
    val C = LocalAppColors.current
    AppCard(accentColor = C.accentBar) {
        Text(text = title, style = AppType.cardSubtitle, color = C.primaryText)
        Spacer(Modifier.height(5.dp))
        Text(
            text = description,
            style = AppType.bodyText,
            color = C.textBody,
            lineHeight = AppType.bodyText.fontSize * 1.55f,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ThreadDetailSheet(
    detail: ThreadDetailContent,
    onDismiss: () -> Unit,
    onOpenAyah: (Int, Int) -> Unit,
) {
    val C = LocalAppColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = C.bg,
        contentColor = C.textPrimary,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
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
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 15.dp)
                .padding(bottom = 20.dp),
        ) {
            when (detail) {
                is ThreadDetailContent.SimilarAyahs -> SimilarAyahsDetail(detail.discovery, onOpenAyah)
                is ThreadDetailContent.Theme -> ThemeDetail(detail.discovery, onOpenAyah)
                is ThreadDetailContent.Root -> RootDetail(detail.discovery, onOpenAyah)
                is ThreadDetailContent.Mutashabihat -> MutashabihatDetail(detail.discovery, onOpenAyah)
            }
        }
    }
}

@Composable
private fun SimilarAyahsDetail(
    discovery: SimilarAyahDiscovery,
    onOpenAyah: (Int, Int) -> Unit,
) {
    val C = LocalAppColors.current
    DetailHeader(
        title = discovery.sourceAyah.referenceLabel(),
        subtitle = "Similar Ayahs",
    )
    DetailAyahCard(
        ayah = discovery.sourceAyah,
        supportingText = discovery.sourceAyah.notePreview ?: "Saved ayah from your study",
        onOpenAyah = onOpenAyah,
    )
    Spacer(Modifier.height(14.dp))
    discovery.relatedAyahs.forEach { ayah ->
        DetailAyahCard(
            ayah = ayah,
            supportingText = "Related in meaning",
            onOpenAyah = onOpenAyah,
        )
        Spacer(Modifier.height(10.dp))
    }
    if (discovery.sourceAyah.notePreview != null) {
        Text(
            text = "Your note",
            style = AppType.sectionHeader,
            color = C.sectionLabel,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = discovery.sourceAyah.notePreview,
            style = AppType.bodyText,
            color = C.textBody,
            lineHeight = AppType.bodyText.fontSize * 1.55f,
        )
    }
}

@Composable
private fun ThemeDetail(
    discovery: ThemeDiscovery,
    onOpenAyah: (Int, Int) -> Unit,
) {
    DetailHeader(
        title = discovery.theme,
        subtitle = "${discovery.ayahs.size} ayahs in your study",
    )
    discovery.ayahs.forEachIndexed { index, ayah ->
        DetailAyahCard(
            ayah = ayah,
            supportingText = ayah.notePreview ?: "Saved under this theme",
            onOpenAyah = onOpenAyah,
        )
        if (index != discovery.ayahs.lastIndex) Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun RootDetail(
    discovery: RootDiscovery,
    onOpenAyah: (Int, Int) -> Unit,
) {
    val C = LocalAppColors.current
    DetailHeader(
        title = "ROOT",
        subtitle = "${discovery.ayahs.size} ayahs in your study share this root",
    )
    AppCard(accentColor = C.accentBar) {
        Text(
            text = discovery.rootArabic,
            style = AppType.arabicRoot,
            color = C.textPrimary,
            textAlign = TextAlign.End,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = discovery.rootTransliteration,
            style = AppType.cardSubtitle,
            color = C.primaryText,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = discovery.rootEnglish,
            style = AppType.bodyText,
            color = C.textBody,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "These ayahs are linked because they share this Arabic root.",
            style = AppType.bodyText,
            color = C.textBody,
        )
    }
    Spacer(Modifier.height(12.dp))
    discovery.ayahs.forEachIndexed { index, item ->
        DetailAyahCard(
            ayah = item.ayah,
            arabicText = highlightArabicWords(
                text = item.ayah.ayahText,
                targets = item.matchedWords,
                textColor = C.textPrimary,
                highlightColor = C.amber,
            ),
            supportingText = item.matchedWords.firstOrNull()?.let { "Matched word in this ayah: $it" }
                ?: "${item.locations.size} root matches in this ayah",
            highlightLabel = if (item.ayah.isReflected || item.ayah.isBookmarked) "In your study" else null,
            onOpenAyah = onOpenAyah,
        )
        if (index != discovery.ayahs.lastIndex) Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun MutashabihatDetail(
    discovery: MutashabihatDiscovery,
    onOpenAyah: (Int, Int) -> Unit,
) {
    val C = LocalAppColors.current
    DetailHeader(
        title = "REPEATED PHRASE",
        subtitle = "${discovery.totalAyahCount} total ayah matches",
    )
    AppCard(accentColor = C.accentBar) {
        Text(
            text = discovery.phraseText,
            style = AppType.arabicDecorative,
            color = C.textPrimary,
            textAlign = TextAlign.End,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = "This exact Arabic phrase repeats in the ayahs below.",
            style = AppType.bodyText,
            color = C.textBody,
        )
    }
    Spacer(Modifier.height(12.dp))
    discovery.allAyahs.forEachIndexed { index, ayah ->
        DetailAyahCard(
            ayah = ayah,
            arabicText = highlightArabicPhrase(
                text = ayah.ayahText,
                phrase = discovery.phraseText,
                textColor = C.textPrimary,
                highlightColor = C.primary,
            ),
            supportingText = when {
                ayah.isReflected -> "You reflected on this ayah"
                ayah.isBookmarked -> "You bookmarked this ayah"
                else -> "Also contains this repeated phrase"
            },
            highlightLabel = if (ayah.isReflected || ayah.isBookmarked) "In your study" else null,
            onOpenAyah = onOpenAyah,
        )
        if (index != discovery.allAyahs.lastIndex) Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun DetailHeader(
    title: String,
    subtitle: String,
) {
    val C = LocalAppColors.current
    Text(
        text = title,
        style = AppType.threadDetailTitle,
        color = C.textPrimary,
    )
    Spacer(Modifier.height(4.dp))
    Text(
        text = subtitle,
        style = AppType.secondaryText.copy(fontSize = 12.sp),
        color = C.textSecondary,
    )
    Spacer(Modifier.height(14.dp))
}

@Composable
private fun DetailAyahCard(
    ayah: StudyActivityAyah,
    arabicText: AnnotatedString = AnnotatedString(ayah.ayahText),
    supportingText: String,
    highlightLabel: String? = null,
    onOpenAyah: (Int, Int) -> Unit,
) {
    val C = LocalAppColors.current
    AppCard(accentColor = C.accentBar, onClick = { onOpenAyah(ayah.surahNumber, ayah.ayahNumber) }) {
        Text(
            text = arabicText,
            style = AppType.arabicAyah.copy(fontSize = 24.sp),
            color = C.textPrimary,
            lineHeight = 38.sp,
            textAlign = TextAlign.End,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = ayah.referenceLabel(),
                style = AppType.cardSubtitle,
                color = C.primaryText,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (highlightLabel != null) {
                    Pill(label = highlightLabel)
                }
                if (ayah.isReflected) {
                    Pill(label = "Reflection")
                }
                if (ayah.isBookmarked) {
                    Pill(label = "Bookmark")
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = ayah.translation,
            style = AppType.bodyText,
            color = C.textBody,
            lineHeight = AppType.bodyText.fontSize * 1.5f,
        )
        Spacer(Modifier.height(8.dp))
        HorizontalDivider(color = C.border, thickness = 1.dp)
        Spacer(Modifier.height(8.dp))
        Text(
            text = supportingText,
            style = AppType.secondaryText,
            color = C.textSecondary,
        )
    }
}

private fun StudyActivityAyah.referenceLabel(): String = "$surahName $surahNumber:$ayahNumber"

private fun highlightArabicWords(
    text: String,
    targets: List<String>,
    textColor: Color,
    highlightColor: Color,
): AnnotatedString {
    if (text.isBlank() || targets.isEmpty()) return AnnotatedString(text)
    val distinctTargets = targets.filter { it.isNotBlank() }.distinct()
    if (distinctTargets.isEmpty()) return AnnotatedString(text)

    return buildAnnotatedString {
        val words = text.split(Regex("\\s+")).filter { it.isNotBlank() }
        words.forEachIndexed { index, word ->
            if (index > 0) append(" ")
            val normalizedWord = normalizeArabicForMatch(word)
            val isMatch = distinctTargets.any { normalizeArabicForMatch(it) == normalizedWord }
            withStyle(
                SpanStyle(
                    color = if (isMatch) highlightColor else textColor,
                    fontWeight = if (isMatch) FontWeight.Bold else FontWeight.Normal,
                    background = if (isMatch) highlightColor.copy(alpha = 0.12f) else Color.Transparent,
                ),
            ) {
                append(word)
            }
        }
    }
}

private fun highlightArabicPhrase(
    text: String,
    phrase: String,
    textColor: Color,
    highlightColor: Color,
): AnnotatedString {
    if (text.isBlank() || phrase.isBlank()) return AnnotatedString(text)
    val exactIndex = text.indexOf(phrase)
    if (exactIndex >= 0) {
        return buildAnnotatedString {
            append(text)
            addStyle(
                SpanStyle(
                    color = highlightColor,
                    fontWeight = FontWeight.Bold,
                    background = highlightColor.copy(alpha = 0.12f),
                ),
                start = exactIndex,
                end = (exactIndex + phrase.length).coerceAtMost(text.length),
            )
        }
    }

    val phraseWords = phrase.split(Regex("\\s+")).filter { it.isNotBlank() }
    if (phraseWords.isEmpty()) return AnnotatedString(text)
    val normalizedPhraseWords = phraseWords.map(::normalizeArabicForMatch)
    val textWords = text.split(Regex("\\s+")).filter { it.isNotBlank() }
    val matchWindow = textWords.windowed(normalizedPhraseWords.size).indexOfFirst { window ->
        window.map(::normalizeArabicForMatch) == normalizedPhraseWords
    }
    if (matchWindow < 0) return AnnotatedString(text)

    return buildAnnotatedString {
        textWords.forEachIndexed { index, word ->
            if (index > 0) append(" ")
            val isMatch = index in matchWindow until (matchWindow + normalizedPhraseWords.size)
            withStyle(
                SpanStyle(
                    color = if (isMatch) highlightColor else textColor,
                    fontWeight = if (isMatch) FontWeight.Bold else FontWeight.Normal,
                    background = if (isMatch) highlightColor.copy(alpha = 0.12f) else Color.Transparent,
                ),
            ) {
                append(word)
            }
        }
    }
}

private fun normalizeArabicForMatch(value: String): String {
    return value
        .replace(Regex("[\\u064B-\\u065F\\u0670]"), "")
        .replace("ٱ", "ا")
        .replace("أ", "ا")
        .replace("إ", "ا")
        .replace("آ", "ا")
        .replace("ى", "ي")
        .replace("ة", "ه")
}
