package io.github.kentprodan.mediatheq.provider.subsonic

import io.github.kentprodan.mediatheq.core.common.IoDispatcher
import io.github.kentprodan.mediatheq.core.common.MqError
import io.github.kentprodan.mediatheq.core.common.MqResult
import io.github.kentprodan.mediatheq.core.common.getOrNull
import io.github.kentprodan.mediatheq.core.model.DeviceProfile
import io.github.kentprodan.mediatheq.core.model.MediaId
import io.github.kentprodan.mediatheq.core.model.PlayMethod
import io.github.kentprodan.mediatheq.core.model.PlaybackReport
import io.github.kentprodan.mediatheq.core.model.PlaybackStream
import io.github.kentprodan.mediatheq.core.model.StreamChoice
import io.github.kentprodan.mediatheq.core.server.PlaybackSource
import io.github.kentprodan.mediatheq.core.server.ServerConnection
import io.github.kentprodan.mediatheq.core.server.SignedInServer
import io.github.kentprodan.mediatheq.provider.subsonic.dto.ExtensionsDto
import io.github.kentprodan.mediatheq.provider.subsonic.dto.PingDto
import io.github.kentprodan.mediatheq.provider.subsonic.dto.SongResponseDto
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import java.util.Collections
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * Streams and play reports of an OpenSubsonic server (#252, ADR 0045): the app picks raw or converted ([chooseStream]).
 * A server with the `playbackReport` extension (Navidrome 0.65) follows the play through `reportPlayback` (state and
 * position on start, pause, seek and stop) and counts it itself; others get the `scrobble` pair. Remote sessions are
 * still the placeholder (Navidrome has none).
 */
class SubsonicPlaybackSource internal constructor(
    private val http: SubsonicHttp,
    private val now: () -> Long = System::currentTimeMillis,
    /** Whether the server takes `reportPlayback`; by default read from its extensions once per address. */
    playbackReport: (suspend (ServerConnection) -> Boolean)? = null,
) : PlaybackSource by SubsonicPlaybackSourceStub {
    @Inject
    constructor(
        okHttpClient: OkHttpClient,
        json: Json,
        @IoDispatcher ioDispatcher: CoroutineDispatcher,
    ) : this(SubsonicHttp(okHttpClient, json, ioDispatcher))

    private val reportsPlayback = ConcurrentHashMap<String, Boolean>()
    private val playbackReport = playbackReport ?: ::extensionsListPlaybackReport

    /** A failed read is not remembered: the next report asks again. */
    private suspend fun extensionsListPlaybackReport(connection: ServerConnection): Boolean =
        reportsPlayback[connection.baseUrl]
            ?: http
                .get(connection, "getOpenSubsonicExtensions", ExtensionsDto.serializer()) {
                    it.openSubsonicExtensions.toExtensions().playbackReport
                }.getOrNull()
                ?.also { reportsPlayback[connection.baseUrl] = it }
            ?: false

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
    ): MqResult<Unit> =
        if (playbackReport(server.connection)) {
            reportPlayback(server, report, if (report.isPaused) "paused" else "playing")
        } else {
            scrobble(server, report, submission = false)
        }

    /** Pause, seek, resume and the periodic tick; plain Subsonic has no progress report. */
    override suspend fun reportProgress(
        server: SignedInServer,
        report: PlaybackReport,
    ): MqResult<Unit> =
        if (playbackReport(server.connection)) {
            reportPlayback(server, report, if (report.isPaused) "paused" else "playing")
        } else {
            MqResult.Success(Unit)
        }

    /** A play is submitted only when enough was heard ([countsAsPlayed]); a failed play is not one. */
    override suspend fun reportStopped(
        server: SignedInServer,
        report: PlaybackReport,
        failed: Boolean,
    ): MqResult<Unit> {
        val known = durations.remove(report.stream.playSessionId)
        if (failed) {
            // The server still has to hear it stopped, or it shows the track playing on.
            return if (playbackReport(server.connection)) {
                reportPlayback(server, report, "stopped", countsPlay = false)
            } else {
                MqResult.Success(Unit)
            }
        }
        // A play from the cache or a download never asked the server for its stream: ask its length now.
        val duration = known ?: songDuration(server, report.stream.itemId)
        val counts = countsAsPlayed(report.position, duration)
        if (playbackReport(server.connection)) return reportPlayback(server, report, "stopped", countsPlay = counts)
        if (!counts) return MqResult.Success(Unit)
        return scrobble(server, report, submission = true)
    }

    /**
     * `reportPlayback` (OpenSubsonic `playbackReport`): [state] at the report's position. Only a stop says whether the
     * server may count the play ([countsPlay], our rule, as for scrobble); a stop is never retried, since it may count.
     */
    private suspend fun reportPlayback(
        server: SignedInServer,
        report: PlaybackReport,
        state: String,
        countsPlay: Boolean? = null,
    ): MqResult<Unit> {
        val id = SubsonicId.raw(report.stream.itemId, SubsonicId.Song) ?: return MqResult.Failure(MqError.NotFound)
        val query =
            listOfNotNull(
                "mediaId" to id,
                "mediaType" to "song",
                "positionMs" to "${report.position.inWholeMilliseconds}",
                "state" to state,
                countsPlay?.let { "ignoreScrobble" to "${!it}" },
            )
        return http.get(
            server.connection,
            "reportPlayback",
            PingDto.serializer(),
            query,
            retry = countsPlay == null,
        ) { }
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
