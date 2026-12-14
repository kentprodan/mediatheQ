package io.github.kentprodan.mediatheq.core.designsystem.tv.component

import android.app.Application
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import com.google.common.truth.Truth.assertWithMessage
import io.github.kentprodan.mediatheq.core.designsystem.tv.MediatheqTvTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * The focused state of each card variant (#518). Layoutlib draws no focus, so the screenshot shows the variants
 * unfocused and this test proves the focused look: the card is drawn 1.05 times larger. The scale is applied while
 * drawing (it leaves the layout alone), so the test counts the image's drawn pixels.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, qualifiers = "w960dp-h540dp-land-television-xhdpi")
class MqTvCardFocusTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `every variant is drawn larger when focused`() {
        // One card at a time, alone in the middle: a neighbour's picture never touches it.
        var shown by mutableStateOf(MqTvCardStyle.Standard)
        val requester = FocusRequester()
        composeRule.setContent {
            MediatheqTvTheme {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    key(shown) {
                        MqTvCard(shown.name, {}, Modifier.focusRequester(requester), "2024", style = shown) {
                            Box(Modifier.fillMaxSize().background(Color.Red).testTag(shown.name))
                        }
                    }
                }
            }
        }

        // The red picture's drawn span along a line through its upper part (Compact's text sits low on it).
        fun drawnWidth(style: MqTvCardStyle): Int {
            val bounds =
                composeRule
                    .onNodeWithTag(style.name, useUnmergedTree = true)
                    .fetchSemanticsNode()
                    .boundsInRoot
            val pixels = composeRule.onRoot().captureToImage().toPixelMap()
            val y = (bounds.top + bounds.height / 4).toInt()
            val from = (bounds.left - bounds.width / 10).toInt().coerceAtLeast(0)
            val to = (bounds.right + bounds.width / 10).toInt().coerceAtMost(pixels.width - 1)
            // From the first red pixel to the last: text drawn over the grown picture leaves gaps, not a smaller span.
            val red = (from..to).filter { x -> pixels[x, y].let { it.red > 0.8f && it.green < 0.3f && it.blue < 0.3f } }
            return red.last() - red.first() + 1
        }

        MqTvCardStyle.entries.forEach { style ->
            shown = style
            composeRule.waitForIdle()
            val unfocused = drawnWidth(style)
            composeRule.runOnIdle { requester.requestFocus() }
            composeRule.onNode(isFocused()).assertExists()
            composeRule.mainClock.advanceTimeBy(1_000)
            // The 2 dp outline covers its inner half on each side of the grown picture: 1 dp, 2 px at xhdpi.
            assertWithMessage(style.name)
                .that((drawnWidth(style) + 2 * OUTLINE_INSIDE_PX) / unfocused)
                .isWithin(0.01f)
                .of(1.05f)
        }
    }
}

private const val OUTLINE_INSIDE_PX = 2f
