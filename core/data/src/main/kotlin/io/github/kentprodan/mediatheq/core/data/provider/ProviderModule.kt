package io.github.kentprodan.mediatheq.core.data.provider

import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.github.kentprodan.mediatheq.core.model.ProviderKind
import io.github.kentprodan.mediatheq.core.server.AuthSource
import io.github.kentprodan.mediatheq.core.server.LibrarySource
import io.github.kentprodan.mediatheq.core.server.LiveEvents
import io.github.kentprodan.mediatheq.core.server.LyricsSource
import io.github.kentprodan.mediatheq.core.server.PlaybackSource
import io.github.kentprodan.mediatheq.core.server.PlaylistEditor
import io.github.kentprodan.mediatheq.core.server.SavedServers
import io.github.kentprodan.mediatheq.core.server.UserDataSink

/** The server sources the repositories inject: each routes a call to the provider of its server (ADR 0043). */
@Module
@InstallIn(SingletonComponent::class)
internal interface ProviderModule {
    @Binds
    fun librarySource(source: RoutingLibrarySource): LibrarySource

    @Binds
    fun playbackSource(source: RoutingPlaybackSource): PlaybackSource

    @Binds
    fun userDataSink(sink: RoutingUserDataSink): UserDataSink

    @Binds
    fun playlistEditor(editor: RoutingPlaylistEditor): PlaylistEditor

    @Binds
    fun lyricsSource(source: RoutingLyricsSource): LyricsSource

    @Binds
    fun liveEvents(events: RoutingLiveEvents): LiveEvents

    @Binds
    fun savedServers(directory: AccountDirectory): SavedServers

    companion object {
        // shortcut: sign-in and the account list still use Jellyfin's AuthSource; Task 5 of #249 picks it per account.
        @Provides
        fun authSource(registry: ProviderRegistry): AuthSource = registry[ProviderKind.Jellyfin].auth
    }
}
