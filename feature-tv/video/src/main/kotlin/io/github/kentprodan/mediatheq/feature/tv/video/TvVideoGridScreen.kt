package io.github.kentprodan.mediatheq.feature.tv.video

import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import io.github.kentprodan.mediatheq.core.common.HeldKey
import io.github.kentprodan.mediatheq.core.designsystem.tv.MqTvIcons
import io.github.kentprodan.mediatheq.core.designsystem.tv.component.MqTvButton
import io.github.kentprodan.mediatheq.core.designsystem.tv.component.MqTvControl
import io.github.kentprodan.mediatheq.core.designsystem.tv.component.MqTvListItem
import io.github.kentprodan.mediatheq.core.designsystem.tv.component.MqTvMessage
import io.github.kentprodan.mediatheq.core.designsystem.tv.component.MqTvSidePanel
import io.github.kentprodan.mediatheq.core.designsystem.tv.component.MqTvTabs
import io.github.kentprodan.mediatheq.core.designsystem.tv.component.rememberMqTvGridState
import io.github.kentprodan.mediatheq.core.designsystem.tv.focusMemory
import io.github.kentprodan.mediatheq.core.designsystem.tv.rememberFocusMemory
import io.github.kentprodan.mediatheq.core.model.MediaId
import io.github.kentprodan.mediatheq.core.ui.tv.MqTvLetterStrip
import io.github.kentprodan.mediatheq.core.ui.tv.MqTvPosterCard
import io.github.kentprodan.mediatheq.core.ui.tv.POSTER_RATIO
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/** Where the Movies and Series tabs lead (#522). */
data class TvVideoNavigation(
    /** A movie's or a series' page. */
    val onOpen: (MediaId) -> Unit = {},
    val onOpenCollection: (MediaId) -> Unit = {},
    /** A genre's or studio's grid: `studio` is false for a genre. */
    val onOpenGroup: (kind: TvVideoKind, studio: Boolean, name: String) -> Unit = { _, _, _ -> },
)

/** The tabs of Movies and Series (#522, owner decisions): Collections only for movies, Studios called Networks for series. */
enum class TvVideoTab {
    All,
    Collections,
    Genres,
    Favorites,
    Studios,
    ;

    companion object {
        fun of(kind: TvVideoKind): List<TvVideoTab> = entries.filter { kind == TvVideoKind.Movies || it != Collections }
    }
}

@Composable
fun TvMoviesRoute(navigation: TvVideoNavigation) = TvVideoTabsRoute(TvVideoKind.Movies, navigation)

@Composable
fun TvSeriesRoute(navigation: TvVideoNavigation) = TvVideoTabsRoute(TvVideoKind.Series, navigation)

/** Movies or Series as tabs (#522): each tab its own grid, which keeps its scroll, focus, sort and filters. */
@Composable
fun TvVideoTabsRoute(
    kind: TvVideoKind,
    navigation: TvVideoNavigation,
    initial: TvVideoTab = TvVideoTab.All,
    /** Draws a tab; the app's routes by default, plain content in tests and screenshots. */
    tabContent: @Composable (tab: TvVideoTab, cameBack: Boolean) -> Unit = { tab, cameBack ->
        TvVideoTabContent(kind, tab, navigation, cameBack)
    },
) {
    val tabs = TvVideoTab.of(kind)
    MqTvTabs(
        tabs,
        { stringResource(it.label(kind)) },
        { it.name },
        initial = tabs.indexOf(initial),
        content = tabContent,
    )
}

@Composable
private fun TvVideoTabContent(
    kind: TvVideoKind,
    tab: TvVideoTab,
    navigation: TvVideoNavigation,
    cameBack: Boolean,
) = when (tab) {
    TvVideoTab.All -> TvVideosRoute(kind, TvVideoOnly.All, navigation.onOpen, cameBack)
    TvVideoTab.Favorites -> TvVideosRoute(kind, TvVideoOnly.Favorites, navigation.onOpen, cameBack)
    TvVideoTab.Collections -> TvCollectionsRoute(navigation.onOpenCollection, cameBack)
    TvVideoTab.Genres -> TvVideoGroupsRoute(kind, studios = false, navigation, cameBack)
    TvVideoTab.Studios -> TvVideoGroupsRoute(kind, studios = true, navigation, cameBack)
}

@StringRes
private fun TvVideoTab.label(kind: TvVideoKind): Int =
    when (this) {
        TvVideoTab.All -> {
            R.string.tv_video_tab_all
        }

        TvVideoTab.Collections -> {
            R.string.tv_video_collections
        }

        TvVideoTab.Genres -> {
            R.string.tv_video_tab_genres
        }

        TvVideoTab.Favorites -> {
            R.string.tv_video_tab_favorites
        }

        TvVideoTab.Studios -> {
            if (kind ==
                TvVideoKind.Series
            ) {
                R.string.tv_video_tab_networks
            } else {
                R.string.tv_video_tab_studios
            }
        }
    }

/** A kind's grid of [only] its posters: a tab, or a genre's or studio's page (#522). */
@Composable
fun TvVideosRoute(
    kind: TvVideoKind,
    only: TvVideoOnly,
    onOpen: (MediaId) -> Unit,
    restoreFocus: Boolean = true,
) {
    val viewModel =
        hiltViewModel<TvVideosViewModel, TvVideosViewModel.Factory>(key = "$kind/$only") { it.create(kind, only) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    TvVideoGridScreen(kind, state, viewModel::onAction, onOpen, only = only, restoreFocus = restoreFocus)
}

@Composable
private fun TvCollectionsRoute(
    onOpen: (MediaId) -> Unit,
    restoreFocus: Boolean,
) {
    val viewModel = hiltViewModel<TvCollectionsViewModel>()
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    TvVideoGridScreen(TvVideoKind.Collections, state, viewModel::onAction, onOpen, restoreFocus = restoreFocus)
}

@Composable
private fun TvVideoGroupsRoute(
    kind: TvVideoKind,
    studios: Boolean,
    navigation: TvVideoNavigation,
    restoreFocus: Boolean,
) {
    val viewModel =
        hiltViewModel<TvVideoGroupsViewModel, TvVideoGroupsViewModel.Factory>(key = "$kind/groups/$studios") {
            it.create(kind, studios)
        }
    val state by viewModel.groups.collectAsStateWithLifecycle()
    TvVideoGroups(kind, state, studios, restoreFocus) { navigation.onOpenGroup(kind, studios, it) }
}

/** The Genres or Studios / Networks tab (#522): six cards across, each a name, its count and its newest picture. */
@Composable
fun TvVideoGroups(
    kind: TvVideoKind,
    state: TvVideoGroupsUiState,
    studios: Boolean,
    restoreFocus: Boolean,
    onOpen: (String) -> Unit,
) {
    when (state) {
        TvVideoGroupsUiState.Loading -> {
            Unit
        }

        TvVideoGroupsUiState.Error -> {
            MqTvMessage(
                stringResource(R.string.tv_video_error_title),
                stringResource(R.string.tv_video_error_body),
                focusAction = false,
            )
        }

        is TvVideoGroupsUiState.Groups if state.groups.isEmpty() -> {
            MqTvMessage(
                stringResource(R.string.tv_video_no_groups),
                stringResource(if (studios) R.string.tv_video_no_studios_body else R.string.tv_video_no_genres_body),
                focusAction = false,
            )
        }

        is TvVideoGroupsUiState.Groups -> {
            val groups = state.groups
            val focus = rememberFocusMemory()
            LazyVerticalGrid(
                // Studios are wide pictures (#576): fewer across.
                GridCells.Fixed(if (studios) WIDE_COLUMNS else COLUMNS),
                Modifier
                    .fillMaxSize()
                    // Down from the tabs: the card focused last, else the first; a request for one card is left alone.
                    .focusProperties {
                        onEnter = {
                            if (requestedFocusDirection != FocusDirection.Enter) focus.restore(groups.first().name)
                        }
                    }.focusGroup(),
                contentPadding = PaddingValues(start = EDGE, end = EDGE, top = 24.dp, bottom = 48.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                items(groups, key = { it.name }, contentType = { "group" }) { group ->
                    MqTvPosterCard(
                        group.name,
                        group.artwork,
                        onClick = { onOpen(group.name) },
                        modifier = Modifier.fillMaxWidth().focusMemory(focus, group.name),
                        subtitle = pluralStringResource(kind.count, group.count, group.count),
                        placeholder = if (kind == TvVideoKind.Series) MqTvIcons.Series else MqTvIcons.Movie,
                        aspectRatio = if (studios) 16f / 9f else POSTER_RATIO,
                    )
                }
            }
            if (restoreFocus) {
                LaunchedEffect(Unit) {
                    withFrameNanos {}
                    focus.restore(null)
                }
            }
        }
    }
}

@Composable
fun TvCollectionRoute(
    id: MediaId,
    onOpen: (MediaId) -> Unit,
) {
    val viewModel =
        hiltViewModel<TvCollectionViewModel, TvCollectionViewModel.Factory>(key = id.toString()) { it.create(id) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    TvVideoGridScreen(TvVideoKind.Collection, state, viewModel::onAction, onOpen)
}

/**
 * The Movies or Series grid on TV (#426): the title with the count, Sort and Filter, then six posters across with the
 * A-Z strip at the side while sorted by name. Coming back from a page focuses the poster that opened it.
 */
@Composable
fun TvVideoGridScreen(
    kind: TvVideoKind,
    state: TvVideoGridUiState,
    onAction: (TvVideoGridAction) -> Unit,
    onOpen: (MediaId) -> Unit,
    modifier: Modifier = Modifier,
    /** Which posters the grid holds (#522): the Favorites tab has no favorites filter and its own empty message. */
    only: TvVideoOnly = TvVideoOnly.All,
    /** Focus the poster focused last when the grid opens; a tab switch leaves focus on the tabs (#522). */
    restoreFocus: Boolean = true,
) {
    var menu by remember { mutableStateOf<GridMenu?>(null) }
    Column(modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(start = EDGE, end = EDGE, top = 24.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                (state as? TvVideoGridUiState.Content)?.title ?: stringResource(kind.title),
                Modifier.semantics { heading() },
                style = MaterialTheme.typography.headlineMedium,
            )
            if (state is TvVideoGridUiState.Content) {
                Text(
                    count(kind, state),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.weight(1f))
                MqTvButton(
                    stringResource(R.string.tv_video_sort, stringResource(state.sort.label)),
                    { menu = GridMenu.Sort },
                )
                if (kind.filters) {
                    MqTvButton(
                        if (state.filter.active == 0) {
                            stringResource(R.string.tv_video_filter)
                        } else {
                            stringResource(R.string.tv_video_filter_active, state.filter.active)
                        },
                        { menu = GridMenu.Filter },
                    )
                }
            }
        }
        when (state) {
            TvVideoGridUiState.Loading -> {
                Unit
            }

            TvVideoGridUiState.Empty if only == TvVideoOnly.Favorites -> {
                MqTvMessage(
                    stringResource(R.string.tv_video_no_favorites),
                    stringResource(R.string.tv_video_no_favorites_body),
                    focusAction = false,
                )
            }

            TvVideoGridUiState.Empty if only is TvVideoOnly.Genre || only is TvVideoOnly.Studio -> {
                MqTvMessage(
                    stringResource(R.string.tv_video_no_groups),
                    stringResource(R.string.tv_video_group_gone_body),
                    focusAction = false,
                )
            }

            TvVideoGridUiState.Empty -> {
                MqTvMessage(
                    stringResource(kind.empty),
                    stringResource(R.string.tv_video_empty_body),
                    action = stringResource(R.string.tv_video_sync_now),
                    onAction = { onAction(TvVideoGridAction.Sync) },
                    focusAction = false,
                )
            }

            TvVideoGridUiState.Error -> {
                MqTvMessage(
                    stringResource(R.string.tv_video_error_title),
                    stringResource(R.string.tv_video_error_body),
                    action = stringResource(R.string.tv_video_sync_now),
                    onAction = { onAction(TvVideoGridAction.Sync) },
                    focusAction = false,
                )
            }

            is TvVideoGridUiState.Content -> {
                if (state.posters.isEmpty()) {
                    MqTvMessage(
                        stringResource(R.string.tv_video_nothing_matches),
                        stringResource(R.string.tv_video_nothing_matches_body),
                        action = stringResource(R.string.tv_video_clear_filters),
                        onAction = { onAction(TvVideoGridAction.ClearFilters) },
                    )
                } else {
                    Grid(kind, state, onOpen, restoreFocus)
                }
            }
        }
    }
    val content = state as? TvVideoGridUiState.Content
    when (menu) {
        GridMenu.Sort -> {
            content?.let {
                SortMenu(kind, it.sort, { menu = null }) { s -> onAction(TvVideoGridAction.SetSort(s)) }
            }
        }

        GridMenu.Filter -> {
            content?.let { FilterMenu(it, onAction, favorites = only != TvVideoOnly.Favorites) { menu = null } }
        }

        null -> {
            Unit
        }
    }
}

@Composable
private fun count(
    kind: TvVideoKind,
    state: TvVideoGridUiState.Content,
): String {
    val shown = state.posters.size
    val all =
        pluralStringResource(
            kind.count,
            state.total,
            state.total,
        )
    return if (shown == state.total) all else stringResource(R.string.tv_video_count_filtered, shown, all)
}

@Composable
private fun Grid(
    kind: TvVideoKind,
    state: TvVideoGridUiState.Content,
    onOpen: (MediaId) -> Unit,
    restoreFocus: Boolean,
) {
    val focus = rememberFocusMemory()
    val grid = rememberMqTvGridState()
    // A new sort or filter starts at the top; the posters keep their keys, so the grid would stay on the old first one.
    val order = Triple(state.sort, state.filter, state.seed)
    var shownOrder by rememberSaveable { mutableStateOf(order.toString()) }
    LaunchedEffect(order) {
        if (order.toString() != shownOrder) grid.scrollToItem(0)
        shownOrder = order.toString()
    }
    val scope = rememberCoroutineScope()
    val first =
        state.posters
            .first()
            .id
            .toString()
    // Holding Up / Down speeds up after a few rows, the current letter large in the middle (#507).
    val held = remember { HeldKey(seekEveryMs = 0) }
    var focused by remember { mutableIntStateOf(0) }
    var heldAt by remember { mutableLongStateOf(0L) }
    var holding by remember { mutableStateOf(false) }
    // Read in a flow, not in composition: every Up / Down press writes it, and the grid must not recompose for that.
    LaunchedEffect(Unit) {
        snapshotFlow { heldAt }.collectLatest {
            delay(HOLD_LETTER_MS)
            holding = false
        }
    }
    Box(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxSize()) {
            LazyVerticalGrid(
                GridCells.Fixed(COLUMNS),
                // Down from the buttons or Left from the strip: the poster focused last, else the first. A request for one
                // poster (the strip's jump) is left alone.
                Modifier
                    .weight(1f)
                    .focusProperties {
                        onEnter = { if (requestedFocusDirection != FocusDirection.Enter) focus.restore(first) }
                    }.focusGroup()
                    .onPreviewKeyEvent { event ->
                        val up = event.key == Key.DirectionUp
                        if (event.type != KeyEventType.KeyDown || !(up || event.key == Key.DirectionDown)) {
                            return@onPreviewKeyEvent false
                        }
                        val at = event.nativeKeyEvent.eventTime
                        val press = held.press(!up, at) ?: 0
                        holding = press > 0
                        heldAt = at
                        val rows = heldRows(press)
                        val target =
                            (focused + (if (up) -rows else rows) * COLUMNS).coerceIn(
                                0,
                                state.posters.lastIndex,
                            )
                        if (rows == 0 || target == focused) return@onPreviewKeyEvent false
                        focused = target
                        scope.launch {
                            if (grid.layoutInfo.visibleItemsInfo.none { it.index == target }) grid.scrollToItem(target)
                            withFrameNanos {}
                            focus.focus(state.posters[target].id.toString())
                        }
                        true
                    },
                state = grid,
                contentPadding = PaddingValues(start = EDGE, end = 16.dp, top = 24.dp, bottom = 48.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                itemsIndexed(state.posters, key = { _, it -> it.id.toString() }, contentType = { _, _ -> "poster" }) {
                    index,
                    poster,
                    ->
                    MqTvPosterCard(
                        poster.title,
                        poster.artwork,
                        onClick = { onOpen(poster.id) },
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .focusMemory(focus, poster.id.toString())
                                .onFocusChanged { if (it.isFocused) focused = index },
                        subtitle = poster.year?.toString(),
                        watched = poster.watched,
                        progress = poster.progress,
                        placeholder = if (kind == TvVideoKind.Series) MqTvIcons.Series else MqTvIcons.Movie,
                    )
                }
            }
            if (state.letters.size > 1) {
                MqTvLetterStrip(state.letters) { letter ->
                    scope.launch {
                        grid.scrollToItem(letter.index)
                        withFrameNanos {}
                        focus.focus(state.posters[letter.index].id.toString())
                    }
                }
            }
        }
        val letter = if (holding) state.letters.lastOrNull { it.index <= focused }?.letter else null
        if (letter != null) {
            Text(
                letter.toString(),
                Modifier
                    .align(Alignment.Center)
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.9f), RoundedCornerShape(24.dp))
                    .padding(horizontal = 48.dp, vertical = 16.dp),
                style = MaterialTheme.typography.displayLarge,
            )
        }
    }
    if (restoreFocus) {
        LaunchedEffect(Unit) {
            // The grid composes its posters when laid out, after this effect starts.
            withFrameNanos {}
            focus.restore(null)
        }
    }
}

private enum class GridMenu { Sort, Filter }

@Composable
private fun SortMenu(
    kind: TvVideoKind,
    current: TvVideoSort,
    onDismiss: () -> Unit,
    onSort: (TvVideoSort) -> Unit,
) {
    val sorts = kind.sorts
    MqTvSidePanel(stringResource(R.string.tv_video_sort_title), onDismiss) { selected ->
        items(sorts) { sort ->
            MqTvListItem(
                stringResource(sort.label),
                {
                    onSort(sort)
                    onDismiss()
                },
                if (sort == current) Modifier.focusRequester(selected) else Modifier,
                selected = sort == current,
                control = MqTvControl.Radio,
            )
        }
    }
}

/**
 * The filters in one side panel (#579): watched state, favorites, then genres and decades on their own pages, and
 * Clear. A page changes inside the same panel (#570); Back from a page returns to the filters.
 */
@Composable
private fun FilterMenu(
    state: TvVideoGridUiState.Content,
    onAction: (TvVideoGridAction) -> Unit,
    favorites: Boolean,
    onDismiss: () -> Unit,
) {
    var page by remember { mutableStateOf(FilterPage.Main) }
    val filter = state.filter
    val title =
        when (page) {
            FilterPage.Main -> R.string.tv_video_filter_title
            FilterPage.Genre -> R.string.tv_video_filter_genre
            FilterPage.Decade -> R.string.tv_video_filter_decade
        }
    val any = stringResource(R.string.tv_video_filter_any)
    MqTvSidePanel(
        stringResource(title),
        onDismiss = { if (page == FilterPage.Main) onDismiss() else page = FilterPage.Main },
        page = page,
    ) { first ->
        when (page) {
            FilterPage.Main -> {
                items(TvWatched.entries) { watched ->
                    MqTvListItem(
                        stringResource(watched.label),
                        { onAction(TvVideoGridAction.SetWatched(watched)) },
                        if (watched == TvWatched.All) Modifier.focusRequester(first) else Modifier,
                        selected = filter.watched == watched,
                        control = MqTvControl.Radio,
                    )
                }
                if (favorites) {
                    item {
                        MqTvListItem(
                            stringResource(R.string.tv_video_filter_favorites),
                            { onAction(TvVideoGridAction.ToggleFavorites) },
                            selected = filter.favorites,
                            control = MqTvControl.Checkbox,
                        )
                    }
                }
                item {
                    MqTvListItem(
                        stringResource(R.string.tv_video_filter_genre),
                        { page = FilterPage.Genre },
                        supporting =
                            filter.genres
                                .sorted()
                                .joinToString()
                                .ifEmpty { any },
                        enabled = state.genres.isNotEmpty(),
                    )
                }
                item {
                    MqTvListItem(
                        stringResource(R.string.tv_video_filter_decade),
                        { page = FilterPage.Decade },
                        supporting =
                            filter.decades
                                .sortedDescending()
                                .map { stringResource(R.string.tv_video_decade, it) }
                                .joinToString()
                                .ifEmpty { any },
                        enabled = state.decades.isNotEmpty(),
                    )
                }
                if (filter.active > 0) {
                    item {
                        MqTvListItem(
                            stringResource(R.string.tv_video_clear_filters),
                            {
                                onAction(TvVideoGridAction.ClearFilters)
                                onDismiss()
                            },
                        )
                    }
                }
            }

            FilterPage.Genre -> {
                choices(state.genres, filter.genres, any, first, label = { it }) {
                    onAction(TvVideoGridAction.ToggleGenre(it))
                }
            }

            FilterPage.Decade -> {
                choices(
                    state.decades,
                    filter.decades,
                    any,
                    first,
                    label = { stringResource(R.string.tv_video_decade, it) },
                ) {
                    onAction(TvVideoGridAction.ToggleDecade(it))
                }
            }
        }
    }
}

private enum class FilterPage { Main, Genre, Decade }

/** Any (none picked), then [choices] as checkboxes (#579): several at once; Any clears them. The page stays open. */
private fun <T : Any> LazyListScope.choices(
    choices: List<T>,
    picked: Set<T>,
    any: String,
    first: FocusRequester,
    label: @Composable (T) -> String,
    onToggle: (T?) -> Unit,
) {
    item(key = "any") {
        MqTvListItem(
            any,
            { onToggle(null) },
            Modifier.focusRequester(first),
            selected = picked.isEmpty(),
            control = MqTvControl.Checkbox,
        )
    }
    items(choices, key = { it.toString() }) { choice ->
        MqTvListItem(label(choice), { onToggle(choice) }, selected = choice in picked, control = MqTvControl.Checkbox)
    }
}

@get:StringRes
private val TvVideoSort.label: Int
    get() =
        when (this) {
            TvVideoSort.Collection -> R.string.tv_video_sort_collection
            TvVideoSort.Name -> R.string.tv_video_sort_name
            TvVideoSort.DateAdded -> R.string.tv_video_sort_date_added
            TvVideoSort.Year -> R.string.tv_video_sort_year
            TvVideoSort.Rating -> R.string.tv_video_sort_rating
            TvVideoSort.Runtime -> R.string.tv_video_sort_runtime
            TvVideoSort.Random -> R.string.tv_video_sort_random
        }

@get:StringRes
private val TvVideoKind.title: Int
    get() =
        when (this) {
            TvVideoKind.Movies -> R.string.tv_video_movies
            TvVideoKind.Series -> R.string.tv_video_series
            TvVideoKind.Collections, TvVideoKind.Collection -> R.string.tv_video_collections
        }

@get:StringRes
private val TvVideoKind.empty: Int
    get() =
        when (this) {
            TvVideoKind.Movies, TvVideoKind.Collection -> R.string.tv_video_no_movies
            TvVideoKind.Series -> R.string.tv_video_no_series
            TvVideoKind.Collections -> R.string.tv_video_no_collections
        }

@get:PluralsRes
private val TvVideoKind.count: Int
    get() =
        when (this) {
            TvVideoKind.Movies, TvVideoKind.Collection -> R.plurals.tv_video_movies_count
            TvVideoKind.Series -> R.plurals.tv_video_series_count
            TvVideoKind.Collections -> R.plurals.tv_video_collections_count
        }

@get:StringRes
private val TvWatched.label: Int
    get() =
        when (this) {
            TvWatched.All -> R.string.tv_video_filter_all
            TvWatched.Unwatched -> R.string.tv_video_filter_unwatched
            TvWatched.Watched -> R.string.tv_video_filter_watched
        }

private val EDGE = 48.dp

/** Six posters across next to the collapsed drawer (owner, #426). */
private const val COLUMNS = 6

private const val HOLD_LETTER_MS = 600L

/** Rows one key-down moves while Up / Down is held in the grid (#507): 0 leaves the first presses to the grid. */
internal fun heldRows(press: Int): Int =
    when {
        press < 4 -> 0
        press < 12 -> 2
        else -> 4
    }

/** Four 16:9 studio pictures across (#576). */
private const val WIDE_COLUMNS = 4
