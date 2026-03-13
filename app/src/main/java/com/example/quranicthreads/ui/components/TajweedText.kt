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
        annotations.forEach { annotation ->
            val color = annotation.rule.toTajweedColor(colors) ?: return@forEach
            val adjustedRange = adjustArabicRange(
                text = text,
                start = annotation.start.coerceIn(0, text.length),
                end = annotation.end.coerceIn(0, text.length),
            )
            val start = adjustedRange.first
            val end = adjustedRange.last
            if (start < end) {
                addStyle(SpanStyle(color = color), start, end)
            }
        }
    }
}

private fun buildBaseArabicText(text: String): AnnotatedString = buildAnnotatedString {
    append(text)
    addStyle(ParagraphStyle(textDirection = TextDirection.Rtl), 0, text.length)
}

private fun adjustArabicRange(text: String, start: Int, end: Int): IntRange {
    if (text.isEmpty()) return 0..0
    var adjustedStart = start.coerceAtMost(text.lastIndex)
    var adjustedEnd = end.coerceAtLeast(start)

    while (adjustedStart > 0 && adjustedStart < text.length && isCombiningMark(text[adjustedStart])) {
        adjustedStart--
    }
    if (adjustedStart > 0 && adjustedStart < text.length && isCombiningMark(text[adjustedStart])) {
        adjustedStart--
    }

    while (adjustedEnd < text.length && isCombiningMark(text[adjustedEnd])) {
        adjustedEnd++
    }

    return adjustedStart..adjustedEnd
}

private fun isCombiningMark(char: Char): Boolean = when (getType(char)) {
    Character.NON_SPACING_MARK.toInt(),
    Character.COMBINING_SPACING_MARK.toInt(),
    Character.ENCLOSING_MARK.toInt() -> true
    else -> false
}

private fun String.toTajweedColor(colors: AppColors): Color? = when (this) {
    "ghunnah" -> if (colors.isDark) Color(0xFFF08A12) else Color(0xFFC77600)
    "ikhfa", "ikhfa_shafawi" -> if (colors.isDark) Color(0xFFFF4747) else Color(0xFFD62F2F)
    "idghaam_ghunnah", "idghaam_shafawi" -> if (colors.isDark) Color(0xFFD676FF) else Color(0xFF9448CC)
    "idghaam_no_ghunnah" -> if (colors.isDark) Color(0xFFD5D8E0) else Color(0xFF7A7F8A)
    "iqlab" -> if (colors.isDark) Color(0xFF67A2FF) else Color(0xFF3C74E0)
    "qalqalah" -> if (colors.isDark) Color(0xFF59C52E) else Color(0xFF3E9D1F)
    else -> null
}
