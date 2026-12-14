package io.github.kentprodan.mediatheq.feature.tv.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListPrefetchStrategy
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.requireDensity
import androidx.compose.ui.node.requireLayoutCoordinates
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.relocation.BringIntoViewModifierNode
import androidx.compose.ui.relocation.bringIntoView
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import io.github.kentprodan.mediatheq.core.data.GenreItem
import io.github.kentprodan.mediatheq.core.data.GenreRow
import io.github.kentprodan.mediatheq.core.data.HomeItems
import io.github.kentprodan.mediatheq.core.data.Mix
import io.github.kentprodan.mediatheq.core.data.TvCardScore
import io.github.kentprodan.mediatheq.core.data.TvCardStyle
import io.github.kentprodan.mediatheq.core.data.TvCarousel
import io.github.kentprodan.mediatheq.core.data.genreRows
import io.github.kentprodan.mediatheq.core.data.resumePosition
import io.github.kentprodan.mediatheq.core.data.tvRowId
import io.github.kentprodan.mediatheq.core.data.tvRowIds
import io.github.kentprodan.mediatheq.core.designsystem.tv.FocusMemory
import io.github.kentprodan.mediatheq.core.designsystem.tv.MqTvIcons
import io.github.kentprodan.mediatheq.core.designsystem.tv.component.MqTvButton
import io.github.kentprodan.mediatheq.core.designsystem.tv.component.MqTvCardStyle
import io.github.kentprodan.mediatheq.core.designsystem.tv.component.MqTvCarousel
import io.github.kentprodan.mediatheq.core.designsystem.tv.component.MqTvMenu
import io.github.kentprodan.mediatheq.core.designsystem.tv.component.MqTvMenuEntry
import io.github.kentprodan.mediatheq.core.designsystem.tv.component.MqTvMessage
import io.github.kentprodan.mediatheq.core.designsystem.tv.component.cardWidth
import io.github.kentprodan.mediatheq.core.designsystem.tv.focusMemory
import io.github.kentprodan.mediatheq.core.designsystem.tv.rememberFocusMemory
import io.github.kentprodan.mediatheq.core.model.Artist
import io.github.kentprodan.mediatheq.core.model.Artwork
import io.github.kentprodan.mediatheq.core.model.HomeSection
import io.github.kentprodan.mediatheq.core.model.MediaId
import io.github.kentprodan.mediatheq.core.model.Series
import io.github.kentprodan.mediatheq.core.model.Video
import io.github.kentprodan.mediatheq.core.model.VideoKind
import io.github.kentprodan.mediatheq.core.ui.tv.FirstPlace
import io.github.kentprodan.mediatheq.core.ui.tv.MqTvAlbumCard
import io.github.kentprodan.mediatheq.core.ui.tv.MqTvBackdrop
import io.github.kentprodan.mediatheq.core.ui.tv.MqTvPosterCard
import io.github.kentprodan.mediatheq.core.ui.tv.MqTvRowHeader
import io.github.kentprodan.mediatheq.core.ui.tv.POSTER_RATIO
import io.github.kentprodan.mediatheq.core.ui.tv.title
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.debounce
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/** Where a cover leads. */
data class TvHomeNavigation(
    val onOpenAlbum: (MediaId) -> Unit = {},
    val onOpenArtist: (MediaId) -> Unit = {},
    val onOpenPlaylist: (MediaId) -> Unit = {},
    /** Video (#431): a movie or series page, or a video played from where it was left. */
    val onOpenMovie: (MediaId) -> Unit = {},
    val onOpenSeries: (MediaId) -> Unit = {},
    val onPlayVideo: (MediaId, Duration) -> Unit = { _, _ -> },
)

@Composable
fun TvHomeRoute(
    navigation: TvHomeNavigation,
    /** The Music page's Home (#622). */
    music: Boolean = false,
    viewModel: TvHomeViewModel =
        hiltViewModel<TvHomeViewModel, TvHomeViewModel.Factory>(key = if (music) "music" else "home") {
            it.create(music)
        },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    TvHomeScreen(state, viewModel::onAction, navigation, music = music)
}

/**
 * Home on TV (#236): a column of rows of covers; in each row the focused card stays 30 % from the left. Select opens an
 * album, artist or playlist, or plays a track or mix; long-press (or the menu key) opens Play, Shuffle, Add to queue.
 */
@Composable
fun TvHomeScreen(
    state: TvHomeUiState,
    onAction: (TvHomeAction) -> Unit,
    navigation: TvHomeNavigation,
    modifier: Modifier = Modifier,
    /** The Music page's Home: it keeps its carousel. */
    music: Boolean = false,
) {
    when (state) {
        TvHomeUiState.Loading -> {
            Box(modifier.fillMaxSize())
        }

        is TvHomeUiState.Syncing -> {
            val progress =
                stringResource(R.string.tv_home_syncing_progress, state.fetched, state.total).takeIf { state.total > 0 }
            Message(
                stringResource(R.string.tv_home_syncing_title),
                stringResource(R.string.tv_home_syncing_body),
                modifier,
                progress,
            )
        }

        TvHomeUiState.Empty -> {
            Message(
                stringResource(R.string.tv_home_empty_title),
                stringResource(R.string.tv_home_empty_body),
                modifier,
            ) {
                onAction(TvHomeAction.Sync)
            }
        }

        is TvHomeUiState.Error -> {
            Message(
                stringResource(R.string.tv_home_error_title),
                stringResource(R.string.tv_home_error_body),
                modifier,
            ) {
                onAction(TvHomeAction.Sync)
            }
        }

        is TvHomeUiState.Content -> {
            Rows(state, onAction, navigation, modifier, music)
        }
    }
}

/** A cover's menu: what it acts on, the name it shows and the artist its Go to artist opens (#346). */
private data class Menu(
    val target: TvHomeTarget,
    val title: String,
    val artistId: MediaId? = null,
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Rows(
    state: TvHomeUiState.Content,
    onAction: (TvHomeAction) -> Unit,
    navigation: TvHomeNavigation,
    modifier: Modifier,
    music: Boolean,
) {
    val rows = state.rows
    val genreRows = state.genreRows
    val cardStyles = state.cardStyles
    val perScreen = state.cardsPerScreen
    val focus = rememberFocusMemory()
    var menu by remember { mutableStateOf<Menu?>(null) }
    var videoMenu by remember { mutableStateOf<Video?>(null) }
    // Immersive rows (#521): the focused card is written here by the cards but read only by the immersive layer of the
    // row that has the focus (after a pause, so moving along a row never flickers): a D-pad move recomposes the cards
    // it touches only.
    val focused = remember { HeroFocus() }
    val hero = rememberHero(focused)
    // The simple Home (owner 2026-12-14): no carousel, two large cards on top, then rows of small ones; the Music page
    // keeps its carousel until its own redesign.
    val showCarousel = music && state.carousel != TvCarousel.Off && state.featured.isNotEmpty()
    val cards =
        remember(
            focus,
            onAction,
            navigation,
            cardStyles,
            perScreen,
            state.immersiveRows,
            state.genreCardStyles,
            state.score,
        ) {
            Cards(
                focus,
                state.score,
                cardStyles,
                perScreen,
                state.immersiveRows,
                state.genreCardStyles,
                state.genreCardsPerScreen,
                onAction,
                navigation,
                onFocused = { focused.info = it },
                openVideoMenu = { videoMenu = it },
            ) { menu = it }
        }
    // Sections and genre rows (#431) in the order from Settings -> Home rows (#621).
    val merge = state.mergeNextUp
    val pair = remember(rows, merge) { topPair(rows, merge) }
    val ordered =
        remember(rows, genreRows, state.rowOrder, merge) {
            val onTop = if (merge) PAIR_SECTIONS else setOf(HomeSection.ContinueWatching)
            val bySection = rows.filterNot { it.section in onTop }.associateBy { tvRowId(it.section) }
            val byGenre = genreRows.associateBy { tvRowId(it.genre) }
            tvRowIds(rows.map { it.section }, genreRows.map { it.genre }, state.rowOrder)
                .mapNotNull { bySection[it] ?: byGenre[it] }
        }
    val immersive = state.immersiveRows
    val sectionRow: @Composable (TvHomeRow) -> Unit = { row ->
        val title = stringResource(row.section.title)
        if (row.section in immersive) {
            ImmersiveRow(row.section.name, title, focused, hero, focus) { with(cards) { row(row) } }
        } else {
            CardRow(title, focus, row.section.name, Modifier.rowFocus(focused, row.section.name)) {
                with(cards) { row(row) }
            }
        }
    }
    // The rows a screen below are kept composed even at rest (the grids' cache window, #507): the default prefetch
    // starts only once the column scrolls, so each Down composed the row coming in during the scroll's first frames.
    val list =
        rememberLazyListState(
            cacheWindow = remember { LazyLayoutCacheWindow(aheadFraction = 1f, behindFraction = 0.5f) },
        )
    val density = LocalDensity.current
    val scrolling =
        remember(density) { minimalScroll(with(density) { ROW_HEADER.toPx() }, with(density) { PEEK.toPx() }) }
    // The guideline's overscan margin top and bottom (#606); an immersive carousel goes edge to edge.
    val top = if (showCarousel && state.carousel == TvCarousel.Immersive) 0.dp else SAFE_VERTICAL
    CompositionLocalProvider(LocalBringIntoViewSpec provides scrolling) {
        LazyColumn(
            modifier.fillMaxSize(),
            state = list,
            contentPadding =
                PaddingValues(
                    top = top,
                    bottom = SAFE_VERTICAL,
                ),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            if (showCarousel) {
                item(key = "featured", contentType = "featured") {
                    // Coming back up to Play brings the whole slide back with the top margin, not only the button.
                    FeaturedCarousel(
                        state,
                        focus,
                        onAction,
                        navigation,
                        Modifier.rowFocus(focused, FEATURED_KEY).showsWholeRow(0.dp, above = top),
                    )
                }
            }
            pair?.let { row ->
                item(key = "pair", contentType = "pair") {
                    CardRow(
                        stringResource(row.section.title),
                        focus,
                        row.section.name,
                        Modifier.rowFocus(focused, row.section.name),
                    ) { with(cards) { pair(row) } }
                }
            }
            items(
                ordered,
                key = { (it as? TvHomeRow)?.section?.name ?: "genre/${(it as GenreRow).genre}" },
                contentType = { "row" },
            ) { row ->
                when (row) {
                    is TvHomeRow -> {
                        sectionRow(row)
                    }

                    is GenreRow -> {
                        CardRow(
                            row.genre,
                            focus,
                            "genre/${row.genre}",
                            Modifier.rowFocus(focused, "genre/${row.genre}"),
                        ) {
                            with(cards) { genre(row) }
                        }
                    }
                }
            }
        }
    }
    // The carousel or the first card on the first visit, the one focused last when coming back from a detail page.
    LaunchedEffect(Unit) {
        // Lazy rows compose their cards when laid out, after this effect starts: wait for that frame.
        withFrameNanos {}
        if (showCarousel) {
            focus.restore(FEATURED_KEY)
        } else {
            (listOfNotNull(pair) + rows).firstNotNullOfOrNull(::firstKey)?.let(focus::restore)
        }
    }
    menu?.let { shown -> CoverMenu(shown, onAction, navigation.onOpenArtist) { menu = null } }
    videoMenu?.let { video -> ResumeMenu(video, onAction, navigation) { videoMenu = null } }
}

/** A titled row of cards. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CardRow(
    title: String,
    focus: FocusMemory,
    /** The row's focus keys up to their last '/': the card it left is focused again when focus comes back. */
    group: String,
    modifier: Modifier = Modifier,
    content: LazyListScope.() -> Unit,
) {
    // 16 dp from the title to the cards (#606): 4 here and the row's 12 dp, which leaves room for the focus scale.
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        MqTvRowHeader(title, Modifier.padding(horizontal = EDGE))
        // Focus coming back into a row lands on the card it left (the column position is kept).
        FirstPlace(EDGE) {
            // While Home is idle, the row below is composed with all the cards it shows (#700): moving down then finds
            // it ready instead of composing them in the first frames of the scroll (35-75 ms on the Streamer). The
            // count belongs to the nested row's state: on the column it did nothing.
            val row = rememberLazyListState(prefetchStrategy = remember { LazyListPrefetchStrategy(ROW_PREFETCH) })
            LazyRow(
                Modifier.fillMaxWidth().focusProperties { onEnter = { focus.restoreIn(group) } },
                state = row,
                contentPadding = PaddingValues(horizontal = EDGE, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                content = content,
            )
        }
    }
}

/** A card's key in the focus memory: by item, so a row that changes while a detail page is open still finds it. */
private fun focusKey(
    row: TvHomeRow,
    item: Any,
): String = "${row.section.name}/$item"

private fun firstKey(row: TvHomeRow): String? =
    when (val items = row.items) {
        is HomeItems.Albums -> items.albums.firstOrNull()?.id
        is HomeItems.Artists -> items.artists.firstOrNull()?.id
        is HomeItems.Playlists -> items.playlists.firstOrNull()?.id
        is HomeItems.Tracks -> items.tracks.firstOrNull()?.id
        is HomeItems.Shortcuts -> Mix.Tracks
        is HomeItems.Videos -> items.videos.firstOrNull()?.id
    }?.let { focusKey(row, it) }

/** The cards of one row, by what the section holds. */
private class Cards(
    val focus: FocusMemory,
    val scoreKind: TvCardScore,
    val cardStyles: Map<HomeSection, TvCardStyle>,
    val perScreen: Map<HomeSection, Int>,
    val immersive: Set<HomeSection>,
    val genreStyles: Map<String, TvCardStyle>,
    val genrePerScreen: Map<String, Int>,
    val onAction: (TvHomeAction) -> Unit,
    val navigation: TvHomeNavigation,
    val onFocused: (HeroInfo?) -> Unit,
    val openVideoMenu: (Video) -> Unit,
    val openMenu: (Menu) -> Unit,
) {
    /** The row's variant from Settings (#518), else [default]. */
    fun style(
        row: TvHomeRow,
        default: MqTvCardStyle,
    ): MqTvCardStyle = cardStyles[row.section]?.let { MqTvCardStyle.valueOf(it.name) } ?: default

    /** How many of the row's cards fit on screen from Settings (#604): Compact cards only (owner 2026-11-28). */
    fun count(
        row: TvHomeRow,
        style: MqTvCardStyle,
    ): Int? = perScreen[row.section]?.takeIf { style == MqTvCardStyle.Compact }

    /** The row's card width (#604): [count] from Settings, else the variant's own. */
    fun width(
        row: TvHomeRow,
        style: MqTvCardStyle,
    ): Dp = count(row, style)?.let(::cardWidth) ?: style.width

    fun LazyListScope.row(row: TvHomeRow) {
        val standard = style(row, MqTvCardStyle.Standard)
        val standardWidth = width(row, standard)
        when (val items = row.items) {
            is HomeItems.Albums -> {
                itemsIndexed(items.albums, key = { _, it -> it.id.toString() }) { index, album ->
                    Card(
                        focusKey(row, album.id),
                        album.title,
                        album.artwork,
                        names(album.albumArtists),
                        Menu(TvHomeTarget.Album(album.id), album.title, album.albumArtists.firstOrNull()?.id),
                        style = standard,
                        width = standardWidth,
                    ) { navigation.onOpenAlbum(album.id) }
                }
            }

            is HomeItems.Artists -> {
                itemsIndexed(items.artists, key = { _, it -> it.id.toString() }) { index, artist ->
                    Card(
                        focusKey(row, artist.id),
                        artist.name,
                        artist.artwork,
                        null,
                        Menu(TvHomeTarget.Artist(artist.id), artist.name),
                        MqTvIcons.Person,
                        standard,
                        standardWidth,
                    ) { navigation.onOpenArtist(artist.id) }
                }
            }

            is HomeItems.Playlists -> {
                itemsIndexed(items.playlists, key = { _, it -> it.id.toString() }) { index, playlist ->
                    Card(
                        focusKey(row, playlist.id),
                        playlist.name,
                        playlist.artwork,
                        null,
                        Menu(TvHomeTarget.Playlist(playlist.id), playlist.name),
                        style = standard,
                        width = standardWidth,
                    ) { navigation.onOpenPlaylist(playlist.id) }
                }
            }

            is HomeItems.Tracks -> {
                itemsIndexed(items.tracks, key = { _, it -> it.id.toString() }) { index, track ->
                    Card(
                        focusKey(row, track.id),
                        track.title,
                        track.artwork,
                        names(track.artists),
                        Menu(TvHomeTarget.Song(track), track.title, track.artists.firstOrNull()?.id),
                        style = standard,
                        width = standardWidth,
                    ) { onAction(TvHomeAction.PlayTracks(items.tracks, index)) }
                }
            }

            is HomeItems.Shortcuts -> {
                val mixes = listOf(Mix.Tracks, Mix.Albums) + items.decades.map(Mix::Decade)
                itemsIndexed(mixes, key = { _, it -> it.toString() }) { index, mix ->
                    val (title, icon) =
                        when (mix) {
                            Mix.Tracks -> {
                                stringResource(R.string.tv_home_track_mix) to MqTvIcons.Shuffle
                            }

                            Mix.Albums -> {
                                stringResource(R.string.tv_home_album_mix) to MqTvIcons.Library
                            }

                            is Mix.Decade -> {
                                stringResource(R.string.tv_home_decade_mix, mix.startYear) to
                                    MqTvIcons.Radio
                            }
                        }
                    Card(
                        focusKey(row, mix),
                        title,
                        null,
                        null,
                        null,
                        icon,
                        style(row, MqTvCardStyle.Compact),
                        width(row, style(row, MqTvCardStyle.Compact)),
                    ) { onAction(TvHomeAction.PlayMix(mix)) }
                }
            }

            is HomeItems.Videos -> {
                val plays = row.section == HomeSection.ContinueWatching || row.section == HomeSection.NextUp
                itemsIndexed(items.videos, key = { _, it -> it.id.toString() }) { _, video ->
                    VideoCard(row, video, items.wide, plays)
                }
            }
        }
    }

    /** The two large cards on top (owner 2026-12-14): the title over the picture, Select plays. */
    fun LazyListScope.pair(row: TvHomeRow) {
        val videos = (row.items as? HomeItems.Videos)?.videos.orEmpty()
        itemsIndexed(videos, key = { _, it -> it.id.toString() }) { _, video ->
            VideoCard(row, video, stills = true, plays = true, large = true)
        }
    }

    /**
     * A genre row (#431): posters, or the variant and size from Settings (#621), a wide one with the backdrop; Select
     * opens the movie or the series.
     */
    fun LazyListScope.genre(row: GenreRow) {
        val style = genreStyles[row.genre]?.let { MqTvCardStyle.valueOf(it.name) } ?: MqTvCardStyle.Standard
        val width =
            genrePerScreen[row.genre]?.takeIf { style == MqTvCardStyle.Compact }?.let(::cardWidth)
                ?: if (style.wide) style.width else POSTER_CARD
        itemsIndexed(row.items, key = { _, it -> it.id.toString() }) { _, item ->
            val movie = (item as? GenreItem.Movie)?.video
            val series = (item as? GenreItem.Show)?.series
            MqTvPosterCard(
                movie?.title ?: series?.title.orEmpty(),
                if (style.wide) {
                    movie?.let { it.thumb ?: it.backdrop ?: it.artwork } ?: series?.let { it.backdrop ?: it.artwork }
                } else {
                    movie?.artwork ?: series?.artwork
                },
                onClick = { if (movie != null) navigation.onOpenMovie(movie.id) else navigation.onOpenSeries(item.id) },
                modifier =
                    Modifier
                        .focusMemory(focus, "genre/${row.genre}/${item.id}")
                        .onFocusChanged {
                            if (it.isFocused) onFocused(movie?.let(::heroInfo) ?: series?.let(::heroInfo))
                        },
                subtitle =
                    listOfNotNull(
                        (movie?.year ?: series?.year)?.toString(),
                        score(
                            scoreKind,
                            movie?.criticRating ?: series?.criticRating,
                            movie?.communityRating ?: series?.communityRating,
                        ),
                    ).joinToString(" · ").ifEmpty { null },
                watched = (movie?.userData ?: series?.userData)?.played == true,
                placeholder = if (movie != null) MqTvIcons.Movie else MqTvIcons.Series,
                aspectRatio = if (style.wide) 16f / 9f else POSTER_RATIO,
                style = style,
                width = width,
            )
        }
    }

    @Composable
    private fun Card(
        key: String,
        title: String,
        artwork: Artwork?,
        subtitle: String?,
        menu: Menu?,
        placeholder: ImageVector = MqTvIcons.MusicNote,
        style: MqTvCardStyle = MqTvCardStyle.Standard,
        width: Dp = style.width,
        onClick: () -> Unit,
    ) {
        val open = menu?.let { { openMenu(it) } }
        MqTvAlbumCard(
            title,
            artwork,
            onClick,
            Modifier
                .focusMemory(focus, key)
                .onFocusChanged { if (it.isFocused) onFocused(HeroInfo(title, subtitle, artwork)) }
                .onPreviewKeyEvent { event ->
                    // The remote's menu key does what a long-press does.
                    val isMenu = event.key == Key.Menu && open != null
                    if (isMenu && event.type == KeyEventType.KeyUp) open?.invoke()
                    isMenu
                },
            subtitle = subtitle,
            placeholder = placeholder,
            onLongClick = open,
            style = style,
            width = width,
        )
    }

    private fun names(artists: List<Artist>): String? = artists.joinToString { it.name }.ifEmpty { null }

    /**
     * A movie or episode (#431): wide stills with progress and the time left for Continue watching and Next up (Select
     * plays), posters for new movies, one card per series for new episodes (Select opens the page).
     */
    @Composable
    private fun VideoCard(
        row: TvHomeRow,
        video: Video,
        stills: Boolean,
        plays: Boolean,
        /** The pair on top: two Compact 16:9 cards across, whatever the row's settings. */
        large: Boolean = false,
    ) {
        // The row's variant (#518): 16:9 stills as Wide classic, posters as Standard; a wide choice shows the backdrop.
        val cardStyle =
            if (large) {
                MqTvCardStyle.Compact
            } else {
                style(
                    row,
                    if (stills) MqTvCardStyle.WideClassic else MqTvCardStyle.Standard,
                )
            }
        // An immersive row shows 16:9 pictures (#601), four across unless the row says otherwise.
        val immersiveRow = row.section in immersive && !large
        val wide = cardStyle.wide || immersiveRow || large
        // A wide variant keeps its own width: half of it is the picture, the rest its text.
        val size =
            when {
                large -> cardWidth(2)
                immersiveRow && !cardStyle.wide && count(row, cardStyle) == null -> cardWidth(4)
                else -> width(row, cardStyle)
            }
        val episode = video.kind == VideoKind.Episode
        val newCount = video.seriesId?.let { row.newEpisodes[it] }
        val title = if (episode) video.seriesName ?: video.title else video.title
        val left = (video.duration - video.resumePosition()).takeIf { video.resumePosition() > Duration.ZERO }
        val subtitle =
            when {
                newCount != null && newCount > 1 -> {
                    pluralStringResource(
                        R.plurals.tv_home_new_episodes,
                        newCount,
                        newCount,
                    )
                }

                left != null -> {
                    // An episode says which one, like Next up: "S2 · E5 · 34 min left".
                    val time = stringResource(R.string.tv_home_time_left, left.inWholeMinutes.coerceAtLeast(1))
                    if (episode) "${episodeLabel(video)} · $time" else time
                }

                episode -> {
                    episodeLabel(video)
                }

                else -> {
                    listOfNotNull(video.year?.toString(), score(scoreKind, video.criticRating, video.communityRating))
                        .joinToString(" · ")
                        .ifEmpty { null }
                }
            }
        // Continue watching cards have a menu (#431): long-press or the remote's menu key.
        val open =
            { openVideoMenu(video) }.takeIf {
                row.section == HomeSection.ContinueWatching && video.resumePosition() > Duration.ZERO
            }
        MqTvPosterCard(
            title,
            // A wide card shows the 16:9 thumb with the title art (#605), else the backdrop.
            if (wide) video.thumb ?: video.backdrop ?: video.artwork else video.artwork,
            onClick = {
                when {
                    plays -> navigation.onPlayVideo(video.id, video.resumePosition())
                    episode -> video.seriesId?.let(navigation.onOpenSeries)
                    else -> navigation.onOpenMovie(video.id)
                }
            },
            modifier =
                Modifier
                    .focusMemory(focus, focusKey(row, video.id))
                    .onFocusChanged { if (it.isFocused) onFocused(heroInfo(video)) }
                    .onPreviewKeyEvent { event ->
                        val isMenu = event.key == Key.Menu && open != null
                        if (isMenu && event.type == KeyEventType.KeyUp) open?.invoke()
                        isMenu
                    },
            subtitle = subtitle,
            progress = video.userData.playedPercentage?.let { (it / 100).toFloat() },
            placeholder = if (episode) MqTvIcons.Series else MqTvIcons.Movie,
            aspectRatio = if (wide) 16f / 9f else POSTER_RATIO,
            onLongClick = open,
            style = cardStyle,
            width = size,
        )
    }
}

@Composable
private fun CoverMenu(
    menu: Menu,
    onAction: (TvHomeAction) -> Unit,
    onOpenArtist: (MediaId) -> Unit,
    onDismiss: () -> Unit,
) = MqTvMenu(
    menu.title,
    listOfNotNull(
        MqTvMenuEntry(
            stringResource(R.string.tv_home_play),
            MqTvIcons.Play,
        ) { onAction(TvHomeAction.Play(menu.target)) },
        MqTvMenuEntry(stringResource(R.string.tv_home_shuffle), MqTvIcons.Shuffle) {
            onAction(TvHomeAction.Play(menu.target, shuffle = true))
        },
        MqTvMenuEntry(stringResource(R.string.tv_home_add_to_queue), MqTvIcons.Add) {
            onAction(TvHomeAction.AddToQueue(menu.target))
        },
        menu.artistId?.let { artist ->
            MqTvMenuEntry(stringResource(R.string.tv_home_go_to_artist), MqTvIcons.Person) { onOpenArtist(artist) }
        },
    ),
    onDismiss,
)

/** A Continue watching card's menu (#431): its page, or out of the row. */
@Composable
private fun ResumeMenu(
    video: Video,
    onAction: (TvHomeAction) -> Unit,
    navigation: TvHomeNavigation,
    onDismiss: () -> Unit,
) {
    val episode = video.kind == VideoKind.Episode
    MqTvMenu(
        if (episode) video.seriesName ?: video.title else video.title,
        listOfNotNull(
            if (episode) {
                video.seriesId?.let { series ->
                    MqTvMenuEntry(stringResource(R.string.tv_home_go_to_series), MqTvIcons.Series) {
                        navigation.onOpenSeries(series)
                    }
                }
            } else {
                MqTvMenuEntry(stringResource(R.string.tv_home_go_to_movie), MqTvIcons.Movie) {
                    navigation.onOpenMovie(video.id)
                }
            },
            MqTvMenuEntry(stringResource(R.string.tv_home_remove_from_resume), null) {
                onAction(TvHomeAction.RemoveFromResume(video.id))
            },
        ),
        onDismiss,
    )
}

/** A state without rows: a title, a line, the sync progress or a Sync now button. */
@Composable
private fun Message(
    title: String,
    body: String,
    modifier: Modifier,
    progress: String? = null,
    onSync: (() -> Unit)? = null,
) = MqTvMessage(
    title,
    body,
    modifier,
    progress,
    onSync?.let { stringResource(R.string.tv_home_sync_now) },
    onSync ?: {},
)

// The screen's start margin: with the menu's 56 dp the first card sits 104 dp in, clear of the collapsed rail.
private val EDGE = 48.dp

// The guideline's overscan margin at the top and bottom (27-28 dp).
private val SAFE_VERTICAL = 28.dp

/** What the hero shows for a card (#504): any card, so the top of Home is never empty. */
private data class HeroInfo(
    val title: String,
    val facts: String?,
    /** A video's backdrop, else the card's own picture. */
    val backdrop: Artwork?,
)

private fun heroInfo(video: Video): HeroInfo {
    val episode = video.kind == VideoKind.Episode
    val facts =
        listOfNotNull(
            if (episode) episodeLabel(video) + " · " + video.title else video.year?.toString(),
            video.officialRating,
            video.genres
                .take(2)
                .joinToString(", ")
                .ifEmpty { null },
        ).joinToString(" · ").ifEmpty { null }
    return HeroInfo(
        if (episode) video.seriesName ?: video.title else video.title,
        facts,
        video.backdrop ?: video.artwork,
    )
}

private fun heroInfo(series: Series): HeroInfo =
    HeroInfo(
        series.title,
        listOfNotNull(
            series.year?.toString(),
            series.genres
                .take(2)
                .joinToString(", ")
                .ifEmpty { null },
        ).joinToString(" · ")
            .ifEmpty { null },
        series.backdrop ?: series.artwork,
    )

/** The card and the row last focused (#521); only the immersive layers read them. */
@Stable
private class HeroFocus {
    var info by mutableStateOf<HeroInfo?>(null)
    var row by mutableStateOf<String?>(null)
}

/**
 * The focused row and card once they rested for [HERO_DELAY], debounced together so a row never shows the card of the
 * row the focus left; the state is read only by the immersive layers.
 */
@OptIn(FlowPreview::class)
@Composable
private fun rememberHero(focus: HeroFocus): State<Pair<String?, HeroInfo?>> =
    produceState<Pair<String?, HeroInfo?>>(null to null, focus) {
        snapshotFlow { focus.row to focus.info }.debounce(HERO_DELAY).collect { value = it }
    }

/**
 * Home scrolls as little as it can (#601, the guideline's immersive list motion): a focused card's row comes into view
 * with its title ([header] above the card) and, below it, [peek] of the next row (its title and the top of its cards),
 * so the row lands at the bottom when going down and at the top when going up. Nothing is pinned: the carousel scrolls
 * away as the rows come up.
 */
private fun minimalScroll(
    header: Float,
    peek: Float,
) = object : BringIntoViewSpec {
    override fun calculateScrollDistance(
        offset: Float,
        size: Float,
        containerSize: Float,
    ): Float {
        val leading = offset - header
        val trailing = offset + size + peek - containerSize
        return when {
            leading < 0 -> leading

            // Never past the row's own top: a row taller than the room left keeps its title in view.
            trailing > 0 -> minOf(trailing, leading)

            else -> 0f
        }
    }
}

// The row title and its padding above the cards, kept in view with the cards.
private val ROW_HEADER = 70.dp

// How much of the next row shows under the focused one: the gap, its title and a thin strip of its cards (#713).
private val PEEK = 90.dp

/**
 * A card asking to be shown brings its whole immersive row instead (#521), so the details above the cards stay on screen,
 * at least [height] tall: a row that is about to grow scrolls once, to where it ends up, while it grows.
 */
private fun Modifier.showsWholeRow(
    height: Dp,
    above: Dp = 0.dp,
): Modifier = this then WholeRowElement(height, above)

/** [above]: room over the row brought along too, like the list's top margin over the first item. */
private data class WholeRowElement(
    val height: Dp,
    val above: Dp,
) : ModifierNodeElement<WholeRowNode>() {
    override fun create() = WholeRowNode(height, above)

    override fun update(node: WholeRowNode) {
        node.height = height
        node.above = above
    }
}

private class WholeRowNode(
    var height: Dp,
    var above: Dp,
) : Modifier.Node(),
    BringIntoViewModifierNode {
    override suspend fun bringIntoView(
        childCoordinates: LayoutCoordinates,
        boundsProvider: () -> Rect?,
    ) {
        // minimalScroll keeps the row header above a request: start it that far into the row, the row's top is its own.
        val (header, least) = with(requireDensity()) { ROW_HEADER.toPx() to height.toPx() }
        val margin = with(requireDensity()) { above.toPx() }
        bringIntoView {
            val size = requireLayoutCoordinates().size.toSize()
            Rect(0f, header - margin, size.width, header + maxOf(size.height, least))
        }
    }
}

/** Marks the row that has the focus (#521), so only its immersive layer shows; read only by that layer. */
private fun Modifier.rowFocus(
    focused: HeroFocus,
    key: String,
): Modifier = onFocusChanged { if (it.hasFocus) focused.row = key }

/**
 * An immersive list (#521, Google TV guidelines): a plain row until it gets the focus, then it grows (#601) to show the
 * focused card's 16:9 backdrop aligned top right under a cinematic scrim and its details, revealed once the focus
 * rests, with its cards low and the next row peeking below.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ImmersiveRow(
    key: String,
    title: String,
    focused: HeroFocus,
    hero: State<Pair<String?, HeroInfo?>>,
    focus: FocusMemory,
    content: LazyListScope.() -> Unit,
) {
    // Open while it is the last focused row, so the focus going to the menu leaves it as it is (#714).
    val open = focused.row == key
    Box(
        Modifier
            .fillMaxWidth()
            .animateContentSize(tween(GROW_MILLIS))
            .then(if (open) Modifier.height(IMMERSIVE_ROW_HEIGHT) else Modifier)
            .rowFocus(focused, key)
            .showsWholeRow(IMMERSIVE_ROW_HEIGHT),
    ) {
        // Hidden at once when the focus leaves the row, shown only after it rested on a card here.
        val info = hero.value.takeIf { (row) -> row == key && focused.row == key }?.second
        // The last info stays while it fades out.
        val shown = remember { mutableStateOf(info) }
        if (info != null) shown.value = info
        val reveal = fadeIn(tween(REVEAL_MILLIS))
        val hide = fadeOut(tween(REVEAL_MILLIS))
        AnimatedVisibility(info != null, Modifier.matchParentSize(), reveal, hide) {
            Box(Modifier.fillMaxSize()) {
                MqTvBackdrop(
                    shown.value?.backdrop,
                    Modifier.align(Alignment.TopEnd).fillMaxWidth(BACKDROP_WIDTH).aspectRatio(16f / 9f),
                ) {}
            }
        }
        // The details sit just above the row's title, like the guideline's immersive list, not at the top of the row.
        Column(Modifier.align(Alignment.BottomStart)) {
            // Gone at once when the focus leaves: fading, it would hold the shrinking row open.
            AnimatedVisibility(info != null, enter = reveal, exit = ExitTransition.None) {
                shown.value?.let { Details(it, Modifier.padding(start = EDGE, bottom = 16.dp)) }
            }
            CardRow(title, focus, key, content = content)
        }
    }
}

private const val GROW_MILLIS = 250

/** The immersive row's details: the focused card's title and facts, no overview (owner, #715). */
@Composable
private fun Details(
    info: HeroInfo,
    modifier: Modifier,
) {
    Column(modifier.widthIn(max = 640.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(info.title, style = MaterialTheme.typography.headlineSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
        info.facts?.let {
            Text(
                it,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * The featured carousel (#521): Card is an inset rounded card, Immersive spans the top of Home. Each slide shows its
 * picture under a scrim with the section as overline, the title, a short description and Play.
 */
@Composable
private fun FeaturedCarousel(
    state: TvHomeUiState.Content,
    focus: FocusMemory,
    onAction: (TvHomeAction) -> Unit,
    navigation: TvHomeNavigation,
    modifier: Modifier,
) {
    val immersive = state.carousel == TvCarousel.Immersive
    MqTvCarousel(
        state.featured.size,
        if (immersive) {
            modifier.fillMaxWidth().height(IMMERSIVE_CAROUSEL_HEIGHT)
        } else {
            modifier
                .padding(horizontal = EDGE)
                .fillMaxWidth()
                .height(CARD_CAROUSEL_HEIGHT)
                .clip(RoundedCornerShape(16.dp))
        },
    ) { index ->
        val item = state.featured[index]
        val slide = slideOf(item)
        MqTvBackdrop(slide.picture, Modifier.fillMaxSize()) {}
        Column(
            Modifier
                .align(Alignment.BottomStart)
                .padding(start = if (immersive) EDGE else 32.dp, bottom = 32.dp, end = 32.dp)
                .widthIn(max = 640.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                stringResource((state.slideSections[item.id] ?: state.featuredSection).title),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                slide.title,
                style = MaterialTheme.typography.headlineMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            slide.description?.let {
                Text(it, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            MqTvButton(
                stringResource(R.string.tv_home_play),
                {
                    when (item) {
                        is Featured.Movie -> navigation.onPlayVideo(item.video.id, item.video.resumePosition())
                        is Featured.AlbumItem -> onAction(TvHomeAction.Play(TvHomeTarget.Album(item.id)))
                        is Featured.PlaylistItem -> onAction(TvHomeAction.Play(TvHomeTarget.Playlist(item.id)))
                    }
                },
                Modifier.padding(top = 8.dp).focusMemory(focus, FEATURED_KEY),
                icon = MqTvIcons.Play,
            )
        }
    }
}

/** What a slide shows. */
private data class Slide(
    val title: String,
    val description: String?,
    val picture: Artwork?,
)

private fun slideOf(item: Featured): Slide =
    when (item) {
        is Featured.Movie -> {
            val info = heroInfo(item.video)
            Slide(info.title, item.video.overview ?: info.facts, info.backdrop)
        }

        is Featured.AlbumItem -> {
            Slide(
                item.album.title,
                item.album.albumArtists
                    .joinToString { it.name }
                    .ifEmpty { null },
                item.album.artwork,
            )
        }

        is Featured.PlaylistItem -> {
            Slide(item.playlist.name, null, item.playlist.artwork)
        }
    }

/** The carousel's Play in the focus memory: the first visit starts there. */
private const val FEATURED_KEY = "featured"

private val CARD_CAROUSEL_HEIGHT = 300.dp
private val IMMERSIVE_CAROUSEL_HEIGHT = 400.dp
private val IMMERSIVE_ROW_HEIGHT = 420.dp
private const val BACKDROP_WIDTH = 0.66f
private const val REVEAL_MILLIS = 300

/** "S2 · E5", or nothing known. */
private fun episodeLabel(video: Video): String =
    listOfNotNull(video.seasonNumber?.let { "S$it" }, video.episodeNumber?.let { "E$it" }).joinToString(" · ")

// Guideline card width (#507): 6 posters per screen, 20 dp apart; the wide variants size themselves (#518).
private val POSTER_CARD = 124.dp
private val HERO_DELAY = 500.milliseconds

// Cards of a row composed ahead: the most a row shows (six per screen) plus the one peeking.
private const val ROW_PREFETCH = 7

/** Continue watching and Next up, the two large cards on top. */
private val PAIR_SECTIONS = setOf(HomeSection.ContinueWatching, HomeSection.NextUp)

/**
 * The pair on top (owner 2026-12-14): Continue watching, then Next up, one card per series (the one to watch now);
 * null when both are empty or hidden.
 */
internal fun topPair(
    rows: List<TvHomeRow>,
    merge: Boolean = true,
): TvHomeRow? {
    fun videos(section: HomeSection) =
        (rows.firstOrNull { it.section == section }?.items as? HomeItems.Videos)?.videos.orEmpty()
    val next = if (merge) videos(HomeSection.NextUp) else emptyList()
    val videos = (videos(HomeSection.ContinueWatching) + next).distinctBy { it.seriesId ?: it.id }
    if (videos.isEmpty()) return null
    return TvHomeRow(HomeSection.ContinueWatching, HomeItems.Videos(videos, wide = true))
}

/**
 * The score under a card (owner 2026-12-14): the critics' as a tomato (Rotten Tomatoes) or the public one as "IMDb 7.2";
 * the other one when the chosen one is missing.
 */
internal fun score(
    kind: TvCardScore,
    critic: Int?,
    community: Double?,
): String? {
    val tomato = critic?.let { "\uD83C\uDF45 $it%" }
    val imdb = community?.takeIf { it > 0 }?.let { "IMDb ${String.format(java.util.Locale.ROOT, "%.1f", it)}" }
    return when (kind) {
        TvCardScore.Critics -> tomato ?: imdb
        TvCardScore.Public -> imdb ?: tomato
        TvCardScore.Off -> null
    }
}
