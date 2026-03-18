package com.example.quranicthreads.ui.screens

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import com.example.quranicthreads.data.model.StudyInlineStyle
import com.example.quranicthreads.data.model.StudyLinkedAyahBlock
import com.example.quranicthreads.data.model.StudyStyleMark
import com.example.quranicthreads.ui.theme.AppColors

internal class StudyRichTextVisualTransformation(
    private val marks: List<StudyStyleMark>,
    private val colors: AppColors,
) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val styled = buildAnnotatedString {
            append(text.text)
            marks.forEach { mark ->
                if (mark.start < mark.end && mark.start < text.length) {
                    addStyle(
                        style = mark.style.toSpanStyle(colors),
                        start = mark.start.coerceAtLeast(0),
                        end = mark.end.coerceAtMost(text.length),
                    )
                }
            }
        }
        return TransformedText(styled, OffsetMapping.Identity)
    }
}

internal fun handleRichTextChange(
    oldValue: TextFieldValue,
    newValue: TextFieldValue,
    marks: List<StudyStyleMark>,
    pendingStyles: Set<StudyInlineStyle>,
): List<StudyStyleMark> {
    val oldText = oldValue.text
    val newText = newValue.text
    if (oldText == newText) return marks

    val prefix = oldText.commonPrefixWith(newText).length
    val suffix = oldText.substring(prefix).commonSuffixWith(newText.substring(prefix)).length
    val oldEnd = oldText.length - suffix
    val newEnd = newText.length - suffix
    val insertedLength = (newEnd - prefix).coerceAtLeast(0)
    val delta = newText.length - oldText.length
    val insertionStyles = stylesForInsertedText(oldValue, marks, pendingStyles)

    val updated = buildList {
        marks.forEach { mark ->
            when {
                mark.end <= prefix -> add(mark)
                mark.start >= oldEnd -> add(mark.shift(delta))
                oldEnd == prefix && prefix in mark.start..mark.end -> {
                    add(mark.copy(end = mark.end + delta))
                }
                else -> {
                    val leftEnd = minOf(mark.end, prefix)
                    if (mark.start < leftEnd) {
                        add(mark.copy(end = leftEnd))
                    }
                    val rightStart = maxOf(mark.start, oldEnd)
                    if (rightStart < mark.end) {
                        add(
                            mark.copy(
                                start = rightStart + delta,
                                end = mark.end + delta,
                            ),
                        )
                    }
                }
            }
        }

        if (insertedLength > 0) {
            insertionStyles.forEach { style ->
                add(
                    StudyStyleMark(
                        start = prefix,
                        end = prefix + insertedLength,
                        style = style,
                    ),
                )
            }
        }
    }

    return normalizeMarks(updated)
}

internal fun applyStyleToSelection(
    value: TextFieldValue,
    marks: List<StudyStyleMark>,
    style: StudyInlineStyle,
): List<StudyStyleMark> {
    val range = normalizedSelection(value.selection)
    if (range.collapsed) return marks

    val relatedStyles = when {
        style.isHeading() -> listOf(StudyInlineStyle.H1, StudyInlineStyle.H2)
        style.isColor() -> listOf(
            StudyInlineStyle.ColorBlue,
            StudyInlineStyle.ColorRed,
            StudyInlineStyle.ColorGreen,
            StudyInlineStyle.ColorPurple,
        )
        else -> listOf(style)
    }
    val shouldRemove = selectionFullyStyled(range, marks, style)

    var updated = marks
    relatedStyles.forEach { related ->
        updated = removeStyleFromRange(updated, range, related)
    }

    if (!shouldRemove) {
        updated = updated + StudyStyleMark(range.start, range.end, style)
    }

    return normalizeMarks(updated)
}

internal data class StudyToolbarStyleUpdate(
    val marks: List<StudyStyleMark>,
    val pendingStyles: Set<StudyInlineStyle>,
)

internal fun applyStyleFromToolbar(
    value: TextFieldValue,
    marks: List<StudyStyleMark>,
    pendingStyles: Set<StudyInlineStyle>,
    style: StudyInlineStyle,
): StudyToolbarStyleUpdate {
    val range = normalizedSelection(value.selection)
    if (!range.collapsed) {
        return StudyToolbarStyleUpdate(
            marks = applyStyleToSelection(value, marks, style),
            pendingStyles = pendingStyles,
        )
    }

    val cursor = range.start
    val relatedStyles = relatedStylesFor(style)
    val activeRelatedStyle = relatedStyles.firstOrNull { related ->
        styleMarkAtOffset(cursor, marks, related) != null
    }

    if (activeRelatedStyle != null) {
        val activeRange = styleMarkAtOffset(cursor, marks, activeRelatedStyle)
            ?.let { TextRange(it.start, it.end) }
            ?: return StudyToolbarStyleUpdate(marks = marks, pendingStyles = pendingStyles)
        var updatedMarks = marks
        relatedStyles.forEach { related ->
            updatedMarks = removeStyleFromRange(updatedMarks, activeRange, related)
        }
        if (activeRelatedStyle != style) {
            updatedMarks = normalizeMarks(updatedMarks + StudyStyleMark(activeRange.start, activeRange.end, style))
        } else {
            updatedMarks = normalizeMarks(updatedMarks)
        }
        return StudyToolbarStyleUpdate(
            marks = updatedMarks,
            pendingStyles = pendingStyles.filterNotTo(linkedSetOf()) { it in relatedStyles },
        )
    }

    return StudyToolbarStyleUpdate(
        marks = marks,
        pendingStyles = togglePendingStyle(pendingStyles, style),
    )
}

internal fun togglePendingStyle(
    pendingStyles: Set<StudyInlineStyle>,
    style: StudyInlineStyle,
): Set<StudyInlineStyle> {
    if (style in pendingStyles) {
        return pendingStyles - style
    }
    val mutable = pendingStyles.toMutableSet()
    if (style.isHeading()) {
        mutable.remove(StudyInlineStyle.H1)
        mutable.remove(StudyInlineStyle.H2)
    }
    if (style.isColor()) {
        mutable.remove(StudyInlineStyle.ColorBlue)
        mutable.remove(StudyInlineStyle.ColorRed)
        mutable.remove(StudyInlineStyle.ColorGreen)
        mutable.remove(StudyInlineStyle.ColorPurple)
    }
    mutable.add(style)
    return mutable
}

internal fun clearPendingColors(
    pendingStyles: Set<StudyInlineStyle>,
): Set<StudyInlineStyle> {
    return pendingStyles.filterNotTo(linkedSetOf()) { it.isColor() }
}

internal fun clearColorFromSelection(
    value: TextFieldValue,
    marks: List<StudyStyleMark>,
): List<StudyStyleMark> {
    val range = normalizedSelection(value.selection)
    if (range.collapsed) return marks

    var updated = marks
    listOf(
        StudyInlineStyle.ColorBlue,
        StudyInlineStyle.ColorRed,
        StudyInlineStyle.ColorGreen,
        StudyInlineStyle.ColorPurple,
    ).forEach { style ->
        updated = removeStyleFromRange(updated, range, style)
    }
    return normalizeMarks(updated)
}

internal fun clearColorFromToolbar(
    value: TextFieldValue,
    marks: List<StudyStyleMark>,
    pendingStyles: Set<StudyInlineStyle>,
): StudyToolbarStyleUpdate {
    val range = normalizedSelection(value.selection)
    if (!range.collapsed) {
        return StudyToolbarStyleUpdate(
            marks = clearColorFromSelection(value, marks),
            pendingStyles = pendingStyles,
        )
    }

    val cursor = range.start
    val activeColorMark = colorStyles().firstNotNullOfOrNull { style ->
        styleMarkAtOffset(cursor, marks, style)
    }
    val updatedMarks = if (activeColorMark != null) {
        clearColorFromSelection(
            value.copy(selection = TextRange(activeColorMark.start, activeColorMark.end)),
            marks,
        )
    } else {
        marks
    }
    return StudyToolbarStyleUpdate(
        marks = updatedMarks,
        pendingStyles = clearPendingColors(pendingStyles),
    )
}

internal fun activeStylesForSelection(
    value: TextFieldValue,
    marks: List<StudyStyleMark>,
    pendingStyles: Set<StudyInlineStyle>,
): Set<StudyInlineStyle> {
    val range = normalizedSelection(value.selection)
    return if (range.collapsed) {
        pendingStyles + activeStylesAtOffset(range.start, marks)
    } else {
        StudyInlineStyle.entries.filterTo(linkedSetOf()) { style ->
            selectionFullyStyled(range, marks, style)
        }
    }
}

internal fun applyBulletList(value: TextFieldValue): TextFieldValue {
    return transformLines(value) { _, line ->
        when {
            NUMBERED_LIST_REGEX.containsMatchIn(line) -> "• ${line.replaceFirst(NUMBERED_LIST_REGEX, "")}"
            line.startsWith(BULLET_PREFIX) -> line.removePrefix(BULLET_PREFIX)
            else -> "• $line"
        }
    }
}

internal fun applyNumberedList(value: TextFieldValue): TextFieldValue {
    val lines = selectedLines(value)
    val allNumbered = lines.all { line -> NUMBERED_LIST_REGEX.containsMatchIn(line.text) }
    return transformLines(value) { index, line ->
        when {
            allNumbered -> line.replaceFirst(NUMBERED_LIST_REGEX, "")
            line.startsWith(BULLET_PREFIX) -> "${index + 1}. ${line.removePrefix(BULLET_PREFIX)}"
            else -> "${index + 1}. ${line.replaceFirst(NUMBERED_LIST_REGEX, "")}"
        }
    }
}

private data class LineSlice(
    val start: Int,
    val end: Int,
    val text: String,
)

private fun transformLines(
    value: TextFieldValue,
    transform: (Int, String) -> String,
): TextFieldValue {
    val lines = selectedLines(value)
    if (lines.isEmpty()) return value

    val replacement = lines.mapIndexed { index, line ->
        transform(index, line.text)
    }.joinToString(separator = "\n")

    val newText = buildString {
        append(value.text.substring(0, lines.first().start))
        append(replacement)
        append(value.text.substring(lines.last().end))
    }

    val selectionEnd = lines.first().start + replacement.length
    return value.copy(
        text = newText,
        selection = TextRange(selectionEnd, selectionEnd),
    )
}

private fun selectedLines(value: TextFieldValue): List<LineSlice> {
    val text = value.text
    if (text.isEmpty()) {
        return listOf(LineSlice(0, 0, ""))
    }

    val range = normalizedSelection(value.selection)
    val blockStart = text.lastIndexOf('\n', startIndex = (range.start - 1).coerceAtLeast(0))
        .let { if (it == -1) 0 else it + 1 }
    val blockEndBase = text.indexOf('\n', startIndex = range.end)
    val blockEnd = if (blockEndBase == -1) text.length else blockEndBase
    val blockText = text.substring(blockStart, blockEnd)
    var offset = blockStart

    return blockText.split('\n').map { line ->
        val lineStart = offset
        val lineEnd = lineStart + line.length
        offset = lineEnd + 1
        LineSlice(lineStart, lineEnd, line)
    }
}

private fun stylesForInsertedText(
    oldValue: TextFieldValue,
    marks: List<StudyStyleMark>,
    pendingStyles: Set<StudyInlineStyle>,
): Set<StudyInlineStyle> {
    if (pendingStyles.isNotEmpty()) return pendingStyles
    val cursor = oldValue.selection.start
    return activeStylesAtOffset(cursor, marks)
}

private fun activeStylesAtOffset(
    offset: Int,
    marks: List<StudyStyleMark>,
): Set<StudyInlineStyle> {
    return marks.filterTo(linkedSetOf()) { mark ->
        offset >= mark.start && offset < mark.end
    }.mapTo(linkedSetOf()) { it.style }
}

private fun styleMarkAtOffset(
    offset: Int,
    marks: List<StudyStyleMark>,
    style: StudyInlineStyle,
): StudyStyleMark? {
    return normalizeMarks(marks.filter { it.style == style })
        .firstOrNull { offset >= it.start && offset < it.end }
}

private fun selectionFullyStyled(
    range: TextRange,
    marks: List<StudyStyleMark>,
    style: StudyInlineStyle,
): Boolean {
    if (range.collapsed) return false
    val sameStyleMarks = normalizeMarks(marks.filter { it.style == style })
    if (sameStyleMarks.isEmpty()) return false

    var cursor = range.start
    while (cursor < range.end) {
        val covering = sameStyleMarks.firstOrNull { cursor >= it.start && cursor < it.end } ?: return false
        cursor = covering.end
    }
    return true
}

private fun removeStyleFromRange(
    marks: List<StudyStyleMark>,
    range: TextRange,
    style: StudyInlineStyle,
): List<StudyStyleMark> {
    return buildList {
        marks.forEach { mark ->
            if (mark.style != style) {
                add(mark)
            } else if (mark.end <= range.start || mark.start >= range.end) {
                add(mark)
            } else {
                if (mark.start < range.start) {
                    add(mark.copy(end = range.start))
                }
                if (mark.end > range.end) {
                    add(mark.copy(start = range.end))
                }
            }
        }
    }
}

private fun normalizeMarks(marks: List<StudyStyleMark>): List<StudyStyleMark> {
    return marks
        .filter { it.start < it.end }
        .sortedWith(compareBy<StudyStyleMark> { it.style.ordinal }.thenBy { it.start }.thenBy { it.end })
        .fold(mutableListOf()) { acc, mark ->
            val previous = acc.lastOrNull()
            if (previous != null && previous.style == mark.style && mark.start <= previous.end) {
                acc[acc.lastIndex] = previous.copy(end = maxOf(previous.end, mark.end))
            } else {
                acc += mark
            }
            acc
        }
}

private fun normalizedSelection(selection: TextRange): TextRange {
    val start = minOf(selection.start, selection.end)
    val end = maxOf(selection.start, selection.end)
    return TextRange(start, end)
}

private fun StudyStyleMark.shift(delta: Int): StudyStyleMark {
    return copy(start = start + delta, end = end + delta)
}

private fun StudyInlineStyle.toSpanStyle(colors: AppColors): SpanStyle {
    return when (this) {
        StudyInlineStyle.Bold -> SpanStyle(fontWeight = FontWeight.Bold)
        StudyInlineStyle.Italic -> SpanStyle(fontStyle = FontStyle.Italic)
        StudyInlineStyle.Underline -> SpanStyle(textDecoration = TextDecoration.Underline)
        StudyInlineStyle.H1 -> headingStyle(colors.textPrimary, 24.sp, FontWeight.Bold)
        StudyInlineStyle.H2 -> headingStyle(colors.textPrimary, 20.sp, FontWeight.SemiBold)
        StudyInlineStyle.ColorBlue -> SpanStyle(color = colors.primaryText)
        StudyInlineStyle.ColorRed -> SpanStyle(color = colors.rose)
        StudyInlineStyle.ColorGreen -> SpanStyle(color = colors.green)
        StudyInlineStyle.ColorPurple -> SpanStyle(color = colors.violet)
    }
}

private fun headingStyle(
    color: Color,
    size: TextUnit,
    weight: FontWeight,
): SpanStyle {
    return SpanStyle(
        color = color,
        fontSize = size,
        fontWeight = weight,
    )
}

private fun StudyInlineStyle.isColor(): Boolean {
    return this == StudyInlineStyle.ColorBlue ||
        this == StudyInlineStyle.ColorRed ||
        this == StudyInlineStyle.ColorGreen ||
        this == StudyInlineStyle.ColorPurple
}

private fun StudyInlineStyle.isHeading(): Boolean {
    return this == StudyInlineStyle.H1 || this == StudyInlineStyle.H2
}

private fun relatedStylesFor(style: StudyInlineStyle): List<StudyInlineStyle> {
    return when {
        style.isHeading() -> listOf(StudyInlineStyle.H1, StudyInlineStyle.H2)
        style.isColor() -> colorStyles()
        else -> listOf(style)
    }
}

private fun colorStyles(): List<StudyInlineStyle> {
    return listOf(
        StudyInlineStyle.ColorBlue,
        StudyInlineStyle.ColorRed,
        StudyInlineStyle.ColorGreen,
        StudyInlineStyle.ColorPurple,
    )
}

private val BULLET_PREFIX = "• "
private val NUMBERED_LIST_REGEX = Regex("^\\d+\\.\\s")
private val AYAH_BLOCK_TOKEN_REGEX = Regex("\\[\\[ayah_block:([A-Za-z0-9_-]+)]]")

internal sealed interface StudyNoteBodySegment {
    data class Text(
        val key: String,
        val start: Int,
        val end: Int,
        val text: String,
    ) : StudyNoteBodySegment

    data class AyahBlock(
        val tokenId: String,
        val block: StudyLinkedAyahBlock,
    ) : StudyNoteBodySegment
}

internal fun buildStudyNoteBodySegments(
    body: String,
    linkedAyahBlocks: List<StudyLinkedAyahBlock>,
): List<StudyNoteBodySegment> {
    val blocksByTokenId = linkedAyahBlocks.associateBy { it.tokenId }
    val segments = mutableListOf<StudyNoteBodySegment>()
    var cursor = 0
    AYAH_BLOCK_TOKEN_REGEX.findAll(body).forEachIndexed { index, match ->
        val tokenId = match.groupValues[1]
        val block = blocksByTokenId[tokenId] ?: return@forEachIndexed
        val textEnd = match.range.first
        segments += StudyNoteBodySegment.Text(
            key = "text-$index-$cursor",
            start = cursor,
            end = textEnd,
            text = body.substring(cursor, textEnd),
        )
        segments += StudyNoteBodySegment.AyahBlock(tokenId = tokenId, block = block)
        cursor = match.range.last + 1
    }
    segments += StudyNoteBodySegment.Text(
        key = "text-tail-$cursor",
        start = cursor,
        end = body.length,
        text = body.substring(cursor),
    )
    return segments
}

internal fun localValueForSegment(
    bodyValue: TextFieldValue,
    segment: StudyNoteBodySegment.Text,
): TextFieldValue {
    val start = (bodyValue.selection.start - segment.start).coerceIn(0, segment.text.length)
    val end = (bodyValue.selection.end - segment.start).coerceIn(0, segment.text.length)
    return TextFieldValue(
        text = segment.text,
        selection = TextRange(start, end),
    )
}

internal fun mergeSegmentEdit(
    oldValue: TextFieldValue,
    segment: StudyNoteBodySegment.Text,
    updatedSegmentValue: TextFieldValue,
): TextFieldValue {
    val newText = buildString {
        append(oldValue.text.substring(0, segment.start))
        append(updatedSegmentValue.text)
        append(oldValue.text.substring(segment.end))
    }
    return oldValue.copy(
        text = newText,
        selection = TextRange(
            start = segment.start + updatedSegmentValue.selection.start,
            end = segment.start + updatedSegmentValue.selection.end,
        ),
    )
}

internal fun marksForSegment(
    marks: List<StudyStyleMark>,
    segment: StudyNoteBodySegment.Text,
): List<StudyStyleMark> {
    return marks.mapNotNull { mark ->
        val start = maxOf(mark.start, segment.start)
        val end = minOf(mark.end, segment.end)
        if (start >= end) {
            null
        } else {
            StudyStyleMark(
                start = start - segment.start,
                end = end - segment.start,
                style = mark.style,
            )
        }
    }
}

internal fun insertLinkedAyahBlock(
    value: TextFieldValue,
    block: StudyLinkedAyahBlock,
): TextFieldValue {
    val token = ayahBlockToken(block.tokenId)
    val selection = normalizedSelection(value.selection)
    val needsLeadingBreak = selection.start > 0 && value.text.getOrNull(selection.start - 1) != '\n'
    val needsTrailingBreak = selection.end < value.text.length && value.text.getOrNull(selection.end) != '\n'
    val prefix = if (needsLeadingBreak) "\n\n" else if (selection.start == 0) "" else "\n"
    val suffix = if (needsTrailingBreak) "\n\n" else if (selection.end == value.text.length) "" else "\n"
    val insertion = "$prefix$token$suffix"
    val newText = buildString {
        append(value.text.substring(0, selection.start))
        append(insertion)
        append(value.text.substring(selection.end))
    }
    val cursor = selection.start + insertion.length
    return value.copy(
        text = newText,
        selection = TextRange(cursor, cursor),
    )
}

internal fun removeLinkedAyahBlock(
    body: String,
    tokenId: String,
): String {
    val token = ayahBlockToken(tokenId)
    return body
        .replace(token, "")
        .replace(Regex("\\n{3,}"), "\n\n")
        .trim()
}

internal fun stripLinkedAyahTokens(body: String): String {
    return AYAH_BLOCK_TOKEN_REGEX.replace(body, "").replace(Regex("\\n{3,}"), "\n\n").trim()
}

internal fun ayahBlockToken(tokenId: String): String = "[[ayah_block:$tokenId]]"

internal fun continueListOnNewline(
    oldValue: TextFieldValue,
    newValue: TextFieldValue,
): TextFieldValue {
    val oldText = oldValue.text
    val newText = newValue.text
    // Only act when exactly one newline was inserted
    if (newText.length != oldText.length + 1) return newValue
    val insertPos = newValue.selection.start - 1
    if (insertPos < 0 || newText.getOrNull(insertPos) != '\n') return newValue

    // Find the line that precedes the inserted newline
    val prevNewline = newText.lastIndexOf('\n', startIndex = maxOf(insertPos - 1, 0))
    val lineStart = if (prevNewline == -1 || prevNewline >= insertPos) 0 else prevNewline + 1
    val lineText = newText.substring(lineStart, insertPos)

    return when {
        // Empty bullet line -> exit list
        lineText == BULLET_PREFIX -> {
            val cleaned = newText.removeRange(lineStart, insertPos + 1)
            newValue.copy(text = cleaned, selection = TextRange(lineStart))
        }
        // Bullet line with content -> continue with new bullet
        lineText.startsWith(BULLET_PREFIX) -> {
            val modified = newText.substring(0, insertPos + 1) + BULLET_PREFIX + newText.substring(insertPos + 1)
            newValue.copy(text = modified, selection = TextRange(insertPos + 1 + BULLET_PREFIX.length))
        }
        // Numbered list -> continue with next number, or exit if line was empty
        NUMBERED_LIST_REGEX.containsMatchIn(lineText) -> {
            val match = NUMBERED_LIST_REGEX.find(lineText)!!
            val currentNum = match.value.substringBefore('.').toIntOrNull() ?: 1
            val content = lineText.removePrefix(match.value)
            if (content.isEmpty()) {
                val cleaned = newText.removeRange(lineStart, insertPos + 1)
                newValue.copy(text = cleaned, selection = TextRange(lineStart))
            } else {
                val prefix = "${currentNum + 1}. "
                val modified = newText.substring(0, insertPos + 1) + prefix + newText.substring(insertPos + 1)
                newValue.copy(text = modified, selection = TextRange(insertPos + 1 + prefix.length))
            }
        }
        else -> newValue
    }
}
