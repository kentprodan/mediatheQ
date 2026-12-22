package io.github.kentprodan.mediatheq.core.ui.tv

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.kentprodan.mediatheq.core.model.SyncStep

/**
 * What a running sync fetches: "Tracks: 2000 of 5000", or "Tracks: 2000" when the server does not say its total
 * (Navidrome, subsonic R8). TV Home and TV Settings.
 */
@Composable
fun syncProgressText(
    step: SyncStep,
    fetched: Int,
    total: Int,
    totalKnown: Boolean,
): String {
    val name = stringResource(step.label)
    return if (totalKnown && total > 0) {
        stringResource(R.string.core_ui_tv_sync_progress, name, fetched, total)
    } else {
        stringResource(R.string.core_ui_tv_sync_progress_count, name, fetched)
    }
}

private val SyncStep.label: Int
    get() =
        when (this) {
            SyncStep.AlbumArtists -> R.string.core_ui_tv_sync_step_artists
            SyncStep.Albums -> R.string.core_ui_tv_sync_step_albums
            SyncStep.Tracks -> R.string.core_ui_tv_sync_step_tracks
            SyncStep.Playlists, SyncStep.PlaylistEntries -> R.string.core_ui_tv_sync_step_playlists
            SyncStep.Movies -> R.string.core_ui_tv_sync_step_movies
            SyncStep.Series, SyncStep.Seasons -> R.string.core_ui_tv_sync_step_series
            SyncStep.Episodes -> R.string.core_ui_tv_sync_step_episodes
            SyncStep.Collections, SyncStep.CollectionItems -> R.string.core_ui_tv_sync_step_collections
        }
