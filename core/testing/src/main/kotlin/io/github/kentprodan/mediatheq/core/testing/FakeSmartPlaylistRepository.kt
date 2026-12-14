package io.github.kentprodan.mediatheq.core.testing

import io.github.kentprodan.mediatheq.core.common.MqResult
import io.github.kentprodan.mediatheq.core.data.SmartPlaylistRepository
import io.github.kentprodan.mediatheq.core.model.SmartPlaylist
import io.github.kentprodan.mediatheq.core.model.Track
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/** Stores playlists in memory; tests set [tracks] per id and [count] for the editor. */
class FakeSmartPlaylistRepository : SmartPlaylistRepository {
    val stored = MutableStateFlow(emptyList<SmartPlaylist>())
    val tracks = MutableStateFlow(emptyMap<Long, List<Track>>())
    var count: (SmartPlaylist) -> Int = { 0 }
    val refreshes = mutableListOf<Pair<Long, Boolean>>()

    override fun playlists(): Flow<List<SmartPlaylist>> = stored

    override fun playlist(id: Long): Flow<SmartPlaylist?> = stored.map { list -> list.firstOrNull { it.id == id } }

    override fun tracks(id: Long): Flow<List<Track>> = tracks.map { it[id].orEmpty() }

    override suspend fun count(playlist: SmartPlaylist): Int = count.invoke(playlist)

    override suspend fun rename(
        id: Long,
        name: String,
    ) = stored.update { list -> list.map { if (it.id == id) it.copy(name = name) else it } }

    override suspend fun save(playlist: SmartPlaylist): Long {
        val id = if (playlist.id == 0L) (stored.value.maxOfOrNull { it.id } ?: 0L) + 1 else playlist.id
        stored.update { list -> list.filterNot { it.id == id } + playlist.copy(id = id) }
        return id
    }

    /** "delete:1:true", "copy:1:true", "lost:1:false": the server copy calls (#698). */
    val serverCalls = mutableListOf<String>()

    override suspend fun delete(
        id: Long,
        alsoServerCopy: Boolean,
    ) {
        serverCalls += "delete:$id:$alsoServerCopy"
        stored.update { list -> list.filterNot { it.id == id } }
    }

    override suspend fun setServerCopy(
        id: Long,
        on: Boolean,
    ): MqResult<Unit> {
        serverCalls += "copy:$id:$on"
        return MqResult.Success(Unit)
    }

    override suspend fun setDownloaded(
        id: Long,
        on: Boolean,
    ) = stored.update { list -> list.map { if (it.id == id) it.copy(downloaded = on) else it } }

    override suspend fun answerServerCopyLost(
        id: Long,
        recreate: Boolean,
    ) {
        serverCalls += "lost:$id:$recreate"
        stored.update { list -> list.map { if (it.id == id) it.copy(serverCopyLost = false) else it } }
    }

    override suspend fun refresh(
        id: Long,
        reshuffle: Boolean,
    ): List<String> {
        refreshes += id to reshuffle
        return tracks.value[id].orEmpty().map { it.id.itemId }
    }

    override suspend fun refreshAll() = Unit
}
