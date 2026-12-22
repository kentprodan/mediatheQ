package io.github.kentprodan.mediatheq.feature.home

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import io.github.kentprodan.mediatheq.core.navigation.AddAccountKey
import io.github.kentprodan.mediatheq.core.navigation.AlbumKey
import io.github.kentprodan.mediatheq.core.navigation.ArtistKey
import io.github.kentprodan.mediatheq.core.navigation.HomeKey
import io.github.kentprodan.mediatheq.core.navigation.HomeSectionListKey
import io.github.kentprodan.mediatheq.core.navigation.HomeSectionSettingsKey
import io.github.kentprodan.mediatheq.core.navigation.MovieKey
import io.github.kentprodan.mediatheq.core.navigation.Navigator
import io.github.kentprodan.mediatheq.core.navigation.PlaylistKey
import io.github.kentprodan.mediatheq.core.navigation.ProvidersSettingsKey
import io.github.kentprodan.mediatheq.core.navigation.SeriesKey
import io.github.kentprodan.mediatheq.core.navigation.SettingsKey
import io.github.kentprodan.mediatheq.core.navigation.VideoPlayerKey

/** Registers the Home tab root; [onOpenDownloads] and [onOpenSearch] switch to their tab (or open over Home). */
fun EntryProviderScope<NavKey>.homeEntry(
    navigator: Navigator,
    onOpenDownloads: () -> Unit,
    onOpenSearch: () -> Unit,
) {
    entry<HomeKey> {
        HomeRoute(
            HomeNavigation(
                onOpenAlbum = { navigator.navigateTo(AlbumKey(it)) },
                onOpenAlbumFrom = { id, origin -> navigator.navigateTo(AlbumKey(id, origin)) },
                onOpenArtist = { navigator.navigateTo(ArtistKey(it)) },
                onOpenArtistFrom = { id, origin -> navigator.navigateTo(ArtistKey(id, origin)) },
                onOpenPlaylist = { navigator.navigateTo(PlaylistKey(it)) },
                onOpenSettings = { navigator.navigateTo(SettingsKey) },
                onOpenServers = { navigator.navigateTo(ProvidersSettingsKey) },
                onOpenDownloads = onOpenDownloads,
                onOpenSearch = onOpenSearch,
                onOpenSection = { navigator.navigateTo(HomeSectionListKey(it)) },
                onPlayVideo = { id, start -> navigator.navigateTo(VideoPlayerKey(id, start.inWholeMilliseconds)) },
                onOpenMovie = { navigator.navigateTo(MovieKey(it)) },
                onOpenSeries = { navigator.navigateTo(SeriesKey(it)) },
                onAddProfile = { navigator.navigateTo(AddAccountKey(it)) },
            ),
        )
    }
    // A section's own settings (#182), opened from its gear in Settings -> Home page.
    entry<HomeSectionSettingsKey> { HomeSectionSettingsRoute(it.section, onBack = { navigator.back() }) }
}
