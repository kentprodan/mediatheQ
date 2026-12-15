package io.github.kentprodan.mediatheq.provider.subsonic

import io.github.kentprodan.mediatheq.core.common.IoDispatcher
import io.github.kentprodan.mediatheq.core.common.MqError
import io.github.kentprodan.mediatheq.core.common.MqResult
import io.github.kentprodan.mediatheq.core.model.DeviceProfile
import io.github.kentprodan.mediatheq.core.model.MediaId
import io.github.kentprodan.mediatheq.core.model.PlayMethod
import io.github.kentprodan.mediatheq.core.model.PlaybackReport
import io.github.kentprodan.mediatheq.core.model.PlaybackStream
import io.github.kentprodan.mediatheq.core.model.StreamChoice
import io.github.kentprodan.mediatheq.core.server.PlaybackSource
import io.github.kentprodan.mediatheq.core.server.SignedInServer
import io.github.kentprodan.mediatheq.provider.subsonic.dto.PingDto
import io.github.kentprodan.mediatheq.provider.subsonic.dto.SongResponseDto
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import java.util.Collections
import java.util.UUID
import javax.inject.Inject
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * Streams and play reports of an OpenSubsonic server (#252, ADR 0045): the app picks raw or converted ([chooseStream]),
 * plays are reported with `scrobble`. Remote sessions are still the placeholder (Navidrome has none).
 */
class SubsonicPlaybackSource internal constructor(
    private val http: SubsonicHttp,
    private val now: () -> Long = System::currentTimeMillis,
) : PlaybackSource by SubsonicPlaybackSourceStub {
    @Inject
    constructor(
        okHttpClient: OkHttpClient,
        json: Json,
        @IoDispatcher ioDispatcher: CoroutineDispatcher,
    ) : this(SubsonicHttp(okHttpClient, json, ioDispatcher))

    /** Track lengths by play session, for the stop rule ([countsAsPlayed]); the last few only. */
    private val durations =
        Collections.synchronizedMap(
            object : LinkedHashMap<String, Duration>() {
                override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Duration>) = size > KEPT_SESSIONS
            },
        )

    override suspend fun stream(
        server: SignedInServer,
        itemId: MediaId,
        profile: DeviceProfile,
        choice: StreamChoice,
    ): MqResult<PlaybackStream> {
        val id = SubsonicId.raw(itemId, SubsonicId.Song) ?: return MqResult.Failure(MqError.NotFound)
        return http.get(server.connection, "getSong", SongResponseDto.serializer(), listOf("id" to id)) { response ->
            val song = response.song ?: return@get null
            val plan = chooseStream(song, profile)
            val session = UUID.randomUUID().toString()
            song.duration?.takeIf { it > 0 }?.let { durations[session] = it.seconds }
            PlaybackStream(
                itemId = itemId,
                url = streamUrl(server.connection.baseUrl, id, plan),
                playMethod = if (plan == StreamPlan.Raw) PlayMethod.DirectPlay else PlayMethod.Transcode,
                mediaSourceId = itemId.itemId,
                playSessionId = session,
                // shortcut: a conversion restarts from the start; transcodeOffset (timeOffset) would make it seekable.
                canSeek = plan == StreamPlan.Raw,
                sizeBytes = song.size.takeIf { plan == StreamPlan.Raw },
            )
        }
    }

    /** The interceptor adds the credentials to each request (ADR 0046); nothing goes in headers. */
    override fun streamHeaders(server: SignedInServer): Map<String, String> = emptyMap()

    /** "Now playing" on the server; not a play yet. */
    override suspend fun reportStart(
        server: SignedInServer,
        report: PlaybackReport,
    ): MqResult<Unit> = scrobble(server, report, submission = false)

    /** Subsonic has no progress report: the server keeps "now playing" from the start report. */
    override suspend fun reportProgress(
        server: SignedInServer,
        report: PlaybackReport,
    ): MqResult<Unit> = MqResult.Success(Unit)

    /** A play is submitted only when enough was heard ([countsAsPlayed]); a failed play is not one. */
    override suspend fun reportStopped(
        server: SignedInServer,
        report: PlaybackReport,
        failed: Boolean,
    ): MqResult<Unit> {
        val known = durations.remove(report.stream.playSessionId)
        if (failed) return MqResult.Success(Unit)
        // A play from the cache or a download never asked the server for its stream: ask its length now.
        val duration = known ?: songDuration(server, report.stream.itemId)
        if (!countsAsPlayed(report.position, duration)) return MqResult.Success(Unit)
        return scrobble(server, report, submission = true)
    }

    private suspend fun songDuration(
        server: SignedInServer,
        itemId: MediaId,
    ): Duration? {
        val id = SubsonicId.raw(itemId, SubsonicId.Song) ?: return null
        val song = http.get(server.connection, "getSong", SongResponseDto.serializer(), listOf("id" to id)) { it.song }
        return (song as? MqResult.Success)
            ?.value
            ?.duration
            ?.takeIf { it > 0 }
            ?.seconds
    }

    private suspend fun scrobble(
        server: SignedInServer,
        report: PlaybackReport,
        submission: Boolean,
    ): MqResult<Unit> {
        val id = SubsonicId.raw(report.stream.itemId, SubsonicId.Song) ?: return MqResult.Failure(MqError.NotFound)
        val query =
            listOfNotNull(
                "id" to id,
                "submission" to "$submission",
                // The play's start: Last.fm and ListenBrainz date a play by it.
                ("time" to "${now() - report.position.inWholeMilliseconds}").takeIf { submission },
            )
        // A submission that reached the server counts again when retried.
        return http.get(server.connection, "scrobble", PingDto.serializer(), query, retry = !submission) { }
    }

    private fun streamUrl(
        baseUrl: String,
        id: String,
        plan: StreamPlan,
    ): String =
        baseUrl
            .toHttpUrl()
            .newBuilder()
            .addPathSegment("rest")
            .addPathSegment("stream")
            .addQueryParameter("v", API_VERSION)
            .addQueryParameter("c", CLIENT_NAME)
            .addQueryParameter("id", id)
            .apply {
                when (plan) {
                    StreamPlan.Raw -> {
                        addQueryParameter("format", "raw")
                    }

                    is StreamPlan.Convert -> {
                        addQueryParameter("format", plan.format)
                        addQueryParameter("maxBitRate", "${plan.maxBitRateKbps}")
                    }
                }
            }.build()
            .toString()

    private companion object {
        const val KEPT_SESSIONS = 16
    }
}
