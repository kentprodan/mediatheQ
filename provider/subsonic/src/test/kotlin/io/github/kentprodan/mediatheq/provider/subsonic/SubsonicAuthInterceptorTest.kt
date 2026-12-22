package io.github.kentprodan.mediatheq.provider.subsonic

import com.google.common.truth.Truth.assertThat
import io.github.kentprodan.mediatheq.core.network.mediatheqOkHttpClient
import io.github.kentprodan.mediatheq.core.server.ServerConnection
import mockwebserver3.MockResponse
import mockwebserver3.RecordedRequest
import mockwebserver3.junit4.MockWebServerRule
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Request
import org.junit.Rule
import org.junit.Test

class SubsonicAuthInterceptorTest {
    @get:Rule
    val serverRule = MockWebServerRule()
    private val server get() = serverRule.server

    private var credentials: SubsonicCredentials? = null

    private val client =
        mediatheqOkHttpClient().newBuilder().addInterceptor(SubsonicAuthInterceptor { credentials }).build()

    private fun account(
        basePath: String = "/",
        apiKey: Boolean = false,
        formPost: Boolean = false,
    ) = SubsonicCredentials(server.url(basePath), "mq", "pw", apiKey, formPost)

    private fun send(
        url: HttpUrl,
        tag: Any? = null,
    ): RecordedRequest {
        server.enqueue(MockResponse(body = "{}"))
        val request =
            Request
                .Builder()
                .url(url)
                .apply {
                    if (tag != null) tag(tag.javaClass, tag)
                    tag(ServerConnection::class, ServerConnection(url.toString(), "d"))
                }.build()
        client.newCall(request).execute().close()
        return server.takeRequest()
    }

    private fun sendUntagged(url: HttpUrl): RecordedRequest {
        server.enqueue(MockResponse(body = "{}"))
        client.newCall(Request.Builder().url(url).build()).execute().close()
        return server.takeRequest()
    }

    private fun assertToken(
        u: String?,
        t: String?,
        s: String?,
    ) {
        assertThat(u).isEqualTo("mq")
        assertThat(s).matches("[0-9a-f]{16}")
        assertThat(t).isEqualTo(subsonicToken("pw", s!!))
    }

    @Test
    fun `tagged login adds query credentials`() {
        val request = send(server.url("/rest/ping?v=1.16.1"), SubsonicLogin("mq", "pw", apiKey = false))
        assertThat(request.method).isEqualTo("GET")
        assertToken(request.url.queryParameter("u"), request.url.queryParameter("t"), request.url.queryParameter("s"))
        assertThat(request.url.queryParameter("p")).isNull()
        assertThat(request.url.queryParameter("v")).isEqualTo("1.16.1")
    }

    @Test
    fun `formPost sends credentials in a form body`() {
        credentials = account(formPost = true)
        val request = send(server.url("/rest/getAlbum?id=al-1&f=json"))
        assertThat(request.method).isEqualTo("POST")
        assertThat(request.headers["Content-Type"]).startsWith("application/x-www-form-urlencoded")
        assertThat(request.url.query).isNull()
        val form =
            request.body!!
                .utf8()
                .split("&")
                .associate { it.substringBefore("=") to it.substringAfter("=") }
        assertThat(form["id"]).isEqualTo("al-1")
        assertThat(form["f"]).isEqualTo("json")
        assertToken(form["u"], form["t"], form["s"])
    }

    @Test
    fun `untagged request to the account host gets query credentials`() {
        credentials = account(formPost = true)
        val request = sendUntagged(server.url("/rest/getCoverArt?id=al-1&size=300"))
        assertThat(request.method).isEqualTo("GET")
        assertThat(request.url.queryParameter("id")).isEqualTo("al-1")
        assertToken(request.url.queryParameter("u"), request.url.queryParameter("t"), request.url.queryParameter("s"))
    }

    @Test
    fun `api key replaces user and token`() {
        credentials = account(apiKey = true)
        val url = sendUntagged(server.url("/rest/stream?id=s-1")).url
        assertThat(url.queryParameter("apiKey")).isEqualTo("pw")
        assertThat(listOf("u", "t", "s", "p").map(url::queryParameter)).containsExactly(null, null, null, null)
    }

    @Test
    fun `other host untouched`() {
        credentials = SubsonicCredentials("http://elsewhere:4533/".toHttpUrl(), "mq", "pw", false, false)
        assertThat(sendUntagged(server.url("/rest/ping")).url.query).isNull()
    }

    @Test
    fun `non rest path untouched`() {
        credentials = account()
        assertThat(sendUntagged(server.url("/auth/login")).url.query).isNull()
    }

    @Test
    fun `base path is respected`() {
        credentials = account(basePath = "/navidrome/")
        assertThat(sendUntagged(server.url("/rest/ping")).url.query).isNull()
        assertThat(sendUntagged(server.url("/navidrome/rest/ping")).url.queryParameter("u")).isEqualTo("mq")
    }

    @Test
    fun `credentials hide the secret`() {
        assertThat(account().toString()).doesNotContain("pw")
        assertThat(SubsonicLogin("mq", "pw", false).toString()).doesNotContain("pw")
    }
}
