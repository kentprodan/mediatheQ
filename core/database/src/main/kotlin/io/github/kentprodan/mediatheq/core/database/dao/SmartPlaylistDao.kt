package io.github.kentprodan.mediatheq.core.database.dao

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.Query
import androidx.room3.RawQuery
import androidx.room3.RoomRawQuery
import androidx.room3.Transaction
import androidx.room3.Update
import io.github.kentprodan.mediatheq.core.database.entity.SmartMatchRow
import io.github.kentprodan.mediatheq.core.database.entity.SmartPlaylistEntity
import io.github.kentprodan.mediatheq.core.database.entity.SmartPlaylistTrackEntity
import kotlinx.coroutines.flow.Flow

/** Smart playlists (#695): their rules, the tracks they matched last, and the query that matches. */
@Dao
interface SmartPlaylistDao {
    @Query("SELECT * FROM smart_playlist ORDER BY name COLLATE NOCASE")
    fun playlists(): Flow<List<SmartPlaylistEntity>>

    @Query("SELECT * FROM smart_playlist WHERE id = :id")
    suspend fun playlist(id: Long): SmartPlaylistEntity?

    @Insert
    suspend fun insert(playlist: SmartPlaylistEntity): Long

    @Query("UPDATE smart_playlist SET name = :name WHERE id = :id")
    suspend fun rename(
        id: Long,
        name: String,
    )

    @Update
    suspend fun update(playlist: SmartPlaylistEntity)

    @Transaction
    suspend fun delete(id: Long) {
        deleteRow(id)
        clearTracks(id)
    }

    @Query("DELETE FROM smart_playlist WHERE id = :id")
    suspend fun deleteRow(id: Long)

    @Query("SELECT track_id FROM smart_playlist_track WHERE playlist_id = :id ORDER BY position")
    suspend fun trackIds(id: Long): List<String>

    @Query("SELECT * FROM smart_playlist WHERE id = :id")
    fun playlistFlow(id: Long): Flow<SmartPlaylistEntity?>

    /** The tracks it matched last, in order, with their artists (offline: the downloaded ones). */
    @Transaction
    @Query(
        "SELECT track.* FROM smart_playlist_track s JOIN track ON track.id = s.track_id " +
            "WHERE s.playlist_id = :id AND (:all OR track.id IN (:downloaded)) ORDER BY s.position",
    )
    fun tracks(
        id: Long,
        all: Boolean,
        downloaded: List<String>,
    ): Flow<List<TrackWithArtists>>

    @Transaction
    suspend fun replaceTracks(
        id: Long,
        trackIds: List<String>,
    ) {
        clearTracks(id)
        insertTracks(trackIds.mapIndexed { position, track -> SmartPlaylistTrackEntity(id, position, track) })
    }

    @Query("DELETE FROM smart_playlist_track WHERE playlist_id = :id")
    suspend fun clearTracks(id: Long)

    @Insert
    suspend fun insertTracks(rows: List<SmartPlaylistTrackEntity>)

    /** The tracks a smart playlist's rules match, as built by the data layer. */
    @RawQuery
    suspend fun matches(query: RoomRawQuery): List<SmartMatchRow>
}
