package io.github.kentprodan.mediatheq.feature.tv.video

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import io.github.kentprodan.mediatheq.core.common.formatDuration
import io.github.kentprodan.mediatheq.core.data.VideoTracks
import io.github.kentprodan.mediatheq.core.data.fileFacts
import io.github.kentprodan.mediatheq.core.designsystem.tv.MqTvIcons
import io.github.kentprodan.mediatheq.core.designsystem.tv.component.MqTvButton
import io.github.kentprodan.mediatheq.core.designsystem.tv.component.MqTvButtonStyle
import io.github.kentprodan.mediatheq.core.designsystem.tv.component.MqTvIconButton
import io.github.kentprodan.mediatheq.core.designsystem.tv.component.MqTvImageButton
import io.github.kentprodan.mediatheq.core.designsystem.tv.component.MqTvMenu
import io.github.kentprodan.mediatheq.core.designsystem.tv.component.MqTvMenuEntry
import io.github.kentprodan.mediatheq.core.designsystem.tv.component.MqTvMessage
import io.github.kentprodan.mediatheq.core.model.Artwork
import io.github.kentprodan.mediatheq.core.model.MediaId
import io.github.kentprodan.mediatheq.core.model.MediaStreamInfo
import io.github.kentprodan.mediatheq.core.model.Person
import io.github.kentprodan.mediatheq.core.model.StreamType
import io.github.kentprodan.mediatheq.core.model.TvTitlePage
import io.github.kentprodan.mediatheq.core.model.Video
import io.github.kentprodan.mediatheq.core.ui.tv.FirstPlace
import io.github.kentprodan.mediatheq.core.ui.tv.MqTvAlbumCard
import io.github.kentprodan.mediatheq.core.ui.tv.MqTvBackdrop
import io.github.kentprodan.mediatheq.core.ui.tv.MqTvCover
import io.github.kentprodan.mediatheq.core.ui.tv.MqTvPosterAccent
import io.github.kentprodan.mediatheq.core.ui.tv.MqTvPosterCard
import io.github.kentprodan.mediatheq.core.ui.tv.MqTvTitle
import kotlinx.coroutines.launch
import kotlin.time.Duration

@Composable
fun TvMovieRoute(
    id: MediaId,
    onOpenMovie: (MediaId) -> Unit = {},
    onOpenPerson: (MediaId, String) -> Unit = { _, _ -> },
    onPlay: (MediaId, Duration) -> Unit,
) {
    val viewModel = hiltViewModel<TvMovieViewModel, TvMovieViewModel.Factory>(key = id.toString()) { it.create(id) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    TvMovieScreen(state, viewModel::onAction, onPlay, onOpenMovie, onOpenPerson)
}

/**
 * A movie's page on TV (#427): its backdrop over the whole screen, dimmed toward the start and the bottom, the title,
 * the facts, the format and the overview, then Play (or Resume and From the start), Favorite, Watched and Audio &
 * subtitles. Play takes the focus.
 */
@Composable
fun TvMovieScreen(
    state: TvMovieUiState,
    onAction: (TvMovieAction) -> Unit,
    onPlay: (MediaId, Duration) -> Unit,
    onOpenMovie: (MediaId) -> Unit = {},
    onOpenPerson: (MediaId, String) -> Unit = { _, _ -> },
) {
    // Accent from the poster (#517): the page in its poster's colors.
    MqTvPosterAccent((state as? TvMovieUiState.Content)?.movie?.artwork) {
        when (state) {
            TvMovieUiState.Loading -> {
                Unit
            }

            is TvMovieUiState.Error -> {
                MqTvMessage(stringResource(R.string.tv_movie_missing), stringResource(R.string.tv_movie_missing_body))
            }

            is TvMovieUiState.Content -> {
                val movie = state.movie
                val scroll = rememberScrollState()
                val scope = rememberCoroutineScope()
                // Google TV's page (owner 2026-12-14): sharp backdrop at the end while the header has the focus,
                // a soft, dark one under the rows.
                var header by remember { mutableStateOf(true) }
                Box(Modifier.fillMaxSize()) {
                    MovieBackdrop(movie.backdrop, soft = !header)
                    // Scrolls down to the rows below the buttons; D-pad focus brings each into view.
                    Column(
                        Modifier
                            .fillMaxSize()
                            .verticalScroll(scroll)
                            .padding(start = 48.dp, end = 48.dp, top = 72.dp, bottom = 48.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(
                            Modifier.onFocusChanged { header = it.hasFocus },
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            MqTvTitle(movie.title, movie.logo, TvTitlePage.Movie)
                            InfoLine(movie, state.format)
                            movie.overview?.let { Overview(it) }
                            // Focus bringing only the buttons into view would leave the title above out (#514).
                            Buttons(
                                state,
                                onAction,
                                onPlay,
                                Modifier.padding(top = 12.dp).onFocusChanged {
                                    if (it.hasFocus) scope.launch { scroll.animateScrollTo(0) }
                                },
                            )
                        }
                        if (state.people.isNotEmpty()) PeopleRow(state.people, onOpenPerson)
                        if (state.similar.isNotEmpty()) SimilarRow(state.similar, onOpenMovie)
                        FileFactsRow(movie, state.tracks?.streams.orEmpty())
                    }
                }
            }
        }
    }
}

/**
 * The backdrop at the end of the screen, faded into the background toward the start and the bottom; [soft] swaps it
 * for a tiny copy stretched over the whole screen and darkened: a blur without a per-frame blur.
 */
@Composable
private fun MovieBackdrop(
    artwork: Artwork?,
    soft: Boolean,
) {
    artwork ?: return
    val background = MaterialTheme.colorScheme.background
    val context = LocalContext.current
    val tiny =
        remember(artwork) {
            ImageRequest
                .Builder(context)
                .data(artwork)
                .size(BLUR_WIDTH, BLUR_HEIGHT)
                .build()
        }
    // Read only while drawing: the fade redraws the layer, it does not recompose the page.
    val softness = animateFloatAsState(if (soft) 1f else 0f, tween(SOFT_MILLIS), label = "soft")
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.align(Alignment.TopEnd).fillMaxWidth(BACKDROP_WIDTH).aspectRatio(16 / 9f)) {
            AsyncImage(artwork, contentDescription = null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
            Box(
                Modifier
                    .matchParentSize()
                    .background(
                        Brush.horizontalGradient(
                            0f to background,
                            0.3f to background.copy(alpha = 0.75f),
                            0.7f to Color.Transparent,
                        ),
                    ).background(Brush.verticalGradient(0.55f to Color.Transparent, 1f to background)),
            )
        }
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = softness.value }) {
            AsyncImage(
                tiny,
                contentDescription = null,
                Modifier.matchParentSize(),
                contentScale = ContentScale.Crop,
            )
            Box(Modifier.matchParentSize().background(background.copy(alpha = SOFT_DIM)))
        }
    }
}

/** "2011 · 1 h 40 min · Comedy, Drama" then badges: the age rating, the scores and the format. */
@Composable
private fun InfoLine(
    movie: Video,
    format: String?,
) {
    val locale = LocalConfiguration.current.locales[0]
    val badges =
        listOfNotNull(
            movie.officialRating,
            movie.criticRating?.let { "\uD83C\uDF45 $it%" },
            movie.communityRating?.takeIf { it > 0 }?.let { "IMDb " + String.format(locale, "%.1f", it) },
        ) + format?.split(" · ").orEmpty()
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        facts(movie).takeIf { it.isNotEmpty() }?.let {
            Text(it, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        badges.forEach { Badge(it) }
    }
}

@Composable
private fun Badge(text: String) {
    Text(
        text,
        Modifier
            .background(MaterialTheme.colorScheme.background.copy(alpha = 0.6f), RoundedCornerShape(4.dp))
            .border(1.dp, MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f), RoundedCornerShape(4.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** Two lines of the overview; select opens it whole, select again closes it. */
@Composable
private fun Overview(text: String) {
    var open by remember { mutableStateOf(false) }
    Surface(
        onClick = { open = !open },
        modifier = Modifier.widthIn(max = OVERVIEW_WIDTH),
        colors =
            ClickableSurfaceDefaults.colors(
                containerColor = Color.Transparent,
                focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
            ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1f),
    ) {
        Text(
            text,
            Modifier.padding(8.dp).animateContentSize(),
            style = MaterialTheme.typography.bodyLarge,
            maxLines = if (open) Int.MAX_VALUE else 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** "Important information" (owner 2026-12-14): every fact of the file, a card each for video, audio and subtitles. */
@Composable
private fun FileFactsRow(
    movie: Video,
    streams: List<MediaStreamInfo>,
) {
    val default = stringResource(R.string.tv_movie_facts_default)
    val forced = stringResource(R.string.tv_movie_facts_forced)
    val facts = remember(movie, streams, default, forced) { fileFacts(movie, streams, default, forced) }
    val cards =
        listOf(
            R.string.tv_movie_facts_video to facts.video,
            R.string.tv_movie_facts_audio to facts.audio,
            R.string.tv_movie_subtitles to facts.subtitles,
        ).filter { it.second.isNotEmpty() }
    if (cards.isEmpty()) return
    RowTitle(stringResource(R.string.tv_movie_facts))
    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        cards.forEach { (title, lines) ->
            // Focusable, so the D-pad reaches the bottom of the page and reads them.
            Surface(
                onClick = {},
                modifier = Modifier.width(FACTS_WIDTH),
                colors =
                    ClickableSurfaceDefaults.colors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f),
                    ),
                scale = ClickableSurfaceDefaults.scale(focusedScale = 1.02f),
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(stringResource(title), style = MaterialTheme.typography.titleSmall)
                    lines.forEach {
                        Text(
                            it,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Buttons(
    state: TvMovieUiState.Content,
    onAction: (TvMovieAction) -> Unit,
    onPlay: (MediaId, Duration) -> Unit,
    modifier: Modifier,
) {
    val movie = state.movie
    val play = remember { FocusRequester() }
    var tracks by remember { mutableStateOf(false) }
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        val resume = state.resumeAt
        if (resume != null) {
            MqTvButton(
                stringResource(R.string.tv_movie_resume, formatDuration(resume)),
                { onPlay(movie.id, resume) },
                Modifier.focusRequester(play),
                icon = MqTvIcons.Resume,
            )
            MqTvButton(
                stringResource(R.string.tv_movie_from_start),
                { onPlay(movie.id, Duration.ZERO) },
                style = MqTvButtonStyle.Outlined,
            )
        } else {
            MqTvButton(
                stringResource(R.string.tv_movie_play),
                { onPlay(movie.id, Duration.ZERO) },
                Modifier.focusRequester(play),
                icon = MqTvIcons.Play,
            )
        }
        if (state.tracks?.streams?.isNotEmpty() == true) {
            MqTvButton(stringResource(R.string.tv_movie_tracks), { tracks = true }, style = MqTvButtonStyle.Outlined)
        }
        // Favorite and Watched as outline icon buttons (#519); the icon shows the state, the name the action.
        MqTvIconButton(
            if (movie.userData.isFavorite) MqTvIcons.FavoriteFilled else MqTvIcons.Favorite,
            stringResource(
                if (movie.userData.isFavorite) R.string.tv_movie_favorite_remove else R.string.tv_movie_favorite,
            ),
            { onAction(TvMovieAction.ToggleFavorite) },
        )
        // One check icon: watched fills the button, so the state never rests on the name alone.
        MqTvIconButton(
            MqTvIcons.Watched,
            stringResource(if (movie.userData.played) R.string.tv_movie_unwatched else R.string.tv_movie_watched),
            { onAction(TvMovieAction.ToggleWatched) },
            outlined = !movie.userData.played,
        )
    }
    state.tracks?.takeIf { tracks }?.let { TracksMenu(it, onAction) { tracks = false } }
    LaunchedEffect(Unit) { runCatching { play.requestFocus() } }
}

/** The audio streams, then Off and the subtitles; the one that will play is marked. */
@Composable
private fun TracksMenu(
    tracks: VideoTracks,
    onAction: (TvMovieAction) -> Unit,
    onDismiss: () -> Unit,
) {
    val trackFormat = stringResource(R.string.tv_movie_track)

    fun MediaStreamInfo.label() = displayTitle ?: title ?: language ?: trackFormat.format(index)
    val audio = tracks.streams.filter { it.type == StreamType.Audio }
    val playingAudio =
        tracks.resolved.audioIndex ?: audio.firstOrNull { it.isDefault }?.index ?: audio.firstOrNull()?.index
    val audioLabel = stringResource(R.string.tv_movie_audio)
    val subtitleLabel = stringResource(R.string.tv_movie_subtitles)
    val off = stringResource(R.string.tv_movie_subtitles_off)
    val entries =
        audio.map { stream ->
            MqTvMenuEntry("$audioLabel: ${stream.label()}", null, stream.index == playingAudio) {
                onAction(TvMovieAction.ChooseAudio(stream.index))
            }
        } +
            MqTvMenuEntry("$subtitleLabel: $off", null, tracks.resolved.subtitleIndex == null) {
                onAction(TvMovieAction.ChooseSubtitle(null))
            } +
            tracks.streams.filter { it.type == StreamType.Subtitle }.map { stream ->
                MqTvMenuEntry(
                    "$subtitleLabel: ${stream.label()}",
                    null,
                    stream.index == tracks.resolved.subtitleIndex,
                ) {
                    onAction(TvMovieAction.ChooseSubtitle(stream.index))
                }
            }
    MqTvMenu(stringResource(R.string.tv_movie_tracks), entries, onDismiss)
}

/** "2011 · 1 h 40 min · Comedy, Drama"; missing parts are left out. */
@Composable
private fun facts(movie: Video): String {
    val runtime =
        movie.duration.takeIf { it.isPositive() }?.toComponents { hours, minutes, _, _ ->
            if (hours > 0) {
                stringResource(R.string.tv_movie_runtime_hours, hours, minutes)
            } else {
                stringResource(R.string.tv_movie_runtime_minutes, minutes)
            }
        }
    val genres =
        movie.genres
            .take(3)
            .joinToString(", ")
            .ifEmpty { null }
    return listOfNotNull(movie.year?.toString(), runtime, genres).joinToString(" · ")
}

/** Cast and crew (#427): actors with their character, then the crew with their job; each opens their page (#432). */
@Composable
private fun PeopleRow(
    people: List<Person>,
    onOpen: (MediaId, String) -> Unit,
) {
    RowTitle(stringResource(R.string.tv_movie_cast))
    FirstPlace {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp), contentPadding = PaddingValues(vertical = 8.dp)) {
            items(people, key = { it.id.toString() + it.kind + it.role }, contentType = { "person" }) { person ->
                // Image buttons (#519): the photo under a scrim with the name and the role.
                MqTvImageButton(
                    person.name,
                    onClick = { onOpen(person.id, person.name) },
                    modifier = Modifier.width(PERSON_WIDTH).aspectRatio(PERSON_RATIO),
                    supporting = person.role ?: person.kind,
                ) { MqTvCover(person.artwork, MqTvIcons.Person) }
            }
        }
    }
}

@Composable
private fun SimilarRow(
    movies: List<Video>,
    onOpen: (MediaId) -> Unit,
) {
    RowTitle(stringResource(R.string.tv_movie_similar))
    FirstPlace {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp), contentPadding = PaddingValues(vertical = 8.dp)) {
            items(movies, key = { it.id.toString() }, contentType = { "poster" }) { movie ->
                MqTvPosterCard(
                    movie.title,
                    movie.artwork,
                    onClick = { onOpen(movie.id) },
                    modifier = Modifier.width(POSTER_WIDTH),
                    subtitle = movie.year?.toString(),
                    watched = movie.userData.played,
                )
            }
        }
    }
}

@Composable
private fun RowTitle(text: String) {
    Text(
        text,
        Modifier.padding(top = 24.dp).semantics { heading() },
        style = MaterialTheme.typography.titleLarge,
    )
}

private val PERSON_WIDTH = 140.dp
private const val PERSON_RATIO = 2 / 3f
private val POSTER_WIDTH = 150.dp
private val OVERVIEW_WIDTH = 560.dp
private val FACTS_WIDTH = 360.dp
private const val BACKDROP_WIDTH = 0.72f
private const val BLUR_WIDTH = 64
private const val BLUR_HEIGHT = 36
private const val SOFT_DIM = 0.72f
private const val SOFT_MILLIS = 400
