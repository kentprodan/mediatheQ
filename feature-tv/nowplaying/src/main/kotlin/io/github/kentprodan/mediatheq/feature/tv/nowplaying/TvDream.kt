package io.github.kentprodan.mediatheq.feature.tv.nowplaying

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import io.github.kentprodan.mediatheq.core.common.MqResult
import io.github.kentprodan.mediatheq.core.data.LibraryRepository
import io.github.kentprodan.mediatheq.core.data.LyricsRepository
import io.github.kentprodan.mediatheq.core.designsystem.tv.MqTvIcons
import io.github.kentprodan.mediatheq.core.model.Artwork
import io.github.kentprodan.mediatheq.core.playback.PlaybackConnection
import io.github.kentprodan.mediatheq.core.ui.tv.MqTvCover
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.transformLatest
import javax.inject.Inject

/** What the system screensaver shows (#387). */
sealed interface TvDreamUiState {
    /** Music plays: its cover, title, artist and the line sung now (synced lyrics only). */
    data class NowPlaying(
        val title: String,
        val artist: String,
        val artwork: Artwork?,
        val line: String? = null,
    ) : TvDreamUiState

    /** Nothing plays: the library's covers, one after another. */
    data class Showcase(
        val covers: List<Artwork>,
    ) : TvDreamUiState
}

/** The screensaver's state (#387): now playing while music plays, else a showcase of album covers. */
class TvDreamModel
    @Inject
    constructor(
        private val playback: PlaybackConnection,
        private val library: LibraryRepository,
        private val lyrics: LyricsRepository,
    ) {
        @OptIn(ExperimentalCoroutinesApi::class)
        val state: Flow<TvDreamUiState> =
            playback.state
                .map { it.item?.takeIf { item -> it.isPlaying && !item.isVideo } }
                .distinctUntilChanged()
                .transformLatest { item ->
                    if (item == null) {
                        val covers =
                            library
                                .albums()
                                .first()
                                .mapNotNull { it.artwork }
                                .shuffled()
                                .take(SHOWCASE_SIZE)
                        emit(TvDreamUiState.Showcase(covers))
                        return@transformLatest
                    }
                    val playing = TvDreamUiState.NowPlaying(item.title, item.artist, item.artwork)
                    emit(playing)
                    val synced = (lyrics.lyrics(item.id) as? MqResult.Success)?.value?.takeIf { it.isSynced }
                    if (synced != null) {
                        playback.position
                            .map {
                                synced.lines
                                    .getOrNull(
                                        synced.currentLineIndex(it),
                                    )?.text
                                    ?.takeIf(String::isNotBlank)
                            }.distinctUntilChanged()
                            .collect { emit(playing.copy(line = it)) }
                    }
                }

        private companion object {
            const val SHOWCASE_SIZE = 40
        }
    }

/**
 * The screensaver (#387): dimmed, drifting slowly so nothing stays on the same pixels (burn-in); a showcase shows
 * each cover for [COVER_TIME_MS].
 */
@Composable
fun TvDreamContent(
    state: TvDreamUiState?,
    modifier: Modifier = Modifier,
    drift: Boolean = true,
) {
    val transition = rememberInfiniteTransition(label = "drift")
    val dx by transition.animateFloat(
        -DRIFT,
        DRIFT,
        infiniteRepeatable(tween(DRIFT_X_MS, easing = LinearEasing), RepeatMode.Reverse),
        label = "x",
    )
    val dy by transition.animateFloat(
        -DRIFT,
        DRIFT,
        infiniteRepeatable(tween(DRIFT_Y_MS, easing = LinearEasing), RepeatMode.Reverse),
        label = "y",
    )
    Box(
        modifier
            .fillMaxSize()
            .background(Color.Black),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .alpha(DIM)
                .graphicsLayer {
                    if (drift) {
                        translationX = dx * density
                        translationY = dy * density
                    }
                },
        ) {
            when (state) {
                is TvDreamUiState.NowPlaying -> NowPlayingDream(state)
                is TvDreamUiState.Showcase -> Showcase(state.covers)
                null -> Unit
            }
        }
    }
}

@Composable
private fun NowPlayingDream(state: TvDreamUiState.NowPlaying) {
    Row(horizontalArrangement = Arrangement.spacedBy(48.dp), verticalAlignment = Alignment.CenterVertically) {
        MqTvCover(state.artwork, MqTvIcons.MusicNote, Modifier.size(COVER).clip(MaterialTheme.shapes.medium))
        Column(Modifier.size(width = TEXT_WIDTH, height = COVER), verticalArrangement = Arrangement.Center) {
            Text(
                state.title,
                style = MaterialTheme.typography.headlineMedium,
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                state.artist,
                style = MaterialTheme.typography.titleLarge,
                color = Color.White.copy(alpha = 0.7f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            state.line?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                    maxLines = 3,
                    modifier = Modifier.padding(top = 24.dp),
                )
            }
        }
    }
}

@Composable
private fun Showcase(covers: List<Artwork>) {
    var index by remember(covers) { mutableIntStateOf(0) }
    LaunchedEffect(covers) {
        while (covers.size > 1) {
            delay(COVER_TIME_MS)
            index = (index + 1) % covers.size
        }
    }
    Crossfade(covers.getOrNull(index), label = "cover") { artwork ->
        MqTvCover(artwork, MqTvIcons.MusicNote, Modifier.size(SHOWCASE_COVER).clip(MaterialTheme.shapes.medium))
    }
}

private val COVER = 320.dp
private val TEXT_WIDTH = 480.dp
private val SHOWCASE_COVER = 360.dp
private const val DRIFT = 120f
private const val DRIFT_X_MS = 97_000
private const val DRIFT_Y_MS = 61_000
private const val DIM = 0.75f
private const val COVER_TIME_MS = 12_000L
