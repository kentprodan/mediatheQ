package io.github.kentprodan.mediatheq.core.data

import io.github.kentprodan.mediatheq.core.datastore.LibraryPreferencesStore
import io.github.kentprodan.mediatheq.core.datastore.StoredAdvanced
import io.github.kentprodan.mediatheq.core.datastore.StoredAlbumPage
import io.github.kentprodan.mediatheq.core.datastore.StoredArtistPage
import io.github.kentprodan.mediatheq.core.datastore.StoredGenrePage
import io.github.kentprodan.mediatheq.core.datastore.StoredHome
import io.github.kentprodan.mediatheq.core.datastore.StoredLibraryPage
import io.github.kentprodan.mediatheq.core.datastore.StoredMediaLists
import io.github.kentprodan.mediatheq.core.datastore.StoredNavigation
import io.github.kentprodan.mediatheq.core.datastore.StoredNowPlaying
import io.github.kentprodan.mediatheq.core.datastore.StoredPlaylistPage
import io.github.kentprodan.mediatheq.core.datastore.StoredSearchPage
import io.github.kentprodan.mediatheq.core.datastore.StoredTheme
import io.github.kentprodan.mediatheq.core.model.HomeKind
import io.github.kentprodan.mediatheq.core.model.HomeSection
import io.github.kentprodan.mediatheq.core.model.HomeSectionSettings
import io.github.kentprodan.mediatheq.core.model.LibraryShortcut
import io.github.kentprodan.mediatheq.core.model.TvLogoSize
import io.github.kentprodan.mediatheq.core.model.TvTitlePage
import io.github.kentprodan.mediatheq.core.model.TvTitleStyle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class DefaultLibraryPreferencesRepository
    @Inject
    constructor(
        private val store: LibraryPreferencesStore,
    ) : LibraryPreferencesRepository {
        override val preferences: Flow<LibraryPreferences> =
            store.values.map { stored ->
                val sorts = librarySorts(stored.sorts)
                LibraryPreferences(
                    albumColumns =
                        stored.albumColumns?.takeIf { it in LibraryPreferences.ALBUM_COLUMNS }
                            ?: LibraryPreferences.DEFAULT_ALBUM_COLUMNS,
                    genresGrid = stored.genresGrid ?: false,
                    sorts = sorts.mapValues { it.value.first },
                    reversedSorts = sorts.filterValues { it.second }.keys,
                    videoSorts =
                        VideoList.entries
                            .mapNotNull { list ->
                                enumOrNull<VideoSort>(stored.sorts[VIDEO_SORT + list.name])?.let { list to it }
                            }.toMap(),
                    ratingMode = enumOrNull<RatingMode>(stored.ratingMode) ?: RatingMode.WholeStars,
                    offlineMode = stored.offlineMode ?: false,
                    autoOffline = enumOrNull<AutoOffline>(stored.autoOffline) ?: AutoOffline.NoNetwork,
                    images =
                        ImagePreferences(
                            persistentCache = stored.imagePersistent ?: false,
                            wifiOnly = stored.imageWifiOnly ?: false,
                            highQuality = stored.imageHighQuality ?: false,
                        ),
                    theme = theme(stored.theme, stored.dynamicColor),
                    navigation = navigation(stored.navigation),
                    mediaLists = mediaLists(stored.mediaLists),
                    nowPlaying = nowPlaying(stored.nowPlaying),
                    home = home(stored.home),
                    libraryPage = libraryPage(stored.libraryPage),
                    albumPage = albumPage(stored.albumPage),
                    artistPage = artistPage(stored.artistPage),
                    genrePage = genrePage(stored.genrePage),
                    playlistPage = playlistPage(stored.playlistPage),
                    searchPage = searchPage(stored.searchPage),
                    advanced = advanced(stored.advanced),
                    qualityDetail = stored.qualityDetail ?: false,
                )
            }

        override suspend fun setAlbumColumns(columns: Int) {
            if (columns in LibraryPreferences.ALBUM_COLUMNS) store.setAlbumColumns(columns)
        }

        override suspend fun setGenresGrid(on: Boolean) = store.setGenresGrid(on)

        override suspend fun setTheme(theme: ThemePreferences) =
            store.setTheme(
                StoredTheme(
                    mode = theme.mode.name,
                    colorSource = theme.colorSource.name,
                    customSeed = theme.customSeed,
                    nowPlayingColors = theme.nowPlayingColors.name,
                    ignoreSurfaces = theme.ignoreSurfaces,
                    instantColors = theme.instantColors,
                    font = theme.font.name,
                ),
            )

        override suspend fun restoreThemeDefaults() = store.setTheme(StoredTheme())

        private fun theme(
            stored: StoredTheme,
            dynamicColor: Boolean?,
        ): ThemePreferences {
            val defaults = ThemePreferences()
            return ThemePreferences(
                mode = enumOrNull<ThemeMode>(stored.mode) ?: defaults.mode,
                // Before #121 a switch chose Material You; it carries over until a source is picked.
                colorSource =
                    enumOrNull<ColorSource>(stored.colorSource)
                        ?: if (dynamicColor == true) ColorSource.MaterialYou else defaults.colorSource,
                customSeed = stored.customSeed?.let { it or OPAQUE } ?: defaults.customSeed,
                nowPlayingColors = enumOrNull<NowPlayingColors>(stored.nowPlayingColors) ?: defaults.nowPlayingColors,
                ignoreSurfaces = stored.ignoreSurfaces ?: defaults.ignoreSurfaces,
                instantColors = stored.instantColors ?: defaults.instantColors,
                font = enumOrNull<AppFont>(stored.font) ?: defaults.font,
            )
        }

        override suspend fun setNavigation(navigation: NavigationPreferences) =
            store.setNavigation(
                StoredNavigation(
                    entries = validNavEntries(navigation.entries).map { it.name },
                    portraitStyle = navigation.portraitStyle.name,
                    landscapeStyle = navigation.landscapeStyle.name,
                    transparencyPercent = validTransparency(navigation.transparencyPercent),
                    slowStartMessages = navigation.slowStartMessages,
                    trackAction = navigation.trackAction.name,
                    expandPlayer = navigation.expandPlayer,
                    simpleTransitions = navigation.simpleTransitions,
                    showFrameRate = navigation.showFrameRate,
                    tvCarousel = navigation.tvCarousel.name,
                    // Comma-separated names in the old one-section key: a single old choice reads as a list of one.
                    tvCarouselSource = navigation.tvCarouselSources?.joinToString(",") { it.name }.orEmpty(),
                    tvCarouselSkipWatched = navigation.tvCarouselSkipWatched,
                    tvImmersiveRows = navigation.tvImmersiveRows.map { it.name },
                    tvMenuStyle = navigation.tvMenuStyle.name,
                    tvTitle = navigation.tvTitle.name,
                    tvLogoSize = navigation.tvLogoSize.name,
                    tvRowOrder = navigation.tvRowOrder,
                    tvGenreCardStyles = navigation.tvGenreCardStyles.mapValues { it.value.name },
                    tvGenreCardsPerScreen = navigation.tvGenreCardsPerScreen.mapValues { "${it.value}" },
                    tvHomeMusic = navigation.tvHomeMusic,
                    tvTitles = navigation.tvTitles.entries.associate { (k, v) -> k.name to v.name },
                    tvLogoSizes = navigation.tvLogoSizes.entries.associate { (k, v) -> k.name to v.name },
                    tvPosterAccent = navigation.tvPosterAccent,
                    tvMergeNextUp = navigation.tvMergeNextUp,
                    tvCardScore = navigation.tvCardScore.name,
                    tvCardStyles = navigation.tvCardStyles.entries.associate { (k, v) -> k.name to v.name },
                    tvCardsPerScreen = navigation.tvCardsPerScreen.entries.associate { (k, v) -> k.name to "$v" },
                    tvMusicHome = navigation.tvMusicHome.toJson(),
                ),
            )

        override suspend fun restoreNavigationDefaults() = store.setNavigation(StoredNavigation())

        private fun navigation(stored: StoredNavigation): NavigationPreferences {
            val defaults = NavigationPreferences()
            return NavigationPreferences(
                // Unknown names (an entry removed in a later version) are dropped.
                entries =
                    stored.entries?.let { names -> validNavEntries(names.mapNotNull { enumOrNull<MainNavEntry>(it) }) }
                        ?: defaults.entries,
                portraitStyle = enumOrNull<PortraitNavStyle>(stored.portraitStyle) ?: defaults.portraitStyle,
                landscapeStyle = enumOrNull<LandscapeNavStyle>(stored.landscapeStyle) ?: defaults.landscapeStyle,
                transparencyPercent =
                    stored.transparencyPercent?.let(::validTransparency) ?: defaults.transparencyPercent,
                slowStartMessages = stored.slowStartMessages ?: defaults.slowStartMessages,
                trackAction = enumOrNull<TrackAction>(stored.trackAction) ?: defaults.trackAction,
                expandPlayer = stored.expandPlayer ?: defaults.expandPlayer,
                simpleTransitions = stored.simpleTransitions ?: defaults.simpleTransitions,
                showFrameRate = stored.showFrameRate ?: defaults.showFrameRate,
                tvCarousel = enumOrNull<TvCarousel>(stored.tvCarousel) ?: defaults.tvCarousel,
                // Empty = the default; unknown names (sections removed later) are dropped.
                tvCarouselSources =
                    stored.tvCarouselSource
                        ?.split(",")
                        ?.mapNotNull { enumOrNull<HomeSection>(it) }
                        ?.distinct()
                        ?.ifEmpty { null },
                tvCarouselSkipWatched = stored.tvCarouselSkipWatched ?: defaults.tvCarouselSkipWatched,
                tvImmersiveRows =
                    stored.tvImmersiveRows?.mapNotNull { enumOrNull<HomeSection>(it) }?.toSet()
                        ?: defaults.tvImmersiveRows,
                tvMenuStyle = enumOrNull<TvMenuStyle>(stored.tvMenuStyle) ?: defaults.tvMenuStyle,
                tvTitle = enumOrNull<TvTitleStyle>(stored.tvTitle) ?: defaults.tvTitle,
                tvLogoSize = enumOrNull<TvLogoSize>(stored.tvLogoSize) ?: defaults.tvLogoSize,
                tvRowOrder = stored.tvRowOrder ?: defaults.tvRowOrder,
                tvGenreCardStyles =
                    stored.tvGenreCardStyles
                        ?.mapNotNull { (k, v) -> enumOrNull<TvCardStyle>(v)?.let { k to it } }
                        ?.toMap() ?: defaults.tvGenreCardStyles,
                tvGenreCardsPerScreen =
                    stored.tvGenreCardsPerScreen
                        ?.mapNotNull { (k, v) -> v.toIntOrNull()?.takeIf { it in CARDS_PER_SCREEN }?.let { k to it } }
                        ?.toMap() ?: defaults.tvGenreCardsPerScreen,
                tvHomeMusic = stored.tvHomeMusic ?: defaults.tvHomeMusic,
                tvTitles = byPage(stored.tvTitles) { enumOrNull<TvTitleStyle>(it) },
                tvLogoSizes = byPage(stored.tvLogoSizes) { enumOrNull<TvLogoSize>(it) },
                tvPosterAccent = stored.tvPosterAccent ?: defaults.tvPosterAccent,
                tvMergeNextUp = stored.tvMergeNextUp ?: defaults.tvMergeNextUp,
                tvCardScore = enumOrNull<TvCardScore>(stored.tvCardScore) ?: defaults.tvCardScore,
                // Unknown names (a section or variant removed later) are dropped.
                tvCardStyles =
                    stored.tvCardStyles
                        ?.mapNotNull { (k, v) ->
                            val section = enumOrNull<HomeSection>(k) ?: return@mapNotNull null
                            val style = enumOrNull<TvCardStyle>(v) ?: return@mapNotNull null
                            section to style
                        }?.toMap() ?: defaults.tvCardStyles,
                tvCardsPerScreen =
                    stored.tvCardsPerScreen
                        ?.mapNotNull { (k, v) ->
                            val section = enumOrNull<HomeSection>(k) ?: return@mapNotNull null
                            val count = v.toIntOrNull()?.takeIf { it in CARDS_PER_SCREEN } ?: return@mapNotNull null
                            section to count
                        }?.toMap() ?: defaults.tvCardsPerScreen,
                tvMusicHome = tvHomeLayout(stored.tvMusicHome),
            )
        }

        /** Stored `Page=Value` pairs (#619), without unknown pages or values. */
        private fun <T : Any> byPage(
            stored: Map<String, String>?,
            value: (String) -> T?,
        ): Map<TvTitlePage, T> =
            stored
                ?.mapNotNull { (k, v) ->
                    val page = enumOrNull<TvTitlePage>(k) ?: return@mapNotNull null
                    page to (value(v) ?: return@mapNotNull null)
                }?.toMap()
                .orEmpty()

        override suspend fun setMediaLists(mediaLists: MediaListPreferences) =
            store.setMediaLists(
                StoredMediaLists(
                    showItemCounts = mediaLists.showItemCounts,
                    topButtonStyle = mediaLists.topButtonStyle.name,
                    hiddenTopButtons = mediaLists.hiddenTopButtons.map { it.name },
                    invertedSortArrows = mediaLists.invertedSortArrows,
                    hideBackButton = mediaLists.hideBackButton,
                    trackInfo = mediaLists.trackInfo.name,
                    secondTrackInfo = mediaLists.secondTrackInfo.name,
                    centerGridText = mediaLists.centerGridText,
                    favoriteOverlay = mediaLists.favoriteOverlay,
                    offlineOverlay = mediaLists.offlineOverlay,
                    swipeRight = mediaLists.swipeRight.name,
                    swipeLeft = mediaLists.swipeLeft.name,
                ),
            )

        override suspend fun restoreMediaListsDefaults() = store.setMediaLists(StoredMediaLists())

        override suspend fun setNowPlaying(nowPlaying: NowPlayingPreferences) =
            store.setNowPlaying(
                StoredNowPlaying(
                    floatingMiniPlayer = nowPlaying.floatingMiniPlayer,
                    miniSwipeToSkip = nowPlaying.miniSwipeToSkip,
                    miniProgress = nowPlaying.miniProgress.name,
                    background = nowPlaying.background.name,
                    progress = nowPlaying.progress.name,
                    fallback = nowPlaying.fallback.name,
                    showRating = nowPlaying.showRating,
                    coverTap = nowPlaying.coverTap.name,
                    coverSwipe = nowPlaying.coverSwipe,
                    playButtonWhenPaused = nowPlaying.playButtonWhenPaused,
                ),
            )

        override suspend fun restoreNowPlayingDefaults() = store.setNowPlaying(StoredNowPlaying())

        override suspend fun setHomeOrder(order: List<HomeSection>) = store.setHomeOrder(order.map { it.name })

        override val homeGenres: Flow<List<String>> = store.homeGenres

        override suspend fun setHomeGenres(genres: List<String>) = store.setHomeGenres(genres.distinct())

        override suspend fun setHomeHidden(hidden: Set<HomeSection>) = store.setHomeHidden(hidden.map { it.name })

        override suspend fun resetHomeRows() = store.setHome(StoredHome())

        // The whole Home page: rows and each section's settings (#182).
        override suspend fun restoreHomeDefaults() = store.setHome(StoredHome(), clearSections = true)

        override suspend fun setHomeSectionSettings(
            section: HomeSection,
            settings: HomeSectionSettings,
        ) = store.setHomeSections(mapOf(section.name to encodeHomeSection(settings.clamped(), section.defaultSettings)))

        override suspend fun applyHomeSectionSettings(
            kind: HomeKind,
            settings: HomeSectionSettings,
        ) = store.setHomeSections(
            HomeSection.entries
                .filter { it.kind == kind }
                .associate { it.name to encodeHomeSection(settings.clamped(), it.defaultSettings) },
        )

        override suspend fun restoreHomeSection(section: HomeSection) =
            store.setHomeSections(mapOf(section.name to null))

        /**
         * Unknown names are dropped. Sections the stored order lacks are new: they follow it in their default order,
         * except the video sections (#275), which go right after the mix buttons; a new section off by default is hidden.
         */
        private fun home(stored: StoredHome): HomePreferences {
            val defaults = HomePreferences()
            val known = stored.order?.mapNotNull { enumOrNull<HomeSection>(it) }?.distinct()
            val new = known?.let { HomeSection.entries.filterNot { it in known } }.orEmpty()
            val order =
                known?.let {
                    val at = known.indexOf(HomeSection.Shortcuts) + 1
                    if (at == 0) {
                        // No mix buttons in the stored order: everything new follows it in the default order.
                        known + new
                    } else {
                        val (videos, others) = new.partition { it.kind == HomeKind.Videos }
                        known.take(at) + videos + known.drop(at) + others
                    }
                } ?: defaults.order
            val hidden =
                stored.hidden
                    ?.mapNotNull { enumOrNull<HomeSection>(it) }
                    ?.toSet()
                    ?.plus(new.filterNot { it.shownByDefault })
                    ?: defaults.hidden
            val settings =
                stored.sections
                    .mapNotNull { (name, value) ->
                        enumOrNull<HomeSection>(name)?.let { it to decodeHomeSection(value, it.defaultSettings) }
                    }.toMap()
            return HomePreferences(order, hidden, settings)
        }

        override suspend fun setLibraryPage(page: LibraryPagePreferences) {
            val defaults = LibraryPagePreferences()
            store.setLibraryPage(
                StoredLibraryPage(
                    shortcuts =
                        page.shortcuts
                            .distinct()
                            .ifEmpty { defaults.shortcuts }
                            .map { it.name },
                    knownShortcuts = LibraryShortcut.entries.map { it.name },
                    style = page.style.name,
                    columns = page.columns.takeIf { it in LibraryPagePreferences.COLUMNS } ?: defaults.columns,
                    landscapeColumns =
                        page.landscapeColumns.takeIf { it in LibraryPagePreferences.LANDSCAPE_COLUMNS }
                            ?: defaults.landscapeColumns,
                    spacing = page.spacing.name,
                ),
            )
        }

        override suspend fun restoreLibraryPageDefaults() = store.setLibraryPage(StoredLibraryPage())

        override suspend fun setAlbumPage(page: AlbumPagePreferences) {
            store.setAlbumPage(
                StoredAlbumPage(
                    headerBackground = page.headerBackground.name,
                    showQuality = page.showQuality,
                    hiddenButtons = page.hiddenButtons.map { it.name },
                    sectionOrder = completeOrder(page.sectionOrder).map { it.name },
                    showMoreFromArtist = page.showMoreFromArtist,
                    moreAlbumsSort = page.moreAlbumsSort.name,
                    alwaysShowTrackArtists = page.alwaysShowTrackArtists,
                    showTrackNumbers = page.showTrackNumbers,
                    showTrackThumbnails = page.showTrackThumbnails,
                    multilineTrackTitles = page.multilineTrackTitles,
                    showAbout = page.showAbout,
                ),
            )
        }

        override suspend fun restoreAlbumPageDefaults() = store.setAlbumPage(StoredAlbumPage())

        override suspend fun setArtistPage(page: ArtistPagePreferences) {
            store.setArtistPage(
                StoredArtistPage(
                    headerBackground = page.headerBackground.name,
                    hiddenButtons = page.hiddenButtons.map { it.name },
                    playAction = page.playAction.name,
                    sectionOrder = completeArtistOrder(page.sectionOrder).map { it.name },
                    albumsSort = page.albumsSort.name,
                    albumSubtitle = page.albumSubtitle.name,
                    albumColumns = page.albumColumns.coerceIn(ArtistPagePreferences.COLUMNS),
                    landscapeAlbumColumns =
                        page.landscapeAlbumColumns.coerceIn(
                            ArtistPagePreferences.LANDSCAPE_COLUMNS,
                        ),
                    showAppearsOn = page.showAppearsOn,
                    showTopTracks = page.showTopTracks,
                    topTracksCount = page.topTracksCount.coerceIn(ArtistPagePreferences.TOP_TRACKS),
                    showAbout = page.showAbout,
                    dynamicColors = page.dynamicColors,
                ),
            )
        }

        override suspend fun restoreArtistPageDefaults() = store.setArtistPage(StoredArtistPage())

        override suspend fun setGenrePage(page: GenrePagePreferences) {
            store.setGenrePage(
                StoredGenrePage(
                    headerBackground = page.headerBackground.name,
                    hiddenButtons = page.hiddenButtons.map { it.name },
                    sectionOrder = completeGenreOrder(page.sectionOrder).map { it.name },
                    showAlbums = page.showAlbums,
                    showArtists = page.showArtists,
                    showAlbumArtists = page.showAlbumArtists,
                    showTopTracks = page.showTopTracks,
                    topTracksCount = page.topTracksCount.coerceIn(GenrePagePreferences.TOP_TRACKS),
                    dynamicColors = page.dynamicColors,
                ),
            )
        }

        override suspend fun restoreGenrePageDefaults() = store.setGenrePage(StoredGenrePage())

        override suspend fun setPlaylistPage(page: PlaylistPagePreferences) {
            store.setPlaylistPage(
                StoredPlaylistPage(
                    headerBackground = page.headerBackground.name,
                    hiddenButtons = page.hiddenButtons.map { it.name },
                    dynamicColors = page.dynamicColors,
                ),
            )
        }

        override suspend fun restorePlaylistPageDefaults() = store.setPlaylistPage(StoredPlaylistPage())

        override suspend fun setSearchPage(page: SearchPagePreferences) {
            store.setSearchPage(
                StoredSearchPage(
                    singleLineChips = page.singleLineChips,
                    showFavorite = page.showFavorite,
                    trackAction = page.trackAction?.name,
                    sort = page.sort.name,
                ),
            )
        }

        override suspend fun restoreSearchPageDefaults() = store.setSearchPage(StoredSearchPage())

        override suspend fun setAdvanced(advanced: AdvancedPreferences) {
            store.setAdvanced(
                StoredAdvanced(
                    keepScreenOn = advanced.keepScreenOn.name,
                    orientation = advanced.orientation.name,
                    corners = advanced.corners.name,
                    showTrackNumber = advanced.showTrackNumber,
                    hideStatusBar = advanced.hideStatusBar,
                    checkUpdates = advanced.checkUpdates,
                ),
            )
        }

        override suspend fun restoreAdvancedDefaults() = store.setAdvanced(StoredAdvanced())

        /** Unknown names fall back to the defaults. */
        private fun advanced(stored: StoredAdvanced): AdvancedPreferences {
            val defaults = AdvancedPreferences()
            return AdvancedPreferences(
                keepScreenOn = enumOrNull<KeepScreenOn>(stored.keepScreenOn) ?: defaults.keepScreenOn,
                orientation = enumOrNull<ScreenOrientation>(stored.orientation) ?: defaults.orientation,
                corners = enumOrNull<CornerStyle>(stored.corners) ?: defaults.corners,
                showTrackNumber = stored.showTrackNumber ?: defaults.showTrackNumber,
                hideStatusBar = stored.hideStatusBar ?: defaults.hideStatusBar,
                checkUpdates = stored.checkUpdates ?: defaults.checkUpdates,
            )
        }

        /** Unknown names fall back to the defaults (an unknown track action = Same as default). */
        private fun searchPage(stored: StoredSearchPage): SearchPagePreferences {
            val defaults = SearchPagePreferences()
            return SearchPagePreferences(
                singleLineChips = stored.singleLineChips ?: defaults.singleLineChips,
                showFavorite = stored.showFavorite ?: defaults.showFavorite,
                trackAction = enumOrNull<TrackAction>(stored.trackAction),
                sort = enumOrNull<SearchSort>(stored.sort) ?: defaults.sort,
            )
        }

        /** Unknown names are dropped. */
        private fun playlistPage(stored: StoredPlaylistPage): PlaylistPagePreferences {
            val defaults = PlaylistPagePreferences()
            return PlaylistPagePreferences(
                headerBackground =
                    enumOrNull<PlaylistHeaderBackground>(stored.headerBackground) ?: defaults.headerBackground,
                hiddenButtons =
                    stored.hiddenButtons?.mapNotNull { enumOrNull<PlaylistButton>(it) }?.toSet()
                        ?: defaults.hiddenButtons,
                dynamicColors = stored.dynamicColors ?: defaults.dynamicColors,
            )
        }

        /** Unknown names are dropped, the order is completed and a count out of range is clamped. */
        private fun genrePage(stored: StoredGenrePage): GenrePagePreferences {
            val defaults = GenrePagePreferences()
            return GenrePagePreferences(
                headerBackground =
                    enumOrNull<GenreHeaderBackground>(stored.headerBackground) ?: defaults.headerBackground,
                hiddenButtons =
                    stored.hiddenButtons?.mapNotNull { enumOrNull<GenreButton>(it) }?.toSet() ?: defaults.hiddenButtons,
                sectionOrder =
                    stored.sectionOrder?.let { names ->
                        completeGenreOrder(names.mapNotNull { enumOrNull<GenreSection>(it) })
                    }
                        ?: defaults.sectionOrder,
                showAlbums = stored.showAlbums ?: defaults.showAlbums,
                showArtists = stored.showArtists ?: defaults.showArtists,
                showAlbumArtists = stored.showAlbumArtists ?: defaults.showAlbumArtists,
                showTopTracks = stored.showTopTracks ?: defaults.showTopTracks,
                topTracksCount =
                    stored.topTracksCount?.coerceIn(GenrePagePreferences.TOP_TRACKS) ?: defaults.topTracksCount,
                dynamicColors = stored.dynamicColors ?: defaults.dynamicColors,
            )
        }

        private fun completeGenreOrder(order: List<GenreSection>): List<GenreSection> =
            order.distinct().let { known -> known + GenreSection.entries.filterNot { it in known } }

        /** Unknown names are dropped, the order is completed and counts out of range are clamped. */
        private fun artistPage(stored: StoredArtistPage): ArtistPagePreferences {
            val defaults = ArtistPagePreferences()
            return ArtistPagePreferences(
                headerBackground =
                    enumOrNull<ArtistHeaderBackground>(stored.headerBackground) ?: defaults.headerBackground,
                hiddenButtons =
                    stored.hiddenButtons
                        ?.mapNotNull {
                            enumOrNull<ArtistButton>(
                                it,
                            )
                        }?.toSet() ?: defaults.hiddenButtons,
                playAction = enumOrNull<ArtistPlayAction>(stored.playAction) ?: defaults.playAction,
                sectionOrder =
                    stored.sectionOrder?.let { names ->
                        completeArtistOrder(names.mapNotNull { enumOrNull<ArtistSection>(it) })
                    }
                        ?: defaults.sectionOrder,
                albumsSort = enumOrNull<MoreAlbumsSort>(stored.albumsSort) ?: defaults.albumsSort,
                albumSubtitle = enumOrNull<ArtistAlbumSubtitle>(stored.albumSubtitle) ?: defaults.albumSubtitle,
                albumColumns = stored.albumColumns?.coerceIn(ArtistPagePreferences.COLUMNS) ?: defaults.albumColumns,
                landscapeAlbumColumns =
                    stored.landscapeAlbumColumns?.coerceIn(ArtistPagePreferences.LANDSCAPE_COLUMNS)
                        ?: defaults.landscapeAlbumColumns,
                showAppearsOn = stored.showAppearsOn ?: defaults.showAppearsOn,
                showTopTracks = stored.showTopTracks ?: defaults.showTopTracks,
                topTracksCount =
                    stored.topTracksCount?.coerceIn(ArtistPagePreferences.TOP_TRACKS) ?: defaults.topTracksCount,
                showAbout = stored.showAbout ?: defaults.showAbout,
                dynamicColors = stored.dynamicColors ?: defaults.dynamicColors,
            )
        }

        private fun completeArtistOrder(order: List<ArtistSection>): List<ArtistSection> =
            order.distinct().let { known -> known + ArtistPagePreferences.DEFAULT_SECTIONS.filterNot { it in known } }

        /** Unknown names are dropped; the order is completed so every section shows once. */
        private fun albumPage(stored: StoredAlbumPage): AlbumPagePreferences {
            val defaults = AlbumPagePreferences()
            return AlbumPagePreferences(
                headerBackground =
                    enumOrNull<AlbumHeaderBackground>(stored.headerBackground) ?: defaults.headerBackground,
                showQuality = stored.showQuality ?: defaults.showQuality,
                hiddenButtons =
                    stored.hiddenButtons?.mapNotNull { enumOrNull<AlbumButton>(it) }?.toSet() ?: defaults.hiddenButtons,
                sectionOrder =
                    stored.sectionOrder?.let { names ->
                        completeOrder(names.mapNotNull { enumOrNull<AlbumSection>(it) })
                    }
                        ?: defaults.sectionOrder,
                showMoreFromArtist = stored.showMoreFromArtist ?: defaults.showMoreFromArtist,
                moreAlbumsSort = enumOrNull<MoreAlbumsSort>(stored.moreAlbumsSort) ?: defaults.moreAlbumsSort,
                alwaysShowTrackArtists = stored.alwaysShowTrackArtists ?: defaults.alwaysShowTrackArtists,
                showTrackNumbers = stored.showTrackNumbers ?: defaults.showTrackNumbers,
                showTrackThumbnails = stored.showTrackThumbnails ?: defaults.showTrackThumbnails,
                multilineTrackTitles = stored.multilineTrackTitles ?: defaults.multilineTrackTitles,
                showAbout = stored.showAbout ?: defaults.showAbout,
            )
        }

        private fun completeOrder(order: List<AlbumSection>): List<AlbumSection> =
            order.distinct().let { known -> known + AlbumSection.entries.filterNot { it in known } }

        /**
         * Unknown or repeated tile names are dropped; none left (or none stored) means every tile. A tile the app did not
         * have when the list was saved is appended, so customized tiles still get new ones (Movies and Series, #270).
         */
        private fun libraryPage(stored: StoredLibraryPage): LibraryPagePreferences {
            val defaults = LibraryPagePreferences()
            val known =
                stored.knownShortcuts?.mapNotNull { enumOrNull<LibraryShortcut>(it) }
                    ?: (LibraryShortcut.entries - TILES_SINCE_270)
            return LibraryPagePreferences(
                shortcuts =
                    stored.shortcuts
                        ?.mapNotNull { enumOrNull<LibraryShortcut>(it) }
                        ?.distinct()
                        ?.ifEmpty { null }
                        ?.let { chosen -> chosen + LibraryShortcut.entries.filter { it !in chosen && it !in known } }
                        ?: defaults.shortcuts,
                style = enumOrNull<LibraryHubStyle>(stored.style) ?: defaults.style,
                columns = stored.columns?.takeIf { it in LibraryPagePreferences.COLUMNS } ?: defaults.columns,
                landscapeColumns =
                    stored.landscapeColumns?.takeIf { it in LibraryPagePreferences.LANDSCAPE_COLUMNS }
                        ?: defaults.landscapeColumns,
                spacing = enumOrNull<LibraryHubSpacing>(stored.spacing) ?: defaults.spacing,
            )
        }

        private fun nowPlaying(stored: StoredNowPlaying): NowPlayingPreferences {
            val defaults = NowPlayingPreferences()
            return NowPlayingPreferences(
                floatingMiniPlayer = stored.floatingMiniPlayer ?: defaults.floatingMiniPlayer,
                miniSwipeToSkip = stored.miniSwipeToSkip ?: defaults.miniSwipeToSkip,
                miniProgress = enumOrNull<MiniProgress>(stored.miniProgress) ?: defaults.miniProgress,
                background = enumOrNull<PlayerBackground>(stored.background) ?: defaults.background,
                progress = enumOrNull<PlayerProgress>(stored.progress) ?: defaults.progress,
                fallback = enumOrNull<ProgressFallback>(stored.fallback) ?: defaults.fallback,
                showRating = stored.showRating ?: defaults.showRating,
                coverTap = enumOrNull<CoverTap>(stored.coverTap) ?: defaults.coverTap,
                coverSwipe = stored.coverSwipe ?: defaults.coverSwipe,
                playButtonWhenPaused = stored.playButtonWhenPaused ?: defaults.playButtonWhenPaused,
            )
        }

        private fun mediaLists(stored: StoredMediaLists): MediaListPreferences {
            val defaults = MediaListPreferences()
            return MediaListPreferences(
                showItemCounts = stored.showItemCounts ?: defaults.showItemCounts,
                topButtonStyle = enumOrNull<TopButtonStyle>(stored.topButtonStyle) ?: defaults.topButtonStyle,
                hiddenTopButtons =
                    stored.hiddenTopButtons?.mapNotNull { enumOrNull<TopButton>(it) }?.toSet()
                        ?: defaults.hiddenTopButtons,
                invertedSortArrows = stored.invertedSortArrows ?: defaults.invertedSortArrows,
                hideBackButton = stored.hideBackButton ?: defaults.hideBackButton,
                trackInfo = enumOrNull<TrackInfo>(stored.trackInfo) ?: defaults.trackInfo,
                secondTrackInfo = enumOrNull<TrackInfo>(stored.secondTrackInfo) ?: defaults.secondTrackInfo,
                centerGridText = stored.centerGridText ?: defaults.centerGridText,
                favoriteOverlay = stored.favoriteOverlay ?: defaults.favoriteOverlay,
                offlineOverlay = stored.offlineOverlay ?: defaults.offlineOverlay,
                swipeRight = enumOrNull<SwipeAction>(stored.swipeRight) ?: defaults.swipeRight,
                swipeLeft = enumOrNull<SwipeAction>(stored.swipeLeft) ?: defaults.swipeLeft,
            )
        }

        override suspend fun setRatingMode(mode: RatingMode) = store.setRatingMode(mode.name)

        override suspend fun setQualityDetail(on: Boolean) = store.setQualityDetail(on)

        override suspend fun setOfflineMode(on: Boolean) = store.setOfflineMode(on)

        override suspend fun setAutoOffline(mode: AutoOffline) = store.setAutoOffline(mode.name)

        override suspend fun restoreOfflineDefaults() = store.clearOffline()

        override suspend fun setImages(images: ImagePreferences?) =
            store.setImages(images?.persistentCache, images?.wifiOnly, images?.highQuality)

        override suspend fun setSort(
            filter: LibraryFilter,
            sort: LibrarySort,
            reversed: Boolean,
        ) {
            if (sort in filter.sorts) store.setSort(filter.name, if (reversed) sort.name + REVERSED else sort.name)
        }

        override suspend fun setVideoSort(
            list: VideoList,
            sort: VideoSort,
        ) = store.setSort(VIDEO_SORT + list.name, sort.name)

        override suspend fun reverseSort(filter: LibraryFilter) =
            store.updateSort(filter.name) { stored ->
                val (sort, reversed) =
                    stored?.let { librarySorts(mapOf(filter.name to it))[filter] } ?: (filter.sorts.first() to false)
                if (reversed) sort.name else sort.name + REVERSED
            }

        /** Tab -> (sort, reversed) from "Name" or "Name,reversed" (#187); unknown tabs, sorts and suffixes drop. */
        private fun librarySorts(stored: Map<String, String>): Map<LibraryFilter, Pair<LibrarySort, Boolean>> =
            stored
                .mapNotNull { (tab, value) ->
                    val filter = enumOrNull<LibraryFilter>(tab) ?: return@mapNotNull null
                    val reversed = value.endsWith(REVERSED)
                    enumOrNull<LibrarySort>(value.removeSuffix(REVERSED))
                        ?.takeIf { it in filter.sorts }
                        ?.let { filter to (it to reversed) }
                }.toMap()

        override val recentSearches: Flow<List<String>> =
            store.recentSearches.map { it.take(MAX_RECENT_SEARCHES) }

        override suspend fun addRecentSearch(query: String) = store.updateRecentSearches { it.withRecentSearch(query) }

        override suspend fun clearRecentSearches() = store.updateRecentSearches { emptyList() }

        private inline fun <reified E : Enum<E>> enumOrNull(name: String?): E? =
            enumValues<E>().firstOrNull {
                it.name ==
                    name
            }

        private companion object {
            const val OPAQUE = 0xFF000000.toInt()

            /** Suffix of a stored sort run against its natural direction (#187). */
            const val REVERSED = ",reversed"

            /** Key prefix of a video grid's sort in the stored sorts (#325); no [LibraryFilter] name has it. */
            const val VIDEO_SORT = "video:"
        }
    }

/** Tiles added after the stored lists began; a list saved before them never knew them (#270). */
private val TILES_SINCE_270 = setOf(LibraryShortcut.Movies, LibraryShortcut.Series)
