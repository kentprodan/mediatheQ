package io.github.kentprodan.mediatheq.provider.subsonic

import io.github.kentprodan.mediatheq.core.common.IoDispatcher
import io.github.kentprodan.mediatheq.core.common.MqError
import io.github.kentprodan.mediatheq.core.common.MqResult
import io.github.kentprodan.mediatheq.core.model.MediaId
import io.github.kentprodan.mediatheq.core.server.PlaylistEditor
import io.github.kentprodan.mediatheq.core.server.SignedInServer
import io.github.kentprodan.mediatheq.provider.subsonic.dto.PingDto
import io.github.kentprodan.mediatheq.provider.subsonic.dto.PlaylistResponseDto
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import javax.inject.Inject

/**
 * Playlist edits on an OpenSubsonic server (#254). An entry's id is its track's (Subsonic has no entry ids), so the
 * edits act as on Jellyfin (R13) and stay right after other edits, queued ones included: removals and moves read the
 * playlist first and work on the indexes it has now. A move rewrites the whole order with `createPlaylist`, which
 * replaces the songs of an existing playlist. Writes are never tried again.
 */
class SubsonicPlaylistEditor internal constructor(
    private val http: SubsonicHttp,
    private val maxIds: Int = SubsonicCapabilities.maxIdsPerRequest,
) : PlaylistEditor {
    @Inject
    constructor(
        okHttpClient: OkHttpClient,
        json: Json,
        @IoDispatcher ioDispatcher: CoroutineDispatcher,
    ) : this(SubsonicHttp(okHttpClient, json, ioDispatcher))

    override suspend fun create(
        server: SignedInServer,
        name: String,
    ): MqResult<MediaId> =
        http.get(
            server.connection,
            "createPlaylist",
            PlaylistResponseDto.serializer(),
            listOf("name" to name),
            retry = false,
        ) {
            it.playlist?.id?.let { id -> SubsonicId.Playlist.of(server.serverId, id) }
        }

    override suspend fun rename(
        server: SignedInServer,
        playlistId: MediaId,
        name: String,
    ): MqResult<Unit> = update(server, playlistId) { listOf("name" to name) }

    override suspend fun deletePlaylist(
        server: SignedInServer,
        playlistId: MediaId,
    ): MqResult<Unit> {
        val id = SubsonicId.raw(playlistId, SubsonicId.Playlist) ?: return MqResult.Failure(MqError.NotFound)
        return write(server, "deletePlaylist", listOf("id" to id))
    }

    override suspend fun add(
        server: SignedInServer,
        playlistId: MediaId,
        trackIds: List<MediaId>,
    ): MqResult<Unit> {
        val songs = trackIds.map { SubsonicId.raw(it, SubsonicId.Song) ?: return MqResult.Failure(MqError.NotFound) }
        songs.chunked(maxIds).forEach { chunk ->
            val result = update(server, playlistId) { chunk.map { "songIdToAdd" to it } }
            if (result is MqResult.Failure) return result
        }
        return MqResult.Success(Unit)
    }

    /** Every copy of each entry's track goes (R13), at the indexes the server has now. */
    override suspend fun remove(
        server: SignedInServer,
        playlistId: MediaId,
        entryIds: List<String>,
    ): MqResult<Unit> {
        val gone = entryIds.map { SubsonicId.raw(MediaId(server.serverId, it), SubsonicId.Song) }.toSet()
        val songs =
            when (val read = songs(server, playlistId)) {
                is MqResult.Success -> read.value
                is MqResult.Failure -> return read
            }
        val indexes = songs.indices.filter { songs[it] in gone }.sortedDescending()
        if (indexes.isEmpty()) return MqResult.Success(Unit)
        return update(server, playlistId) { indexes.map { "songIndexToRemove" to "$it" } }
    }

    /** The first copy of the entry's track goes to [newIndex] (R13; past the end = the end). */
    override suspend fun move(
        server: SignedInServer,
        playlistId: MediaId,
        entryId: String,
        newIndex: Int,
    ): MqResult<Unit> {
        val id = SubsonicId.raw(playlistId, SubsonicId.Playlist) ?: return MqResult.Failure(MqError.NotFound)
        val song =
            SubsonicId.raw(MediaId(server.serverId, entryId), SubsonicId.Song)
                ?: return MqResult.Failure(MqError.NotFound)
        val songs =
            when (val read = songs(server, playlistId)) {
                is MqResult.Success -> read.value.toMutableList()
                is MqResult.Failure -> return read
            }
        val from = songs.indexOf(song)
        if (from < 0) return MqResult.Failure(MqError.NotFound)
        songs.removeAt(from)
        songs.add(newIndex.coerceIn(0, songs.size), song)
        // shortcut: the whole order in one request (createPlaylist cannot be split); a form POST with formPost, fine
        // for thousands of ids on Navidrome; a GET-only server behind a proxy may refuse a long URL.
        return write(server, "createPlaylist", listOf("playlistId" to id) + songs.map { "songId" to it })
    }

    /** The playlist's song ids as the server has them now, entries without one left out. */
    private suspend fun songs(
        server: SignedInServer,
        playlistId: MediaId,
    ): MqResult<List<String>> {
        val id = SubsonicId.raw(playlistId, SubsonicId.Playlist) ?: return MqResult.Failure(MqError.NotFound)
        return http.get(server.connection, "getPlaylist", PlaylistResponseDto.serializer(), listOf("id" to id)) {
            it.playlist
                ?.entry
                .orEmpty()
                .mapNotNull { song -> song.id?.takeIf(String::isNotEmpty) }
        }
    }

    private suspend fun update(
        server: SignedInServer,
        playlistId: MediaId,
        params: () -> List<Pair<String, String>>,
    ): MqResult<Unit> {
        val id = SubsonicId.raw(playlistId, SubsonicId.Playlist) ?: return MqResult.Failure(MqError.NotFound)
        return write(server, "updatePlaylist", listOf("playlistId" to id) + params())
    }

    private suspend fun write(
        server: SignedInServer,
        endpoint: String,
        query: List<Pair<String, String>>,
    ): MqResult<Unit> = http.get(server.connection, endpoint, PingDto.serializer(), query, retry = false) { }
}
