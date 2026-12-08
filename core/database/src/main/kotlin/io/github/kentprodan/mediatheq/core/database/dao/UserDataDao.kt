package io.github.kentprodan.mediatheq.core.database.dao

import androidx.room3.Dao
import androidx.room3.Insert
import androidx.room3.OnConflictStrategy
import androidx.room3.Query
import androidx.room3.Transaction
import io.github.kentprodan.mediatheq.core.database.entity.PendingUserDataEntity
import io.github.kentprodan.mediatheq.core.database.entity.UserDataColumns

/**
 * Per-user data (favorite, rating, plays) of one item, whatever its kind. Jellyfin ids are unique across kinds, so a
 * write goes to every library table and its staging twin: a sync in flight then swaps in the new value too.
 */
@Dao
interface UserDataDao {
    /** The stored user data of [id] (track, album, artist, movie, episode, series or season), `null` when unknown. */
    @Query(
        """
        SELECT is_favorite, rating, play_count, last_played_at, played FROM track WHERE server_id = :serverId AND id = :id
        UNION ALL
        SELECT is_favorite, rating, play_count, last_played_at, played FROM album WHERE server_id = :serverId AND id = :id
        UNION ALL
        SELECT is_favorite, rating, play_count, last_played_at, played FROM artist WHERE server_id = :serverId AND id = :id
        UNION ALL
        SELECT is_favorite, rating, play_count, last_played_at, played FROM video WHERE server_id = :serverId AND id = :id
        UNION ALL
        SELECT is_favorite, rating, play_count, last_played_at, played FROM series WHERE server_id = :serverId AND id = :id
        UNION ALL
        SELECT is_favorite, rating, play_count, last_played_at, played FROM season WHERE server_id = :serverId AND id = :id
        LIMIT 1
        """,
    )
    suspend fun userData(
        serverId: String,
        id: String,
    ): UserDataColumns?

    /** Writes [data] on [id] in every table that holds it. */
    @Transaction
    suspend fun setUserData(
        serverId: String,
        id: String,
        data: UserDataColumns,
    ) {
        val (favorite, rating, playCount, lastPlayed, played) = data
        updateTrack(serverId, id, favorite, rating, playCount, lastPlayed, played)
        updateAlbum(serverId, id, favorite, rating, playCount, lastPlayed, played)
        updateArtist(serverId, id, favorite, rating, playCount, lastPlayed, played)
        updateTrackStaging(serverId, id, favorite, rating, playCount, lastPlayed, played)
        updateAlbumStaging(serverId, id, favorite, rating, playCount, lastPlayed, played)
        updateArtistStaging(serverId, id, favorite, rating, playCount, lastPlayed, played)
        updateVideo(serverId, id, favorite, rating, playCount, lastPlayed, played)
        updateSeries(serverId, id, favorite, rating, playCount, lastPlayed, played)
        updateSeason(serverId, id, favorite, rating, playCount, lastPlayed, played)
        updateVideoStaging(serverId, id, favorite, rating, playCount, lastPlayed, played)
        updateSeriesStaging(serverId, id, favorite, rating, playCount, lastPlayed, played)
        updateSeasonStaging(serverId, id, favorite, rating, playCount, lastPlayed, played)
    }

    /**
     * The episodes of season or series [parentId] marked [played] with it (#428): the server marks the children of a
     * season or series too, so the page shows it at once; watched clears their resume points.
     */
    @Query(
        """
        UPDATE video SET played = :played,
            position_ms = CASE WHEN :played THEN 0 ELSE position_ms END,
            played_percentage = CASE WHEN :played THEN NULL ELSE played_percentage END
        WHERE server_id = :serverId AND (season_id = :parentId OR series_id = :parentId)
        """,
    )
    suspend fun setChildrenPlayed(
        serverId: String,
        parentId: String,
        played: Boolean,
    )

    /**
     * A movie's or an episode's resume point (#273): from the server's user data (a socket event after a play), or
     * cleared when it is marked watched.
     */
    @Transaction
    suspend fun setVideoProgress(
        serverId: String,
        id: String,
        positionMs: Long,
        playedPercentage: Double?,
    ) {
        updateVideoProgress(serverId, id, positionMs, playedPercentage)
        // A sync in flight swaps staging in later: it must not bring the old resume point back.
        updateVideoStagingProgress(serverId, id, positionMs, playedPercentage)
    }

    /** A movie's or an episode's length, `null` when it is not in the library or unknown. */
    @Query("SELECT duration_ms FROM video WHERE server_id = :serverId AND id = :id")
    suspend fun videoDurationMs(
        serverId: String,
        id: String,
    ): Long?

    @Query(
        """
        UPDATE video SET position_ms = :positionMs, played_percentage = :playedPercentage
        WHERE server_id = :serverId AND id = :id
        """,
    )
    suspend fun updateVideoProgress(
        serverId: String,
        id: String,
        positionMs: Long,
        playedPercentage: Double?,
    )

    @Query(
        """
        UPDATE video_staging SET position_ms = :positionMs, played_percentage = :playedPercentage
        WHERE server_id = :serverId AND id = :id
        """,
    )
    suspend fun updateVideoStagingProgress(
        serverId: String,
        id: String,
        positionMs: Long,
        playedPercentage: Double?,
    )

    /** Writes [data] on [id] and queues [pending] for the server in one transaction, so neither is lost alone. */
    @Transaction
    suspend fun setUserDataAndQueue(
        data: UserDataColumns,
        pending: PendingUserDataEntity,
    ) {
        setUserData(pending.serverId, pending.itemId, data)
        queue(pending)
    }

    /** Stores [pending] (replacing the item's row) as the newest change. */
    @Transaction
    suspend fun queue(pending: PendingUserDataEntity) = insertPending(pending.copy(seq = nextSeq()))

    /** The unsent change of [id] for [userId], if any. */
    @Query("SELECT * FROM pending_user_data WHERE server_id = :serverId AND user_id = :userId AND item_id = :id")
    suspend fun pendingChange(
        serverId: String,
        userId: String,
        id: String,
    ): PendingUserDataEntity?

    /** Every unsent change of [userId], oldest first. */
    @Query("SELECT * FROM pending_user_data WHERE server_id = :serverId AND user_id = :userId ORDER BY seq")
    suspend fun pendingChanges(
        serverId: String,
        userId: String,
    ): List<PendingUserDataEntity>

    /** Drops the change of [id] unless it changed again since [seq] was read. Returns the rows deleted. */
    @Query(
        """
        DELETE FROM pending_user_data
        WHERE server_id = :serverId AND user_id = :userId AND item_id = :id AND seq = :seq
        """,
    )
    suspend fun deletePending(
        serverId: String,
        userId: String,
        id: String,
        seq: Long,
    ): Int

    @Query("SELECT COALESCE(MAX(seq), 0) + 1 FROM pending_user_data")
    suspend fun nextSeq(): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPending(pending: PendingUserDataEntity)

    @Query(
        """
        UPDATE video SET is_favorite = :favorite, rating = :rating, play_count = :playCount,
        last_played_at = :lastPlayed, played = :played WHERE server_id = :serverId AND id = :id
        """,
    )
    suspend fun updateVideo(
        serverId: String,
        id: String,
        favorite: Boolean,
        rating: Double?,
        playCount: Int,
        lastPlayed: Long?,
        played: Boolean,
    )

    @Query(
        """
        UPDATE series SET is_favorite = :favorite, rating = :rating, play_count = :playCount,
        last_played_at = :lastPlayed, played = :played WHERE server_id = :serverId AND id = :id
        """,
    )
    suspend fun updateSeries(
        serverId: String,
        id: String,
        favorite: Boolean,
        rating: Double?,
        playCount: Int,
        lastPlayed: Long?,
        played: Boolean,
    )

    @Query(
        """
        UPDATE season SET is_favorite = :favorite, rating = :rating, play_count = :playCount,
        last_played_at = :lastPlayed, played = :played WHERE server_id = :serverId AND id = :id
        """,
    )
    suspend fun updateSeason(
        serverId: String,
        id: String,
        favorite: Boolean,
        rating: Double?,
        playCount: Int,
        lastPlayed: Long?,
        played: Boolean,
    )

    @Query(
        """
        UPDATE video_staging SET is_favorite = :favorite, rating = :rating, play_count = :playCount,
        last_played_at = :lastPlayed, played = :played WHERE server_id = :serverId AND id = :id
        """,
    )
    suspend fun updateVideoStaging(
        serverId: String,
        id: String,
        favorite: Boolean,
        rating: Double?,
        playCount: Int,
        lastPlayed: Long?,
        played: Boolean,
    )

    @Query(
        """
        UPDATE series_staging SET is_favorite = :favorite, rating = :rating, play_count = :playCount,
        last_played_at = :lastPlayed, played = :played WHERE server_id = :serverId AND id = :id
        """,
    )
    suspend fun updateSeriesStaging(
        serverId: String,
        id: String,
        favorite: Boolean,
        rating: Double?,
        playCount: Int,
        lastPlayed: Long?,
        played: Boolean,
    )

    @Query(
        """
        UPDATE season_staging SET is_favorite = :favorite, rating = :rating, play_count = :playCount,
        last_played_at = :lastPlayed, played = :played WHERE server_id = :serverId AND id = :id
        """,
    )
    suspend fun updateSeasonStaging(
        serverId: String,
        id: String,
        favorite: Boolean,
        rating: Double?,
        playCount: Int,
        lastPlayed: Long?,
        played: Boolean,
    )

    @Query(
        """
        UPDATE track SET is_favorite = :favorite, rating = :rating, play_count = :playCount,
        last_played_at = :lastPlayed, played = :played WHERE server_id = :serverId AND id = :id
        """,
    )
    suspend fun updateTrack(
        serverId: String,
        id: String,
        favorite: Boolean,
        rating: Double?,
        playCount: Int,
        lastPlayed: Long?,
        played: Boolean,
    )

    @Query(
        """
        UPDATE album SET is_favorite = :favorite, rating = :rating, play_count = :playCount,
        last_played_at = :lastPlayed, played = :played WHERE server_id = :serverId AND id = :id
        """,
    )
    suspend fun updateAlbum(
        serverId: String,
        id: String,
        favorite: Boolean,
        rating: Double?,
        playCount: Int,
        lastPlayed: Long?,
        played: Boolean,
    )

    @Query(
        """
        UPDATE artist SET is_favorite = :favorite, rating = :rating, play_count = :playCount,
        last_played_at = :lastPlayed, played = :played WHERE server_id = :serverId AND id = :id
        """,
    )
    suspend fun updateArtist(
        serverId: String,
        id: String,
        favorite: Boolean,
        rating: Double?,
        playCount: Int,
        lastPlayed: Long?,
        played: Boolean,
    )

    @Query(
        """
        UPDATE track_staging SET is_favorite = :favorite, rating = :rating, play_count = :playCount,
        last_played_at = :lastPlayed, played = :played WHERE server_id = :serverId AND id = :id
        """,
    )
    suspend fun updateTrackStaging(
        serverId: String,
        id: String,
        favorite: Boolean,
        rating: Double?,
        playCount: Int,
        lastPlayed: Long?,
        played: Boolean,
    )

    @Query(
        """
        UPDATE album_staging SET is_favorite = :favorite, rating = :rating, play_count = :playCount,
        last_played_at = :lastPlayed, played = :played WHERE server_id = :serverId AND id = :id
        """,
    )
    suspend fun updateAlbumStaging(
        serverId: String,
        id: String,
        favorite: Boolean,
        rating: Double?,
        playCount: Int,
        lastPlayed: Long?,
        played: Boolean,
    )

    @Query(
        """
        UPDATE artist_staging SET is_favorite = :favorite, rating = :rating, play_count = :playCount,
        last_played_at = :lastPlayed, played = :played WHERE server_id = :serverId AND id = :id
        """,
    )
    suspend fun updateArtistStaging(
        serverId: String,
        id: String,
        favorite: Boolean,
        rating: Double?,
        playCount: Int,
        lastPlayed: Long?,
        played: Boolean,
    )
}
