package io.github.kentprodan.mediatheq.feature.playlist

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.kentprodan.mediatheq.core.data.DownloadOrigin
import io.github.kentprodan.mediatheq.core.data.DownloadRepository
import io.github.kentprodan.mediatheq.core.data.SmartPlaylistRepository
import io.github.kentprodan.mediatheq.core.model.SmartPlaylist
import io.github.kentprodan.mediatheq.core.model.Track
import io.github.kentprodan.mediatheq.core.playback.PlaybackConnection
import io.github.kentprodan.mediatheq.core.playback.TrackCommands
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.time.Duration

sealed interface SmartPlaylistUiState {
    data object Loading : SmartPlaylistUiState

    /** Deleted here or elsewhere: the screen closes. */
    data object Gone : SmartPlaylistUiState

    data class Content(
        val playlist: SmartPlaylist,
        val tracks: List<Track>,
        val currentTrackId: String? = null,
    ) : SmartPlaylistUiState {
        val duration: Duration get() = tracks.fold(Duration.ZERO) { total, track -> total + track.duration }
    }
}

sealed interface SmartPlaylistAction {
    data object Play : SmartPlaylistAction

    data object Shuffle : SmartPlaylistAction

    data class PlayTrack(
        val index: Int,
    ) : SmartPlaylistAction

    data class RateTrack(
        val track: Track,
        val halfStars: Int?,
    ) : SmartPlaylistAction

    /** Matches again now and draws a new random order. */
    data object Refresh : SmartPlaylistAction

    data object Download : SmartPlaylistAction

    data class Rename(
        val name: String,
    ) : SmartPlaylistAction

    /** [alsoServerCopy]: the server copy goes too (#698). */
    data class Delete(
        val alsoServerCopy: Boolean = false,
    ) : SmartPlaylistAction

    /** "Show on the server too" (#698). */
    data class SetServerCopy(
        val on: Boolean,
    ) : SmartPlaylistAction

    /** The answer to "the server copy was deleted". */
    data class AnswerServerCopyLost(
        val recreate: Boolean,
    ) : SmartPlaylistAction
}

/** A smart playlist's page (#696): the tracks the rules matched last; no manual edits, the rules decide. */
@HiltViewModel(assistedFactory = SmartPlaylistViewModel.Factory::class)
class SmartPlaylistViewModel
    @AssistedInject
    constructor(
        @Assisted private val id: Long,
        private val repository: SmartPlaylistRepository,
        private val playback: PlaybackConnection,
        private val commands: TrackCommands,
        private val downloads: DownloadRepository,
    ) : ViewModel() {
        private val deleted = MutableStateFlow(false)

        val uiState: StateFlow<SmartPlaylistUiState> =
            combine(
                repository.playlist(id),
                repository.tracks(id),
                playback.state.map { it.item?.id?.itemId }.distinctUntilChanged(),
                deleted,
            ) { playlist, tracks, current, gone ->
                if (playlist == null || gone) {
                    SmartPlaylistUiState.Gone
                } else {
                    SmartPlaylistUiState.Content(playlist, tracks, current)
                }
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SmartPlaylistUiState.Loading)

        fun onAction(action: SmartPlaylistAction) {
            val content = uiState.value as? SmartPlaylistUiState.Content ?: return
            // The queue takes a copy: it stays as it is while the list changes (a play moves a track out of "never played").
            val tracks = content.tracks
            when (action) {
                SmartPlaylistAction.Play -> {
                    if (tracks.isNotEmpty()) playback.play(tracks)
                }

                SmartPlaylistAction.Shuffle -> {
                    if (tracks.isNotEmpty()) playback.play(tracks, shuffle = true)
                }

                is SmartPlaylistAction.PlayTrack -> {
                    playback.play(tracks, action.index)
                }

                is SmartPlaylistAction.RateTrack -> {
                    viewModelScope.launch { commands.rate(action.track, action.halfStars) }
                }

                SmartPlaylistAction.Refresh -> {
                    viewModelScope.launch { repository.refresh(id, reshuffle = true) }
                }

                SmartPlaylistAction.Download -> {
                    downloads.download(tracks, DownloadOrigin.Single)
                }

                is SmartPlaylistAction.Rename -> {
                    val name = action.name.trim()
                    if (name.isNotEmpty()) viewModelScope.launch { repository.rename(id, name) }
                }

                is SmartPlaylistAction.Delete -> {
                    deleted.value = true
                    viewModelScope.launch { repository.delete(id, action.alsoServerCopy) }
                }

                is SmartPlaylistAction.SetServerCopy -> {
                    viewModelScope.launch { repository.setServerCopy(id, action.on) }
                }

                is SmartPlaylistAction.AnswerServerCopyLost -> {
                    viewModelScope.launch { repository.answerServerCopyLost(id, action.recreate) }
                }
            }
        }

        @AssistedFactory
        interface Factory {
            fun create(id: Long): SmartPlaylistViewModel
        }
    }
