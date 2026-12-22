package io.github.kentprodan.mediatheq.provider.subsonic

import com.google.common.truth.Truth.assertThat
import io.github.kentprodan.mediatheq.core.common.MqError
import io.github.kentprodan.mediatheq.core.common.MqResult
import io.github.kentprodan.mediatheq.core.model.QuickConnectCode
import io.github.kentprodan.mediatheq.core.model.ServerId
import io.github.kentprodan.mediatheq.core.model.ServerInfo
import io.github.kentprodan.mediatheq.core.network.MediatheqJson
import io.github.kentprodan.mediatheq.core.network.mediatheqOkHttpClient
import io.github.kentprodan.mediatheq.core.server.AuthSession
import io.github.kentprodan.mediatheq.core.server.ServerConnection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.junit4.MockWebServerRule
import okhttp3.Interceptor
import org.junit.Rule
import org.junit.Test

/** Contract tests against responses recorded from the local Navidrome 0.65.0 (docs/dev/navidrome-test-server.md). */
class SubsonicAuthSourceTest {
    @get:Rule
    val serverRule = MockWebServerRule()
    private val server get() = serverRule.server

    /** URLs as the provider built them, before the credentials interceptor ran. */
    private val builtUrls = mutableListOf<String>()

    private val client =
        mediatheqOkHttpClient()
            .newBuilder()
            .addInterceptor(
                Interceptor { chain ->
                    builtUrls += chain.request().url.toString()
                    chain.proceed(chain.request())
                },
            ).addInterceptor(SubsonicAuthInterceptor { null })
            .build()

    private val source = SubsonicAuthSource(SubsonicHttp(client, MediatheqJson, Dispatchers.Unconfined))

    private val connection get() = ServerConnection(server.url("/").toString(), deviceId = "d")

    private fun enqueue(
        path: String,
        code: Int = 200,
    ) = server.enqueue(MockResponse(code = code, body = javaClass.getResource("/subsonic/$path")!!.readText()))

    @Test
    fun `server info from navidrome 0_65_0`() =
        runTest {
            enqueue("get_open_subsonic_extensions/navidrome_0_65_0.json")

            assertThat(source.serverInfo(connection))
                .isEqualTo(
                    MqResult.Success(ServerInfo(SUBSONIC_SERVER_INFO_ID, "Navidrome", "0.65.0", isSupported = true)),
                )
            val url = server.takeRequest().url
            assertThat(url.encodedPath).isEqualTo("/rest/getOpenSubsonicExtensions")
            assertThat(listOf("u", "t", "s").map(url::queryParameter)).containsExactly(null, null, null)
        }

    @Test
    fun `plain subsonic is unsupported`() =
        runTest {
            enqueue("ping/plain_subsonic.json")

            assertThat((source.serverInfo(connection) as MqResult.Success<ServerInfo>).value.isSupported).isFalse()
        }

    @Test
    fun `a server without the extensions endpoint falls back to ping and is unsupported`() =
        runTest {
            server.enqueue(MockResponse(code = 404))
            enqueue("ping/plain_subsonic.json")

            assertThat((source.serverInfo(connection) as MqResult.Success<ServerInfo>).value.isSupported).isFalse()
            assertThat(server.takeRequest().url.encodedPath).isEqualTo("/rest/getOpenSubsonicExtensions")
            assertThat(server.takeRequest().url.encodedPath).isEqualTo("/rest/ping")
        }

    @Test
    fun `login succeeds`() =
        runTest {
            enqueue("ping/open_subsonic.json")

            val session = (source.login(connection, "mq", "pw") as MqResult.Success<AuthSession>).value

            assertThat(session.serverId.value).startsWith("sub-")
            assertThat(session.userId).isEqualTo("mq")
            assertThat(session.userName).isEqualTo("mq")
            assertThat(session.accessToken).isEqualTo("pw")
            val url = server.takeRequest().url
            assertThat(url.queryParameter("u")).isEqualTo("mq")
            assertThat(url.queryParameter("t")).isEqualTo(subsonicToken("pw", url.queryParameter("s")!!))
        }

    @Test
    fun `wrong password is Unauthorized`() =
        runTest {
            enqueue("ping/wrong_password.json")

            assertThat(source.login(connection, "mq", "nope")).isEqualTo(MqResult.Failure(MqError.Unauthorized))
        }

    @Test
    fun `quick connect is unsupported`() =
        runTest {
            val unsupported = MqResult.Failure(MqError.Client(0, "unsupported"))
            val code = QuickConnectCode("123456", "secret")
            assertThat(source.isQuickConnectEnabled(connection)).isEqualTo(unsupported)
            assertThat(source.startQuickConnect(connection)).isEqualTo(unsupported)
            assertThat(source.isQuickConnectApproved(connection, code)).isEqualTo(unsupported)
            assertThat(source.loginWithQuickConnect(connection, code)).isEqualTo(unsupported)
        }

    @Test
    fun `logout sends nothing`() =
        runTest {
            assertThat(source.logout(connection)).isEqualTo(MqResult.Success(Unit))
            assertThat(server.requestCount).isEqualTo(0)
        }

    @Test
    fun `extensions of navidrome 0_65_0`() =
        runTest {
            enqueue("get_open_subsonic_extensions/navidrome_0_65_0.json")

            assertThat(source.extensions(connection)).isEqualTo(
                MqResult.Success(
                    SubsonicExtensions(
                        songLyrics = true,
                        formPost = true,
                        transcodeOffset = true,
                        transcoding = true,
                        playbackReport = true,
                        apiKeyAuthentication = true,
                        topSongsByArtistId = true,
                        sonicSimilarity = false,
                    ),
                ),
            )
        }

    @Test
    fun `no url leaves the module with credentials`() =
        runTest {
            enqueue("get_open_subsonic_extensions/navidrome_0_65_0.json")
            enqueue("ping/open_subsonic.json")
            enqueue("get_open_subsonic_extensions/navidrome_0_65_0.json")
            source.serverInfo(connection)
            source.login(connection, "mq", "pw")
            source.extensions(connection)

            assertThat(builtUrls).hasSize(3)
            builtUrls.forEach { assertThat(it).doesNotContainMatch("[?&](u|t|s|p|apiKey)=") }
        }

    @Test
    fun `a server error on discovery is that error, not unsupported`() =
        runTest {
            repeat(3) { server.enqueue(MockResponse(code = 502)) }

            assertThat(source.serverInfo(connection)).isEqualTo(MqResult.Failure(MqError.Server(502)))
            assertThat(server.requestCount).isEqualTo(3)
        }

    @Test
    fun `an OpenSubsonic server without the extensions endpoint is supported by its anonymous ping`() =
        runTest {
            server.enqueue(MockResponse(code = 404))
            enqueue("ping/no_credentials.json")

            assertThat(source.serverInfo(connection))
                .isEqualTo(
                    MqResult.Success(ServerInfo(SUBSONIC_SERVER_INFO_ID, "Navidrome", "0.65.0", isSupported = true)),
                )
        }

    @Test
    fun `login keeps the saved server id`() =
        runTest {
            enqueue("ping/open_subsonic.json")

            val session =
                (
                    source.login(
                        connection,
                        "mq",
                        "pw",
                        existingServerId = ServerId("sub-saved"),
                    ) as MqResult.Success<AuthSession>
                ).value

            assertThat(session.serverId).isEqualTo(ServerId("sub-saved"))
        }
}
