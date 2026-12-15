package io.github.kentprodan.mediatheq.core.testing

import io.github.kentprodan.mediatheq.core.common.MqError
import io.github.kentprodan.mediatheq.core.common.MqResult
import io.github.kentprodan.mediatheq.core.data.DroppedPlaylistEdits
import io.github.kentprodan.mediatheq.core.data.PlaylistItem
import io.github.kentprodan.mediatheq.core.data.PlaylistRepository
import io.github.kentprodan.mediatheq.core.model.MediaId
import io.github.kentprodan.mediatheq.core.model.Playlist
import io.github.kentprodan.mediatheq.core.model.PlaylistConflict
import io.github.kentprodan.mediatheq.core.model.PlaylistResolution
import io.github.kentprodan.mediatheq.core.model.Track
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlin.time.Duration

/**
 * [PlaylistRepository] in memory, for ViewModel tests: edits change [playlists] and [items] at once, are recorded in
 * [calls] (e.g. "remove:p1:e1,e2") and answer with [failure] when it is set (then nothing changes).
 */
class FakePlaylistRepository : PlaylistRepository {
    val playlists = MutableStateFlow<List<Playlist>>(emptyList())
    val items = MutableStateFlow<Map<MediaId, List<PlaylistItem>>>(emptyMap())
    val calls = mutableListOf<String>()
    var failure: MqError? = null

    /** The id [create] gives the new playlist. */
    var createdId: MediaId? = null

    override fun playlist(id: MediaId): Flow<Playlist?> = playlists.map { all -> all.firstOrNull { it.id == id } }

    override fun items(id: MediaId): Flow<List<PlaylistItem>> = items.map { it[id].orEmpty() }

    override fun allItems(id: MediaId): Flow<List<PlaylistItem>> = items(id)

    /** Calls of [refresh], kept apart from [calls] (the screen refreshes on its own when it opens). */
    val refreshes = mutableListOf<MediaId>()

    /** Makes only [add] fail, e.g. after a successful [create]. */
    var addFailure: MqError? = null

    override suspend fun create(name: String): MqResult<MediaId> {
        calls += "create:$name"
        failure?.let { return MqResult.Failure(it) }
        val id = checkNotNull(createdId) { "set createdId first" }
        playlists.value += Playlist(id, name)
        return MqResult.Success(id)
    }

    /** Playlists deleted on the server: [refresh] answers `NotFound`. */
    val gone = mutableSetOf<MediaId>()

    /** [add] appends entries (ids "n1", "n2"...), as a server that answers at once (#698). */
    var addAppends = false
    private var nextEntry = 0

    override suspend fun refresh(id: MediaId): MqResult<Unit> {
        refreshes += id
        return if (id in gone) MqResult.Failure(MqError.NotFound) else MqResult.Success(Unit)
    }

    override suspend fun rename(
        id: MediaId,
        name: String,
    ) = edit("rename:${id.itemId}:$name") {
        playlists.value = playlists.value.map { if (it.id == id) it.copy(name = name) else it }
    }

    override suspend fun delete(id: MediaId) =
        edit("delete:${id.itemId}") { playlists.value = playlists.value.filterNot { it.id == id } }

    override suspend fun add(
        id: MediaId,
        trackIds: List<MediaId>,
    ): MqResult<Unit> {
        val call = "add:${id.itemId}:${trackIds.joinToString(",") { it.itemId }}"
        addFailure?.let {
            calls += call
            return MqResult.Failure(it)
        }
        return edit(call) {
            if (addAppends) {
                val list = items.value[id].orEmpty()
                items.value +=
                    id to
                    list +
                    trackIds.mapIndexed { i, track ->
                        PlaylistItem(
                            "n${++nextEntry}",
                            list.size + i,
                            Track(track, track.itemId, emptyList(), Duration.ZERO),
                        )
                    }
            }
        }
    }

    override suspend fun remove(
        id: MediaId,
        entryIds: Set<String>,
    ) = edit("remove:${id.itemId}:${entryIds.sorted().joinToString(",")}") {
        items.value += id to items.value[id].orEmpty().filterNot { it.entryId in entryIds }
    }

    override suspend fun move(
        id: MediaId,
        item: PlaylistItem,
        target: PlaylistItem,
    ) = edit("move:${id.itemId}:${item.entryId}:${target.position}") {
        // As the repository: items a step behind (another position) move nothing; positions are renumbered after.
        val list = items.value[id].orEmpty().toMutableList()
        val from = list.indexOf(item)
        val to = list.indexOf(target)
        if (from >= 0 && to >= 0) {
            list.add(to, list.removeAt(from))
            items.value += id to list.mapIndexed { i, it -> it.copy(position = i) }
        }
    }

    override val conflicts = MutableStateFlow<List<PlaylistConflict>>(emptyList())

    /** A resolve drops the conflict (recorded as "resolve:p1:Merge"), unless [failure] is set. */
    override suspend fun resolve(
        id: MediaId,
        resolution: PlaylistResolution,
    ) = edit("resolve:${id.itemId}:$resolution") {
        conflicts.value = conflicts.value.filterNot { it.playlistId == id }
    }

    override val droppedEdits = MutableStateFlow<List<DroppedPlaylistEdits>>(emptyList())

    override fun acknowledgeDroppedEdits() {
        droppedEdits.value = emptyList()
    }

    private fun edit(
        call: String,
        change: () -> Unit,
    ): MqResult<Unit> {
        calls += call
        failure?.let { return MqResult.Failure(it) }
        change()
        return MqResult.Success(Unit)
    }
}
