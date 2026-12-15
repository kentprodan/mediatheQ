package io.github.kentprodan.mediatheq.provider.jellyfin

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import io.github.kentprodan.mediatheq.core.model.ProviderKind
import io.github.kentprodan.mediatheq.core.server.MediaServer
import io.github.kentprodan.mediatheq.core.server.ServerCapabilities

/** What Jellyfin 12 can do: everything the app knows (ADR 0043). */
internal val JellyfinCapabilities = ServerCapabilities(video = true)

@Module
@InstallIn(SingletonComponent::class)
internal object JellyfinModule {
    @Provides
    @IntoSet
    fun mediaServer(
        auth: JellyfinAuthSource,
        library: JellyfinLibrarySource,
        playback: JellyfinPlaybackSource,
        userData: JellyfinUserDataSink,
        playlists: JellyfinPlaylistEditor,
        lyrics: JellyfinLyricsSource,
        live: JellyfinLiveEvents,
    ): MediaServer =
        MediaServer(
            ProviderKind.Jellyfin,
            JellyfinCapabilities,
            auth,
            library,
            playback,
            userData,
            playlists,
            lyrics,
            live,
        )

    // shortcut: the app mode and video repositories still read one ServerCapabilities (Jellyfin's) until the libraries
    // plan replaces the app mode; the sync and LiveSync ask the registry per server.
    @Provides
    fun capabilities(): ServerCapabilities = JellyfinCapabilities
}
