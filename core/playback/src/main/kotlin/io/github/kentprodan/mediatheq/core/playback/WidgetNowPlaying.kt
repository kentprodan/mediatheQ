package io.github.kentprodan.mediatheq.core.playback

import androidx.media3.common.Player
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject
import javax.inject.Singleton

/** What the home screen widget shows (owner 2026-12-13): the current item and whether it plays. */
data class WidgetNowPlaying(
    val title: String,
    val subtitle: String,
    val artwork: String?,
    val isPlaying: Boolean,
)

/** Told when [NowPlayingWidgetState] changes; the widget module binds one (Hilt set, empty without it). */
fun interface NowPlayingWatcher {
    fun changed()
}

/**
 * The service's current item for the widget, without connecting a controller (which would start the service): written
 * by the service while it runs, `null` once it stops.
 */
@Singleton
class NowPlayingWidgetState
    @Inject
    constructor(
        private val watchers: Set<@JvmSuppressWildcards NowPlayingWatcher>,
    ) {
        private val state = MutableStateFlow<WidgetNowPlaying?>(null)

        /** The current item, `null` while the service is not running or the queue is empty. */
        val current: StateFlow<WidgetNowPlaying?> = state

        internal fun set(value: WidgetNowPlaying?) {
            if (state.value == value) return
            state.value = value
            watchers.forEach(NowPlayingWatcher::changed)
        }

        /** The widget's view of [player] now. */
        internal fun update(player: Player) {
            val metadata = player.mediaMetadata
            set(
                player.currentMediaItem?.let {
                    WidgetNowPlaying(
                        title = metadata.title?.toString().orEmpty(),
                        subtitle = (metadata.artist ?: metadata.albumTitle)?.toString().orEmpty(),
                        artwork = metadata.artworkUri?.toString(),
                        isPlaying = player.isPlaying,
                    )
                },
            )
        }
    }

/** Keeps [NowPlayingWidgetState] in step with the service's player. */
internal class WidgetStateListener(
    private val player: Player,
    private val state: NowPlayingWidgetState,
) : Player.Listener {
    override fun onEvents(
        player: Player,
        events: Player.Events,
    ) {
        if (events.containsAny(
                Player.EVENT_MEDIA_METADATA_CHANGED,
                Player.EVENT_MEDIA_ITEM_TRANSITION,
                Player.EVENT_IS_PLAYING_CHANGED,
                Player.EVENT_TIMELINE_CHANGED,
            )
        ) {
            state.update(this.player)
        }
    }
}
