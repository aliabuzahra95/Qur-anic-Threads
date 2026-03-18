package com.example.quranicthreads

import androidx.activity.ComponentActivity
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.test.swipeRight
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.quranicthreads.data.model.StudyInlineStyle
import com.example.quranicthreads.ui.screens.StudyEditorTestTags
import com.example.quranicthreads.ui.screens.StudyEditorToolbar
import com.example.quranicthreads.ui.theme.AppTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ExampleInstrumentedTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun toolbarButtonsRespondToSingleTapAndToggle() {
        composeRule.setContent {
            AppTheme {
                val activeStyles = remember { mutableStateOf(setOf<StudyInlineStyle>()) }
                val showColorChoices = remember { mutableStateOf(false) }
                StudyEditorToolbar(
                    activeStyles = activeStyles.value,
                    showColorChoices = showColorChoices.value,
                    onToggleColorChoices = { showColorChoices.value = !showColorChoices.value },
                    onApplyInlineStyle = { style ->
                        activeStyles.value = if (style in activeStyles.value) {
                            activeStyles.value - style
                        } else {
                            activeStyles.value + style
                        }
                    },
                    onApplyBulletList = {},
                    onApplyNumberedList = {},
                )
            }
        }

        composeRule.onNodeWithTag(StudyEditorTestTags.BUTTON_BOLD).assertExists().performClick()
        composeRule.onNodeWithTag(StudyEditorTestTags.BUTTON_BOLD).assertIsSelected()

        composeRule.onNodeWithTag(StudyEditorTestTags.BUTTON_BOLD).performClick()
        composeRule.onNodeWithTag(StudyEditorTestTags.BUTTON_BOLD).assertIsNotSelected()

        composeRule.onNodeWithTag(StudyEditorTestTags.BUTTON_ITALIC).performClick()
        composeRule.onNodeWithTag(StudyEditorTestTags.BUTTON_ITALIC).assertIsSelected()

        composeRule.onNodeWithTag(StudyEditorTestTags.BUTTON_UNDERLINE).performClick()
        composeRule.onNodeWithTag(StudyEditorTestTags.BUTTON_UNDERLINE).assertIsSelected()
    }

    @Test
    fun toolbarColorButtonResponds() {
        composeRule.setContent {
            AppTheme {
                val activeStyles = remember { mutableStateOf(setOf<StudyInlineStyle>()) }
                val showColorChoices = remember { mutableStateOf(false) }
                StudyEditorToolbar(
                    activeStyles = activeStyles.value,
                    showColorChoices = showColorChoices.value,
                    onToggleColorChoices = { showColorChoices.value = !showColorChoices.value },
                    onApplyInlineStyle = { style ->
                        activeStyles.value = if (style in activeStyles.value) activeStyles.value - style else activeStyles.value + style
                    },
                    onApplyBulletList = {},
                    onApplyNumberedList = {},
                )
            }
        }

        composeRule.onNodeWithTag(StudyEditorTestTags.BUTTON_COLOR).performClick()
        composeRule.onNodeWithTag(StudyEditorTestTags.BUTTON_COLOR).assertIsSelected()
    }

    @Test
    fun toolbarSupportsHorizontalSwipe() {
        composeRule.setContent {
            AppTheme {
                StudyEditorToolbar(
                    activeStyles = emptySet(),
                    showColorChoices = true,
                    onToggleColorChoices = {},
                    onApplyInlineStyle = {},
                    onApplyBulletList = {},
                    onApplyNumberedList = {},
                )
            }
        }

        composeRule.onNodeWithTag(StudyEditorTestTags.TOOLBAR)
            .assertExists()
            .assert(hasScrollAction())
            .performTouchInput { swipeLeft() }

        composeRule.onNodeWithTag(StudyEditorTestTags.TOOLBAR)
            .performTouchInput { swipeRight() }

        composeRule.onNodeWithTag(StudyEditorTestTags.BUTTON_COLOR).assertExists()
    }
}
