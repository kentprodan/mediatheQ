package io.github.kentprodan.mediatheq.provider.subsonic

import com.google.common.truth.Truth.assertThat
import io.github.kentprodan.mediatheq.core.common.MqError
import io.github.kentprodan.mediatheq.core.common.MqResult
import io.github.kentprodan.mediatheq.core.network.MediatheqJson
import io.github.kentprodan.mediatheq.core.network.mediatheqOkHttpClient
import io.github.kentprodan.mediatheq.core.server.ServerConnection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.Serializable
import mockwebserver3.MockResponse
import mockwebserver3.junit4.MockWebServerRule
import org.junit.Rule
import org.junit.Test

class SubsonicHttpTest {
    @get:Rule
    val serverRule = MockWebServerRule()
    private val server get() = serverRule.server

    private val http = SubsonicHttp(mediatheqOkHttpClient(), MediatheqJson, Dispatchers.Unconfined)

    @Serializable
    private data class Envelope(
        val status: String,
        val version: String,
    )

    private fun connection(path: String = "/") = ServerConnection(server.url(path).toString(), deviceId = "d")

    private suspend fun ping(path: String = "/") = http.get(connection(path), "ping", Envelope.serializer()) { it }

    private fun ok() =
        server.enqueue(MockResponse(body = """{"subsonic-response":{"status":"ok","version":"1.16.1"}}"""))

    @Test
    fun `get builds rest path with standard params`() =
        runTest {
            ok()
            assertThat(ping()).isEqualTo(MqResult.Success(Envelope("ok", "1.16.1")))
            val url = server.takeRequest().url
            assertThat(url.encodedPath).isEqualTo("/rest/ping")
            assertThat(url.queryParameter("v")).isEqualTo("1.16.1")
            assertThat(url.queryParameter("c")).isEqualTo("mediatheQ")
            assertThat(url.queryParameter("f")).isEqualTo("json")
        }

    @Test
    fun `keeps the base path`() =
        runTest {
            ok()
            ping("/navidrome/")
            assertThat(server.takeRequest().url.encodedPath).isEqualTo("/navidrome/rest/ping")
        }

    @Test
    fun `failed envelope on HTTP 200 maps the code`() =
        runTest {
            server.enqueue(
                MockResponse(
                    body =
                        """{"subsonic-response":{"status":"failed","version":"1.16.1",""" +
                            """"error":{"code":40,"message":"Wrong username or password"}}}""",
                ),
            )
            assertThat(ping()).isEqualTo(MqResult.Failure(MqError.Unauthorized))
        }

    @Test
    fun `http 503 is retried then Server`() =
        runTest {
            repeat(3) { server.enqueue(MockResponse(code = 503)) }
            assertThat(ping()).isEqualTo(MqResult.Failure(MqError.Server(503)))
            assertThat(server.requestCount).isEqualTo(3)
        }

    @Test
    fun `malformed json is Unknown`() =
        runTest {
            server.enqueue(MockResponse(body = "{not json"))
            assertThat((ping() as MqResult.Failure).error).isInstanceOf(MqError.Unknown::class.java)
        }

    @Test
    fun `a redirect is not followed, so credentials never go to another host`() =
        runTest {
            val other = mockwebserver3.MockWebServer().apply { start() }
            server.enqueue(
                MockResponse(
                    code = 307,
                    headers = okhttp3.Headers.headersOf("Location", other.url("/rest/ping").toString()),
                ),
            )

            assertThat(ping()).isEqualTo(MqResult.Failure(MqError.Client(307)))
            assertThat(other.requestCount).isEqualTo(0)
            other.close()
        }
}
