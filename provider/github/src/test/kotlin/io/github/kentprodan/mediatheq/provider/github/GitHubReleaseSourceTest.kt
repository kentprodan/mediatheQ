package io.github.kentprodan.mediatheq.provider.github

import com.google.common.truth.Truth.assertThat
import io.github.kentprodan.mediatheq.core.common.MqError
import io.github.kentprodan.mediatheq.core.common.MqResult
import io.github.kentprodan.mediatheq.core.model.AppRelease
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.junit4.MockWebServerRule
import okhttp3.OkHttpClient
import org.junit.Rule
import org.junit.Test

class GitHubReleaseSourceTest {
    @get:Rule
    val serverRule = MockWebServerRule()
    private val server get() = serverRule.server
    private val source by lazy { GitHubReleaseSource(OkHttpClient(), server.url("/")) }

    @Test
    fun `the latest release's tag without the v and its page`() =
        runTest {
            server.enqueue(
                MockResponse(
                    code = 200,
                    body = """{"tag_name":"v0.2.0","html_url":"https://github.com/r/releases/tag/v0.2.0","x":1}""",
                ),
            )

            val release = source.latest()

            assertThat(server.takeRequest().url.encodedPath).isEqualTo("/repos/kentprodan/mediatheQ/releases/latest")
            assertThat(release)
                .isEqualTo(MqResult.Success(AppRelease("0.2.0", "https://github.com/r/releases/tag/v0.2.0")))
        }

    @Test
    fun `no release yet is none, a server error a failure`() =
        runTest {
            server.enqueue(MockResponse(code = 404))
            server.enqueue(MockResponse(code = 503))

            assertThat(source.latest()).isEqualTo(MqResult.Success(null))
            assertThat(source.latest()).isEqualTo(MqResult.Failure(MqError.Server(503)))
        }
}
