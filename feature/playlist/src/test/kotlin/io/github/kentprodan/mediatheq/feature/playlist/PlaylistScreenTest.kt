package io.github.kentprodan.mediatheq.feature.playlist

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.google.common.truth.Truth.assertThat
import io.github.kentprodan.mediatheq.core.common.MqError
import io.github.kentprodan.mediatheq.core.data.PlaylistButton
import io.github.kentprodan.mediatheq.core.data.PlaylistItem
import io.github.kentprodan.mediatheq.core.data.PlaylistPagePreferences
import io.github.kentprodan.mediatheq.core.designsystem.component.LocalBottomBarsPadding
import io.github.kentprodan.mediatheq.core.designsystem.theme.MediatheqTheme
import io.github.kentprodan.mediatheq.core.model.MediaId
import io.github.kentprodan.mediatheq.core.model.Playlist
import io.github.kentprodan.mediatheq.core.model.ResumePoint
import io.github.kentprodan.mediatheq.core.model.ServerId
import io.github.kentprodan.mediatheq.core.model.Track
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

// Plain Application: the stateless screen needs no Hilt graph. Tall screen: every row is laid out.
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, qualifiers = "w411dp-h1600dp")
class PlaylistScreenTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val items =
        listOf(0, 2).map {
            PlaylistItem("e$it", it, Track(MediaId(ServerId("s"), "t$it"), "Track $it", emptyList(), 3.minutes))
        }
    private val content = PlaylistUiState.Content(Playlist(MediaId(ServerId("s"), "p1"), "Drum"), items)

    private fun show(
        state: PlaylistUiState,
        actions: MutableList<PlaylistAction>,
    ) = composeRule.setContent { MediatheqTheme { PlaylistScreen(state, { actions += it }, onBack = {}) } }

    @Test
    fun `a failed edit says so above the mini player and the navigation bar`() {
        // #416: the screen draws under the bottom bars, which hid its snackbar.
        val bars = 200.dp
        composeRule.setContent {
            MediatheqTheme {
                CompositionLocalProvider(LocalBottomBarsPadding provides bars) {
                    PlaylistScreen(content.copy(error = MqError.Network), {}, onBack = {})
                }
            }
        }

        val message = composeRule.onNodeWithText("The change could not be saved and was undone.").getBoundsInRoot()
        val root = composeRule.onRoot().getBoundsInRoot()
        assertThat(message.bottom.value).isAtMost((root.bottom - bars).value)
    }

    @Test
    fun `a long press starts selecting`() {
        val actions = mutableListOf<PlaylistAction>()
        show(content, actions)

        composeRule.onNodeWithText("Track 2").performTouchInput { longClick() }

        assertThat(actions).containsExactly(PlaylistAction.ToggleSelection(2))
    }

    @Test
    fun `while selecting, taps toggle items and the toolbar removes or clears`() {
        val actions = mutableListOf<PlaylistAction>()
        show(content.copy(selected = setOf("e0")), actions)

        composeRule.onNodeWithText("1 selected").assertExists()
        composeRule.onNodeWithText("Track 2").performClick()
        composeRule.onNodeWithContentDescription("Remove from playlist").performClick()
        composeRule.onNodeWithContentDescription("Clear selection").performClick()

        assertThat(actions)
            .containsExactly(
                PlaylistAction.ToggleSelection(2),
                PlaylistAction.RemoveSelected,
                PlaylistAction.ClearSelection,
            ).inOrder()
    }

    @Test
    fun `rows offer move up and move down to TalkBack`() {
        val actions = mutableListOf<PlaylistAction>()
        show(content, actions)

        val row = composeRule.onNode(hasCustomAction("Move down")).fetchSemanticsNode()
        val moveDown = row.config[SemanticsActions.CustomActions].single { it.label == "Move down" }
        composeRule.runOnUiThread { moveDown.action() }

        assertThat(actions).containsExactly(PlaylistAction.Move(0, 2))
    }

    @Test
    fun `a tap plays the item outside selection`() {
        val actions = mutableListOf<PlaylistAction>()
        show(content, actions)

        composeRule.onNodeWithText("Track 0").performClick()

        assertThat(actions).containsExactly(PlaylistAction.PlayItem(0))
    }

    @Test
    fun `a selected row is marked selected`() {
        show(content.copy(selected = setOf("e2")), mutableListOf())

        composeRule.onNode(hasText("Track 2") and isSelected()).assertExists()
        composeRule.onNode(hasText("Track 0") and isSelected()).assertDoesNotExist()
    }

    private fun hasCustomAction(label: String) =
        SemanticsMatcher("has custom action $label") { node ->
            node.config.getOrElse(SemanticsActions.CustomActions) { emptyList() }.any { it.label == label }
        }

    @Test
    fun `More offers Edit, rename and delete, and Edit starts selecting`() {
        val actions = mutableListOf<PlaylistAction>()
        show(content, actions)

        composeRule.onNodeWithContentDescription("More options for Drum").performClick()
        composeRule.onNodeWithText("Rename").assertExists()
        composeRule.onNodeWithText("Delete playlist").assertExists()
        composeRule.onNodeWithText("Edit").performClick()

        assertThat(actions).containsExactly(PlaylistAction.StartEditing)
    }

    @Test
    fun `a read-only playlist offers no edits`() {
        val actions = mutableListOf<PlaylistAction>()
        val readOnly = content.copy(playlist = content.playlist.copy(readOnly = true))
        show(readOnly, actions)

        composeRule.onNodeWithContentDescription("More options for Drum").performClick()
        listOf("Rename", "Delete playlist", "Edit").forEach { composeRule.onNodeWithText(it).assertDoesNotExist() }
        assertThat(readOnly.canEdit).isFalse()
    }

    @Test
    fun `Resume shows once the playlist was played from here, and a hidden button moves to More`() {
        val actions = mutableListOf<PlaylistAction>()
        val resumed = content.copy(resume = ResumePoint(items[0].track.id, 30.seconds))
        show(resumed.copy(page = PlaylistPagePreferences(hiddenButtons = setOf(PlaylistButton.Shuffle))), actions)

        composeRule.onNodeWithText("Resume").performClick()
        composeRule.onNodeWithText("Shuffle").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("More options for Drum").performClick()
        composeRule.onNodeWithText("Shuffle").performClick()

        assertThat(actions).containsExactly(PlaylistAction.Resume, PlaylistAction.Shuffle).inOrder()
    }

    @Test
    fun `Edit with nothing selected keeps the toolbar commands off but Select all on`() {
        val actions = mutableListOf<PlaylistAction>()
        show(content.copy(editing = true), actions)

        composeRule.onNodeWithText("0 selected").assertExists()
        composeRule.onNodeWithContentDescription("More actions").performClick()
        composeRule.onNodeWithText("Add to playlist").assertIsNotEnabled()
        composeRule.onNodeWithText("Select all").performClick()

        assertThat(actions).containsExactly(PlaylistAction.SelectAll)
    }
}
