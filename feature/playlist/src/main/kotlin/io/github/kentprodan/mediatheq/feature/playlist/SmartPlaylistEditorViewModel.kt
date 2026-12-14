package io.github.kentprodan.mediatheq.feature.playlist

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.kentprodan.mediatheq.core.data.LibraryRepository
import io.github.kentprodan.mediatheq.core.data.SmartPlaylistRepository
import io.github.kentprodan.mediatheq.core.model.SmartField
import io.github.kentprodan.mediatheq.core.model.SmartLimit
import io.github.kentprodan.mediatheq.core.model.SmartMatch
import io.github.kentprodan.mediatheq.core.model.SmartOp
import io.github.kentprodan.mediatheq.core.model.SmartPlaylist
import io.github.kentprodan.mediatheq.core.model.SmartRule
import io.github.kentprodan.mediatheq.core.model.SmartSort
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SmartEditorUiState(
    val draft: SmartPlaylist,
    /** How many tracks the rules match now; `null` while counting the first time. */
    val count: Int? = null,
    /** Value pickers from the library. */
    val genres: List<String> = emptyList(),
    val labels: List<String> = emptyList(),
    /** Stored: the screen closes. */
    val saved: Boolean = false,
) {
    val canSave: Boolean get() = draft.name.isNotBlank() && draft.rules.isNotEmpty()
}

sealed interface SmartEditorAction {
    data class SetName(
        val name: String,
    ) : SmartEditorAction

    data class SetMatch(
        val match: SmartMatch,
    ) : SmartEditorAction

    data object AddRule : SmartEditorAction

    data class RemoveRule(
        val index: Int,
    ) : SmartEditorAction

    /** A new field starts with its kind's first operator and no values. */
    data class SetField(
        val index: Int,
        val field: SmartField,
    ) : SmartEditorAction

    data class SetOp(
        val index: Int,
        val op: SmartOp,
    ) : SmartEditorAction

    data class SetValues(
        val index: Int,
        val values: List<String>,
    ) : SmartEditorAction

    data class SetSort(
        val sort: SmartSort,
    ) : SmartEditorAction

    data class SetDescending(
        val descending: Boolean,
    ) : SmartEditorAction

    data class SetLimit(
        val limit: SmartLimit?,
    ) : SmartEditorAction

    data object Save : SmartEditorAction
}

/** The smart playlist editor (#696): the draft lives here until Save; the count follows the rules, debounced. */
@OptIn(FlowPreview::class, kotlinx.coroutines.ExperimentalCoroutinesApi::class)
@HiltViewModel(assistedFactory = SmartPlaylistEditorViewModel.Factory::class)
class SmartPlaylistEditorViewModel
    @AssistedInject
    constructor(
        @Assisted private val id: Long,
        private val repository: SmartPlaylistRepository,
        library: LibraryRepository,
    ) : ViewModel() {
        private val draft = MutableStateFlow(SmartPlaylist(id = id, name = ""))
        private val saved = MutableStateFlow(false)

        private val count =
            draft
                .map { it.copy(name = "") }
                .distinctUntilChanged()
                .debounce(COUNT_DEBOUNCE_MS)
                .mapLatest<SmartPlaylist, Int?> { repository.count(it) }
                .onStart { emit(null) }

        private val pickers =
            combine(library.genres(), library.recordLabels()) { genres, labels ->
                genres.map { it.name }.distinct().sorted() to labels.map { it.name }.distinct().sorted()
            }.onStart { emit(emptyList<String>() to emptyList()) }

        val uiState: StateFlow<SmartEditorUiState> =
            combine(draft, count, pickers, saved) { draft, count, (genres, labels), saved ->
                SmartEditorUiState(draft, count, genres, labels, saved)
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SmartEditorUiState(draft.value))

        init {
            if (id != 0L) viewModelScope.launch { repository.playlist(id).first()?.let { draft.value = it } }
        }

        fun onAction(action: SmartEditorAction) {
            when (action) {
                is SmartEditorAction.SetName -> {
                    draft.update { it.copy(name = action.name) }
                }

                is SmartEditorAction.SetMatch -> {
                    draft.update { it.copy(match = action.match) }
                }

                SmartEditorAction.AddRule -> {
                    draft.update { it.copy(rules = it.rules + NEW_RULE) }
                }

                is SmartEditorAction.RemoveRule -> {
                    draft.update {
                        it.copy(
                            rules =
                                it.rules.filterIndexed { i, _ ->
                                    i !=
                                        action.index
                                },
                        )
                    }
                }

                is SmartEditorAction.SetField -> {
                    rule(action.index) {
                        SmartRule(
                            action.field,
                            action.field.kind.ops
                                .first(),
                        )
                    }
                }

                is SmartEditorAction.SetOp -> {
                    rule(action.index) { it.copy(op = action.op) }
                }

                is SmartEditorAction.SetValues -> {
                    rule(action.index) { it.copy(values = action.values) }
                }

                is SmartEditorAction.SetSort -> {
                    draft.update { it.copy(sort = action.sort) }
                }

                is SmartEditorAction.SetDescending -> {
                    draft.update { it.copy(descending = action.descending) }
                }

                is SmartEditorAction.SetLimit -> {
                    draft.update { it.copy(limit = action.limit) }
                }

                SmartEditorAction.Save -> {
                    val playlist = draft.value.let { it.copy(name = it.name.trim()) }
                    if (!SmartEditorUiState(playlist).canSave || saved.value) return
                    viewModelScope.launch {
                        repository.save(playlist)
                        saved.value = true
                    }
                }
            }
        }

        private fun rule(
            index: Int,
            change: (SmartRule) -> SmartRule,
        ) = draft.update { playlist ->
            playlist.copy(rules = playlist.rules.mapIndexed { i, rule -> if (i == index) change(rule) else rule })
        }

        @AssistedFactory
        interface Factory {
            fun create(id: Long): SmartPlaylistEditorViewModel
        }

        private companion object {
            const val COUNT_DEBOUNCE_MS = 300L
            val NEW_RULE = SmartRule(SmartField.Genre, SmartOp.Is)
        }
    }
