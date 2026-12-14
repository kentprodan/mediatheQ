package io.github.kentprodan.mediatheq.feature.playlist

import com.google.common.truth.Truth.assertThat
import io.github.kentprodan.mediatheq.core.model.Genre
import io.github.kentprodan.mediatheq.core.model.MediaId
import io.github.kentprodan.mediatheq.core.model.ServerId
import io.github.kentprodan.mediatheq.core.model.SmartField
import io.github.kentprodan.mediatheq.core.model.SmartLimit
import io.github.kentprodan.mediatheq.core.model.SmartLimitUnit
import io.github.kentprodan.mediatheq.core.model.SmartOp
import io.github.kentprodan.mediatheq.core.model.SmartPlaylist
import io.github.kentprodan.mediatheq.core.model.SmartRule
import io.github.kentprodan.mediatheq.core.model.Track
import io.github.kentprodan.mediatheq.core.playback.RadioStarter
import io.github.kentprodan.mediatheq.core.playback.TrackCommands
import io.github.kentprodan.mediatheq.core.testing.FakeDownloadRepository
import io.github.kentprodan.mediatheq.core.testing.FakeLibraryPreferencesRepository
import io.github.kentprodan.mediatheq.core.testing.FakeLibraryRepository
import io.github.kentprodan.mediatheq.core.testing.FakePlaybackConnection
import io.github.kentprodan.mediatheq.core.testing.FakePlaybackConnection.PlayCall
import io.github.kentprodan.mediatheq.core.testing.FakeSimilarRepository
import io.github.kentprodan.mediatheq.core.testing.FakeSmartPlaylistRepository
import io.github.kentprodan.mediatheq.core.testing.FakeUserDataRepository
import io.github.kentprodan.mediatheq.core.testing.MainDispatcherRule
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import kotlin.time.Duration.Companion.minutes

class SmartPlaylistViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repository = FakeSmartPlaylistRepository()
    private val playback = FakePlaybackConnection()
    private val downloads = FakeDownloadRepository()
    private val commands by lazy {
        TrackCommands(
            playback,
            FakeUserDataRepository(),
            downloads,
            FakeLibraryPreferencesRepository(),
            RadioStarter(FakeSimilarRepository(), playback, CoroutineScope(Dispatchers.Unconfined)),
        )
    }
    private val library = FakeLibraryRepository()

    private fun track(id: String) = Track(MediaId(ServerId("s"), id), id, emptyList(), 3.minutes)

    private val tracks = listOf(track("t1"), track("t2"))
    private val rock = SmartPlaylist(1, "Rock", rules = listOf(SmartRule(SmartField.Genre, SmartOp.Is, listOf("Rock"))))

    @Test
    fun `the page plays a copy of the matched tracks and updates on demand with a new order`() =
        runTest(mainDispatcherRule.testDispatcher) {
            repository.stored.value = listOf(rock)
            repository.tracks.value = mapOf(1L to tracks)
            val viewModel = SmartPlaylistViewModel(1, repository, playback, commands, downloads)
            backgroundScope.launch { viewModel.uiState.collect() }

            val content = viewModel.uiState.value as SmartPlaylistUiState.Content
            assertThat(content.duration).isEqualTo(6.minutes)
            viewModel.onAction(SmartPlaylistAction.PlayTrack(1))
            viewModel.onAction(SmartPlaylistAction.Refresh)

            assertThat(playback.plays).containsExactly(PlayCall(tracks, 1, false))
            assertThat(repository.refreshes).containsExactly(1L to true)
        }

    @Test
    fun `deleting closes the page`() =
        runTest(mainDispatcherRule.testDispatcher) {
            repository.stored.value = listOf(rock)
            val viewModel = SmartPlaylistViewModel(1, repository, playback, commands, downloads)
            backgroundScope.launch { viewModel.uiState.collect() }

            viewModel.onAction(SmartPlaylistAction.Delete(alsoServerCopy = true))

            assertThat(viewModel.uiState.value).isEqualTo(SmartPlaylistUiState.Gone)
            assertThat(repository.stored.value).isEmpty()
            assertThat(repository.serverCalls).containsExactly("delete:1:true")
        }

    @Test
    fun `the editor needs a name and a rule, resets a rule on a new field, counts after a pause, and saves`() =
        runTest(mainDispatcherRule.testDispatcher) {
            library.genres.value = listOf(Genre(MediaId(ServerId("s"), "g"), "Rock"))
            repository.count = { it.rules.size * 10 }
            val viewModel = SmartPlaylistEditorViewModel(0, repository, library)
            backgroundScope.launch { viewModel.uiState.collect() }

            viewModel.onAction(SmartEditorAction.SetName("Loud"))
            assertThat(viewModel.uiState.value.canSave).isFalse()
            viewModel.onAction(SmartEditorAction.AddRule)
            viewModel.onAction(SmartEditorAction.SetValues(0, listOf("Rock")))
            viewModel.onAction(SmartEditorAction.SetField(0, SmartField.TrackStars))
            viewModel.onAction(SmartEditorAction.SetValues(0, listOf("4")))
            viewModel.onAction(SmartEditorAction.SetLimit(SmartLimit(SmartLimitUnit.Tracks, 25)))
            runCurrent()
            assertThat(viewModel.uiState.value.count).isNull()
            advanceTimeBy(400)

            val state = viewModel.uiState.value
            assertThat(state.genres).containsExactly("Rock")
            assertThat(state.count).isEqualTo(10)
            assertThat(
                state.draft.rules,
            ).containsExactly(SmartRule(SmartField.TrackStars, SmartOp.AtLeast, listOf("4")))
            viewModel.onAction(SmartEditorAction.Save)
            runCurrent()

            assertThat(viewModel.uiState.value.saved).isTrue()
            assertThat(
                repository.stored.value
                    .single()
                    .copy(id = 0),
            ).isEqualTo(state.draft)
        }

    @Test
    fun `the editor loads a stored playlist`() =
        runTest(mainDispatcherRule.testDispatcher) {
            repository.stored.value = listOf(rock)
            val viewModel = SmartPlaylistEditorViewModel(1, repository, library)
            backgroundScope.launch { viewModel.uiState.collect() }
            runCurrent()

            assertThat(viewModel.uiState.value.draft).isEqualTo(rock)
        }
}
