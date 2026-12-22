// Generated from the :core:server interfaces (tools/gen_routing.py); keep in step when they change.
package io.github.kentprodan.mediatheq.core.data.provider

import io.github.kentprodan.mediatheq.core.common.MqResult
import io.github.kentprodan.mediatheq.core.model.Album
import io.github.kentprodan.mediatheq.core.model.Artist
import io.github.kentprodan.mediatheq.core.model.Artwork
import io.github.kentprodan.mediatheq.core.model.Chapter
import io.github.kentprodan.mediatheq.core.model.DeviceProfile
import io.github.kentprodan.mediatheq.core.model.Lyrics
import io.github.kentprodan.mediatheq.core.model.MediaId
import io.github.kentprodan.mediatheq.core.model.MediaSegment
import io.github.kentprodan.mediatheq.core.model.Person
import io.github.kentprodan.mediatheq.core.model.PlaybackReport
import io.github.kentprodan.mediatheq.core.model.PlaybackStream
import io.github.kentprodan.mediatheq.core.model.PlayerExtras
import io.github.kentprodan.mediatheq.core.model.Playlist
import io.github.kentprodan.mediatheq.core.model.PlaylistEntry
import io.github.kentprodan.mediatheq.core.model.RemoteSession
import io.github.kentprodan.mediatheq.core.model.Season
import io.github.kentprodan.mediatheq.core.model.Series
import io.github.kentprodan.mediatheq.core.model.StreamChoice
import io.github.kentprodan.mediatheq.core.model.Track
import io.github.kentprodan.mediatheq.core.model.TrickplayInfo
import io.github.kentprodan.mediatheq.core.model.UserData
import io.github.kentprodan.mediatheq.core.model.Video
import io.github.kentprodan.mediatheq.core.model.VideoCollection
import io.github.kentprodan.mediatheq.core.server.LibraryPage
import io.github.kentprodan.mediatheq.core.server.LibrarySource
import io.github.kentprodan.mediatheq.core.server.LiveEvent
import io.github.kentprodan.mediatheq.core.server.LiveEvents
import io.github.kentprodan.mediatheq.core.server.LyricsSource
import io.github.kentprodan.mediatheq.core.server.PlaybackSource
import io.github.kentprodan.mediatheq.core.server.PlaylistEditor
import io.github.kentprodan.mediatheq.core.server.SignedInServer
import io.github.kentprodan.mediatheq.core.server.UserDataSink
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import kotlin.time.Duration

/** [LibrarySource] of the provider each call's server belongs to (ADR 0043 amended, #249). */
internal class RoutingLibrarySource
    @Inject
    constructor(
        private val registry: ProviderRegistry,
    ) : LibrarySource {
        override suspend fun albumArtists(
            server: SignedInServer,
            startIndex: Int,
            limit: Int,
        ): MqResult<LibraryPage<Artist>> = registry.of(server.serverId).library.albumArtists(server, startIndex, limit)

        override suspend fun albums(
            server: SignedInServer,
            startIndex: Int,
            limit: Int,
        ): MqResult<LibraryPage<Album>> = registry.of(server.serverId).library.albums(server, startIndex, limit)

        override suspend fun tracks(
            server: SignedInServer,
            startIndex: Int,
            limit: Int,
        ): MqResult<LibraryPage<Track>> = registry.of(server.serverId).library.tracks(server, startIndex, limit)

        override suspend fun playlists(
            server: SignedInServer,
            startIndex: Int,
            limit: Int,
        ): MqResult<LibraryPage<Playlist>> = registry.of(server.serverId).library.playlists(server, startIndex, limit)

        override suspend fun movies(
            server: SignedInServer,
            startIndex: Int,
            limit: Int,
        ): MqResult<LibraryPage<Video>> = registry.of(server.serverId).library.movies(server, startIndex, limit)

        override suspend fun series(
            server: SignedInServer,
            startIndex: Int,
            limit: Int,
        ): MqResult<LibraryPage<Series>> = registry.of(server.serverId).library.series(server, startIndex, limit)

        override suspend fun seasons(
            server: SignedInServer,
            startIndex: Int,
            limit: Int,
        ): MqResult<LibraryPage<Season>> = registry.of(server.serverId).library.seasons(server, startIndex, limit)

        override suspend fun episodes(
            server: SignedInServer,
            startIndex: Int,
            limit: Int,
        ): MqResult<LibraryPage<Video>> = registry.of(server.serverId).library.episodes(server, startIndex, limit)

        override suspend fun collections(
            server: SignedInServer,
            startIndex: Int,
            limit: Int,
        ): MqResult<LibraryPage<VideoCollection>> =
            registry.of(server.serverId).library.collections(server, startIndex, limit)

        override suspend fun collectionItems(
            server: SignedInServer,
            collectionId: MediaId,
            startIndex: Int,
            limit: Int,
        ): MqResult<LibraryPage<MediaId>> =
            registry.of(server.serverId).library.collectionItems(server, collectionId, startIndex, limit)

        override suspend fun resumeVideos(
            server: SignedInServer,
            limit: Int,
        ): MqResult<Map<MediaId, UserData>> = registry.of(server.serverId).library.resumeVideos(server, limit)

        override suspend fun instantMix(
            server: SignedInServer,
            seed: MediaId,
            limit: Int,
        ): MqResult<List<MediaId>> = registry.of(server.serverId).library.instantMix(server, seed, limit)

        override suspend fun people(
            server: SignedInServer,
            itemId: MediaId,
        ): MqResult<List<Person>> = registry.of(server.serverId).library.people(server, itemId)

        override suspend fun searchPeople(
            server: SignedInServer,
            query: String,
            limit: Int,
        ): MqResult<List<Person>> = registry.of(server.serverId).library.searchPeople(server, query, limit)

        override suspend fun personItems(
            server: SignedInServer,
            personId: MediaId,
        ): MqResult<List<MediaId>> = registry.of(server.serverId).library.personItems(server, personId)

        override suspend fun similarVideos(
            server: SignedInServer,
            itemId: MediaId,
            limit: Int,
        ): MqResult<List<MediaId>> = registry.of(server.serverId).library.similarVideos(server, itemId, limit)

        override suspend fun similarAlbums(
            server: SignedInServer,
            albumId: MediaId,
            limit: Int,
        ): MqResult<List<MediaId>> = registry.of(server.serverId).library.similarAlbums(server, albumId, limit)

        override suspend fun similarArtists(
            server: SignedInServer,
            artistId: MediaId,
            limit: Int,
        ): MqResult<List<MediaId>> = registry.of(server.serverId).library.similarArtists(server, artistId, limit)

        override suspend fun playerExtras(
            server: SignedInServer,
            videoId: MediaId,
        ): MqResult<PlayerExtras> = registry.of(server.serverId).library.playerExtras(server, videoId)

        override suspend fun segments(
            server: SignedInServer,
            videoId: MediaId,
        ): MqResult<List<MediaSegment>> = registry.of(server.serverId).library.segments(server, videoId)

        override fun trickplayTileUrl(
            baseUrl: String,
            videoId: MediaId,
            trickplay: TrickplayInfo,
            index: Int,
        ): String = registry.of(videoId.serverId).library.trickplayTileUrl(baseUrl, videoId, trickplay, index)

        override fun chapterImageUrl(
            baseUrl: String,
            videoId: MediaId,
            chapter: Chapter,
            widthPx: Int,
        ): String? = registry.of(videoId.serverId).library.chapterImageUrl(baseUrl, videoId, chapter, widthPx)

        override suspend fun playlist(
            server: SignedInServer,
            playlistId: MediaId,
        ): MqResult<Playlist> = registry.of(server.serverId).library.playlist(server, playlistId)

        override fun imageUrl(
            baseUrl: String,
            artwork: Artwork,
            widthPx: Int,
        ): String = registry.forBaseUrl(baseUrl).library.imageUrl(baseUrl, artwork, widthPx)

        override suspend fun image(
            baseUrl: String,
            artwork: Artwork,
            widthPx: Int,
        ): MqResult<ByteArray> = registry.forBaseUrl(baseUrl).library.image(baseUrl, artwork, widthPx)

        override suspend fun playlistEntries(
            server: SignedInServer,
            playlistId: MediaId,
            startIndex: Int,
            limit: Int,
        ): MqResult<LibraryPage<PlaylistEntry>> =
            registry.of(server.serverId).library.playlistEntries(server, playlistId, startIndex, limit)
    }

/** [PlaybackSource] of the provider each call's server belongs to (ADR 0043 amended, #249). */
internal class RoutingPlaybackSource
    @Inject
    constructor(
        private val registry: ProviderRegistry,
    ) : PlaybackSource {
        override suspend fun stream(
            server: SignedInServer,
            itemId: MediaId,
            profile: DeviceProfile,
            choice: StreamChoice,
        ): MqResult<PlaybackStream> = registry.of(server.serverId).playback.stream(server, itemId, profile, choice)

        override fun streamHeaders(server: SignedInServer): Map<String, String> =
            registry.of(server.serverId).playback.streamHeaders(server)

        override suspend fun reportCapabilities(server: SignedInServer): MqResult<Unit> =
            registry.of(server.serverId).playback.reportCapabilities(server)

        override suspend fun remoteSessions(server: SignedInServer): MqResult<List<RemoteSession>> =
            registry.of(server.serverId).playback.remoteSessions(server)

        override suspend fun playOn(
            server: SignedInServer,
            session: RemoteSession,
            itemId: MediaId,
            startPosition: Duration,
        ): MqResult<Unit> = registry.of(server.serverId).playback.playOn(server, session, itemId, startPosition)

        override suspend fun reportStart(
            server: SignedInServer,
            report: PlaybackReport,
        ): MqResult<Unit> = registry.of(server.serverId).playback.reportStart(server, report)

        override suspend fun reportProgress(
            server: SignedInServer,
            report: PlaybackReport,
        ): MqResult<Unit> = registry.of(server.serverId).playback.reportProgress(server, report)

        override suspend fun reportStopped(
            server: SignedInServer,
            report: PlaybackReport,
            failed: Boolean,
        ): MqResult<Unit> = registry.of(server.serverId).playback.reportStopped(server, report, failed)
    }

/** [UserDataSink] of the provider each call's server belongs to (ADR 0043 amended, #249). */
internal class RoutingUserDataSink
    @Inject
    constructor(
        private val registry: ProviderRegistry,
    ) : UserDataSink {
        override suspend fun setFavorite(
            server: SignedInServer,
            itemId: MediaId,
            isFavorite: Boolean,
        ): MqResult<Unit> = registry.of(server.serverId).userData.setFavorite(server, itemId, isFavorite)

        override suspend fun setPlayed(
            server: SignedInServer,
            itemId: MediaId,
            played: Boolean,
        ): MqResult<Unit> = registry.of(server.serverId).userData.setPlayed(server, itemId, played)

        override suspend fun clearResume(
            server: SignedInServer,
            itemId: MediaId,
        ): MqResult<Unit> = registry.of(server.serverId).userData.clearResume(server, itemId)

        override suspend fun setRating(
            server: SignedInServer,
            itemId: MediaId,
            rating: Double?,
        ): MqResult<Unit> = registry.of(server.serverId).userData.setRating(server, itemId, rating)
    }

/** [PlaylistEditor] of the provider each call's server belongs to (ADR 0043 amended, #249). */
internal class RoutingPlaylistEditor
    @Inject
    constructor(
        private val registry: ProviderRegistry,
    ) : PlaylistEditor {
        override suspend fun create(
            server: SignedInServer,
            name: String,
        ): MqResult<MediaId> = registry.of(server.serverId).playlists.create(server, name)

        override suspend fun rename(
            server: SignedInServer,
            playlistId: MediaId,
            name: String,
        ): MqResult<Unit> = registry.of(server.serverId).playlists.rename(server, playlistId, name)

        override suspend fun deletePlaylist(
            server: SignedInServer,
            playlistId: MediaId,
        ): MqResult<Unit> = registry.of(server.serverId).playlists.deletePlaylist(server, playlistId)

        override suspend fun add(
            server: SignedInServer,
            playlistId: MediaId,
            trackIds: List<MediaId>,
        ): MqResult<Unit> = registry.of(server.serverId).playlists.add(server, playlistId, trackIds)

        override suspend fun remove(
            server: SignedInServer,
            playlistId: MediaId,
            entryIds: List<String>,
        ): MqResult<Unit> = registry.of(server.serverId).playlists.remove(server, playlistId, entryIds)

        override suspend fun move(
            server: SignedInServer,
            playlistId: MediaId,
            entryId: String,
            newIndex: Int,
        ): MqResult<Unit> = registry.of(server.serverId).playlists.move(server, playlistId, entryId, newIndex)
    }

/** [LyricsSource] of the provider each call's server belongs to (ADR 0043 amended, #249). */
internal class RoutingLyricsSource
    @Inject
    constructor(
        private val registry: ProviderRegistry,
    ) : LyricsSource {
        override suspend fun lyrics(
            server: SignedInServer,
            trackId: MediaId,
        ): MqResult<Lyrics?> = registry.of(server.serverId).lyrics.lyrics(server, trackId)
    }

/** [LiveEvents] of the provider each call's server belongs to (ADR 0043 amended, #249). */
internal class RoutingLiveEvents
    @Inject
    constructor(
        private val registry: ProviderRegistry,
    ) : LiveEvents {
        override fun events(server: SignedInServer): Flow<LiveEvent> = registry.of(server.serverId).live.events(server)
    }
