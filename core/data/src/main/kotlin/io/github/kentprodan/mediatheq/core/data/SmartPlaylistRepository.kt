package io.github.kentprodan.mediatheq.core.data

import androidx.room3.RoomRawQuery
import io.github.kentprodan.mediatheq.core.common.MqError
import io.github.kentprodan.mediatheq.core.common.MqResult
import io.github.kentprodan.mediatheq.core.common.map
import io.github.kentprodan.mediatheq.core.database.dao.SmartPlaylistDao
import io.github.kentprodan.mediatheq.core.database.entity.SmartMatchRow
import io.github.kentprodan.mediatheq.core.database.entity.SmartPlaylistEntity
import io.github.kentprodan.mediatheq.core.model.MediaId
import io.github.kentprodan.mediatheq.core.model.ServerId
import io.github.kentprodan.mediatheq.core.model.SmartLimit
import io.github.kentprodan.mediatheq.core.model.SmartLimitUnit
import io.github.kentprodan.mediatheq.core.model.SmartMatch
import io.github.kentprodan.mediatheq.core.model.SmartPlaylist
import io.github.kentprodan.mediatheq.core.model.SmartRule
import io.github.kentprodan.mediatheq.core.model.SmartSort
import io.github.kentprodan.mediatheq.core.model.Track
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import javax.inject.Inject
import kotlin.random.Random
import kotlin.time.Clock

/**
 * Smart playlists (#695), kept in the account's database and evaluated on its synced library. A playlist's tracks are
 * the list it matched last, refreshed when it opens, after each sync and on demand.
 */
interface SmartPlaylistRepository {
    fun playlists(): Flow<List<SmartPlaylist>>

    fun playlist(id: Long): Flow<SmartPlaylist?>

    /** The tracks it matched last, in order (offline: the downloaded ones). */
    fun tracks(id: Long): Flow<List<Track>>

    /** How many tracks [playlist] would match now, without storing anything (the editor's live count). */
    suspend fun count(playlist: SmartPlaylist): Int

    suspend fun rename(
        id: Long,
        name: String,
    )

    /** Stores [playlist] (a new one when its id is 0) and matches its tracks again; returns its id. */
    suspend fun save(playlist: SmartPlaylist): Long

    /** Deletes the rules; [alsoServerCopy] deletes the server copy too (#698). */
    suspend fun delete(
        id: Long,
        alsoServerCopy: Boolean = false,
    )

    /**
     * Turns the server copy on (#698: one normal playlist of the same name, created now and kept in step) or off (the
     * server playlist stays, no longer updated). Fails when the server cannot create it.
     */
    suspend fun setServerCopy(
        id: Long,
        on: Boolean,
    ): MqResult<Unit>

    /** Downloads the playlist and keeps it downloaded (#699), or removes the downloads no other origin keeps. */
    suspend fun setDownloaded(
        id: Long,
        on: Boolean,
    )

    /** The "server copy was deleted" notice was answered: [recreate] makes a new one. */
    suspend fun answerServerCopyLost(
        id: Long,
        recreate: Boolean,
    )

    /**
     * Matches the tracks again. A random order keeps its tracks in place and adds new ones last; [reshuffle] ("Update
     * now") draws a new order.
     */
    suspend fun refresh(
        id: Long,
        reshuffle: Boolean = false,
    ): List<String>

    /** Every playlist matched again, after a sync. */
    suspend fun refreshAll()
}

class DefaultSmartPlaylistRepository
    @Inject
    constructor(
        private val dao: SmartPlaylistDao,
        private val clock: Clock,
        private val filter: OfflineFilter,
        /** The server copies (#698); `null` in tests that do not need them. */
        private val serverPlaylists: PlaylistRepository? = null,
        /** Downloaded smart playlists (#699); `null` in tests that do not need them. */
        private val downloads: SmartDownloadSync? = null,
    ) : SmartPlaylistRepository {
        override fun playlists(): Flow<List<SmartPlaylist>> = dao.playlists().map { rows -> rows.map { it.toDomain() } }

        override fun playlist(id: Long): Flow<SmartPlaylist?> = dao.playlistFlow(id).map { it?.toDomain() }

        override fun tracks(id: Long): Flow<List<Track>> =
            filter.of { all, downloaded -> dao.tracks(id, all, downloaded) }.map { rows -> rows.map { it.toDomain() } }

        override suspend fun count(playlist: SmartPlaylist): Int =
            smartOrder(playlist, matches(playlist), emptyList(), 0).size

        override suspend fun rename(
            id: Long,
            name: String,
        ) {
            dao.rename(id, name)
            dao
                .playlist(id)
                ?.toDomain()
                ?.serverCopy
                ?.let { serverPlaylists?.rename(it, name) }
        }

        override suspend fun save(playlist: SmartPlaylist): Long {
            val definition = playlist.toJson()
            val id =
                if (playlist.id == 0L) {
                    dao.insert(
                        SmartPlaylistEntity(
                            name = playlist.name,
                            definition = definition,
                            seed = Random.nextLong(),
                            serverCopy = playlist.serverCopy?.toString(),
                        ),
                    )
                } else {
                    val stored = dao.playlist(playlist.id) ?: return playlist.id
                    dao.update(stored.copy(name = playlist.name, definition = definition))
                    playlist.id
                }
            refresh(id)
            return id
        }

        override suspend fun delete(
            id: Long,
            alsoServerCopy: Boolean,
        ) {
            val copy = dao.playlist(id)?.toDomain()?.serverCopy
            downloads?.release(id)
            dao.delete(id)
            if (alsoServerCopy && copy != null) serverPlaylists?.delete(copy)
        }

        override suspend fun setServerCopy(
            id: Long,
            on: Boolean,
        ): MqResult<Unit> {
            val stored = dao.playlist(id) ?: return MqResult.Failure(MqError.NotFound)
            val playlists = serverPlaylists ?: return MqResult.Failure(MqError.NotFound)
            if (!on) {
                dao.update(stored.copy(serverCopy = null, serverCopyLost = false))
                return MqResult.Success(Unit)
            }
            if (stored.serverCopy != null) return MqResult.Success(Unit)
            return when (val created = playlists.create(stored.name)) {
                is MqResult.Failure -> {
                    created.map {}
                }

                is MqResult.Success -> {
                    dao.update(stored.copy(serverCopy = created.value.toString(), serverCopyLost = false))
                    refresh(id)
                    MqResult.Success(Unit)
                }
            }
        }

        override suspend fun setDownloaded(
            id: Long,
            on: Boolean,
        ) {
            val stored = dao.playlist(id) ?: return
            dao.update(stored.copy(downloaded = on))
            val sync = downloads ?: return
            if (on) sync.keep(id, allTracks(id)) else sync.release(id)
        }

        override suspend fun answerServerCopyLost(
            id: Long,
            recreate: Boolean,
        ) {
            val stored = dao.playlist(id) ?: return
            dao.update(stored.copy(serverCopyLost = false))
            if (recreate) setServerCopy(id, on = true)
        }

        override suspend fun refresh(
            id: Long,
            reshuffle: Boolean,
        ): List<String> {
            var stored = dao.playlist(id) ?: return emptyList()
            if (reshuffle) {
                stored = stored.copy(seed = Random.nextLong())
                dao.update(stored)
            }
            val playlist = stored.toDomain()
            val previous = if (reshuffle) emptyList() else dao.trackIds(id)
            val ordered = smartOrder(playlist, matches(playlist), previous, stored.seed)
            if (ordered != previous) dao.replaceTracks(id, ordered)
            if (stored.downloaded) downloads?.keep(id, allTracks(id))
            val copy = playlist.serverCopy
            if (copy != null && serverPlaylists != null) {
                val desired = ordered.map { MediaId(copy.serverId, it) }
                if (!mirror(serverPlaylists, copy, desired)) {
                    // Deleted on the server: phone only from now on, and the page says so once.
                    dao.playlist(id)?.let { dao.update(it.copy(serverCopy = null, serverCopyLost = true)) }
                }
            }
            return ordered
        }

        /** Every track of the list, offline mode or not: what the downloads follow. */
        private suspend fun allTracks(id: Long): List<Track> =
            dao.tracks(id, true, emptyList()).first().map { it.toDomain() }

        private suspend fun matches(playlist: SmartPlaylist): List<SmartMatchRow> {
            val (sql, args) = smartQuery(playlist, clock.now())
            return dao.matches(
                RoomRawQuery(sql) { statement ->
                    args.forEachIndexed { index, arg ->
                        when (arg) {
                            is String -> statement.bindText(index + 1, arg)
                            is Long -> statement.bindLong(index + 1, arg)
                            is Double -> statement.bindDouble(index + 1, arg)
                            else -> statement.bindText(index + 1, arg.toString())
                        }
                    }
                },
            )
        }

        override suspend fun refreshAll() {
            dao.playlists().first().forEach { refresh(it.id) }
        }
    }

private fun SmartPlaylistEntity.toDomain(): SmartPlaylist =
    smartPlaylist(definition).copy(
        id = id,
        name = name,
        serverCopy =
            serverCopy?.let {
                MediaId(ServerId(it.substringBeforeLast(':')), it.substringAfterLast(':'))
            },
        serverCopyLost = serverCopyLost,
        downloaded = downloaded,
    )

/** The rules as stored: JSON, so a field added later reads as its default. */
internal fun SmartPlaylist.toJson(): String =
    buildJsonObject {
        put("match", match.name)
        put(
            "rules",
            JsonArray(
                rules.map { rule ->
                    buildJsonObject {
                        put("field", rule.field.name)
                        put("op", rule.op.name)
                        put("values", JsonArray(rule.values.map(::JsonPrimitive)))
                    }
                },
            ),
        )
        put("sort", sort.name)
        put("descending", descending)
        limit?.let {
            put(
                "limit",
                buildJsonObject {
                    put("unit", it.unit.name)
                    put("count", it.count)
                },
            )
        }
    }.toString()

/** The stored rules; a rule with an unknown field or operator (from a later version) is left out. */
internal fun smartPlaylist(json: String): SmartPlaylist {
    val root = runCatching { Json.parseToJsonElement(json).jsonObject }.getOrNull() ?: JsonObject(emptyMap())

    fun string(
        obj: JsonObject,
        key: String,
    ) = obj[key]?.let { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() }
    val rules =
        root["rules"]?.let { runCatching { it.jsonArray }.getOrNull() }.orEmpty().mapNotNull { element ->
            val obj = runCatching { element.jsonObject }.getOrNull() ?: return@mapNotNull null
            SmartRule(
                enumOrNull(string(obj, "field")) ?: return@mapNotNull null,
                enumOrNull(string(obj, "op")) ?: return@mapNotNull null,
                obj["values"]
                    ?.let { runCatching { it.jsonArray }.getOrNull() }
                    .orEmpty()
                    .mapNotNull { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() },
            )
        }
    val limit =
        root["limit"]?.let { runCatching { it.jsonObject }.getOrNull() }?.let { obj ->
            val unit = enumOrNull<SmartLimitUnit>(string(obj, "unit"))
            val count = obj["count"]?.let { runCatching { it.jsonPrimitive.intOrNull }.getOrNull() }
            if (unit != null && count != null) SmartLimit(unit, count) else null
        }
    return SmartPlaylist(
        name = "",
        match = enumOrNull<SmartMatch>(string(root, "match")) ?: SmartMatch.All,
        rules = rules,
        sort = enumOrNull<SmartSort>(string(root, "sort")) ?: SmartSort.Random,
        descending = root["descending"]?.let { runCatching { it.jsonPrimitive.booleanOrNull }.getOrNull() } ?: false,
        limit = limit,
    )
}
