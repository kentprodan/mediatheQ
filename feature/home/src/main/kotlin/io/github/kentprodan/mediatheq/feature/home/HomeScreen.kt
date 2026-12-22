package io.github.kentprodan.mediatheq.feature.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.kentprodan.mediatheq.core.common.MqError
import io.github.kentprodan.mediatheq.core.data.HomeItems
import io.github.kentprodan.mediatheq.core.data.SyncStatus
import io.github.kentprodan.mediatheq.core.designsystem.component.MqCarouselItem
import io.github.kentprodan.mediatheq.core.designsystem.component.MqCoverCarousel
import io.github.kentprodan.mediatheq.core.designsystem.component.MqEmptyState
import io.github.kentprodan.mediatheq.core.designsystem.component.bottomBarsPadding
import io.github.kentprodan.mediatheq.core.designsystem.component.plusBottomBars
import io.github.kentprodan.mediatheq.core.designsystem.icon.MqIcons
import io.github.kentprodan.mediatheq.core.designsystem.theme.MediatheqSizes
import io.github.kentprodan.mediatheq.core.designsystem.theme.MediatheqSpacing
import io.github.kentprodan.mediatheq.core.model.Album
import io.github.kentprodan.mediatheq.core.model.AppMode
import io.github.kentprodan.mediatheq.core.model.HomeDisplay
import io.github.kentprodan.mediatheq.core.model.HomeKind
import io.github.kentprodan.mediatheq.core.model.HomeSection
import io.github.kentprodan.mediatheq.core.model.HomeSectionSettings
import io.github.kentprodan.mediatheq.core.model.MediaId
import io.github.kentprodan.mediatheq.core.model.ProviderKind
import io.github.kentprodan.mediatheq.core.model.Track
import io.github.kentprodan.mediatheq.core.ui.AlbumCard
import io.github.kentprodan.mediatheq.core.ui.ArtistCard
import io.github.kentprodan.mediatheq.core.ui.DownloadMenuItem
import io.github.kentprodan.mediatheq.core.ui.FavoriteMenuItem
import io.github.kentprodan.mediatheq.core.ui.LocalMediaListStyle
import io.github.kentprodan.mediatheq.core.ui.NothingDownloaded
import io.github.kentprodan.mediatheq.core.ui.PlaylistCard
import io.github.kentprodan.mediatheq.core.ui.ProviderPickerDialog
import io.github.kentprodan.mediatheq.core.ui.QueueMenuItems
import io.github.kentprodan.mediatheq.core.ui.TrackRow
import io.github.kentprodan.mediatheq.core.ui.label
import io.github.kentprodan.mediatheq.core.ui.title
import kotlin.time.Duration
import io.github.kentprodan.mediatheq.core.ui.R as UiR

/** Where Home opens things. */
data class HomeNavigation(
    val onOpenAlbum: (MediaId) -> Unit = {},
    /** An album opened from a section's card (#418): the card is named so its cover flies back to it. */
    val onOpenAlbumFrom: (MediaId, String) -> Unit = { id, _ -> onOpenAlbum(id) },
    val onOpenArtist: (MediaId) -> Unit = {},
    val onOpenArtistFrom: (MediaId, String) -> Unit = { id, _ -> onOpenArtist(id) },
    val onOpenPlaylist: (MediaId) -> Unit = {},
    val onOpenSettings: () -> Unit = {},
    /** The servers and their sync, from the profile menu (#536). */
    val onOpenServers: () -> Unit = {},
    /** The search app bar (#533): the Search tab when it is in the navigation, else Search over Home. */
    val onOpenSearch: () -> Unit = {},
    val onOpenDownloads: () -> Unit = {},
    /** A section's full list (#183); `null` (the settings preview) leaves headers untappable. */
    val onOpenSection: ((HomeSection) -> Unit)? = null,
    /** Plays a movie or an episode from where it was left (#275). */
    val onPlayVideo: (MediaId, Duration) -> Unit = { _, _ -> },
    val onOpenMovie: (MediaId) -> Unit = {},
    val onOpenSeries: (MediaId) -> Unit = {},
    /** Add profile (#443): signs in another user, as Settings -> Manage media providers does. */
    val onAddProfile: (ProviderKind) -> Unit = {},
)

@Composable
internal fun HomeRoute(
    navigation: HomeNavigation,
    viewModel: HomeViewModel = hiltViewModel(),
    profilesViewModel: ProfilesViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val mode by viewModel.modeToggle.collectAsStateWithLifecycle()
    val profiles by profilesViewModel.profiles.collectAsStateWithLifecycle()
    var profilesOpen by rememberSaveable { mutableStateOf(false) }
    var picking by rememberSaveable { mutableStateOf(false) }
    HomeScreen(
        state,
        viewModel::onAction,
        navigation,
        mode = mode,
        profile = profiles.firstOrNull { it.active }?.userName,
        onOpenProfiles = { profilesOpen = true },
    )
    if (profilesOpen) {
        ProfilesSheet(
            profiles,
            onSwitch = { profilesViewModel.switchTo(it.id) },
            onAdd = {
                profilesOpen = false
                picking = true
            },
        ) { profilesOpen = false }
    }
    if (picking) {
        ProviderPickerDialog(
            onPick = {
                picking = false
                navigation.onAddProfile(it)
            },
        ) { picking = false }
    }
}

/**
 * Stateless Home tab: a search app bar (the mode and profile menus in it), the chosen sections (#127) in their order
 * and display, and the Shuffle all / mixes FAB menu (#533).
 */
@Composable
fun HomeScreen(
    state: HomeUiState,
    onAction: (HomeAction) -> Unit,
    navigation: HomeNavigation,
    modifier: Modifier = Modifier,
    /** The mode menu in the search bar (ADR 0051, #533); `null` hides it. */
    mode: AppMode? = null,
    /** The active profile's name for its initial (#443); `null` shows a person. */
    profile: String? = null,
    onOpenProfiles: () -> Unit = {},
) {
    val listState = rememberLazyListState()
    Scaffold(
        modifier = modifier,
        topBar = {
            HomeSearchBar(navigation, mode, { onAction(HomeAction.SetMode(it)) }, profile, onOpenProfiles)
        },
        floatingActionButton = {
            if (state is HomeUiState.Content && state.showShuffle) ShuffleFabMenu(onAction)
        },
        // The app shell already pads for the navigation bar.
        contentWindowInsets = WindowInsets(0),
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) { HomeBody(state, onAction, navigation, listState) }
    }
}

@Composable
private fun HomeBody(
    state: HomeUiState,
    onAction: (HomeAction) -> Unit,
    navigation: HomeNavigation,
    listState: LazyListState,
) {
    Box(Modifier.fillMaxSize()) {
        when (state) {
            HomeUiState.Loading -> {
                // A local read of a few milliseconds: nothing to show meanwhile.
            }

            HomeUiState.FirstSync -> {
                MqEmptyState(
                    MqIcons.MusicNote,
                    stringResource(R.string.home_first_sync_title),
                    body = stringResource(R.string.home_first_sync_body),
                )
            }

            HomeUiState.Empty -> {
                MqEmptyState(
                    MqIcons.MusicNote,
                    stringResource(R.string.home_empty_title),
                    body = stringResource(R.string.home_empty_body),
                    actionLabel = stringResource(R.string.home_sync_now),
                    onAction = { onAction(HomeAction.Sync) },
                )
            }

            HomeUiState.VideoMode -> {
                MqEmptyState(
                    MqIcons.Movie,
                    stringResource(R.string.home_video_mode_title),
                    body = stringResource(R.string.home_video_mode_body),
                )
            }

            HomeUiState.NothingDownloaded -> {
                NothingDownloaded(navigation.onOpenDownloads)
            }

            is HomeUiState.Error -> {
                val offline = state.error == MqError.Network
                MqEmptyState(
                    if (offline) MqIcons.CloudOff else MqIcons.MusicNote,
                    stringResource(if (offline) R.string.home_offline_title else R.string.home_error_title),
                    body = stringResource(if (offline) R.string.home_offline_body else R.string.home_error_body),
                    actionLabel = stringResource(R.string.home_retry),
                    onAction = { onAction(HomeAction.Sync) },
                )
            }

            is HomeUiState.Content -> {
                val pullState = rememberPullToRefreshState()
                PullToRefreshBox(
                    isRefreshing = state.refreshing,
                    onRefresh = { onAction(HomeAction.Refresh) },
                    modifier = Modifier.fillMaxSize(),
                    state = pullState,
                    indicator = {
                        Column(
                            Modifier.align(Alignment.TopCenter),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            PullToRefreshDefaults.Indicator(state = pullState, isRefreshing = state.refreshing)
                            if (state.refreshing) SyncProgressPill(state.progress)
                        }
                    },
                ) {
                    HomeContent(state, onAction, navigation, listState)
                }
            }
        }
    }
}

@Composable
private fun HomeContent(
    content: HomeUiState.Content,
    onAction: (HomeAction) -> Unit,
    navigation: HomeNavigation,
    listState: LazyListState,
) {
    val flying =
        remember(
            content.sections,
        ) {
            flyingCovers(
                content.sections.map {
                    (it.items as? HomeItems.Albums)
                        ?.albums
                        .takeUnless { _ ->
                            it.settings.display ==
                                HomeDisplay.Carousel
                        }.orEmpty()
                },
            )
        }
    // The Shuffle all FAB never covers the last row.
    val bottom = if (content.showShuffle) MediatheqSizes.fabClearance else MediatheqSpacing.l
    LazyColumn(Modifier.fillMaxSize(), listState, PaddingValues(bottom = bottom).plusBottomBars()) {
        // Genre rows (#441) follow the last video section.
        val split = content.sections.indexOfLast { it.items is HomeItems.Videos } + 1
        content.sections.forEachIndexed { index, section ->
            if (index == split) genreRows(content.genreRows, navigation)
            section(section, flying[index], onAction, navigation)
        }
        if (split >= content.sections.size) genreRows(content.genreRows, navigation)
    }
}

/**
 * One section: its header, then its items in the section's display and settings (#182). Keys are text (saveable).
 * Also the preview of the section's settings page.
 */
internal fun LazyListScope.section(
    content: HomeSectionContent,
    flying: Set<MediaId>,
    onAction: (HomeAction) -> Unit,
    navigation: HomeNavigation,
) {
    val key = content.section.name
    val settings = content.settings
    if (settings.showHeader) {
        item(key = "$key-title", contentType = "title") { SectionHeader(content, navigation.onOpenSection) }
    }
    val items = content.items
    if (items is HomeItems.Shortcuts) {
        item(key = "$key-items") { MixShortcuts(items, onAction) }
        return
    }
    if (items is HomeItems.Videos) {
        item(key = "$key-items") { VideoRow(content.section, items, navigation) }
        return
    }
    // Tracks have no cards: a track section always lists its rows.
    if (items is HomeItems.Tracks) {
        itemsIndexed(items.tracks, key = { _, track -> "$key-${track.id}" }, contentType = { _, _ -> "track" }) {
            index,
            track,
            ->
            HomeTrackRow(
                track,
                onPlay = { onAction(HomeAction.PlayTracks(items.tracks, index)) },
                onAction,
                showArtists = !settings.hideSubtitles,
            )
        }
        return
    }
    item(key = "$key-items") {
        // The section's own text and overlay choices over Settings -> Media lists (#182).
        val style = LocalMediaListStyle.current
        CompositionLocalProvider(
            LocalMediaListStyle provides
                style.copy(
                    centerGridText = settings.centerText ?: style.centerGridText,
                    favoriteOverlay = settings.favoriteOverlay ?: style.favoriteOverlay,
                    offlineOverlay = settings.offlineOverlay ?: style.offlineOverlay,
                ),
        ) { SectionItems(items, settings, flying, onAction, navigation, origin = key) }
    }
}

@Composable
private fun SectionItems(
    items: HomeItems,
    settings: HomeSectionSettings,
    flying: Set<MediaId>,
    onAction: (HomeAction) -> Unit,
    navigation: HomeNavigation,
    /** The section, named in its cards' shared cover keys (#418). */
    origin: String,
) {
    run {
        when (settings.display) {
            HomeDisplay.Carousel -> {
                MqCoverCarousel(
                    carouselItems(items),
                    onClick = { open(it.key as MediaId, items, navigation) },
                )
            }

            HomeDisplay.Grid -> {
                CardRow(items, flying, navigation, settings, onAction, rows = settings.gridRows, origin = origin)
            }

            // A list of albums, artists or playlists is a row of cards (List is for tracks).
            HomeDisplay.Row, HomeDisplay.List -> {
                CardRow(items, flying, navigation, settings, onAction, rows = 1, origin = origin)
            }
        }
    }
}

@Composable
private fun SectionHeader(
    content: HomeSectionContent,
    onOpen: ((HomeSection) -> Unit)?,
) {
    // The whole header opens the full list, with or without the ">" (#182, #183); the mix buttons have none.
    // The video sections have no full list yet: their header opens nothing.
    val open = onOpen?.takeIf { content.section.kind != HomeKind.Shortcuts && content.section.kind != HomeKind.Videos }
    Row(
        Modifier
            .fillMaxWidth()
            .then(
                if (open != null) {
                    Modifier.clickable(role = Role.Button) { open(content.section) }
                } else {
                    Modifier
                },
            ).padding(
                start = MediatheqSpacing.l,
                end = MediatheqSpacing.l,
                top = MediatheqSpacing.l,
                bottom = MediatheqSpacing.s,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            stringResource(content.section.title),
            Modifier.weight(1f).semantics { heading() },
            style = MaterialTheme.typography.titleLarge,
        )
        if (content.settings.moreIndicator) {
            Icon(MqIcons.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/** Cards scrolling sideways; with [rows] > 1 each column holds that many cards (a horizontal grid). */
@Composable
private fun CardRow(
    items: HomeItems,
    flying: Set<MediaId>,
    navigation: HomeNavigation,
    settings: HomeSectionSettings,
    onAction: (HomeAction) -> Unit,
    rows: Int,
    origin: String,
) {
    val subtitles = !settings.hideSubtitles
    val cards: List<@Composable (Modifier) -> Unit> =
        when (items) {
            is HomeItems.Albums -> {
                items.albums.map { album ->
                    { modifier: Modifier ->
                        AlbumCard(
                            album,
                            { navigation.onOpenAlbumFrom(album.id, origin) },
                            modifier,
                            sharedCover = album.id in flying,
                            coverOrigin = origin,
                            showSubtitle = subtitles,
                            onPlay = { onAction(HomeAction.PlayAlbum(album.id)) }.takeIf { settings.playButton },
                        )
                    }
                }
            }

            is HomeItems.Artists -> {
                items.artists.map { artist ->
                    { modifier: Modifier ->
                        ArtistCard(
                            artist,
                            { navigation.onOpenArtistFrom(artist.id, origin) },
                            modifier,
                            onPlay = { onAction(HomeAction.PlayArtist(artist.id)) }.takeIf { settings.playButton },
                            coverOrigin = origin,
                        )
                    }
                }
            }

            is HomeItems.Playlists -> {
                items.playlists.map { playlist ->
                    { modifier: Modifier ->
                        PlaylistCard(
                            playlist,
                            { navigation.onOpenPlaylist(playlist.id) },
                            modifier,
                            showSubtitle = subtitles,
                            onPlay = { onAction(HomeAction.PlayPlaylist(playlist.id)) }.takeIf { settings.playButton },
                        )
                    }
                }
            }

            is HomeItems.Tracks, is HomeItems.Shortcuts, is HomeItems.Videos -> {
                emptyList()
            }
        }
    LazyRow(
        contentPadding = PaddingValues(horizontal = MediatheqSpacing.l),
        horizontalArrangement = Arrangement.spacedBy(MediatheqSpacing.m),
    ) {
        items(cards.chunked(rows)) { column ->
            Column(verticalArrangement = Arrangement.spacedBy(MediatheqSpacing.s)) {
                column.forEach { card -> card(Modifier.width(MediatheqSizes.albumCardInRow)) }
            }
        }
    }
}

@Composable
private fun HomeTrackRow(
    track: Track,
    onPlay: () -> Unit,
    onAction: (HomeAction) -> Unit,
    showArtists: Boolean,
) {
    TrackRow(
        track,
        onClick = onPlay,
        showCover = true,
        showArtists = showArtists,
        menuItems = { close ->
            QueueMenuItems(
                onPlayNext = { onAction(HomeAction.PlayNext(track)) },
                onAddToQueue = { onAction(HomeAction.AddToQueue(track)) },
                close = close,
            )
            FavoriteMenuItem(track.userData.isFavorite, { onAction(HomeAction.SetFavorite(track, it)) }, close)
            DownloadMenuItem({ onAction(HomeAction.Download(track)) }, close)
        },
    )
}

private fun carouselItems(items: HomeItems): List<MqCarouselItem> =
    when (items) {
        is HomeItems.Albums -> {
            items.albums.map {
                MqCarouselItem(
                    it.id,
                    it.artwork,
                    it.title,
                    it.albumArtists.joinToString { a ->
                        a.name
                    },
                    it.artwork?.blurHash,
                )
            }
        }

        is HomeItems.Artists -> {
            items.artists.map { MqCarouselItem(it.id, it.artwork, it.name, null, it.artwork?.blurHash) }
        }

        is HomeItems.Playlists -> {
            items.playlists.map { MqCarouselItem(it.id, it.artwork, it.name, null, it.artwork?.blurHash) }
        }

        is HomeItems.Tracks, is HomeItems.Shortcuts, is HomeItems.Videos -> {
            emptyList()
        }
    }

private fun open(
    id: MediaId,
    items: HomeItems,
    navigation: HomeNavigation,
) = when (items) {
    is HomeItems.Albums -> navigation.onOpenAlbum(id)
    is HomeItems.Artists -> navigation.onOpenArtist(id)
    is HomeItems.Playlists -> navigation.onOpenPlaylist(id)
    is HomeItems.Tracks, is HomeItems.Shortcuts, is HomeItems.Videos -> Unit
}

/**
 * For each row, the albums whose cover flies into the album page: every card of a card row (#418). Each card names its
 * section in the shared key, so an album in several rows never has two visible covers with one key.
 */
internal fun flyingCovers(rows: List<List<Album>>): List<Set<MediaId>> =
    rows.map { row -> row.mapTo(HashSet()) { it.id } }

/** Under the pull to refresh indicator while the pulled sync runs: "Tracks: 1200 of 5690" (#256 follow-up). */
@Composable
internal fun SyncProgressPill(progress: SyncStatus.Running?) {
    val text =
        progress?.let {
            if (it.totalKnown) {
                stringResource(UiR.string.sync_progress, stringResource(it.step.label), it.fetched, it.total)
            } else {
                stringResource(UiR.string.sync_progress_count, stringResource(it.step.label), it.fetched)
            }
        } ?: stringResource(R.string.home_syncing)
    Surface(
        Modifier.padding(top = MediatheqSpacing.s).semantics { liveRegion = LiveRegionMode.Polite },
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Text(
            text,
            Modifier.padding(horizontal = MediatheqSpacing.m, vertical = MediatheqSpacing.xs),
            style = MaterialTheme.typography.labelLarge,
        )
    }
}
