package io.github.kentprodan.mediatheq.core.playback

import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import android.view.View
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.util.Util
import androidx.media3.session.MediaController
import androidx.media3.session.SessionError
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.kentprodan.mediatheq.core.common.AppLog
import io.github.kentprodan.mediatheq.core.common.ApplicationScope
import io.github.kentprodan.mediatheq.core.common.DefaultDispatcher
import io.github.kentprodan.mediatheq.core.data.ArtworkUrlResolver
import io.github.kentprodan.mediatheq.core.model.MediaId
import io.github.kentprodan.mediatheq.core.model.RepeatMode
import io.github.kentprodan.mediatheq.core.model.Track
import io.github.kentprodan.mediatheq.core.model.Video
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.util.concurrent.ExecutionException
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/**
 * [PlaybackConnection] over a [MediaController] to [MediatheqPlaybackService] (architecture skill, section 7). Commands
 * run on the application scope, so they finish even if the screen that sent them is gone; a newer queue replaces an
 * unfinished older one, so two quick taps never play the first tap's queue.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@UnstableApi
@Singleton
internal class MediaControllerPlaybackConnection
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
        private val artworkUrls: ArtworkUrlResolver,
        @ApplicationScope private val scope: CoroutineScope,
        private val log: AppLog,
        @DefaultDispatcher private val defaultDispatcher: CoroutineDispatcher,
        private val styledSubtitles: StyledSubtitles,
        private val secondarySubtitles: SecondarySubtitles,
        private val playbackDetails: PlaybackDetails,
        private val trackRequests: VideoTrackRequests,
    ) : PlaybackConnection {
        // Touched on the main thread only (Media3 session threading).
        private var controller: ListenableFuture<MediaController>? = null
        private var playJob: Job? = null

        // The connected controller, null while disconnected; the screens' flows follow it across reconnects.
        private val connected = MutableStateFlow<MediaController?>(null)

        // The service's audio output state (bit-perfect, DAC), from the session extras.
        private val output = MutableStateFlow(AudioOutputInfo())

        override val error = MutableStateFlow<PlaybackError?>(null)

        override val expandRequested = MutableStateFlow(false)

        override fun acknowledgeExpand() {
            expandRequested.value = false
        }

        override fun dismissError() {
            error.value = null
        }

        override val state: StateFlow<PlayerUiModel> =
            connected
                .flatMapLatest { c ->
                    c?.let { combine(c.changes(), output) { _, output -> c.toPlayerUiModel(output) } }
                        ?: flowOf(PlayerUiModel())
                }.onStart { command {} }
                .flowOn(Dispatchers.Main.immediate)
                .stateIn(scope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), PlayerUiModel())

        override val position: StateFlow<Duration> =
            connected
                .flatMapLatest { c -> c?.positions(POSITION_TICK) ?: flowOf(Duration.ZERO) }
                .flowOn(Dispatchers.Main.immediate)
                .stateIn(scope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), Duration.ZERO)

        override fun play(
            queue: List<Track>,
            startIndex: Int,
            shuffle: Boolean,
            startPosition: Duration,
            playlistId: MediaId?,
        ) {
            if (queue.isEmpty()) return
            expandRequested.value = true
            playJob?.cancel()
            playJob =
                command { controller ->
                    controller.playQueue(queue.toMediaItems(playlistId), startIndex, shuffle, startPosition)
                }
        }

        override fun playVideo(
            video: Video,
            startPosition: Duration,
        ) {
            expandRequested.value = false
            playJob?.cancel()
            playJob =
                command { controller ->
                    val artwork = video.artwork?.let { artworkUrls.url(it, NOTIFICATION_ART_WIDTH) }
                    // A repeated or shuffled music queue must not loop the video: it would never end and hand back.
                    controller.repeatMode = Player.REPEAT_MODE_OFF
                    controller.shuffleModeEnabled = false
                    controller.setMediaItem(
                        video.toMediaItem(artwork, startPosition),
                        startPosition.inWholeMilliseconds,
                    )
                    controller.prepare()
                    controller.play()
                }
        }

        override fun cancelNext() {
            command { if (it.hasNextMediaItem()) it.removeMediaItem(it.nextMediaItemIndex) }
        }

        override fun reloadVideo() {
            command { controller ->
                val item = controller.currentMediaItem?.takeIf { it.isVideo() } ?: return@command
                val index = controller.currentMediaItemIndex
                val position = controller.currentPosition.milliseconds
                val playing = controller.playWhenReady
                // In place: a new queue dropped the next episode and, for a moment, the player screen's video, which
                // closed the screen (#453, Quality in the player).
                controller.replaceMediaItem(index, item.withVideoStart(position))
                controller.seekTo(index, position.inWholeMilliseconds)
                controller.prepare()
                controller.playWhenReady = playing
            }
        }

        override fun styledSubtitleOverlay(context: Context): View = styledSubtitles.overlay(context)

        override val secondarySubtitleLanguage get() = secondarySubtitles.language

        override val secondarySubtitleCues get() = secondarySubtitles.cues

        override val engineDetails get() = playbackDetails.details

        override fun applyVideoTracks() = trackRequests.request()

        override fun chooseSecondarySubtitles(language: String?) = secondarySubtitles.choose(language)

        override val videoPlayer: StateFlow<Player?> =
            connected
                .onStart { command {} }
                .stateIn(scope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

        override val queue: StateFlow<List<QueueItem>> =
            connected
                .flatMapLatest { c ->
                    c?.changes(Player.EVENT_TIMELINE_CHANGED, Player.EVENT_SHUFFLE_MODE_ENABLED_CHANGED)?.map {
                        c.toQueueItems()
                    } ?: flowOf(emptyList())
                }.onStart { command {} }
                .flowOn(Dispatchers.Main.immediate)
                .stateIn(scope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

        override fun playNext(tracks: List<Track>) {
            if (tracks.isEmpty()) return
            // A play that never produced a track must not open the player for this one.
            expandRequested.value = false
            command { it.playNext(tracks.toMediaItems()) }
        }

        override fun addToQueue(tracks: List<Track>) {
            if (tracks.isEmpty()) return
            expandRequested.value = false
            command { it.addToQueue(tracks.toMediaItems()) }
        }

        override fun moveQueueItem(
            entryId: String,
            to: Int,
        ) {
            command { it.moveEntry(entryId, to) }
        }

        override fun removeQueueItem(entryId: String) {
            command { it.removeEntry(entryId) }
        }

        override fun skipToQueueItem(entryId: String) {
            command { it.skipToEntry(entryId) }
        }

        // Off the main thread: a library mix is thousands of items, built there it froze the TV's screen (#345).
        private suspend fun List<Track>.toMediaItems(playlistId: MediaId? = null): List<MediaItem> =
            withContext(defaultDispatcher) {
                map { track ->
                    val artwork = track.artwork?.let { artworkUrls.url(it, NOTIFICATION_ART_WIDTH) }
                    track.toMediaItem(artwork, playlistId = playlistId)
                }
            }

        override fun pause() {
            command { it.pause() }
        }

        override fun togglePlayPause() {
            command { Util.handlePlayPauseButtonAction(it) }
        }

        override fun next() {
            command { it.seekToNext() }
        }

        override fun previous() {
            command { it.seekToPrevious() }
        }

        override fun seekTo(position: Duration) {
            command { it.seekTo(position.inWholeMilliseconds) }
        }

        override fun setShuffle(enabled: Boolean) {
            command { it.shuffleModeEnabled = enabled }
        }

        override fun setRepeatMode(mode: RepeatMode) {
            command { it.repeatMode = mode.toPlayerRepeatMode() }
        }

        /** Runs [block] with the connected controller on the main thread; a failed connection is retried next time. */
        private fun command(block: suspend (MediaController) -> Unit): Job =
            scope.launch(Dispatchers.Main.immediate) {
                val controller =
                    try {
                        connect().await()
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        // Rejected or the service died while connecting: try again on the next command.
                        log.warn(TAG, "Could not connect to the playback service", e)
                        controller = null
                        return@launch
                    }
                output.value = controller.sessionExtras.toAudioOutputInfo()
                connected.value = controller
                block(controller)
            }

        private fun connect(): ListenableFuture<MediaController> =
            controller ?: MediaController
                .Builder(context, SessionToken(context, ComponentName(context, MediatheqPlaybackService::class.java)))
                .setListener(
                    object : MediaController.Listener {
                        override fun onExtrasChanged(
                            controller: MediaController,
                            extras: Bundle,
                        ) {
                            output.value = extras.toAudioOutputInfo()
                        }

                        override fun onError(
                            controller: MediaController,
                            sessionError: SessionError,
                        ) {
                            sessionError.extras.toPlaybackError()?.let { error.value = it }
                        }

                        // The service went away (e.g. stopped after the task was removed): connect again next time.
                        override fun onDisconnected(controller: MediaController) {
                            this@MediaControllerPlaybackConnection.controller = null
                            connected.value = null
                        }
                    },
                ).buildAsync()
                .also { controller = it }

        private suspend fun ListenableFuture<MediaController>.await(): MediaController =
            suspendCancellableCoroutine { continuation ->
                addListener(
                    {
                        try {
                            continuation.resume(get())
                        } catch (e: ExecutionException) {
                            continuation.resumeWithException(e.cause ?: e)
                        }
                    },
                    ContextCompat.getMainExecutor(context),
                )
            }

        private companion object {
            const val TAG = "PlaybackConnection"

            // Synced lyrics mark the sung line within ~100 ms of the audio (#23).
            val POSITION_TICK = 100.milliseconds
            const val STOP_TIMEOUT_MS = 5_000L
        }
    }

/**
 * Emits once at once and again after every batch of player events (on the player's thread); with [only], just after
 * batches that hold one of those events. (WrongConstant: [only] holds @Player.Event values; lint cannot see through
 * the spread array.)
 */
@SuppressLint("WrongConstant")
internal fun Player.changes(vararg only: @Player.Event Int): Flow<Unit> =
    callbackFlow {
        val listener =
            object : Player.Listener {
                override fun onEvents(
                    player: Player,
                    events: Player.Events,
                ) {
                    if (only.isEmpty() || events.containsAny(*only)) trySend(Unit)
                }
            }
        trySend(Unit)
        addListener(listener)
        awaitClose { removeListener(listener) }
    }

/** The position now and after every event (seek, pause, next track); repeated every [tick] only while playing. */
@OptIn(ExperimentalCoroutinesApi::class)
internal fun Player.positions(tick: Duration): Flow<Duration> =
    changes().flatMapLatest {
        flow {
            do {
                emit(currentPosition.milliseconds)
                delay(tick)
            } while (isPlaying)
        }
    }
