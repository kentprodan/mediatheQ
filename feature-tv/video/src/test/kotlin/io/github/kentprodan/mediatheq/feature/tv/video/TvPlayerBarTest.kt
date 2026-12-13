package io.github.kentprodan.mediatheq.feature.tv.video

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.runtime.mutableStateOf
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
import io.github.kentprodan.mediatheq.core.model.Chapter
import io.github.kentprodan.mediatheq.core.model.MediaId
import io.github.kentprodan.mediatheq.core.model.PlayerExtras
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

    private val state = mutableStateOf(playing("e1"))
    private val nextIn = mutableStateOf<Int?>(null)
    private var left = 0

    private fun playing(id: String) =
        TvPlayerUiState.Playing(
            Video(MediaId(ServerId("s"), id), VideoKind.Episode, "Pilot"),
            isPlaying = true,
            isBuffering = false,
            40.minutes,
            hasNext = true,
        )

    private fun show(extras: PlayerExtras = PlayerExtras()) {
        composeRule.setContent {
            MediatheqTvTheme {
                TvPlayerScreen(
                    state.value,
                    { 10.minutes },
                    nextIn.value,
                    { actions += it },
                    { left++ },
                    extras = extras,
                ) {}
            }
        }
        composeRule.waitForIdle()
    }

    /** A press of its own: [gapMs] after the last one (a held key on the Streamer is presses 200 ms apart). */
    private fun press(
        key: Key,
        gapMs: Long = 1_000,
    ) {
        composeRule.onRoot().performKeyInput {
            advanceEventTime(gapMs)
            pressKey(key)
        }
        composeRule.waitForIdle()
    }

    @Test
    fun `on the progress line Right moves the scrub point, and Select seeks there`() {
        show()
        press(Key.DirectionCenter)
        press(Key.DirectionUp)
        press(Key.DirectionRight)
        press(Key.DirectionRight)

        // The scrub point's time shows at the line's start before anything seeks.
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
        press(Key.Back)

        assertThat(composeRule.onAllNodesWithText("10:10").fetchSemanticsNodes()).isEmpty()
        assertThat(left).isEqualTo(0)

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
        show(PlayerExtras(chapters = listOf(Chapter(0, 0.minutes, "One"), Chapter(1, 20.minutes, "Two"))))
        press(Key.DirectionCenter)
        press(Key.DirectionRight)
        press(Key.DirectionCenter)

        assertThat(actions).contains(TvPlayerAction.PlayNextNow)
        composeRule.onNodeWithContentDescription("Chapters").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Quality").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Zoom").assertIsDisplayed()
    }

    @Test
    fun `a key held on the Streamer (presses 200 ms apart, repeat count 0) moves the point faster`() {
        show()
        repeat(7) { press(Key.DirectionRight, gapMs = 200) }
        press(Key.DirectionCenter)

        // Steps x1, x1, x1, x2, x2, x2, x3 of 10 s: 120 s, not the 70 s of seven single presses (#353).
        assertThat(
            actions.filterIsInstance<TvPlayerAction.SeekTo>().single().position,
        ).isEqualTo(12.minutes)
    }

    @Test
    fun `Select seeks to a waiting point even when the next-episode card shows up`() {
        show()
        press(Key.DirectionRight)
        nextIn.value = 10
        composeRule.waitForIdle()
        press(Key.DirectionCenter)

        assertThat(actions).doesNotContain(TvPlayerAction.PlayNextNow)
        assertThat(
            actions.filterIsInstance<TvPlayerAction.SeekTo>().single().position,
        ).isEqualTo(10.minutes + 10.seconds)
    }

    @Test
    fun `another video drops the scrub point`() {
        show()
        press(Key.DirectionRight)
        state.value = playing("e2")
        composeRule.waitForIdle()

        assertThat(composeRule.onAllNodesWithText("10:10").fetchSemanticsNodes()).isEmpty()
        press(Key.DirectionCenter)
        assertThat(actions.filterIsInstance<TvPlayerAction.SeekTo>()).isEmpty()
    }

    @Test
    fun `one Back hides the bar without leaving`() {
        show()
        press(Key.DirectionCenter)
        press(Key.Back)

        assertThat(composeRule.onAllNodesWithContentDescription("Zoom").fetchSemanticsNodes()).isEmpty()
        assertThat(left).isEqualTo(0)
    }
}
