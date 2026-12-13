package io.github.kentprodan.mediatheq.feature.playlist

import com.google.common.truth.Truth.assertThat
import io.github.kentprodan.mediatheq.core.data.SmartPreset
import io.github.kentprodan.mediatheq.core.data.SmartPresetOffer
import io.github.kentprodan.mediatheq.core.datastore.LibraryPreferencesStore
import io.github.kentprodan.mediatheq.core.testing.FakeSmartPlaylistRepository
import io.github.kentprodan.mediatheq.core.testing.InMemoryPreferencesDataStore
import io.github.kentprodan.mediatheq.core.testing.MainDispatcherRule
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test

class SmartPresetsViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repository = FakeSmartPlaylistRepository()
    private val offer = SmartPresetOffer(LibraryPreferencesStore(InMemoryPreferencesDataStore()))

    @Test
    fun `all start checked, a present one stays checked and is not added twice, an unchecked one is left out`() =
        runTest(mainDispatcherRule.testDispatcher) {
            repository.save(SmartPreset.Favorites.playlist("Loved"))
            val viewModel = SmartPresetsViewModel(repository, offer)
            backgroundScope.launch { viewModel.uiState.collect() }
            runCurrent()

            assertThat(
                viewModel.uiState.value.rows
                    .all { it.checked },
            ).isTrue()
            viewModel.onAction(SmartPresetsAction.Toggle(SmartPreset.Unrated))
            viewModel.onAction(SmartPresetsAction.Toggle(SmartPreset.Favorites))
            viewModel.onAction(SmartPresetsAction.Add(SmartPreset.entries.associateWith { it.name }))
            runCurrent()

            val names = repository.stored.value.map { it.name }
            assertThat(names).containsExactly(
                "Loved",
                "MostPlayed",
                "RecentlyAdded",
                "LongForgotten",
                "NeverPlayed",
                "RarelyPlayed",
            )
            assertThat(viewModel.uiState.value.done).isTrue()
            assertThat(offer.pending.first()).isFalse()
        }

    @Test
    fun `skip adds nothing and is not offered again`() =
        runTest(mainDispatcherRule.testDispatcher) {
            val viewModel = SmartPresetsViewModel(repository, offer)
            viewModel.onAction(SmartPresetsAction.Skip)
            runCurrent()

            assertThat(repository.stored.value).isEmpty()
            assertThat(offer.pending.first()).isFalse()
        }
}
