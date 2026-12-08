package io.github.kentprodan.mediatheq.core.testing

import io.github.kentprodan.mediatheq.core.data.CleanupPreview
import io.github.kentprodan.mediatheq.core.data.DownloadOrigin
import io.github.kentprodan.mediatheq.core.data.DownloadRepository
import io.github.kentprodan.mediatheq.core.data.TrackDownload
import io.github.kentprodan.mediatheq.core.data.VideoDownload
import io.github.kentprodan.mediatheq.core.data.VideoToDownload
import io.github.kentprodan.mediatheq.core.model.DownloadState
import io.github.kentprodan.mediatheq.core.model.MediaId
import io.github.kentprodan.mediatheq.core.model.ServerId
import io.github.kentprodan.mediatheq.core.model.Track
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/** [DownloadRepository] in memory: [download] queues, tests move states with [setState]. */
class FakeDownloadRepository(
    initial: List<TrackDownload> = emptyList(),
) : DownloadRepository {
    override val downloads = MutableStateFlow(initial)
    override val freeBytes = MutableStateFlow(0L)
    override val paused = MutableStateFlow(false)

    /** What [cleanupPreview] answers; [cleanup] counts its calls and drops the failed downloads. */
    var preview = CleanupPreview(0, 0)
    var cleanups = 0
        private set

    override fun pauseAll() {
        paused.value = true
    }

    override fun resumeAll() {
        paused.value = false
    }

    override suspend fun cleanupPreview() = preview

    override suspend fun cleanup() {
        cleanups++
        downloads.update { current -> current.filterNot { it.state == DownloadState.Failed } }
    }

    override val videoDownloads = MutableStateFlow<List<VideoDownload>>(emptyList())

    /** Every [downloadVideos] call (#279): the videos with their subtitle indexes, and the origin. */
    val videoRequests = mutableListOf<Pair<List<VideoToDownload>, DownloadOrigin?>>()

    override fun downloadVideos(
        videos: List<VideoToDownload>,
        origin: DownloadOrigin?,
    ) {
        videoRequests += videos to origin
        videoDownloads.update { current ->
            val added = origin?.let(::setOf).orEmpty()
            current.map { if (videos.any { v -> v.id == it.id }) it.copy(origins = it.origins + added) else it } +
                videos
                    .filter { v ->
                        current.none { it.id == v.id }
                    }.map { VideoDownload(it.id, it.title, DownloadState.Queued, origins = added) }
        }
    }

    override val completedIds =
        combine(downloads, videoDownloads) { tracks, videos ->
            tracks.filter { it.state == DownloadState.Completed }.mapTo(HashSet()) { it.track.id } +
                videos.filter { it.state == DownloadState.Completed }.map { it.id }
        }.distinctUntilChanged()

    override fun download(
        tracks: List<Track>,
        origin: DownloadOrigin?,
    ) {
        downloads.update { current ->
            val added = origin?.let(::setOf).orEmpty()
            current.map { if (it.track in tracks) it.copy(origins = it.origins + added) else it } +
                tracks
                    .filter { track ->
                        current.none { it.track.id == track.id }
                    }.map { TrackDownload(it, DownloadState.Queued, origins = added) }
        }
    }

    override fun removeCollection(origin: DownloadOrigin) {
        if (origin == DownloadOrigin.Single) return
        downloads.update { current ->
            current
                .filterNot { it.origins == setOf(origin) }
                .map { it.copy(origins = it.origins - origin) }
        }
        videoDownloads.update { current ->
            current
                .filterNot { it.origins == setOf(origin) }
                .map { it.copy(origins = it.origins - origin) }
        }
    }

    override fun remove(ids: List<MediaId>) {
        downloads.update { current -> current.filterNot { it.track.id in ids } }
        videoDownloads.update { current -> current.filterNot { it.id in ids } }
    }

    val removedServers = mutableListOf<ServerId>()

    override suspend fun removeServer(serverId: ServerId) {
        removedServers += serverId
        downloads.update { current -> current.filterNot { it.track.id.serverId == serverId } }
    }

    override fun isDownloaded(id: MediaId) =
        downloads.value.any {
            it.track.id == id &&
                it.state == DownloadState.Completed
        }

    fun setState(
        id: MediaId,
        state: DownloadState,
    ) {
        downloads.update { current -> current.map { if (it.track.id == id) it.copy(state = state) else it } }
    }

    override fun removeOrigin(
        ids: List<MediaId>,
        origin: DownloadOrigin,
    ) {
        downloads.update { current ->
            current.mapNotNull {
                when {
                    it.track.id !in ids -> it
                    (it.origins - origin).isEmpty() -> null
                    else -> it.copy(origins = it.origins - origin)
                }
            }
        }
        videoDownloads.update { current ->
            current.mapNotNull {
                when {
                    it.id !in ids -> it
                    (it.origins - origin).isEmpty() -> null
                    else -> it.copy(origins = it.origins - origin)
                }
            }
        }
    }
}
