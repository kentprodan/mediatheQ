// Generated (tools/gen_routing.py). Placeholders until #251-#254: video answers empty (Navidrome has none),
// everything else "not implemented yet"; each issue replaces its stub with the real source.
package io.github.kentprodan.mediatheq.provider.subsonic

import io.github.kentprodan.mediatheq.core.common.MqError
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
import kotlinx.coroutines.flow.emptyFlow
import kotlin.time.Duration

private val NOT_YET = MqResult.Failure(MqError.Client(0, "not implemented yet"))

internal object SubsonicLibrarySourceStub : LibrarySource {
    override suspend fun albumArtists(
        server: SignedInServer,
        startIndex: Int,
        limit: Int,
    ): MqResult<LibraryPage<Artist>> = NOT_YET

    override suspend fun albums(
        server: SignedInServer,
        startIndex: Int,
        limit: Int,
    ): MqResult<LibraryPage<Album>> = NOT_YET

    override suspend fun tracks(
        server: SignedInServer,
        startIndex: Int,
        limit: Int,
    ): MqResult<LibraryPage<Track>> = NOT_YET

    override suspend fun playlists(
        server: SignedInServer,
        startIndex: Int,
        limit: Int,
    ): MqResult<LibraryPage<Playlist>> = NOT_YET

    override suspend fun movies(
        server: SignedInServer,
        startIndex: Int,
        limit: Int,
    ): MqResult<LibraryPage<Video>> = MqResult.Success(LibraryPage(emptyList(), totalCount = 0))

    override suspend fun series(
        server: SignedInServer,
        startIndex: Int,
        limit: Int,
    ): MqResult<LibraryPage<Series>> = MqResult.Success(LibraryPage(emptyList(), totalCount = 0))

    override suspend fun seasons(
        server: SignedInServer,
        startIndex: Int,
        limit: Int,
    ): MqResult<LibraryPage<Season>> = MqResult.Success(LibraryPage(emptyList(), totalCount = 0))

    override suspend fun episodes(
        server: SignedInServer,
        startIndex: Int,
        limit: Int,
    ): MqResult<LibraryPage<Video>> = MqResult.Success(LibraryPage(emptyList(), totalCount = 0))

    override suspend fun collections(
        server: SignedInServer,
        startIndex: Int,
        limit: Int,
    ): MqResult<LibraryPage<VideoCollection>> = MqResult.Success(LibraryPage(emptyList(), totalCount = 0))

    override suspend fun collectionItems(
        server: SignedInServer,
        collectionId: MediaId,
        startIndex: Int,
        limit: Int,
    ): MqResult<LibraryPage<MediaId>> = MqResult.Success(LibraryPage(emptyList(), totalCount = 0))

    override suspend fun resumeVideos(
        server: SignedInServer,
        limit: Int,
    ): MqResult<Map<MediaId, UserData>> = MqResult.Success(emptyMap())

    override suspend fun instantMix(
        server: SignedInServer,
        seed: MediaId,
        limit: Int,
    ): MqResult<List<MediaId>> = NOT_YET

    override suspend fun people(
        server: SignedInServer,
        itemId: MediaId,
    ): MqResult<List<Person>> = MqResult.Success(emptyList())

    override suspend fun searchPeople(
        server: SignedInServer,
        query: String,
        limit: Int,
    ): MqResult<List<Person>> = MqResult.Success(emptyList())

    override suspend fun personItems(
        server: SignedInServer,
        personId: MediaId,
    ): MqResult<List<MediaId>> = MqResult.Success(emptyList())

    override suspend fun similarVideos(
        server: SignedInServer,
        itemId: MediaId,
        limit: Int,
    ): MqResult<List<MediaId>> = MqResult.Success(emptyList())

    override suspend fun similarAlbums(
        server: SignedInServer,
        albumId: MediaId,
        limit: Int,
    ): MqResult<List<MediaId>> = NOT_YET

    override suspend fun similarArtists(
        server: SignedInServer,
        artistId: MediaId,
        limit: Int,
    ): MqResult<List<MediaId>> = NOT_YET

    override suspend fun playerExtras(
        server: SignedInServer,
        videoId: MediaId,
    ): MqResult<PlayerExtras> = NOT_YET

    override suspend fun segments(
        server: SignedInServer,
        videoId: MediaId,
    ): MqResult<List<MediaSegment>> = MqResult.Success(emptyList())

    override fun trickplayTileUrl(
        baseUrl: String,
        videoId: MediaId,
        trickplay: TrickplayInfo,
        index: Int,
    ): String = ""

    override fun chapterImageUrl(
        baseUrl: String,
        videoId: MediaId,
        chapter: Chapter,
        widthPx: Int,
    ): String? = null

    override suspend fun playlist(
        server: SignedInServer,
        playlistId: MediaId,
    ): MqResult<Playlist> = NOT_YET

    override fun imageUrl(
        baseUrl: String,
        artwork: Artwork,
        widthPx: Int,
    ): String = ""

    override suspend fun image(
        baseUrl: String,
        artwork: Artwork,
        widthPx: Int,
    ): MqResult<ByteArray> = NOT_YET

    override suspend fun playlistEntries(
        server: SignedInServer,
        playlistId: MediaId,
        startIndex: Int,
        limit: Int,
    ): MqResult<LibraryPage<PlaylistEntry>> = NOT_YET
}

internal object SubsonicPlaybackSourceStub : PlaybackSource {
    override suspend fun stream(
        server: SignedInServer,
        itemId: MediaId,
        profile: DeviceProfile,
        choice: StreamChoice,
    ): MqResult<PlaybackStream> = NOT_YET

    override fun streamHeaders(server: SignedInServer): Map<String, String> = emptyMap()

    override suspend fun reportCapabilities(server: SignedInServer): MqResult<Unit> = NOT_YET

    override suspend fun remoteSessions(server: SignedInServer): MqResult<List<RemoteSession>> = NOT_YET

    override suspend fun playOn(
        server: SignedInServer,
        session: RemoteSession,
        itemId: MediaId,
        startPosition: Duration,
    ): MqResult<Unit> = NOT_YET

    override suspend fun reportStart(
        server: SignedInServer,
        report: PlaybackReport,
    ): MqResult<Unit> = NOT_YET

    override suspend fun reportProgress(
        server: SignedInServer,
        report: PlaybackReport,
    ): MqResult<Unit> = NOT_YET

    override suspend fun reportStopped(
        server: SignedInServer,
        report: PlaybackReport,
        failed: Boolean,
    ): MqResult<Unit> = NOT_YET
}

internal object SubsonicUserDataSinkStub : UserDataSink {
    override suspend fun setFavorite(
        server: SignedInServer,
        itemId: MediaId,
        isFavorite: Boolean,
    ): MqResult<Unit> = NOT_YET

    override suspend fun setPlayed(
        server: SignedInServer,
        itemId: MediaId,
        played: Boolean,
    ): MqResult<Unit> = NOT_YET

    override suspend fun clearResume(
        server: SignedInServer,
        itemId: MediaId,
    ): MqResult<Unit> = NOT_YET

    override suspend fun setRating(
        server: SignedInServer,
        itemId: MediaId,
        rating: Double?,
    ): MqResult<Unit> = NOT_YET
}

internal object SubsonicPlaylistEditorStub : PlaylistEditor {
    override suspend fun create(
        server: SignedInServer,
        name: String,
    ): MqResult<MediaId> = NOT_YET

    override suspend fun rename(
        server: SignedInServer,
        playlistId: MediaId,
        name: String,
    ): MqResult<Unit> = NOT_YET

    override suspend fun deletePlaylist(
        server: SignedInServer,
        playlistId: MediaId,
    ): MqResult<Unit> = NOT_YET

    override suspend fun add(
        server: SignedInServer,
        playlistId: MediaId,
        trackIds: List<MediaId>,
    ): MqResult<Unit> = NOT_YET

    override suspend fun remove(
        server: SignedInServer,
        playlistId: MediaId,
        entryIds: List<String>,
    ): MqResult<Unit> = NOT_YET

    override suspend fun move(
        server: SignedInServer,
        playlistId: MediaId,
        entryId: String,
        newIndex: Int,
    ): MqResult<Unit> = NOT_YET
}

internal object SubsonicLyricsSourceStub : LyricsSource {
    override suspend fun lyrics(
        server: SignedInServer,
        trackId: MediaId,
    ): MqResult<Lyrics?> = NOT_YET
}

internal object SubsonicLiveEventsStub : LiveEvents {
    override fun events(server: SignedInServer): Flow<LiveEvent> = emptyFlow()
}
