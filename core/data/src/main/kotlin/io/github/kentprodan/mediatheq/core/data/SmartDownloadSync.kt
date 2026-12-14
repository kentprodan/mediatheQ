package io.github.kentprodan.mediatheq.core.data

import dagger.Lazy
import io.github.kentprodan.mediatheq.core.model.Track
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/**
 * Keeps a downloaded smart playlist's tracks downloaded (#699): tracks that start matching are downloaded (by the
 * download settings, Wi-Fi only included), those that stop are released; a track an album or another playlist holds
 * stays, as with any origin.
 */
class SmartDownloadSync
    @Inject
    constructor(
        // Lazy: the download repository's graph reaches the library sync, which refreshes smart playlists.
        private val downloads: Lazy<DownloadRepository>,
    ) {
        /** Makes the downloads of playlist [id] follow [tracks], its current list. */
        suspend fun keep(
            id: Long,
            tracks: List<Track>,
        ) {
            val repository = downloads.get()
            val held =
                repository.downloads
                    .first()
                    .filter { download -> download.origins.any { it.isFor(id) } }
                    .map { it.track.id }
                    .toSet()
            val wanted = tracks.mapTo(HashSet()) { it.id }
            (held - wanted).groupBy { it.serverId }.forEach { (server, ids) ->
                repository.removeOrigin(ids, DownloadOrigin.SmartPlaylist(id, server))
            }
            tracks.filter { it.id !in held }.groupBy { it.id.serverId }.forEach { (server, new) ->
                repository.download(new, DownloadOrigin.SmartPlaylist(id, server))
            }
        }

        /** Playlist [id] is no longer downloaded: its tracks go unless another origin keeps them. */
        suspend fun release(id: Long) {
            val repository = downloads.get()
            repository.downloads
                .first()
                .flatMap { it.origins }
                .filter { it.isFor(id) }
                .toSet()
                .forEach(repository::removeCollection)
        }

        private fun DownloadOrigin.isFor(id: Long) = this is DownloadOrigin.SmartPlaylist && this.id == id
    }
