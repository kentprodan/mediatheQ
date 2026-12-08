package io.github.kentprodan.mediatheq.feature.tv.video

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import io.github.kentprodan.mediatheq.core.designsystem.tv.MediatheqTvTheme
import io.github.kentprodan.mediatheq.core.model.MediaId
import io.github.kentprodan.mediatheq.core.model.Person
import io.github.kentprodan.mediatheq.core.model.ServerId
import io.github.kentprodan.mediatheq.core.model.Video
import io.github.kentprodan.mediatheq.core.model.VideoKind
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, qualifiers = "w960dp-h540dp-land-television-xhdpi")
class TvMovieScreenTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private fun id(value: String) = MediaId(ServerId("s"), value)

    @Test
    fun `coming back up to the buttons scrolls the page to its top (#514)`() {
        val movie =
            Video(id("m1"), VideoKind.Movie, "Blade Runner", overview = "A blade runner must pursue replicants.")
        val state =
            TvMovieUiState.Content(
                movie,
                format = null,
                resumeAt = null,
                people = (1..8).map { Person(id("p$it"), "Person $it", "Role $it") },
                similar = (1..8).map { Video(id("s$it"), VideoKind.Movie, "Similar $it") },
            )
        composeRule.setContent { MediatheqTvTheme { TvMovieScreen(state, {}, { _, _ -> }) } }
        composeRule.waitForIdle()

        val press = { key: Key -> composeRule.onRoot().performKeyInput { pressKey(key) } }
        press(Key.DirectionDown)
        press(Key.DirectionDown)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Blade Runner").assertIsNotDisplayed()

        press(Key.DirectionUp)
        press(Key.DirectionUp)
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Blade Runner").assertIsDisplayed()
    }
}
