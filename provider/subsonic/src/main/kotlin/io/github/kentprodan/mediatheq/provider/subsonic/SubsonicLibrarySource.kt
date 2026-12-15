package io.github.kentprodan.mediatheq.provider.subsonic

import io.github.kentprodan.mediatheq.core.common.IoDispatcher
import io.github.kentprodan.mediatheq.core.common.MqError
import io.github.kentprodan.mediatheq.core.common.MqResult
import io.github.kentprodan.mediatheq.core.model.Album
import io.github.kentprodan.mediatheq.core.model.Artist
import io.github.kentprodan.mediatheq.core.model.Artwork
import io.github.kentprodan.mediatheq.core.model.MediaId
import io.github.kentprodan.mediatheq.core.model.Playlist
import io.github.kentprodan.mediatheq.core.model.PlaylistEntry
import io.github.kentprodan.mediatheq.core.model.Track
import io.github.kentprodan.mediatheq.core.server.LibraryPage
import io.github.kentprodan.mediatheq.core.server.LibrarySource
import io.github.kentprodan.mediatheq.core.server.SignedInServer
import io.github.kentprodan.mediatheq.provider.subsonic.dto.AlbumListResponseDto
import io.github.kentprodan.mediatheq.provider.subsonic.dto.ArtistsResponseDto
import io.github.kentprodan.mediatheq.provider.subsonic.dto.PlaylistResponseDto
import io.github.kentprodan.mediatheq.provider.subsonic.dto.PlaylistsResponseDto
import io.github.kentprodan.mediatheq.provider.subsonic.dto.SearchResponseDto
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import javax.inject.Inject

/**
 * The library of an OpenSubsonic server (#251, subsonic skill section 4): the music the sync reads, playlists and
 * covers. Everything else (mixes, similar items, video) is still the placeholder until its issue.
 */
class SubsonicLibrarySource internal constructor(
    private val http: SubsonicHttp,
) : LibrarySource by SubsonicLibrarySourceStub {
    @Inject
    constructor(
        okHttpClient: OkHttpClient,
        json: Json,
        @IoDispatcher ioDispatcher: CoroutineDispatcher,
    ) : this(SubsonicHttp(okHttpClient, json, ioDispatcher))

    // shortcut: getArtists has no paging, so every page asks for all artists and slices; fine for a few thousand.
    override suspend fun albumArtists(
        server: SignedInServer,
        startIndex: Int,
        limit: Int,
    ): MqResult<LibraryPage<Artist>> =
        http.get(server.connection, "getArtists", ArtistsResponseDto.serializer()) { response ->
            response.artists.index
                .flatMap { it.artist }
                .filter { it.isAlbumArtist() }
                .mapNotNull { it.toArtist(server.serverId) }
                .slice(startIndex, limit)
        }

    override suspend fun albums(
        server: SignedInServer,
        startIndex: Int,
        limit: Int,
    ): MqResult<LibraryPage<Album>> =
        http.get(
            server.connection,
            "getAlbumList2",
            AlbumListResponseDto.serializer(),
            listOf("type" to "alphabeticalByName", "size" to "$limit", "offset" to "$startIndex"),
        ) { response ->
            val albums = response.albumList2.album
            openEnded(albums.mapNotNull { it.toAlbum(server.serverId) }, albums.size, startIndex, limit)
        }

    /** Every song through `search3` with an empty query (OpenSubsonic), artists and albums not asked for. */
    override suspend fun tracks(
        server: SignedInServer,
        startIndex: Int,
        limit: Int,
    ): MqResult<LibraryPage<Track>> =
        http.get(
            server.connection,
            "search3",
            SearchResponseDto.serializer(),
            listOf(
                "query" to "",
                "artistCount" to "0",
                "albumCount" to "0",
                "songCount" to "$limit",
                "songOffset" to "$startIndex",
            ),
        ) { response ->
            val songs = response.searchResult3.song
            openEnded(songs.mapNotNull { it.toTrack(server.serverId) }, songs.size, startIndex, limit)
        }

    override suspend fun playlists(
        server: SignedInServer,
        startIndex: Int,
        limit: Int,
    ): MqResult<LibraryPage<Playlist>> =
        http.get(server.connection, "getPlaylists", PlaylistsResponseDto.serializer()) { response ->
            response.playlists.playlist
                .mapNotNull { it.toPlaylist(server.serverId) }
                .slice(startIndex, limit)
        }

    override suspend fun playlist(
        server: SignedInServer,
        playlistId: MediaId,
    ): MqResult<Playlist> {
        val id = SubsonicId.raw(playlistId, SubsonicId.Playlist) ?: return MqResult.Failure(MqError.NotFound)
        return http.get(server.connection, "getPlaylist", PlaylistResponseDto.serializer(), listOf("id" to id)) {
            it.playlist?.toPlaylist(server.serverId)
        }
    }

    /** All entries come in one answer; an entry's id is its position, as `updatePlaylist`'s `songIndexToRemove` takes. */
    override suspend fun playlistEntries(
        server: SignedInServer,
        playlistId: MediaId,
        startIndex: Int,
        limit: Int,
    ): MqResult<LibraryPage<PlaylistEntry>> {
        val id = SubsonicId.raw(playlistId, SubsonicId.Playlist) ?: return MqResult.Failure(MqError.NotFound)
        return http.get(server.connection, "getPlaylist", PlaylistResponseDto.serializer(), listOf("id" to id)) {
            it.playlist
                ?.entry
                ?.mapNotNull { song ->
                    // Subsonic entries have no id of their own: the track stands in, as on Jellyfin (R13).
                    song.id
                        ?.takeIf(String::isNotEmpty)
                        ?.let { songId ->
                            SubsonicId.Song.of(server.serverId, songId).let { PlaylistEntry(it.itemId, it) }
                        }
                }?.slice(startIndex, limit)
        }
    }

    /**
     * `getCoverArt` without credentials (the interceptor adds them per request, ADR 0046); the size is rounded up to
     * a step of [SIZE_STEP] so the server and Coil cache a few sizes, not one per pixel width.
     */
    override fun imageUrl(
        baseUrl: String,
        artwork: Artwork,
        widthPx: Int,
    ): String =
        baseUrl
            .toHttpUrl()
            .newBuilder()
            .addPathSegment("rest")
            .addPathSegment("getCoverArt")
            .addQueryParameter("v", API_VERSION)
            .addQueryParameter("c", CLIENT_NAME)
            .addQueryParameter("id", artwork.itemId)
            .addQueryParameter("size", "${(widthPx.coerceAtLeast(1) + SIZE_STEP - 1) / SIZE_STEP * SIZE_STEP}")
            .build()
            .toString()

    override suspend fun image(
        baseUrl: String,
        artwork: Artwork,
        widthPx: Int,
    ): MqResult<ByteArray> = http.bytes(imageUrl(baseUrl, artwork, widthPx))

    private companion object {
        const val SIZE_STEP = 100
    }
}

private fun <T> List<T>.slice(
    startIndex: Int,
    limit: Int,
) = LibraryPage(drop(startIndex).take(limit), size)

/**
 * A page of a listing whose size the server does not say: one more than seen while pages come full, so the sync asks
 * again, and exact at the last page ([received] counts the server's items, skipped ones included).
 */
private fun <T> openEnded(
    items: List<T>,
    received: Int,
    startIndex: Int,
    limit: Int,
) = LibraryPage(items, startIndex + items.size + if (received >= limit) 1 else 0, totalKnown = received < limit)
