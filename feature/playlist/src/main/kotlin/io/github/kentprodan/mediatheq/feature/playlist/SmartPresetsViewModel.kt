package io.github.kentprodan.mediatheq.feature.playlist

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.kentprodan.mediatheq.core.data.SmartPlaylistRepository
import io.github.kentprodan.mediatheq.core.data.SmartPreset
import io.github.kentprodan.mediatheq.core.data.SmartPresetOffer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SmartPresetsUiState(
    val rows: List<Row> = emptyList(),
    /** Added or skipped: the screen closes. */
    val done: Boolean = false,
) {
    /** [present]: added already (checked and disabled, never added twice). */
    data class Row(
        val preset: SmartPreset,
        val present: Boolean,
        val checked: Boolean,
    )

    val canAdd: Boolean get() = rows.any { it.checked && !it.present }
}

sealed interface SmartPresetsAction {
    data class Toggle(
        val preset: SmartPreset,
    ) : SmartPresetsAction

    /** Adds the checked presets under [names] (the phone's language). */
    data class Add(
        val names: Map<SmartPreset, String>,
    ) : SmartPresetsAction

    data object Skip : SmartPresetsAction
}

/** The presets checklist (#697), in onboarding once and in Settings: all checked to start with. */
@HiltViewModel
class SmartPresetsViewModel
    @Inject
    constructor(
        private val repository: SmartPlaylistRepository,
        private val offer: SmartPresetOffer,
    ) : ViewModel() {
        private val unchecked = MutableStateFlow(emptySet<SmartPreset>())
        private val done = MutableStateFlow(false)

        val uiState: StateFlow<SmartPresetsUiState> =
            combine(repository.playlists(), unchecked, done) { stored, unchecked, done ->
                SmartPresetsUiState(
                    SmartPreset.entries.map { preset ->
                        val present = stored.any { preset.isIn(it) }
                        SmartPresetsUiState.Row(preset, present, present || preset !in unchecked)
                    },
                    done,
                )
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SmartPresetsUiState())

        fun onAction(action: SmartPresetsAction) {
            when (action) {
                is SmartPresetsAction.Toggle -> {
                    unchecked.update { if (action.preset in it) it - action.preset else it + action.preset }
                }

                is SmartPresetsAction.Add -> {
                    viewModelScope.launch {
                        val stored = repository.playlists().first()
                        SmartPreset.entries
                            .filter { it !in unchecked.value && stored.none(it::isIn) }
                            .forEach { preset -> repository.save(preset.playlist(action.names[preset] ?: preset.name)) }
                        finish()
                    }
                }

                SmartPresetsAction.Skip -> {
                    viewModelScope.launch { finish() }
                }
            }
        }

        private suspend fun finish() {
            offer.done()
            done.value = true
        }
    }
