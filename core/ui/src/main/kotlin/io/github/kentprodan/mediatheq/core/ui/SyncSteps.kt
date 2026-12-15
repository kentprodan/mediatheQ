package io.github.kentprodan.mediatheq.core.ui

import io.github.kentprodan.mediatheq.core.model.SyncStep

/** The step's name for people: Home's pull to refresh and the Sync manager. */
val SyncStep.label: Int
    get() =
        when (this) {
            SyncStep.AlbumArtists -> R.string.sync_step_album_artists

            SyncStep.Albums -> R.string.sync_step_albums

            SyncStep.Tracks -> R.string.sync_step_tracks

            SyncStep.Playlists -> R.string.sync_step_playlists

            SyncStep.PlaylistEntries -> R.string.sync_step_playlist_entries

            SyncStep.Movies -> R.string.sync_step_movies

            // Seasons are quick and part of a series: one step for the user.
            SyncStep.Series, SyncStep.Seasons -> R.string.sync_step_series

            SyncStep.Episodes -> R.string.sync_step_episodes

            SyncStep.Collections, SyncStep.CollectionItems -> R.string.sync_step_collections
        }
