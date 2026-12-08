package io.github.kentprodan.mediatheq.core.playback

import io.github.kentprodan.mediatheq.core.common.ApplicationScope
import io.github.kentprodan.mediatheq.core.common.IoDispatcher
import io.github.kentprodan.mediatheq.core.data.DownloadRepository
import io.github.kentprodan.mediatheq.core.data.VideoPreferencesRepository
import io.github.kentprodan.mediatheq.core.data.VideoRepository
import io.github.kentprodan.mediatheq.core.data.WatchedRemoval
import io.github.kentprodan.mediatheq.core.data.watchedRemovals
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours

/**
 * Removes watched video downloads made by hand (#413) per Settings -> Video: a pass when the downloads, their videos'
 * user data (watched), what plays or the setting change, and every hour for the delays. Lives in `:core:playback` because it must spare what plays now.
 * shortcut: a play reported offline and not yet sent is not waited for; the server's watched flag decides once synced.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class WatchedDownloadCleaner
    @Inject
    constructor(
        private val downloads: DownloadRepository,
        private val videos: VideoRepository,
        private val preferences: VideoPreferencesRepository,
        private val playback: PlaybackConnection,
        private val clock: Clock,
        @param:ApplicationScope private val scope: CoroutineScope,
        @param:IoDispatcher private val io: CoroutineDispatcher,
    ) {
        fun start() {
            scope.launch(io) {
                val hourly =
                    flow {
                        while (true) {
                            emit(Unit)
                            delay(1.hours)
                        }
                    }
                // The videos live: "Right away" acted only at the next hourly pass after a video became watched.
                val withVideos =
                    downloads.videoDownloads.flatMapLatest { list ->
                        if (list.isEmpty()) {
                            flowOf(list to emptyMap())
                        } else {
                            combine(list.map { d -> videos.video(d.id) }) { found ->
                                list to found.filterNotNull().associateBy { it.id }
                            }
                        }
                    }
                val playing = playback.state.map { it.item?.id }.distinctUntilChanged()
                combine(withVideos, preferences.preferences, playing, hourly) { (list, known), prefs, now, _ ->
                    Triple(list, known, prefs) to now
                }.collect { (content, now) ->
                    val (list, known, prefs) = content
                    if (prefs.watchedRemoval == WatchedRemoval.Off || list.isEmpty()) return@collect
                    val plan =
                        watchedRemovals(
                            list,
                            known,
                            prefs.watchedRemoval,
                            prefs.watchedRemovalSince,
                            clock.now(),
                            now,
                        )
                    plan.forEach { (id, origins) -> origins.forEach { downloads.removeOrigin(listOf(id), it) } }
                }
            }
        }
    }
