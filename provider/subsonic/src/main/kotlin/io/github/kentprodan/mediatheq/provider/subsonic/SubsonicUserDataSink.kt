package io.github.kentprodan.mediatheq.provider.subsonic

import io.github.kentprodan.mediatheq.core.common.IoDispatcher
import io.github.kentprodan.mediatheq.core.common.MqError
import io.github.kentprodan.mediatheq.core.common.MqResult
import io.github.kentprodan.mediatheq.core.model.MediaId
import io.github.kentprodan.mediatheq.core.server.SignedInServer
import io.github.kentprodan.mediatheq.core.server.UserDataSink
import io.github.kentprodan.mediatheq.provider.subsonic.dto.PingDto
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import javax.inject.Inject
import kotlin.math.ceil

/**
 * Favorites (`star` / `unstar`) and whole-star ratings (`setRating` 1-5, 0 clears) of an OpenSubsonic server (#253).
 * Writes are never tried again (a lost answer would not tell whether it landed); an offline write waits in
 * `pending_user_data` as on Jellyfin. Watched and resume points are for video, which Subsonic has not.
 */
class SubsonicUserDataSink internal constructor(
    private val http: SubsonicHttp,
) : UserDataSink by SubsonicUserDataSinkStub {
    @Inject
    constructor(
        okHttpClient: OkHttpClient,
        json: Json,
        @IoDispatcher ioDispatcher: CoroutineDispatcher,
    ) : this(SubsonicHttp(okHttpClient, json, ioDispatcher))

    override suspend fun setFavorite(
        server: SignedInServer,
        itemId: MediaId,
        isFavorite: Boolean,
    ): MqResult<Unit> {
        val param =
            STAR_PARAMS.firstNotNullOfOrNull { (kind, name) -> SubsonicId.raw(itemId, kind)?.let { name to it } }
                ?: return MqResult.Failure(MqError.NotFound)
        return write(server, if (isFavorite) "star" else "unstar", listOf(param))
    }

    override suspend fun setRating(
        server: SignedInServer,
        itemId: MediaId,
        rating: Double?,
    ): MqResult<Unit> {
        val id =
            STAR_PARAMS.firstNotNullOfOrNull { (kind, _) -> SubsonicId.raw(itemId, kind) }
                ?: return MqResult.Failure(MqError.NotFound)
        // The app's 0-10 in whole stars; a half star (from another client's value) rounds up.
        val stars = rating?.let { ceil(it / 2).toInt().coerceIn(1, 5) } ?: 0
        return write(server, "setRating", listOf("id" to id, "rating" to "$stars"))
    }

    private suspend fun write(
        server: SignedInServer,
        endpoint: String,
        query: List<Pair<String, String>>,
    ): MqResult<Unit> = http.get(server.connection, endpoint, PingDto.serializer(), query, retry = false) { }

    private companion object {
        /** What can be starred and rated, and the parameter `star` takes its id in. */
        val STAR_PARAMS =
            listOf(SubsonicId.Song to "id", SubsonicId.Album to "albumId", SubsonicId.Artist to "artistId")
    }
}
