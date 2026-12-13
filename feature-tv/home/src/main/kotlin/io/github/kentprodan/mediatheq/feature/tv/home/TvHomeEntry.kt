package io.github.kentprodan.mediatheq.feature.tv.home

import androidx.compose.runtime.Composable
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import io.github.kentprodan.mediatheq.core.navigation.AlbumKey
import io.github.kentprodan.mediatheq.core.navigation.ArtistKey
import io.github.kentprodan.mediatheq.core.navigation.HomeKey
import io.github.kentprodan.mediatheq.core.navigation.MovieKey
import io.github.kentprodan.mediatheq.core.navigation.Navigator
import io.github.kentprodan.mediatheq.core.navigation.PlaylistKey
import io.github.kentprodan.mediatheq.core.navigation.SeriesKey
import io.github.kentprodan.mediatheq.core.navigation.VideoPlayerKey

/** Registers Home on TV (#236); album, artist and playlist pages are their own entries. */
fun EntryProviderScope<NavKey>.tvHomeEntry(navigator: Navigator) {
    entry<HomeKey> { TvHomeRoute(homeNavigation(navigator)) }
}

/** The Music page's Home tab (#622): Home with music only, laid out by its own settings. */
@Composable
fun TvMusicHomeRoute(navigator: Navigator) = TvHomeRoute(homeNavigation(navigator), music = true)

private fun homeNavigation(navigator: Navigator) =
    TvHomeNavigation(
        onOpenAlbum = { navigator.navigateTo(AlbumKey(it)) },
        onOpenArtist = { navigator.navigateTo(ArtistKey(it)) },
        onOpenPlaylist = { navigator.navigateTo(PlaylistKey(it)) },
        onOpenMovie = { navigator.navigateTo(MovieKey(it)) },
        onOpenSeries = { navigator.navigateTo(SeriesKey(it)) },
        onPlayVideo = { id, at -> navigator.navigateTo(VideoPlayerKey(id, at.inWholeMilliseconds)) },
    )
