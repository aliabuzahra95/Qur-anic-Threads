package com.example.quranicthreads.ui.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ParagraphStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDirection
import com.example.quranicthreads.data.model.TajweedAnnotation
import com.example.quranicthreads.ui.theme.AppColors
import java.lang.Character.getType

fun buildArabicText(
    text: String,
    annotations: List<TajweedAnnotation>,
    tajweedEnabled: Boolean,
    colors: AppColors,
): AnnotatedString {
    if (!tajweedEnabled || annotations.isEmpty()) {
        return buildBaseArabicText(text)
    }

    return buildAnnotatedString {
        append(text)
        addStyle(ParagraphStyle(textDirection = TextDirection.Rtl), 0, text.length)
        addWordAnnotations(text)
        annotations.forEach { annotation ->
            val color = annotation.rule.toTajweedColor(colors) ?: return@forEach
            val (start, end) = adjustArabicRange(
                text = text,
                start = annotation.start.coerceIn(0, text.length),
                end = annotation.end.coerceIn(0, text.length),
            )
            if (start < end) {
                addStyle(SpanStyle(color = color), start, end)
            }
        }
    }
}

private fun buildBaseArabicText(text: String): AnnotatedString = buildAnnotatedString {
    append(text)
    addStyle(ParagraphStyle(textDirection = TextDirection.Rtl), 0, text.length)
    addWordAnnotations(text)
}

private fun AnnotatedString.Builder.addWordAnnotations(text: String) {
    var wordIndex = 0
    var cursor = 0
    while (cursor < text.length) {
        while (cursor < text.length && text[cursor].isWhitespace()) {
            cursor++
        }
        if (cursor >= text.length) break
        val start = cursor
        while (cursor < text.length && !text[cursor].isWhitespace()) {
            cursor++
        }
        val end = cursor
        if (start < end) {
            wordIndex++
            val surface = text.substring(start, end)
            addStringAnnotation(tag = WORD_INDEX_TAG, annotation = wordIndex.toString(), start = start, end = end)
            addStringAnnotation(tag = WORD_TEXT_TAG, annotation = surface, start = start, end = end)
        }
    }
}

private fun adjustArabicRange(text: String, start: Int, end: Int): Pair<Int, Int> {
    if (text.isEmpty()) return 0 to 0
    var adjustedStart = start.coerceAtMost(text.lastIndex)
    var adjustedEnd = end.coerceAtLeast(start).coerceAtMost(text.lastIndex)

    while (adjustedStart > 0 && adjustedStart < text.length && isCombiningMark(text[adjustedStart])) {
        adjustedStart--
    }
    if (adjustedStart > 0 && adjustedStart < text.length && isCombiningMark(text[adjustedStart])) {
        adjustedStart--
    }

    while (adjustedEnd + 1 < text.length && isCombiningMark(text[adjustedEnd + 1])) {
        adjustedEnd++
    }

    return adjustedStart to (adjustedEnd + 1)
}

private fun isCombiningMark(char: Char): Boolean = when (getType(char)) {
    Character.NON_SPACING_MARK.toInt(),
    Character.COMBINING_SPACING_MARK.toInt(),
    Character.ENCLOSING_MARK.toInt() -> true
    else -> false
}

private fun String.toTajweedColor(colors: AppColors): Color? = when (this) {
    "ghunnah" -> if (colors.isDark) Color(0xFFF08A12) else Color(0xFFC77600)

    "ikhfa",
    "ikhafa",
    "ikhfaa",
    "ikhafa_shafawi",
    "ikhfa_shafawi",
    "ikhfaa_shafawi" -> if (colors.isDark) Color(0xFFFF4747) else Color(0xFFD62F2F)

    "idghaam_ghunnah",
    "idghaam_shafawi",
    "idgham_ghunnah",
    "idgham_shafawi",
    "idgham_wo_ghunnah",
    "idghaam_wo_ghunnah",
    "idghaam_no_ghunnah",
    "idgham_no_ghunnah",
    "idgham_without_ghunnah",
    "idghaam_without_ghunnah",
    "idgham_bila_ghunnah",
    "idghaam_bila_ghunnah",
    "idgham_mutajanisayn",
    "idgham_mutaqaribayn" -> if (colors.isDark) Color(0xFFD676FF) else Color(0xFF9448CC)

    "madda_normal",
    "madda_obligatory",
    "madda_permissible",
    "madda_necessary",
    "ham_wasl",
    "slnt",
    "laam_shamsiyah" -> if (colors.isDark) Color(0xFFD5D8E0) else Color(0xFF7A7F8A)

    "iqlab" -> if (colors.isDark) Color(0xFF67A2FF) else Color(0xFF3C74E0)

    "qalqalah",
    "qalaqah" -> if (colors.isDark) Color(0xFF59C52E) else Color(0xFF3E9D1F)

    else -> null
}

const val WORD_INDEX_TAG = "word_index"
const val WORD_TEXT_TAG = "word_text"
