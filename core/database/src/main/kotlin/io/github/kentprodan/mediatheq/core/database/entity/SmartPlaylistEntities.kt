package io.github.kentprodan.mediatheq.core.database.entity

import androidx.room3.ColumnInfo
import androidx.room3.Entity
import androidx.room3.PrimaryKey

/** A smart playlist's rules (#695), as JSON, and the seed of its random order; the account's database holds it. */
@Entity(tableName = "smart_playlist")
data class SmartPlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val definition: String,
    val seed: Long,
    /** The server playlist kept in step with it (#698), as "serverId:itemId"; `null` = phone only. */
    @ColumnInfo(name = "server_copy") val serverCopy: String? = null,
    /** The server copy was deleted: the page says so once. */
    @ColumnInfo(name = "server_copy_lost", defaultValue = "0") val serverCopyLost: Boolean = false,
    /** Downloaded (#699): its tracks stay downloaded as the rules change. */
    @ColumnInfo(defaultValue = "0") val downloaded: Boolean = false,
)

/** The tracks a smart playlist matched last, in order (#695). */
@Entity(tableName = "smart_playlist_track", primaryKeys = ["playlist_id", "position"])
data class SmartPlaylistTrackEntity(
    @ColumnInfo(name = "playlist_id") val playlistId: Long,
    val position: Int,
    @ColumnInfo(name = "track_id") val trackId: String,
)

/** A track that matches, with what the limit needs. */
data class SmartMatchRow(
    val id: String,
    @ColumnInfo(name = "duration_ms") val durationMillis: Long,
    @ColumnInfo(name = "size_bytes") val sizeBytes: Long?,
)
