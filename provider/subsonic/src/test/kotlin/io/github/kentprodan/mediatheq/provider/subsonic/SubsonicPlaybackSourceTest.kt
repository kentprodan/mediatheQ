package io.github.kentprodan.mediatheq.provider.subsonic

import com.google.common.truth.Truth.assertThat
import io.github.kentprodan.mediatheq.core.common.MqResult
import io.github.kentprodan.mediatheq.core.model.DeviceProfile
import io.github.kentprodan.mediatheq.core.model.MediaId
import io.github.kentprodan.mediatheq.core.model.PlayMethod
import io.github.kentprodan.mediatheq.core.model.PlaybackReport
import io.github.kentprodan.mediatheq.core.model.PlaybackStream
import io.github.kentprodan.mediatheq.core.model.ServerId
import io.github.kentprodan.mediatheq.core.model.TranscodingTarget
import io.github.kentprodan.mediatheq.core.network.MediatheqJson
import io.github.kentprodan.mediatheq.core.network.mediatheqOkHttpClient
import io.github.kentprodan.mediatheq.core.server.ServerConnection
import io.github.kentprodan.mediatheq.core.server.SignedInServer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.junit4.MockWebServerRule
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Rule
import org.junit.Test
import java.util.concurrent.TimeUnit
import kotlin.time.Duration.Companion.seconds

/** Contract tests of streams and reports (#252); fixtures hand-written in Navidrome 0.65.0's shape over the test audio. */
class SubsonicPlaybackSourceTest {
    @get:Rule
    val serverRule = MockWebServerRule()
    private val mock get() = serverRule.server

    private val client = mediatheqOkHttpClient()
    private val http = SubsonicHttp(client, MediatheqJson, Dispatchers.Unconfined)

    // A server without the playbackReport extension: plays go through scrobble.
    private val source = SubsonicPlaybackSource(http, now = { 1_700_000_000_000 }, playbackReport = { false })

    // Navidrome 0.65 lists playbackReport.
    private val reporting = SubsonicPlaybackSource(http, now = { 1_700_000_000_000 }, playbackReport = { true })

    private val serverId = ServerId("sub-1")
    private val server get() = SignedInServer(ServerConnection(mock.url("/").toString(), "d", "pw"), serverId, "mq")
    private val song = MediaId(serverId, "s/a1b2c3d4e5f60718293a4b5c6d7e8f90")

    private val phone =
        DeviceProfile(
            listOf("flac", "mp3"),
            listOf("flac", "mp3"),
            TranscodingTarget("mp4", "opus", 256_000, 2, segmented = true),
            null,
        )

    // A request that never comes fails the test instead of hanging it.
    private fun mockwebserver3.MockWebServer.next() = takeRequest(5, TimeUnit.SECONDS)!!

    private fun enqueue(path: String) =
        mock.enqueue(MockResponse(code = 200, body = javaClass.getResource("/subsonic/$path")!!.readText()))

    private suspend fun stream(
        profile: DeviceProfile = phone,
        via: SubsonicPlaybackSource = source,
    ): PlaybackStream {
        enqueue("get_song/flac.json")
        return (via.stream(server, song, profile) as MqResult.Success).value
    }

    @Test
    fun `a file the device plays streams raw, seekable, with its size`() =
        runTest {
            val stream = stream()

            val getSong = mock.next().url
            assertThat(getSong.encodedPath).isEqualTo("/rest/getSong")
            assertThat(getSong.queryParameter("id")).isEqualTo("a1b2c3d4e5f60718293a4b5c6d7e8f90")
            val url = stream.url.toHttpUrl()
            assertThat(url.encodedPath).isEqualTo("/rest/stream")
            assertThat(url.queryParameter("id")).isEqualTo("a1b2c3d4e5f60718293a4b5c6d7e8f90")
            assertThat(url.queryParameter("format")).isEqualTo("raw")
            assertThat(url.queryParameter("maxBitRate")).isNull()
            assertThat(stream.playMethod).isEqualTo(PlayMethod.DirectPlay)
            assertThat(stream.canSeek).isTrue()
            assertThat(stream.sizeBytes).isEqualTo(2_880_044)
            assertThat(stream.mediaSourceId).isEqualTo(song.itemId)
            assertThat(source.streamHeaders(server)).isEmpty()
        }

    @Test
    fun `over the cap it streams Opus as one live stream that cannot be sought`() =
        runTest {
            val stream = stream(phone.copy(maxStreamingBitrate = 256_000))

            val url = stream.url.toHttpUrl()
            assertThat(url.queryParameter("format")).isEqualTo("opus")
            assertThat(url.queryParameter("maxBitRate")).isEqualTo("256")
            assertThat(stream.playMethod).isEqualTo(PlayMethod.Transcode)
            assertThat(stream.canSeek).isFalse()
            assertThat(stream.segmented).isFalse()
            assertThat(listOf("u", "t", "s", "p", "apiKey").map(url::queryParameter))
                .containsExactly(null, null, null, null, null)
        }

    // DeviceProfileBuilder.download (#144, :core:playback): Original keeps the direct-play lists, a bitrate has none.
    private fun download(kbps: Int?) =
        DeviceProfile(
            if (kbps == null) phone.directPlayContainers else emptyList(),
            if (kbps == null) phone.directPlayCodecs else emptyList(),
            TranscodingTarget("ogg", "opus", (kbps ?: 256) * 1000, 2),
            kbps?.times(1000),
        )

    @Test
    fun `downloads ask for the file raw, or one Opus file at 256 or 192`() =
        runTest {
            val shapes =
                listOf(null, 256, 192).map { kbps ->
                    val url = stream(download(kbps)).url.toHttpUrl()
                    mock.next()
                    listOf(url.encodedPath, url.queryParameter("format"), url.queryParameter("maxBitRate"))
                }

            assertThat(shapes)
                .containsExactly(
                    listOf("/rest/stream", "raw", null),
                    listOf("/rest/stream", "opus", "256"),
                    listOf("/rest/stream", "opus", "192"),
                ).inOrder()
        }

    @Test
    fun `start says now playing, progress asks nothing`() =
        runTest {
            val stream = stream()
            mock.next()
            enqueue("scrobble/ok.json")

            assertThat(
                source.reportStart(server, PlaybackReport(stream, 0.seconds, false)),
            ).isEqualTo(MqResult.Success(Unit))
            assertThat(
                source.reportProgress(server, PlaybackReport(stream, 5.seconds, true)),
            ).isEqualTo(MqResult.Success(Unit))

            val url = mock.next().url
            assertThat(url.encodedPath).isEqualTo("/rest/scrobble")
            assertThat(url.queryParameter("id")).isEqualTo("a1b2c3d4e5f60718293a4b5c6d7e8f90")
            assertThat(url.queryParameter("submission")).isEqualTo("false")
            assertThat(mock.requestCount).isEqualTo(2)
        }

    @Test
    fun `stopping after half the track submits the play with its time`() =
        runTest {
            val stream = stream()
            mock.next()
            enqueue("scrobble/ok.json")

            source.reportStopped(server, PlaybackReport(stream, 15.seconds, false), failed = false)

            val url = mock.next().url
            assertThat(url.encodedPath).isEqualTo("/rest/scrobble")
            assertThat(url.queryParameter("submission")).isEqualTo("true")
            // The play's start, as Last.fm and ListenBrainz take it.
            assertThat(url.queryParameter("time")).isEqualTo("1699999985000")
        }

    @Test
    fun `stopping early or after a failure sends nothing`() =
        runTest {
            val early = stream()
            val failed = stream()

            source.reportStopped(server, PlaybackReport(early, 10.seconds, false), failed = false)
            source.reportStopped(server, PlaybackReport(failed, 20.seconds, false), failed = true)

            assertThat(mock.requestCount).isEqualTo(2)
        }

    @Test
    fun `a play from the cache or a download asks the track's length before submitting`() =
        runTest {
            val local = PlaybackStream(song, "", PlayMethod.DirectPlay, song.itemId, "local", canSeek = true)
            enqueue("get_song/flac.json")
            enqueue("scrobble/ok.json")

            source.reportStopped(server, PlaybackReport(local, 15.seconds, false), failed = false)

            assertThat(mock.next().url.encodedPath).isEqualTo("/rest/getSong")
            assertThat(mock.next().url.queryParameter("submission")).isEqualTo("true")
        }

    @Test
    fun `a submitted play is sent once, even when the answer is lost`() =
        runTest {
            val stream = stream()
            mock.next()
            mock.enqueue(MockResponse(code = 502))
            enqueue("scrobble/ok.json")

            source.reportStopped(server, PlaybackReport(stream, 15.seconds, false), failed = false)

            assertThat(mock.requestCount).isEqualTo(2)
        }

    @Test
    fun `a track whose length the server does not know needs 4 minutes`() =
        runTest {
            val unknownLength =
                javaClass
                    .getResource(
                        "/subsonic/get_song/flac.json",
                    )!!
                    .readText()
                    .replace("\"duration\":30", "\"duration\":0")
            repeat(2) { mock.enqueue(MockResponse(code = 200, body = unknownLength)) }
            val stream = (source.stream(server, song, phone) as MqResult.Success).value
            mock.next()

            source.reportStopped(server, PlaybackReport(stream, 1.seconds, false), failed = false)

            // Asked the length again (still unknown), submitted nothing.
            assertThat(mock.next().url.encodedPath).isEqualTo("/rest/getSong")
            assertThat(mock.requestCount).isEqualTo(2)
        }

    private fun report(url: okhttp3.HttpUrl) =
        listOf("mediaId", "mediaType", "positionMs", "state", "ignoreScrobble").map(url::queryParameter)

    @Test
    fun `with playbackReport the server follows start, pause, seek and resume with the position`() =
        runTest {
            val stream = stream()
            mock.next()
            repeat(3) { enqueue("report_playback/ok.json") }

            reporting.reportStart(server, PlaybackReport(stream, 0.seconds, false))
            reporting.reportProgress(server, PlaybackReport(stream, 12.seconds, true))
            reporting.reportProgress(server, PlaybackReport(stream, 20.seconds, false))

            val id = "a1b2c3d4e5f60718293a4b5c6d7e8f90"
            assertThat(List(3) { mock.next().url }.map { it.encodedPath to report(it) })
                .containsExactly(
                    "/rest/reportPlayback" to listOf(id, "song", "0", "playing", null),
                    "/rest/reportPlayback" to listOf(id, "song", "12000", "paused", null),
                    "/rest/reportPlayback" to listOf(id, "song", "20000", "playing", null),
                ).inOrder()
        }

    @Test
    fun `with playbackReport a stop lets the server count the play only when enough was heard, never by scrobble`() =
        runTest {
            val heard = stream(via = reporting)
            val early = stream(via = reporting)
            repeat(2) { mock.next() }
            repeat(2) { enqueue("report_playback/ok.json") }

            reporting.reportStopped(server, PlaybackReport(heard, 15.seconds, false), failed = false)
            reporting.reportStopped(server, PlaybackReport(early, 10.seconds, false), failed = false)

            val stops = List(2) { mock.next().url }
            assertThat(stops.map { it.encodedPath }).containsExactly("/rest/reportPlayback", "/rest/reportPlayback")
            assertThat(stops.map { it.queryParameter("state") to it.queryParameter("ignoreScrobble") })
                .containsExactly("stopped" to "false", "stopped" to "true")
                .inOrder()
        }

    @Test
    fun `whether the server takes playbackReport is read from its extensions once`() =
        runTest {
            val detecting = SubsonicPlaybackSource(http, now = { 1_700_000_000_000 })
            val stream = stream()
            mock.next()
            enqueue("get_open_subsonic_extensions/navidrome_0_65_0.json")
            repeat(2) { enqueue("report_playback/ok.json") }

            detecting.reportStart(server, PlaybackReport(stream, 0.seconds, false))
            detecting.reportProgress(server, PlaybackReport(stream, 5.seconds, true))

            assertThat(List(3) { mock.next().url.encodedPath })
                .containsExactly("/rest/getOpenSubsonicExtensions", "/rest/reportPlayback", "/rest/reportPlayback")
                .inOrder()
        }
}
