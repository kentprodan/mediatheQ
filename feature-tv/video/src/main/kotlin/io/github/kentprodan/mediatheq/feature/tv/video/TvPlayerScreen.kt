package io.github.kentprodan.mediatheq.feature.tv.video

import android.view.Display
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.annotation.StringRes
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Icon
import androidx.tv.material3.IconButton
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import io.github.kentprodan.mediatheq.core.common.HeldKey
import io.github.kentprodan.mediatheq.core.common.formatDuration
import io.github.kentprodan.mediatheq.core.data.DisplayMatch
import io.github.kentprodan.mediatheq.core.data.VideoTracks
import io.github.kentprodan.mediatheq.core.designsystem.tv.MqTvIcons
import io.github.kentprodan.mediatheq.core.designsystem.tv.component.MqTvButton
import io.github.kentprodan.mediatheq.core.designsystem.tv.component.MqTvCard
import io.github.kentprodan.mediatheq.core.designsystem.tv.component.MqTvCardStyle
import io.github.kentprodan.mediatheq.core.designsystem.tv.component.MqTvControl
import io.github.kentprodan.mediatheq.core.designsystem.tv.component.MqTvListItem
import io.github.kentprodan.mediatheq.core.designsystem.tv.component.MqTvMenu
import io.github.kentprodan.mediatheq.core.designsystem.tv.component.MqTvMenuEntry
import io.github.kentprodan.mediatheq.core.designsystem.tv.component.MqTvMessage
import io.github.kentprodan.mediatheq.core.designsystem.tv.component.MqTvSidePanel
import io.github.kentprodan.mediatheq.core.designsystem.tv.component.cardWidth
import io.github.kentprodan.mediatheq.core.designsystem.tv.component.mqTvPointer
import io.github.kentprodan.mediatheq.core.model.Chapter
import io.github.kentprodan.mediatheq.core.model.MediaSegment
import io.github.kentprodan.mediatheq.core.model.MediaStreamInfo
import io.github.kentprodan.mediatheq.core.model.PlayerExtras
import io.github.kentprodan.mediatheq.core.model.SegmentType
import io.github.kentprodan.mediatheq.core.model.StreamType
import io.github.kentprodan.mediatheq.core.model.TrickplayInfo
import io.github.kentprodan.mediatheq.core.model.Video
import io.github.kentprodan.mediatheq.core.model.VideoKind
import io.github.kentprodan.mediatheq.core.model.VideoQuality
import io.github.kentprodan.mediatheq.core.model.isTextSubtitle
import io.github.kentprodan.mediatheq.core.navigation.VideoPlayerKey
import io.github.kentprodan.mediatheq.core.ui.tv.FirstPlace
import io.github.kentprodan.mediatheq.core.ui.tv.MqTvSubtitles
import io.github.kentprodan.mediatheq.core.ui.tv.MqTvTrickplayPreview
import io.github.kentprodan.mediatheq.core.ui.tv.MqTvVideoSurface
import kotlinx.coroutines.delay
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import kotlin.math.roundToInt
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

@Composable
fun TvPlayerRoute(
    key: VideoPlayerKey,
    onBack: () -> Unit,
) {
    val viewModel =
        hiltViewModel<TvPlayerViewModel, TvPlayerViewModel.Factory>(key = key.toString()) { it.create(key) }
    // Home or another app on top: the video pauses, like on Back (nothing plays a picture nobody sees).
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { viewModel.onAction(TvPlayerAction.Leave) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val player by viewModel.videoPlayer.collectAsStateWithLifecycle()
    // Read where it is shown only: ticking 10 times a second, it would recompose the whole player.
    val position = viewModel.position.collectAsStateWithLifecycle()
    val nextIn by viewModel.nextIn.collectAsStateWithLifecycle()
    val style by viewModel.subtitleStyle.collectAsStateWithLifecycle()
    val quality by viewModel.quality.collectAsStateWithLifecycle()
    val extras by viewModel.extras.collectAsStateWithLifecycle()
    val skip by viewModel.skipButton.collectAsStateWithLifecycle()
    val displayMatch by viewModel.displayMatch.collectAsStateWithLifecycle()
    val format by viewModel.videoFormat.collectAsStateWithLifecycle()
    val subtitleDelay by viewModel.subtitleDelay.collectAsStateWithLifecycle()
    val seekSteps by viewModel.seekSteps.collectAsStateWithLifecycle()
    val secondLanguage by viewModel.secondarySubtitleLanguage.collectAsStateWithLifecycle()
    val secondCues by viewModel.secondarySubtitleCues.collectAsStateWithLifecycle()
    val showDetails by viewModel.showDetails.collectAsStateWithLifecycle()
    val details by viewModel.engineDetails.collectAsStateWithLifecycle()
    val videoPlayback by viewModel.videoPlayback.collectAsStateWithLifecycle()
    MatchDisplay(
        format,
        displayMatch,
        onSwitching = { viewModel.onAction(TvPlayerAction.DisplaySwitching) },
        onSettled = { viewModel.onAction(TvPlayerAction.DisplaySettled) },
    )
    val stillWatching by viewModel.stillWatching.collectAsStateWithLifecycle()
    if (stillWatching) {
        MqTvMenu(
            stringResource(R.string.tv_player_still_watching),
            listOf(
                MqTvMenuEntry(stringResource(R.string.tv_player_keep_watching), null) {
                    viewModel.onAction(TvPlayerAction.KeepWatching)
                },
                MqTvMenuEntry(stringResource(R.string.tv_player_stop_watching), null) {
                    viewModel.onAction(TvPlayerAction.Leave)
                    onBack()
                },
            ),
        ) { viewModel.onAction(TvPlayerAction.KeepWatching) }
    }
    LaunchedEffect(state) { if (state == TvPlayerUiState.Ended) onBack() }
    TvPlayerScreen(
        state,
        { position.value },
        nextIn,
        viewModel::onAction,
        quality = quality,
        extras = extras,
        skip = skip,
        subtitleDelay = subtitleDelay,
        secondLanguage = secondLanguage,
        seekSteps = seekSteps,
        showDetails = showDetails,
        details = { TvPlaybackDetails(details, videoPlayback, player, it) },
        onLeave = {
            viewModel.onAction(TvPlayerAction.Leave)
            onBack()
        },
    ) { scale ->
        MqTvVideoSurface(player, Modifier.fillMaxSize(), scale)
        MqTvSubtitles(player, Modifier.fillMaxSize(), style, viewModel::styledSubtitleOverlay, secondCues)
    }
}

/**
 * The TV video player (#429). Hidden controls: Left and Right move a scrub point (held, faster) that only Select seeks
 * to, Select or Up or Down shows the bar, Play/Pause toggles. The bar (title, the scrub line with the end time,
 * Play/Pause, Next, chapters, audio & subtitles, quality, zoom) hides 5 s after the last key. Paused, the title and
 * overview show over a dimmed picture. Back drops the point and hides the bar first, then leaves.
 */
@Composable
fun TvPlayerScreen(
    state: TvPlayerUiState,
    position: () -> Duration,
    nextIn: Int?,
    onAction: (TvPlayerAction) -> Unit,
    onLeave: () -> Unit,
    quality: VideoQuality = VideoQuality.Original,
    extras: PlayerExtras = PlayerExtras(),
    /** The segment whose Skip button shows (#430); `null` for none. */
    skip: MediaSegment? = null,
    /** How much later (negative: earlier) the subtitles show (#456). */
    subtitleDelay: Duration = Duration.ZERO,
    /** The second subtitle track's language (#635), `null` for none. */
    secondLanguage: String? = null,
    /** How far Left / Right move the scrub point a press (Settings). */
    seekSteps: SeekSteps = SeekSteps(),
    /** The playback details over the picture (#670), toggled from the bar (#678); they show with the bar only. */
    showDetails: Boolean = false,
    details: @Composable (Modifier) -> Unit = {},
    surface: @Composable (ContentScale) -> Unit,
) {
    // Fit each time a video opens; Fill and Stretch from the bar (owner, #429).
    var zoom by remember { mutableStateOf(TvZoom.Fit) }
    var menu by remember { mutableStateOf<PlayerMenu?>(null) }
    var bar by remember { mutableStateOf(false) }
    var keys by remember { mutableIntStateOf(0) }
    // The scrub point (owner 2026-12-09): Left / Right move it with its trickplay frame, Select seeks, Back drops it.
    var scrub by remember { mutableStateOf<Duration?>(null) }
    val playingId = (state as? TvPlayerUiState.Playing)?.video?.id
    // Another video (Next, auto-advance) plays in the same screen: an old point would seek it.
    LaunchedEffect(playingId) { scrub = null }
    // A held Left or Right (#353), told by timing: the Streamer sends a held key as presses with repeatCount 0.
    val held = remember { HeldKey() }

    fun step(
        forward: Boolean,
        atMs: Long,
    ) {
        val duration = (state as? TvPlayerUiState.Playing)?.duration ?: return
        if (duration <= Duration.ZERO) return
        val repeat = held.press(forward, atMs, playingId) ?: return
        scrub = videoSeekTarget(scrub ?: position(), duration, forward, repeat, seekSteps)
    }

    fun seekToScrub() {
        scrub?.let { onAction(TvPlayerAction.SeekTo(it)) }
        scrub = null
    }
    val root = remember { FocusRequester() }
    BackHandler {
        when {
            // Changed one's mind: one Back drops the point and the bar with it (owner 2026-12-09).
            scrub != null -> {
                scrub = null
                bar = false
            }

            bar -> {
                bar = false
            }

            else -> {
                onLeave()
            }
        }
    }
    // A scrub point left alone goes without seeking; the video plays on from where it is.
    LaunchedEffect(scrub, keys) {
        if (scrub != null) {
            delay(SCRUB_IDLE)
            scrub = null
        }
    }
    LaunchedEffect(bar, keys, menu) {
        if (bar && menu == null) {
            delay(BAR_TIME)
            bar = false
        }
    }
    // Back on the picture when the bar or the next-episode card goes, so the D-pad scrubs again.
    LaunchedEffect(bar, nextIn == null) { if (!bar && nextIn == null) runCatching { root.requestFocus() } }
    // A movie never meets the screensaver; paused, the screen may sleep.
    // Paused (#435): after a few minutes the movie's own screensaver; the screen may sleep only after a long pause.
    val paused = (state as? TvPlayerUiState.Playing)?.let { !it.isPlaying && !it.isBuffering } == true
    var saver by remember { mutableStateOf(false) }
    var sleepAllowed by remember { mutableStateOf(false) }
    LaunchedEffect(paused, keys) {
        saver = false
        sleepAllowed = false
        if (paused) {
            delay(SAVER_AFTER)
            saver = true
            delay(SLEEP_AFTER)
            sleepAllowed = true
        }
    }
    KeepScreenOn((state as? TvPlayerUiState.Playing)?.isPlaying == true || (paused && !sleepAllowed))
    val playing = state as? TvPlayerUiState.Playing
    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(root)
            .onPreviewKeyEvent { event ->
                keys++
                if (event.type == KeyEventType.KeyDown && event.nativeKeyEvent.repeatCount == 0) {
                    onAction(TvPlayerAction.KeyPressed)
                }
                // A key on the screensaver only wakes the player (the count above closes it).
                if (saver) return@onPreviewKeyEvent true
                // Back over the chapters, a scrub point or the bar closes it at once: left to the focus system, the
                // first Back only moved the focus out of the row or off the button (owner 2026-12-09: Back needed twice).
                if (event.key == Key.Back && (scrub != null || menu == PlayerMenu.Chapters || (bar && menu == null))) {
                    if (event.type == KeyEventType.KeyUp) {
                        if (menu == PlayerMenu.Chapters) {
                            menu = null
                        } else {
                            scrub = null
                            bar = false
                        }
                    }
                    return@onPreviewKeyEvent true
                }
                // The bar's buttons and the next-episode card take their own keys; not the card while a point waits,
                // or the Select meant to seek would start the next episode.
                if (bar || (nextIn != null && scrub == null)) return@onPreviewKeyEvent false
                val down = event.type == KeyEventType.KeyDown
                if (scrub != null && (event.key == Key.DirectionCenter || event.key == Key.Enter)) {
                    if (!down) seekToScrub()
                    return@onPreviewKeyEvent true
                }
                // Select on the Skip button while it shows (left and right move the scrub point).
                if (skip != null && (event.key == Key.DirectionCenter || event.key == Key.Enter)) {
                    if (event.type == KeyEventType.KeyDown) onAction(TvPlayerAction.SkipSegment)
                    return@onPreviewKeyEvent true
                }
                when (event.key) {
                    Key.DirectionLeft, Key.DirectionRight -> {
                        if (down) step(event.key == Key.DirectionRight, event.nativeKeyEvent.eventTime)
                        true
                    }

                    Key.DirectionCenter, Key.Enter, Key.DirectionUp, Key.DirectionDown -> {
                        if (!down) bar = true
                        true
                    }

                    Key.MediaPlayPause, Key.MediaPlay, Key.MediaPause -> {
                        if (down) onAction(TvPlayerAction.TogglePlayPause)
                        true
                    }

                    else -> {
                        false
                    }
                }
            }.mqTvPointer()
            .focusable(),
    ) {
        surface(zoom.scale)
        when (state) {
            is TvPlayerUiState.Error -> {
                Surface(Modifier.fillMaxSize()) {
                    MqTvMessage(stringResource(R.string.tv_player_error), stringResource(R.string.tv_player_error_body))
                }
            }

            is TvPlayerUiState.Playing -> {
                if (!state.isPlaying && !state.isBuffering && !bar) PauseInfo(state.video)
                // Any key (counted above) brings the paused player back.
                if (saver && !bar) PauseScreensaver(state.video)
                if (menu == PlayerMenu.Chapters) {
                    ChaptersOverlay(extras.chapters, position, onChoose = {
                        scrub = null
                        onAction(TvPlayerAction.SeekTo(it))
                    }) {
                        menu = null
                    }
                } else if (bar) {
                    if (showDetails) details(Modifier.align(Alignment.TopStart).padding(24.dp))
                    Bar(
                        state,
                        position,
                        onAction,
                        extras.chapters,
                        extras.trickplay,
                        scrub,
                        ::step,
                        ::seekToScrub,
                        showDetails,
                        onMenu = { menu = it },
                    )
                } else if (scrub != null) {
                    Box(Modifier.align(Alignment.BottomCenter).padding(EDGE)) {
                        Scrubber(
                            position,
                            state.duration,
                            extras.chapters.map { it.start },
                            extras.trickplay,
                            scrub,
                            ::step,
                            ::seekToScrub,
                        )
                    }
                }
                skip?.takeIf { !bar }?.let { segment -> SkipButton(segment, Modifier.align(Alignment.BottomEnd)) }
                nextIn?.let { NextCard(it, onAction, Modifier.align(Alignment.BottomEnd)) }
            }

            TvPlayerUiState.Loading, TvPlayerUiState.Ended -> {
                Unit
            }
        }
    }
    when (menu) {
        PlayerMenu.Quality -> {
            MqTvMenu(
                stringResource(R.string.tv_player_quality),
                QUALITIES.map { q ->
                    val label = stringResource(q.label)
                    MqTvMenuEntry(label, null, q == quality) {
                        onAction(TvPlayerAction.SetQuality(q))
                    }
                },
            ) { menu = null }
        }

        PlayerMenu.Chapters -> {
            // Over the picture, inside the player (above).
            Unit
        }

        PlayerMenu.Audio -> {
            playing?.tracks?.let { AudioPanel(it, onAction) { menu = null } }
        }

        PlayerMenu.Subtitles -> {
            playing?.tracks?.let { SubtitlesPanel(it, secondLanguage, subtitleDelay, onAction) { menu = null } }
        }

        PlayerMenu.Zoom -> {
            MqTvMenu(
                stringResource(R.string.tv_player_zoom),
                TvZoom.entries.map { z ->
                    val label = stringResource(z.label)
                    MqTvMenuEntry(label, null, z == zoom) { zoom = z }
                },
            ) { menu = null }
        }

        null -> {
            Unit
        }
    }
    if (playing == null) LaunchedEffect(Unit) { runCatching { root.requestFocus() } }
}

@Composable
private fun KeepScreenOn(on: Boolean) {
    val view = LocalView.current
    DisposableEffect(view, on) {
        view.keepScreenOn = on
        onDispose { view.keepScreenOn = false }
    }
}

/**
 * The pause screensaver (#435): the video's backdrop drifting slowly, its title and the clock, so a long pause never
 * shows a still frame.
 */
@Composable
private fun PauseScreensaver(video: Video) {
    val drift = rememberInfiniteTransition(label = "drift")
    val scale by drift.animateFloat(
        1f,
        DRIFT_SCALE,
        infiniteRepeatable(tween(DRIFT_MS, easing = LinearEasing), RepeatMode.Reverse),
        label = "scale",
    )
    var now by remember { mutableStateOf(LocalTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = LocalTime.now()
            delay(CLOCK_TICK)
        }
    }
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        (video.backdrop ?: video.artwork)?.let { art ->
            coil3.compose.AsyncImage(
                art,
                contentDescription = null,
                modifier =
                    Modifier.fillMaxSize().graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    },
                contentScale = ContentScale.Crop,
            )
        }
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.7f))),
            ),
        )
        Column(Modifier.align(Alignment.BottomStart).padding(EDGE)) {
            Text(titleOf(video), style = MaterialTheme.typography.headlineMedium, color = Color.White)
        }
        Text(
            now.format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)),
            Modifier.align(Alignment.TopEnd).padding(EDGE),
            style = MaterialTheme.typography.displaySmall,
            color = Color.White,
        )
    }
}

@Composable
private fun PauseInfo(video: Video) {
    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.55f))) {
        Column(Modifier.align(Alignment.BottomStart).padding(EDGE), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(titleOf(video), style = MaterialTheme.typography.headlineMedium, color = Color.White)
            video.overview?.let {
                Text(
                    it,
                    Modifier.widthIn(max = 840.dp),
                    style = MaterialTheme.typography.bodyLarge,
                    color = Color.White.copy(alpha = 0.85f),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun Bar(
    state: TvPlayerUiState.Playing,
    position: () -> Duration,
    onAction: (TvPlayerAction) -> Unit,
    chapters: List<Chapter>,
    trickplay: TrickplayInfo?,
    scrub: Duration?,
    onStep: (forward: Boolean, atMs: Long) -> Unit,
    onSelect: () -> Unit,
    showDetails: Boolean,
    onMenu: (PlayerMenu) -> Unit,
) {
    val first = remember { FocusRequester() }
    val line = remember { FocusRequester() }
    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.8f)))),
    ) {
        Column(Modifier.align(Alignment.BottomStart).padding(EDGE), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // Hidden (its room kept) while scrubbing: the frame above the point would cover it.
            Text(
                titleOf(state.video),
                Modifier.alpha(if (scrub == null) 1f else 0f),
                style = MaterialTheme.typography.headlineSmall,
                color = Color.White,
            )
            Scrubber(
                position,
                state.duration,
                chapters.map { it.start },
                trickplay,
                scrub,
                onStep,
                onSelect,
                Modifier.focusRequester(line),
            )
            Row(
                Modifier.widthIn(max = 1600.dp).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MqTvButton(
                    stringResource(if (state.isPlaying) R.string.tv_player_pause else R.string.tv_player_play),
                    { onAction(TvPlayerAction.TogglePlayPause) },
                    Modifier.focusRequester(first),
                    icon = if (state.isPlaying) MqTvIcons.Pause else MqTvIcons.Play,
                )
                // Next beside Play (owner 2026-12-09).
                if (state.hasNext) {
                    MqTvButton(
                        stringResource(R.string.tv_player_next),
                        { onAction(TvPlayerAction.PlayNextNow) },
                        icon = MqTvIcons.SkipNext,
                    )
                }
                // Seeking is on the progress line now (owner 2026-12-09); the rest sits on the right.
                Spacer(Modifier.weight(1f))
                if (chapters.isNotEmpty()) {
                    BarIcon(MqTvIcons.Chapters, stringResource(R.string.tv_player_chapters)) {
                        onMenu(PlayerMenu.Chapters)
                    }
                }
                BarIcon(MqTvIcons.Quality, stringResource(R.string.tv_player_quality)) { onMenu(PlayerMenu.Quality) }
                BarIcon(MqTvIcons.Zoom, stringResource(R.string.tv_player_zoom)) { onMenu(PlayerMenu.Zoom) }
                val streams = state.tracks?.streams.orEmpty()
                if (streams.count { it.type == StreamType.Audio } > 1) {
                    BarIcon(MqTvIcons.Audio, stringResource(R.string.tv_player_audio)) { onMenu(PlayerMenu.Audio) }
                }
                if (streams.any { it.type == StreamType.Subtitle }) {
                    BarIcon(
                        MqTvIcons.Subtitles,
                        stringResource(R.string.tv_movie_subtitles),
                        selected = state.tracks?.resolved?.subtitleIndex != null,
                    ) { onMenu(PlayerMenu.Subtitles) }
                }
                BarIcon(
                    MqTvIcons.Info,
                    stringResource(R.string.tv_settings_playback_details_short),
                    selected = showDetails,
                ) {
                    onAction(TvPlayerAction.ToggleDetails)
                }
            }
        }
    }
    // A point already waiting: the line takes the keys, so Select seeks there rather than pausing.
    LaunchedEffect(Unit) { runCatching { (if (scrub != null) line else first).requestFocus() } }
}

/**
 * The bar's progress line, focusable (owner 2026-12-09, as YouTube and Jellyfin's own TV app): Left / Right move a scrub
 * point (held, faster) with its trickplay frame above it, the time at the line's start; only Select seeks there. The
 * player keeps the point ([target]) with the bar hidden too, and Back drops it.
 */
@Composable
private fun Scrubber(
    position: () -> Duration,
    duration: Duration,
    marks: List<Duration>,
    trickplay: TrickplayInfo?,
    target: Duration?,
    onStep: (forward: Boolean, atMs: Long) -> Unit,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var focused by remember { mutableStateOf(false) }
    val canScrub = duration > Duration.ZERO
    Progress(
        { target ?: position() },
        duration,
        marks,
        modifier
            .onFocusChanged { focused = it.isFocused }
            .onPreviewKeyEvent { event ->
                if (!canScrub) return@onPreviewKeyEvent false
                val down = event.type == KeyEventType.KeyDown
                when (event.key) {
                    // The same steps as with the bar hidden (Settings), growing when held; on the player's live point.
                    Key.DirectionLeft, Key.DirectionRight -> {
                        if (down) onStep(event.key == Key.DirectionRight, event.nativeKeyEvent.eventTime)
                        true
                    }

                    Key.DirectionCenter, Key.Enter -> {
                        if (!down) onSelect()
                        true
                    }

                    else -> {
                        false
                    }
                }
            }.mqTvPointer()
            .focusable(),
        focused = focused || target != null,
    ) { fraction ->
        val at = target ?: return@Progress
        Column(
            Modifier.layout { measurable, constraints ->
                // Above the scrub point, kept on screen; it takes no room, so the bar does not move.
                val bubble = measurable.measure(Constraints())
                val x = (constraints.maxWidth * fraction - bubble.width / 2f).roundToInt()
                layout(0, 0) {
                    bubble.place(
                        x.coerceIn(0, (constraints.maxWidth - bubble.width).coerceAtLeast(0)),
                        -bubble.height - SCRUB_GAP.roundToPx(),
                    )
                }
            },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            // The frame only: the time shows at the line's start (owner 2026-12-09).
            trickplay?.let { MqTvTrickplayPreview(it, at) }
        }
    }
}

/** The bar's line: elapsed, the bar, the total and when it ends ("ends at 22:41"). */
@Composable
private fun Progress(
    position: () -> Duration,
    duration: Duration,
    /** Chapter starts, marked on the bar (#430). */
    marks: List<Duration> = emptyList(),
    modifier: Modifier = Modifier,
    /** Focused (the bar's scrubber): thicker, with a knob at the point. */
    focused: Boolean = false,
    /** Drawn over the bar, given the point's place on it (0..1). */
    overlay: @Composable (Float) -> Unit = {},
) {
    val now = position()
    val fraction = if (duration > Duration.ZERO) (now / duration).toFloat().coerceIn(0f, 1f) else 0f
    val left = (duration - now).coerceAtLeast(Duration.ZERO)
    val endsAt =
        LocalTime
            .now()
            .plusSeconds(left.inWholeSeconds)
            .format(DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT))
    val track = Color.White.copy(alpha = 0.3f)
    val bar = MaterialTheme.colorScheme.primary
    Column(Modifier.widthIn(max = 1600.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(
            modifier.fillMaxWidth().height(if (focused) 10.dp else 6.dp).drawBehind {
                drawRect(track)
                drawRect(bar, size = Size(size.width * fraction, size.height))
                if (duration > Duration.ZERO) {
                    marks.forEach { start ->
                        val x = size.width * (start / duration).toFloat()
                        drawRect(
                            Color.Black.copy(alpha = 0.7f),
                            topLeft = Offset(x, 0f),
                            size = Size(MARK_WIDTH, size.height),
                        )
                    }
                }
                if (focused) drawCircle(Color.White, size.height * KNOB, Offset(size.width * fraction, size.height / 2))
            },
        ) { overlay(fraction) }
        Row {
            Text(formatDuration(now), style = MaterialTheme.typography.labelLarge, color = Color.White)
            Spacer(Modifier.weight(1f))
            Text(
                stringResource(R.string.tv_player_ends_at, formatDuration(duration), endsAt),
                style = MaterialTheme.typography.labelLarge,
                color = Color.White,
            )
        }
    }
}

@Composable
private fun NextCard(
    seconds: Int,
    onAction: (TvPlayerAction) -> Unit,
    modifier: Modifier,
) {
    val now = remember { FocusRequester() }
    Surface(modifier.padding(EDGE), shape = MaterialTheme.shapes.large) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.tv_player_next_in, seconds), style = MaterialTheme.typography.titleMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                MqTvButton(stringResource(R.string.tv_player_play_now), {
                    onAction(TvPlayerAction.PlayNextNow)
                }, Modifier.focusRequester(now))
                MqTvButton(stringResource(R.string.tv_series_confirm_cancel), { onAction(TvPlayerAction.CancelNext) })
            }
        }
    }
    LaunchedEffect(Unit) { runCatching { now.requestFocus() } }
}

/** An icon-only bar button (#678); [label] is what TalkBack says. */
@Composable
private fun BarIcon(
    icon: ImageVector,
    label: String,
    selected: Boolean = false,
    onClick: () -> Unit,
) {
    // 40 dp like the bar's text buttons, one height across the row (owner 2026-12-09).
    IconButton(onClick, Modifier.mqTvPointer().size(40.dp)) {
        Icon(
            icon,
            contentDescription = label,
            Modifier.size(22.dp),
            tint = if (selected) MaterialTheme.colorScheme.primary else Color.Unspecified,
        )
    }
}

private fun MediaStreamInfo.label(trackFormat: String) = displayTitle ?: title ?: language ?: trackFormat.format(index)

/** The audio tracks in a side panel (#678); the one playing is checked and focused, a pick applies at once. */
@Composable
private fun AudioPanel(
    tracks: VideoTracks,
    onAction: (TvPlayerAction) -> Unit,
    onDismiss: () -> Unit,
) {
    val trackFormat = stringResource(R.string.tv_movie_track)
    val audio = tracks.streams.filter { it.type == StreamType.Audio }
    val playing = tracks.resolved.audioIndex ?: audio.firstOrNull { it.isDefault }?.index ?: audio.firstOrNull()?.index
    MqTvSidePanel(stringResource(R.string.tv_player_audio), onDismiss) { current ->
        items(audio) { stream ->
            MqTvListItem(
                stream.label(trackFormat),
                {
                    onAction(TvPlayerAction.ChooseAudio(stream.index))
                    onDismiss()
                },
                if (stream.index == playing) Modifier.focusRequester(current) else Modifier,
                selected = stream.index == playing,
                control = MqTvControl.Radio,
            )
        }
    }
}

/**
 * The subtitles in a side panel (#678): Off and each track, then a second track at the top (#635, plain text ones by
 * language) and the timing (#456, stays open while stepping). Back closes it.
 */
@Composable
private fun SubtitlesPanel(
    tracks: VideoTracks,
    secondLanguage: String?,
    delay: Duration,
    onAction: (TvPlayerAction) -> Unit,
    onDismiss: () -> Unit,
) {
    val trackFormat = stringResource(R.string.tv_movie_track)
    val off = stringResource(R.string.tv_movie_subtitles_off)
    val subtitles = tracks.streams.filter { it.type == StreamType.Subtitle }
    val chosen = tracks.resolved.subtitleIndex
    val second = subtitles.filter { it.isTextSubtitle() && it.language != null }.distinctBy { it.language }
    val seconds = "%.1f".format(delay.absoluteValue.inWholeMilliseconds / 1000.0)
    val timing =
        when {
            delay.isPositive() -> stringResource(R.string.tv_player_subtitles_later_by, seconds)
            delay.isNegative() -> stringResource(R.string.tv_player_subtitles_earlier_by, seconds)
            else -> stringResource(R.string.tv_player_subtitles_in_step)
        }
    val timingTitle = stringResource(R.string.tv_player_subtitle_timing)
    val secondTitle = stringResource(R.string.tv_player_second_subtitles)
    MqTvSidePanel(stringResource(R.string.tv_movie_subtitles), onDismiss) { current ->
        item(key = "off") {
            MqTvListItem(
                off,
                {
                    onAction(TvPlayerAction.ChooseSubtitle(null))
                    onDismiss()
                },
                if (chosen == null) Modifier.focusRequester(current) else Modifier,
                selected = chosen == null,
                control = MqTvControl.Radio,
            )
        }
        items(subtitles, key = { "s${it.index}" }) { stream ->
            MqTvListItem(
                stream.label(trackFormat),
                {
                    onAction(TvPlayerAction.ChooseSubtitle(stream.index))
                    onDismiss()
                },
                if (stream.index == chosen) Modifier.focusRequester(current) else Modifier,
                selected = stream.index == chosen,
                control = MqTvControl.Radio,
            )
        }
        if (chosen != null) {
            item(key = "timing") { PanelHeading(timingTitle, timing) }
            item(key = "earlier") {
                MqTvListItem(stringResource(R.string.tv_player_subtitles_earlier), {
                    onAction(TvPlayerAction.ShiftSubtitles(later = false))
                })
            }
            item(key = "later") {
                MqTvListItem(stringResource(R.string.tv_player_subtitles_later), {
                    onAction(TvPlayerAction.ShiftSubtitles(later = true))
                })
            }
            item(key = "reset") {
                MqTvListItem(
                    stringResource(R.string.tv_player_subtitles_reset),
                    { onAction(TvPlayerAction.ShiftSubtitles(later = null)) },
                    enabled = delay != Duration.ZERO,
                )
            }
        }
        if (second.isNotEmpty()) {
            item(key = "second") { PanelHeading(secondTitle, null) }
            item(key = "second-off") {
                MqTvListItem(
                    off,
                    { onAction(TvPlayerAction.ChooseSecondSubtitles(null)) },
                    selected = secondLanguage == null,
                    control = MqTvControl.Radio,
                )
            }
            items(second, key = { "t${it.index}" }) { stream ->
                MqTvListItem(
                    stream.label(trackFormat),
                    { onAction(TvPlayerAction.ChooseSecondSubtitles(stream.language)) },
                    selected = stream.language == secondLanguage,
                    control = MqTvControl.Radio,
                )
            }
        }
    }
}

@Composable
private fun PanelHeading(
    title: String,
    detail: String?,
) {
    Column(Modifier.padding(start = 12.dp, top = 20.dp, bottom = 4.dp)) {
        Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleSmall)
        detail?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
    }
}

/** A movie's title, or "Series · S2 · E5 · Episode title". */
private fun titleOf(video: Video): String =
    if (video.kind == VideoKind.Episode) {
        listOfNotNull(
            video.seriesName,
            episodeCode(video).takeIf { it != video.title },
            video.title,
        ).joinToString(" · ")
    } else {
        video.title
    }

internal enum class PlayerMenu { Chapters, Quality, Zoom, Audio, Subtitles }

/** "Skip intro" or "Skip credits" (#430): Select skips while it shows; it goes after a few seconds by itself. */
@Composable
private fun SkipButton(
    segment: MediaSegment,
    modifier: Modifier,
) {
    Surface(modifier.padding(EDGE), shape = MaterialTheme.shapes.extraLarge) {
        Text(
            stringResource(
                if (segment.type ==
                    SegmentType.Outro
                ) {
                    R.string.tv_player_skip_credits
                } else {
                    R.string.tv_player_skip_intro
                },
            ),
            Modifier.padding(horizontal = 24.dp, vertical = 12.dp),
            style = MaterialTheme.typography.titleMedium,
        )
    }
}

/**
 * The chapters over the bottom of the picture (#430, owner 2026-12-09: in the app's design, not a dialog): a row of
 * their frames under a dark fade, the one playing focused first; Back closes it.
 */
@Composable
private fun ChaptersOverlay(
    chapters: List<Chapter>,
    position: () -> Duration,
    onChoose: (Duration) -> Unit,
    onDismiss: () -> Unit,
) {
    // Where it opened: the focus starts there and does not follow playback.
    val current = remember { chapters.indexOfLast { it.start <= position() }.coerceAtLeast(0) }
    val focus = remember { FocusRequester() }
    BackHandler(onBack = onDismiss)
    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(0.35f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.9f))),
    ) {
        Column(Modifier.align(Alignment.BottomStart).padding(vertical = EDGE)) {
            Text(
                stringResource(R.string.tv_player_chapters),
                Modifier.padding(horizontal = EDGE).semantics { heading() },
                style = MaterialTheme.typography.headlineSmall,
                color = Color.White,
            )
            FirstPlace(EDGE) {
                LazyRow(
                    Modifier.padding(top = 16.dp),
                    state = rememberLazyListState(current),
                    contentPadding = PaddingValues(horizontal = EDGE),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    itemsIndexed(chapters, key = { _, c -> c.index }) { i, chapter ->
                        MqTvCard(
                            chapter.name ?: stringResource(R.string.tv_player_chapter, chapter.index + 1),
                            {
                                onChoose(chapter.start)
                                onDismiss()
                            },
                            if (i == current) Modifier.focusRequester(focus) else Modifier,
                            subtitle = formatDuration(chapter.start),
                            imageAspectRatio = 16f / 9f,
                            // Four across, the text over the frame (owner 2026-12-09).
                            style = MqTvCardStyle.Compact,
                            width = cardWidth(4),
                        ) {
                            chapter.imageUrl?.let {
                                coil3.compose.AsyncImage(
                                    it,
                                    null,
                                    Modifier.fillMaxSize(),
                                    contentScale = ContentScale.Crop,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
    LaunchedEffect(Unit) {
        withFrameNanos {}
        runCatching { focus.requestFocus() }
    }
}

private val SCRUB_GAP = 16.dp
private val SCRUB_IDLE = 8.seconds

/** The scrubber's knob radius, in bar heights. */
private const val KNOB = 1.1f
private const val MARK_WIDTH = 3f

/** Fit shows the whole picture, Fill crops it to the screen, Stretch fills it out of shape. */
internal enum class TvZoom(
    val scale: ContentScale,
    @param:StringRes val label: Int,
) {
    Fit(ContentScale.Fit, R.string.tv_player_zoom_fit),
    Fill(ContentScale.Crop, R.string.tv_player_zoom_fill),
    Stretch(ContentScale.FillBounds, R.string.tv_player_zoom_stretch),
}

/** Auto is the original stream when the network allows; the others ask the server to convert. */
private val QUALITIES = listOf(VideoQuality.Original, VideoQuality.P1080, VideoQuality.P720)

@get:StringRes
private val VideoQuality.label: Int
    get() =
        when (this) {
            VideoQuality.Original -> R.string.tv_player_quality_auto
            VideoQuality.P1080 -> R.string.tv_player_quality_1080
            VideoQuality.P720 -> R.string.tv_player_quality_720
            VideoQuality.P480, VideoQuality.P360 -> R.string.tv_player_quality_low
        }

private val EDGE = 48.dp
private val SAVER_AFTER = 5.minutes
private val SLEEP_AFTER = 30.minutes
private val CLOCK_TICK = 15.seconds
private const val DRIFT_MS = 30_000
private const val DRIFT_SCALE = 1.1f
private val BAR_TIME = 5.seconds

/**
 * Switches the TV to the video's frame rate (and resolution) while the player shows (#384) and back to the TV's own
 * mode when it closes; the display's modes come from Android, the choice from [chooseDisplayMode]. A real switch is
 * told [onSwitching] first, then [onSettled] once the display and HDMI audio are quiet (#631); no switch is settled at
 * once. The next video keeps the mode when it wants the same one, and an unknown rate gives the viewer's mode back.
 */
@Composable
private fun MatchDisplay(
    format: Pair<Float, Int>?,
    match: DisplayMatch,
    onSwitching: () -> Unit,
    onSettled: () -> Unit,
) {
    val activity = LocalActivity.current
    // The TV's own mode, before this player switched it: the resolution reference and the mode handed back.
    val viewer = remember(activity) { activity?.display?.mode?.toTvMode() }
    LaunchedEffect(format, match) {
        val display = activity?.display
        if (display == null || viewer == null) {
            onSettled()
            return@LaunchedEffect
        }
        val modes = display.supportedModes.map { it.toTvMode() }
        val wanted = format?.let { (rate, height) -> chooseDisplayMode(rate, height, modes, viewer, match) }
        val current = display.mode.toTvMode()
        if (sameDisplayMode(wanted ?: viewer, current)) {
            onSettled()
            return@LaunchedEffect
        }
        onSwitching()
        activity.window.attributes = activity.window.attributes.apply { preferredDisplayModeId = wanted?.id ?: 0 }
        awaitDisplaySettled(activity)
        onSettled()
    }
    DisposableEffect(activity) {
        onDispose {
            activity?.window?.attributes = activity?.window?.attributes?.apply { preferredDisplayModeId = 0 }
        }
    }
}

private fun Display.Mode.toTvMode() = TvDisplayMode(modeId, physicalWidth, physicalHeight, refreshRate)
