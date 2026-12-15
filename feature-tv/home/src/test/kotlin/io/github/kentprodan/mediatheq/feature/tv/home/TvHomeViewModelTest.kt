package io.github.kentprodan.mediatheq.feature.tv.home

import com.google.common.truth.Truth.assertThat
import io.github.kentprodan.mediatheq.core.common.MqError
import io.github.kentprodan.mediatheq.core.data.GenreItem
import io.github.kentprodan.mediatheq.core.data.GenreRow
import io.github.kentprodan.mediatheq.core.data.HomeItems
import io.github.kentprodan.mediatheq.core.data.HomeShuffle
import io.github.kentprodan.mediatheq.core.data.Mix
import io.github.kentprodan.mediatheq.core.data.PlaylistItem
import io.github.kentprodan.mediatheq.core.data.SyncStatus
import io.github.kentprodan.mediatheq.core.data.TvCardStyle
import io.github.kentprodan.mediatheq.core.data.TvCarousel
import io.github.kentprodan.mediatheq.core.data.genreRows
import io.github.kentprodan.mediatheq.core.model.Album
import io.github.kentprodan.mediatheq.core.model.AppMode
import io.github.kentprodan.mediatheq.core.model.Artist
import io.github.kentprodan.mediatheq.core.model.HomeSection
import io.github.kentprodan.mediatheq.core.model.MediaId
import io.github.kentprodan.mediatheq.core.model.Series
import io.github.kentprodan.mediatheq.core.model.ServerId
import io.github.kentprodan.mediatheq.core.model.SyncStep
import io.github.kentprodan.mediatheq.core.model.Track
import io.github.kentprodan.mediatheq.core.model.UserData
import io.github.kentprodan.mediatheq.core.model.Video
import io.github.kentprodan.mediatheq.core.model.VideoKind
import io.github.kentprodan.mediatheq.core.playback.TrackTaps
import io.github.kentprodan.mediatheq.core.testing.FakeAppModeRepository
import io.github.kentprodan.mediatheq.core.testing.FakeLibraryPreferencesRepository
import io.github.kentprodan.mediatheq.core.testing.FakeLibraryRepository
import io.github.kentprodan.mediatheq.core.testing.FakeLibrarySyncRepository
import io.github.kentprodan.mediatheq.core.testing.FakePlaybackConnection
import io.github.kentprodan.mediatheq.core.testing.FakePlaylistRepository
import io.github.kentprodan.mediatheq.core.testing.FakeVideoRepository
import io.github.kentprodan.mediatheq.core.testing.MainDispatcherRule
import io.github.kentprodan.mediatheq.core.testing.TestClock
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

class TvHomeViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val library = FakeLibraryRepository()
    private val sync = FakeLibrarySyncRepository()
    private val playback = FakePlaybackConnection()
    private val preferences = FakeLibraryPreferencesRepository()
    private val playlists = FakePlaylistRepository()
    private val userData =
        io.github.kentprodan.mediatheq.core.testing
            .FakeUserDataRepository()

    private fun id(value: String) = MediaId(ServerId("s"), value)

    private fun day(n: Int) = Instant.fromEpochSeconds(0) + n.days

    private val ada = Artist(id("ar"), "Ada")
    private val alpha = Album(id("alpha"), "alpha", listOf(ada), dateAdded = day(1))
    private val beta =
        Album(id("beta"), "beta", listOf(ada), dateAdded = day(5), userData = UserData(isFavorite = true))

    private fun track(
        name: String,
        album: Album,
    ) = Track(id(name), name, listOf(ada), Duration.ZERO, albumId = album.id)

    private val tracks = listOf(track("a1", alpha), track("a2", alpha), track("b1", beta))

    private fun newViewModel() =
        TvHomeViewModel(
            library,
            sync,
            playback,
            TrackTaps(playback, preferences),
            playlists,
            preferences,
            HomeShuffle(1),
            TestClock(day(20)),
            mainDispatcherRule.testDispatcher,
        )

    private fun TestScope.viewModel(status: SyncStatus = SyncStatus.Idle(day(10))): TvHomeViewModel {
        sync.status.value = status
        val viewModel =
            newViewModel()
        backgroundScope.launch { viewModel.uiState.collect() }
        return viewModel
    }

    private fun TestScope.withLibrary(): TvHomeViewModel {
        library.albums.value = listOf(alpha, beta)
        library.tracks.value = tracks
        return viewModel()
    }

    private fun test(block: suspend TestScope.() -> Unit) = runTest(mainDispatcherRule.testDispatcher) { block() }

    @Test
    fun `before anything is collected the screen is loading`() =
        test {
            val viewModel =
                newViewModel()
            assertThat(viewModel.uiState.value).isEqualTo(TvHomeUiState.Loading)
        }

    @Test
    fun `rows follow the Home rows order with video and music together, new episodes one card per series (#431)`() =
        test {
            library.albums.value = listOf(alpha, beta)
            library.tracks.value = tracks
            val videos = FakeVideoRepository()
            val show = id("show")

            fun episode(n: Int) =
                Video(
                    id("e$n"),
                    VideoKind.Episode,
                    "E$n",
                    seriesId = show,
                    seriesName = "Show",
                    episodeNumber = n,
                    dateAdded = kotlin.time.Instant.fromEpochSeconds(n.toLong()),
                )
            videos.movies.value = listOf(episode(3), episode(2), episode(1))
            preferences.setHomeOrder(
                listOf(HomeSection.FavoriteAlbums, HomeSection.RecentlyAddedEpisodes) +
                    HomeSection.entries.filterNot {
                        it == HomeSection.FavoriteAlbums || it == HomeSection.RecentlyAddedEpisodes
                    },
            )
            preferences.setHomeHidden(emptySet())
            sync.status.value = SyncStatus.Idle(day(10))
            val viewModel =
                TvHomeViewModel(
                    library,
                    sync,
                    playback,
                    TrackTaps(playback, preferences),
                    playlists,
                    preferences,
                    HomeShuffle(1),
                    TestClock(day(20)),
                    mainDispatcherRule.testDispatcher,
                    videos,
                    FakeAppModeRepository(AppMode.Both),
                    userData,
                )
            backgroundScope.launch { viewModel.uiState.collect() }
            runCurrent()

            val rows = (viewModel.uiState.value as TvHomeUiState.Content).rows
            assertThat(rows.take(2).map { it.section })
                .containsExactly(HomeSection.FavoriteAlbums, HomeSection.RecentlyAddedEpisodes)
                .inOrder()
            viewModel.onAction(TvHomeAction.RemoveFromResume(id("e1")))
            runCurrent()
            assertThat(userData.calls).containsExactly("removeFromResume:e1")
            val episodes = rows.single { it.section == HomeSection.RecentlyAddedEpisodes }
            assertThat((episodes.items as HomeItems.Videos).videos.map { it.id }).containsExactly(id("e3"))
            assertThat(episodes.newEpisodes).containsExactly(show, 3)
        }

    @Test
    fun `Music Home shows music rows only, laid out by its own settings (#622)`() =
        test {
            library.albums.value = listOf(alpha, beta)
            library.tracks.value = tracks
            val videos = FakeVideoRepository()
            videos.movies.value = listOf(Video(id("m"), VideoKind.Movie, "M", dateAdded = day(3)))
            preferences.setHomeHidden(emptySet())
            preferences.setNavigation(
                preferences.preferences.value.navigation.copy(
                    tvMusicHome =
                        io.github.kentprodan.mediatheq.core.data.TvHomeLayout(
                            hidden = setOf(HomeSection.Shortcuts),
                            rowOrder = listOf(HomeSection.FavoriteAlbums.name),
                            carousel = io.github.kentprodan.mediatheq.core.data.TvCarousel.Off,
                            cardStyles = mapOf(HomeSection.FavoriteAlbums to TvCardStyle.Classic),
                        ),
                ),
            )
            sync.status.value = SyncStatus.Idle(day(10))
            val viewModel =
                TvHomeViewModel(
                    library,
                    sync,
                    playback,
                    TrackTaps(playback, preferences),
                    playlists,
                    preferences,
                    HomeShuffle(1),
                    TestClock(day(20)),
                    mainDispatcherRule.testDispatcher,
                    videos,
                    FakeAppModeRepository(AppMode.Both),
                    userData,
                    music = true,
                )
            backgroundScope.launch { viewModel.uiState.collect() }
            runCurrent()

            val content = viewModel.uiState.value as TvHomeUiState.Content
            assertThat(content.rows.map { it.section }).doesNotContain(HomeSection.Shortcuts)
            assertThat(content.rows.none { it.items is HomeItems.Videos }).isTrue()
            assertThat(content.rows.map { it.section }).contains(HomeSection.FavoriteAlbums)
            assertThat(content.rowOrder).containsExactly(HomeSection.FavoriteAlbums.name)
            assertThat(content.cardStyles).containsExactly(HomeSection.FavoriteAlbums, TvCardStyle.Classic)
            assertThat(content.featured).isEmpty()
        }

    @Test
    fun `rows follow the phone's sections in their order, empty ones left out`() =
        test {
            preferences.setHomeOrder(listOf(HomeSection.FavoriteAlbums, HomeSection.RecentlyAddedAlbums))
            val viewModel = withLibrary()

            val rows = (viewModel.uiState.value as TvHomeUiState.Content).rows
            assertThat(rows.take(2).map { it.section })
                .containsExactly(HomeSection.FavoriteAlbums, HomeSection.RecentlyAddedAlbums)
                .inOrder()
            assertThat((rows[0].items as HomeItems.Albums).albums).containsExactly(beta)
            assertThat((rows[1].items as HomeItems.Albums).albums).containsExactly(beta, alpha).inOrder()
            // No playlists: that section is empty and left out, as on the phone.
            assertThat(rows.map { it.section }).doesNotContain(HomeSection.FavoritePlaylists)
        }

    @Test
    fun `an empty library shows the sync, its failure, or that the server has no music`() =
        test {
            val viewModel = viewModel(SyncStatus.Running(SyncStep.Albums, 120, 900))
            assertThat(viewModel.uiState.value).isEqualTo(TvHomeUiState.Syncing(120, 900, SyncStep.Albums))

            sync.status.value = SyncStatus.Failed(MqError.Network, null)
            runCurrent()
            assertThat(viewModel.uiState.value).isEqualTo(TvHomeUiState.Error(MqError.Network))

            sync.status.value = SyncStatus.Idle(day(10))
            runCurrent()
            assertThat(viewModel.uiState.value).isEqualTo(TvHomeUiState.Empty)

            // Retry from those states.
            viewModel.onAction(TvHomeAction.Sync)
            runCurrent()
            assertThat(sync.syncCalls).isEqualTo(1)
        }

    @Test
    fun `before the first sync starts the screen shows the sync without numbers`() =
        test {
            assertThat(viewModel(SyncStatus.Idle(null)).uiState.value).isEqualTo(TvHomeUiState.Syncing())
        }

    @Test
    fun `the menu plays, shuffles and queues a cover's tracks`() =
        test {
            val viewModel = withLibrary()
            val target = TvHomeTarget.Album(alpha.id)

            viewModel.onAction(TvHomeAction.Play(target))
            viewModel.onAction(TvHomeAction.Play(target, shuffle = true))
            viewModel.onAction(TvHomeAction.AddToQueue(TvHomeTarget.Song(tracks[2])))
            runCurrent()

            assertThat(playback.plays.map { it.queue to it.shuffle })
                .containsExactly(tracks.take(2) to false, tracks.take(2) to true)
                .inOrder()
            assertThat(playback.addedToQueue).containsExactly(listOf(tracks[2]))
        }

    @Test
    fun `a track plays its row from it, a mix plays its tracks`() =
        test {
            val viewModel = withLibrary()

            viewModel.onAction(TvHomeAction.PlayTracks(tracks, 1))
            viewModel.onAction(TvHomeAction.PlayMix(Mix.Tracks))
            runCurrent()

            assertThat(playback.plays.first().startIndex).isEqualTo(1)
            assertThat(playback.plays.last().queue).containsExactlyElementsIn(tracks)
        }

    @Test
    fun `an artist plays its albums one after the other, a playlist its entries`() =
        test {
            val viewModel = withLibrary()
            library.artistAlbums.value = mapOf(ada.id to listOf(alpha, beta))
            playlists.items.value = mapOf(id("pl") to listOf(PlaylistItem("e1", 0, tracks[2])))

            viewModel.onAction(TvHomeAction.Play(TvHomeTarget.Artist(ada.id)))
            viewModel.onAction(TvHomeAction.AddToQueue(TvHomeTarget.Playlist(id("pl"))))
            runCurrent()

            assertThat(playback.plays.single().queue).containsExactlyElementsIn(tracks).inOrder()
            assertThat(playback.addedToQueue).containsExactly(listOf(tracks[2]))
        }

    @Test
    fun `the album mix plays every album whole`() =
        test {
            val viewModel = withLibrary()

            viewModel.onAction(TvHomeAction.PlayMix(Mix.Albums))
            runCurrent()

            assertThat(playback.plays.single().queue).containsExactlyElementsIn(tracks)
        }

    @Test
    fun `genre rows mix movies and series of each picked genre, newest first, in the order picked (#431)`() {
        fun at(n: Long) = Instant.fromEpochSeconds(n)
        val heat = Video(id("m1"), VideoKind.Movie, "Heat", genres = listOf("Crime", "Drama"), dateAdded = at(1))
        val up = Video(id("m2"), VideoKind.Movie, "Up", genres = listOf("Animation"), dateAdded = at(3))
        val wire = Series(id("s1"), "The Wire", genres = listOf("Crime"), dateAdded = at(2))

        val rows = genreRows(listOf("Crime", "Western", "Animation"), listOf(heat, up), listOf(wire), 20)

        assertThat(rows.map { it.genre }).containsExactly("Crime", "Animation").inOrder()
        assertThat(rows.first().items.map { it.id }).containsExactly(wire.id, heat.id).inOrder()
    }

    @Test
    fun `the carousel shows new albums by default and the immersive rows from Settings (#521)`() =
        test {
            preferences.setNavigation(
                preferences.preferences.value.navigation
                    .copy(tvImmersiveRows = setOf(HomeSection.FavoriteAlbums)),
            )
            val state = withLibrary().uiState.value as TvHomeUiState.Content

            assertThat(state.carousel).isEqualTo(TvCarousel.Card)
            assertThat(state.featuredSection).isEqualTo(HomeSection.RecentlyAddedAlbums)
            assertThat(state.featured.map { it.id }).containsExactly(beta.id, alpha.id).inOrder()
            assertThat(state.immersiveRows).containsExactly(HomeSection.FavoriteAlbums)
        }

    @Test
    fun `the default shows new albums when no unwatched video is left, a chosen section stays (#521, #575)`() =
        test {
            library.albums.value = listOf(alpha, beta)
            library.tracks.value = tracks
            val videos = FakeVideoRepository()
            videos.movies.value = listOf(Video(id("m1"), VideoKind.Movie, "Seen", userData = UserData(played = true)))
            val viewModel =
                TvHomeViewModel(
                    library,
                    sync,
                    playback,
                    TrackTaps(playback, preferences),
                    playlists,
                    preferences,
                    HomeShuffle(1),
                    TestClock(day(20)),
                    mainDispatcherRule.testDispatcher,
                    videos,
                    FakeAppModeRepository(AppMode.Both),
                    userData,
                )
            backgroundScope.launch { viewModel.uiState.collect() }
            runCurrent()

            var state = viewModel.uiState.value as TvHomeUiState.Content
            assertThat(state.featuredSection).isEqualTo(HomeSection.RecentlyAddedAlbums)
            assertThat(state.featured.map { it.id }).containsExactly(beta.id, alpha.id).inOrder()

            preferences.setNavigation(
                preferences.preferences.value.navigation
                    .copy(tvCarouselSources = listOf(HomeSection.RecentlyAddedMovies)),
            )
            runCurrent()
            state = viewModel.uiState.value as TvHomeUiState.Content
            assertThat(state.featuredSection).isEqualTo(HomeSection.RecentlyAddedMovies)
            assertThat(state.featured).isEmpty()
        }

    @Test
    fun `a carousel turned off has no slides (#521)`() =
        test {
            preferences.setNavigation(
                preferences.preferences.value.navigation
                    .copy(tvCarousel = TvCarousel.Off),
            )

            assertThat((withLibrary().uiState.value as TvHomeUiState.Content).featured).isEmpty()
        }

    @Test
    fun `the carousel sources are the chosen ones the mode has, else the default (#575)`() {
        assertThat(carouselSources(null, AppMode.Both))
            .containsExactly(
                HomeSection.RecentlyAddedMovies,
                HomeSection.RecentlyAddedEpisodes,
                HomeSection.ContinueWatching,
            ).inOrder()
        assertThat(carouselSources(null, AppMode.Music)).containsExactly(HomeSection.RecentlyAddedAlbums)
        assertThat(carouselSources(listOf(HomeSection.FavoriteAlbums, HomeSection.ContinueWatching), AppMode.Music))
            .containsExactly(HomeSection.FavoriteAlbums)
        assertThat(carouselSources(listOf(HomeSection.ContinueWatching), AppMode.Music))
            .containsExactly(HomeSection.RecentlyAddedAlbums)
    }

    @Test
    fun `several sources take turns, an item in two shows once, at most six slides (#575)`() {
        fun movies(vararg n: Int) = n.map { Featured.Movie(Video(id("v$it"), VideoKind.Movie, "Movie $it")) }
        val mixed =
            mixSlides(
                mapOf(
                    HomeSection.RecentlyAddedMovies to movies(1, 2, 3, 4),
                    HomeSection.ContinueWatching to movies(2, 9),
                    HomeSection.RecentlyAddedEpisodes to emptyList(),
                ),
            )

        assertThat(mixed.map { it.second.id.itemId }).containsExactly("v1", "v2", "v9", "v3", "v4").inOrder()
        assertThat(mixed[0].first).isEqualTo(HomeSection.RecentlyAddedMovies)
        assertThat(mixed[1].first).isEqualTo(HomeSection.ContinueWatching)
        assertThat(mixSlides(mapOf(HomeSection.RecentlyAddedMovies to movies(*(1..9).toList().toIntArray()))))
            .hasSize(FEATURED_COUNT)
    }

    @Test
    fun `the carousel leaves out watched videos on demand and keeps at most six slides (#521)`() {
        val videos =
            (1..8).map {
                Video(id("v$it"), VideoKind.Movie, "Movie $it", userData = UserData(played = it <= 2))
            }

        assertThat(featured(HomeItems.Videos(videos, wide = false), skipWatched = true).map { it.id })
            .containsExactlyElementsIn((3..8).map { id("v$it") })
            .inOrder()
        assertThat(featured(HomeItems.Videos(videos, wide = false), skipWatched = false).map { it.id })
            .containsExactlyElementsIn((1..6).map { id("v$it") })
            .inOrder()
    }
}
