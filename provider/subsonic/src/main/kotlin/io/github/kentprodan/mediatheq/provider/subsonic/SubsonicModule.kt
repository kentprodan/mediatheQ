package io.github.kentprodan.mediatheq.provider.subsonic

import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import io.github.kentprodan.mediatheq.core.model.ProviderKind
import io.github.kentprodan.mediatheq.core.server.MediaServer
import io.github.kentprodan.mediatheq.core.server.SavedServers
import io.github.kentprodan.mediatheq.core.server.ServerCapabilities
import okhttp3.Interceptor

/** What Navidrome 0.65 can do through OpenSubsonic (design 5.5): no video, Quick Connect or push, 5-step ratings. */
internal val SubsonicCapabilities =
    ServerCapabilities(
        video = false,
        quickConnect = false,
        liveEvents = false,
        ratingSteps = 5,
        spatialAudioInfo = false,
        reportsProgress = false,
        seekableConversions = false,
    )

@Module
@InstallIn(SingletonComponent::class)
internal interface SubsonicModule {
    @Binds
    @IntoSet
    fun authInterceptor(interceptor: SubsonicAuthInterceptor): Interceptor

    companion object {
        @Provides
        @IntoSet
        fun mediaServer(
            auth: SubsonicAuthSource,
            library: SubsonicLibrarySource,
            playback: SubsonicPlaybackSource,
            userData: SubsonicUserDataSink,
            lyrics: SubsonicLyricsSource,
            playlists: SubsonicPlaylistEditor,
        ): MediaServer =
            MediaServer(
                ProviderKind.Subsonic,
                SubsonicCapabilities,
                auth,
                library,
                playback,
                userData,
                playlists,
                lyrics,
                SubsonicLiveEventsStub,
            )

        @Provides
        fun credentialSource(servers: SavedServers): SubsonicCredentialSource = savedCredentials(servers)
    }
}
