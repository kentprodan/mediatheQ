package io.github.kentprodan.mediatheq.provider.subsonic

import com.google.common.truth.Truth.assertThat
import io.github.kentprodan.mediatheq.core.common.MqError
import io.github.kentprodan.mediatheq.core.common.MqResult
import io.github.kentprodan.mediatheq.core.model.LyricLine
import io.github.kentprodan.mediatheq.core.model.Lyrics
import io.github.kentprodan.mediatheq.core.model.MediaId
import io.github.kentprodan.mediatheq.core.model.ServerId
import io.github.kentprodan.mediatheq.core.network.MediatheqJson
import io.github.kentprodan.mediatheq.core.network.mediatheqOkHttpClient
import io.github.kentprodan.mediatheq.core.server.ServerConnection
import io.github.kentprodan.mediatheq.core.server.SignedInServer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import mockwebserver3.junit4.MockWebServerRule
import org.junit.Rule
import org.junit.Test
import java.util.concurrent.TimeUnit
import kotlin.time.Duration.Companion.milliseconds

/** Contract tests of favorites, ratings and lyrics (#253); fixtures hand-written in Navidrome 0.65.0's shape. */
class SubsonicUserDataTest {
    @get:Rule
    val serverRule = MockWebServerRule()
    private val mock get() = serverRule.server

    private val http = SubsonicHttp(mediatheqOkHttpClient(), MediatheqJson, Dispatchers.Unconfined)
    private val sink = SubsonicUserDataSink(http)
    private val lyrics = SubsonicLyricsSource(http)

    private val serverId = ServerId("sub-1")
    private val server get() = SignedInServer(ServerConnection(mock.url("/").toString(), "d", "pw"), serverId, "mq")

    private fun id(raw: String) = MediaId(serverId, raw)

    private fun MockWebServer.next() = takeRequest(5, TimeUnit.SECONDS)!!.url

    private fun enqueue(path: String) =
        mock.enqueue(MockResponse(code = 200, body = javaClass.getResource("/subsonic/$path")!!.readText()))

    @Test
    fun `favorites star and unstar by the id's kind`() =
        runTest {
            repeat(4) { enqueue("star/ok.json") }

            sink.setFavorite(server, id("s/t1"), true)
            sink.setFavorite(server, id("al/a1"), true)
            sink.setFavorite(server, id("ar/r1"), true)
            sink.setFavorite(server, id("s/t1"), false)

            listOf(
                "star" to ("id" to "t1"),
                "star" to ("albumId" to "a1"),
                "star" to ("artistId" to "r1"),
                "unstar" to ("id" to "t1"),
            ).forEach { (endpoint, param) ->
                val url = mock.next()
                assertThat(url.encodedPath).isEqualTo("/rest/$endpoint")
                assertThat(url.queryParameter(param.first)).isEqualTo(param.second)
            }
        }

    @Test
    fun `a favorite on something that cannot be starred is not found without asking`() =
        runTest {
            assertThat(sink.setFavorite(server, id("pl/p1"), true)).isEqualTo(MqResult.Failure(MqError.NotFound))
            assertThat(mock.requestCount).isEqualTo(0)
        }

    @Test
    fun `ratings go as 1 to 5 stars, a clear as 0`() =
        runTest {
            repeat(3) { enqueue("set_rating/ok.json") }

            sink.setRating(server, id("s/t1"), 8.0)
            sink.setRating(server, id("al/a1"), 7.0)
            sink.setRating(server, id("s/t1"), null)

            listOf(("t1" to "4"), ("a1" to "4"), ("t1" to "0")).forEach { (item, stars) ->
                val url = mock.next()
                assertThat(url.encodedPath).isEqualTo("/rest/setRating")
                assertThat(url.queryParameter("id")).isEqualTo(item)
                assertThat(url.queryParameter("rating")).isEqualTo(stars)
            }
        }

    @Test
    fun `a write is not tried again`() =
        runTest {
            mock.enqueue(MockResponse(code = 502))

            assertThat(sink.setFavorite(server, id("s/t1"), true)).isInstanceOf(MqResult.Failure::class.java)
            assertThat(mock.requestCount).isEqualTo(1)
        }

    @Test
    fun `synced lyrics are preferred, with the offset applied`() =
        runTest {
            enqueue("get_lyrics_by_song_id/synced.json")

            val result = lyrics.lyrics(server, id("s/t1"))

            val url = mock.next()
            assertThat(url.encodedPath).isEqualTo("/rest/getLyricsBySongId")
            assertThat(url.queryParameter("id")).isEqualTo("t1")
            assertThat(result)
                .isEqualTo(
                    MqResult.Success(
                        Lyrics(
                            listOf(
                                LyricLine("First line", 1100.milliseconds),
                                LyricLine("Second line", 5600.milliseconds),
                            ),
                        ),
                    ),
                )
        }

    @Test
    fun `plain lyrics have no times, none is null`() =
        runTest {
            enqueue("get_lyrics_by_song_id/unsynced.json")
            enqueue("get_lyrics_by_song_id/none.json")

            assertThat(lyrics.lyrics(server, id("s/t1")))
                .isEqualTo(MqResult.Success(Lyrics(listOf(LyricLine("Only words"), LyricLine("no times")))))
            assertThat(lyrics.lyrics(server, id("s/t2"))).isEqualTo(MqResult.Success(null))
        }

    @Test
    fun `a server error is not taken for no lyrics`() =
        runTest {
            mock.enqueue(
                MockResponse(
                    code = 200,
                    body =
                        """{"subsonic-response":{"status":"failed","version":"1.16.1",""" +
                            """"error":{"code":0,"message":"boom"}}}""",
                ),
            )

            assertThat(lyrics.lyrics(server, id("s/t1"))).isInstanceOf(MqResult.Failure::class.java)
        }
}
