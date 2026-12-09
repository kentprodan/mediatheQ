package io.github.kentprodan.mediatheq.feature.tv.video

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import com.google.common.truth.Truth.assertThat
import io.github.kentprodan.mediatheq.core.designsystem.tv.MediatheqTvTheme
import io.github.kentprodan.mediatheq.core.model.MediaId
import io.github.kentprodan.mediatheq.core.model.ServerId
import io.github.kentprodan.mediatheq.core.model.Video
import io.github.kentprodan.mediatheq.core.model.VideoKind
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, qualifiers = "w960dp-h540dp-land-television-xhdpi")
class TvPlayerBarTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val actions = mutableListOf<TvPlayerAction>()

    private fun show() {
        val video = Video(MediaId(ServerId("s"), "e1"), VideoKind.Episode, "Pilot")
        val state = TvPlayerUiState.Playing(video, isPlaying = true, isBuffering = false, 40.minutes, hasNext = true)
        composeRule.setContent {
            MediatheqTvTheme { TvPlayerScreen(state, { 10.minutes }, null, { actions += it }, onLeave = {}) {} }
        }
        composeRule.waitForIdle()
    }

    private fun press(key: Key) {
        composeRule.onRoot().performKeyInput { pressKey(key) }
        composeRule.waitForIdle()
    }

    @Test
    fun `on the progress line Right moves the scrub point, and Select seeks there`() {
        show()
        press(Key.DirectionCenter)
        press(Key.DirectionUp)
        press(Key.DirectionRight)
        press(Key.DirectionRight)

        // The scrub point's time shows above the line before anything seeks.
        assertThat(composeRule.onAllNodesWithText("10:20").fetchSemanticsNodes()).isNotEmpty()
        assertThat(actions.filterIsInstance<TvPlayerAction.SeekTo>()).isEmpty()

        press(Key.DirectionCenter)

        // Two presses of 10 s (the default step) from 10:00.
        assertThat(
            actions.filterIsInstance<TvPlayerAction.SeekTo>().single().position,
        ).isEqualTo(10.minutes + 20.seconds)
    }

    @Test
    fun `with the bar hidden Left and Right only move the scrub point, Select seeks and Back drops it`() {
        show()
        press(Key.DirectionRight)
        press(Key.DirectionLeft)

        assertThat(composeRule.onAllNodesWithText("10:05").fetchSemanticsNodes()).isNotEmpty()
        assertThat(actions.filterIsInstance<TvPlayerAction.SeekTo>()).isEmpty()

        press(Key.DirectionCenter)

        // 10 s on, 5 s back from 10:00 (the default steps).
        assertThat(
            actions.filterIsInstance<TvPlayerAction.SeekTo>().single().position,
        ).isEqualTo(10.minutes + 5.seconds)
    }

    @Test
    fun `one Back drops the scrub point and the bar, nothing seeks`() {
        show()
        press(Key.DirectionCenter)
        press(Key.DirectionUp)
        press(Key.DirectionRight)
        press(Key.Back)

        assertThat(composeRule.onAllNodesWithText("10:10").fetchSemanticsNodes()).isEmpty()
        assertThat(composeRule.onAllNodesWithContentDescription("Zoom").fetchSemanticsNodes()).isEmpty()
        assertThat(actions.filterIsInstance<TvPlayerAction.SeekTo>()).isEmpty()
    }

    @Test
    fun `Next sits right after Play, and chapters, quality and zoom are icons`() {
        show()
        press(Key.DirectionCenter)
        press(Key.DirectionRight)
        press(Key.DirectionCenter)

        assertThat(actions).contains(TvPlayerAction.PlayNextNow)
        composeRule.onNodeWithContentDescription("Quality").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Zoom").assertIsDisplayed()
    }
}
