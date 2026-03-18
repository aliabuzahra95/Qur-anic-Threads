package com.example.quranicthreads.ui.screens

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.example.quranicthreads.data.model.StudyInlineStyle
import com.example.quranicthreads.data.model.StudyStyleMark
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StudyRichTextTest {

    @Test
    fun collapsedCursorInsideActiveStyleRemovesThatStyle() {
        val value = TextFieldValue(
            text = "Hello world",
            selection = TextRange(2, 2),
        )
        val marks = listOf(StudyStyleMark(start = 0, end = 5, style = StudyInlineStyle.Bold))

        val update = applyStyleFromToolbar(
            value = value,
            marks = marks,
            pendingStyles = emptySet(),
            style = StudyInlineStyle.Bold,
        )

        assertTrue(update.marks.isEmpty())
        assertTrue(update.pendingStyles.isEmpty())
    }

    @Test
    fun collapsedCursorInsideHeadingSwapsToNewHeading() {
        val value = TextFieldValue(
            text = "Heading",
            selection = TextRange(3, 3),
        )
        val marks = listOf(StudyStyleMark(start = 0, end = 7, style = StudyInlineStyle.H1))

        val update = applyStyleFromToolbar(
            value = value,
            marks = marks,
            pendingStyles = emptySet(),
            style = StudyInlineStyle.H2,
        )

        assertEquals(
            listOf(StudyStyleMark(start = 0, end = 7, style = StudyInlineStyle.H2)),
            update.marks,
        )
        assertTrue(update.pendingStyles.isEmpty())
    }

    @Test
    fun collapsedCursorWithoutExistingStyleTogglesPendingStyle() {
        val value = TextFieldValue(
            text = "Body",
            selection = TextRange(4, 4),
        )

        val update = applyStyleFromToolbar(
            value = value,
            marks = emptyList(),
            pendingStyles = emptySet(),
            style = StudyInlineStyle.Italic,
        )

        assertTrue(update.marks.isEmpty())
        assertEquals(setOf(StudyInlineStyle.Italic), update.pendingStyles)
    }

    @Test
    fun clearColorFromCollapsedCursorRemovesActiveColorMark() {
        val value = TextFieldValue(
            text = "Colored",
            selection = TextRange(2, 2),
        )
        val marks = listOf(StudyStyleMark(start = 0, end = 7, style = StudyInlineStyle.ColorBlue))

        val update = clearColorFromToolbar(
            value = value,
            marks = marks,
            pendingStyles = setOf(StudyInlineStyle.ColorBlue),
        )

        assertTrue(update.marks.isEmpty())
        assertTrue(update.pendingStyles.isEmpty())
    }
}
