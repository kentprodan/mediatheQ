package io.github.kentprodan.mediatheq.core.designsystem.tv.component

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import com.google.common.truth.Truth.assertThat
import io.github.kentprodan.mediatheq.core.designsystem.tv.MediatheqTvTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, qualifiers = "w960dp-h540dp-land-television-xhdpi")
class MqTvPointerTest {
    @get:Rule
    val composeRule = createComposeRule()

    private val clicked = mutableListOf<String>()

    private fun show() {
        composeRule.setContent {
            MediatheqTvTheme {
                Column {
                    listOf("One", "Two").forEach { name ->
                        MqTvButton(name, onClick = { clicked += name }, modifier = Modifier.mqTvPointer())
                    }
                }
            }
        }
    }

    @Test
    fun `the pointer over a button focuses it`() {
        show()
        composeRule.onNodeWithText("Two").performMouseInput { moveTo(center) }
        composeRule.onNodeWithText("Two").assertIsFocused()
        composeRule.onNodeWithText("One").assertIsNotFocused()
        assertThat(clicked).isEmpty()
    }

    @Test
    fun `a mouse click runs the button's action`() {
        show()
        composeRule.onNodeWithText("One").performMouseInput { click(center) }
        composeRule.waitForIdle()
        assertThat(clicked).containsExactly("One")
    }

    @Test
    fun `a tap runs the action, a drag does not`() {
        show()
        composeRule.onNodeWithText("Two").performTouchInput { swipeUp() }
        composeRule.waitForIdle()
        assertThat(clicked).isEmpty()
        composeRule.onNodeWithText("Two").performTouchInput { click(center) }
        composeRule.waitForIdle()
        assertThat(clicked).containsExactly("Two")
    }
}
