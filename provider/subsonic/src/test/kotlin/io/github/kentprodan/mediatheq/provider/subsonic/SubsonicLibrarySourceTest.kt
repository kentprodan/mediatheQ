package io.github.kentprodan.mediatheq.provider.subsonic

import com.google.common.truth.Truth.assertThat
import io.github.kentprodan.mediatheq.core.common.MqError
import io.github.kentprodan.mediatheq.core.common.MqResult
import io.github.kentprodan.mediatheq.core.model.Artwork
import io.github.kentprodan.mediatheq.core.model.AudioFormat
import io.github.kentprodan.mediatheq.core.model.MediaId
import io.github.kentprodan.mediatheq.core.model.PlaylistEntry
import io.github.kentprodan.mediatheq.core.model.ServerId
import io.github.kentprodan.mediatheq.core.network.MediatheqJson
import io.github.kentprodan.mediatheq.core.network.mediatheqOkHttpClient
import io.github.kentprodan.mediatheq.core.server.LibraryPage
import io.github.kentprodan.mediatheq.core.server.ServerConnection
import io.github.kentprodan.mediatheq.core.server.SignedInServer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.junit4.MockWebServerRule
import okhttp3.Headers.Companion.headersOf
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.Interceptor
import org.junit.Rule
import org.junit.Test

/**
 * Contract tests of the library calls (#251). Fixtures are hand-written in the shape of Navidrome 0.65.0's answers
 * over the generated test audio (docs/dev/navidrome-test-server.md); never from a real library.
 */
class SubsonicLibrarySourceTest {
    @get:Rule
    val serverRule = MockWebServerRule()
    private val mock get() = serverRule.server

    /** URLs as the provider built them, before the credentials interceptor ran (R1). */
    private val builtUrls = mutableListOf<String>()

    private val client =
        mediatheqOkHttpClient()
            .newBuilder()
            .addInterceptor(
                Interceptor { chain ->
                    builtUrls += chain.request().url.toString()
                    chain.proceed(chain.request())
                },
            ).addInterceptor(
                SubsonicAuthInterceptor { url ->
                    SubsonicCredentials(mock.url("/"), "mq", "pw", apiKey = false, formPost = false)
                        .takeIf { url.host == mock.hostName }
                },
            ).build()

    private val source = SubsonicLibrarySource(SubsonicHttp(client, MediatheqJson, Dispatchers.Unconfined))

    private val serverId = ServerId("sub-1")
    private val server get() = SignedInServer(ServerConnection(mock.url("/").toString(), "d", "pw"), serverId, "mq")

    private fun id(raw: String) = MediaId(serverId, raw)

    private fun enqueue(path: String) =
        mock.enqueue(MockResponse(code = 200, body = javaClass.getResource("/subsonic/$path")!!.readText()))

    private fun query() = mock.takeRequest().url

    @Test
    fun `album artists come from getArtists by role, sliced in memory`() =
        runTest {
            enqueue("get_artists/page.json")

            val page = (source.albumArtists(server, 1, 500) as MqResult.Success).value

            val url = query()
            assertThat(url.encodedPath).isEqualTo("/rest/getArtists")
            assertThat(page.totalCount).isEqualTo(2)
            assertThat(page.items.map { it.name }).containsExactly("Test Artist")
            assertThat(
                page.items
                    .single()
                    .userData.rating,
            ).isEqualTo(8.0)
        }

    @Test
    fun `albums page through getAlbumList2 by name and ask again after a full page`() =
        runTest {
            enqueue("get_album_list2/page.json")

            val page = (source.albums(server, 4, 2) as MqResult.Success).value

            val url = query()
            assertThat(url.encodedPath).isEqualTo("/rest/getAlbumList2")
            assertThat(listOf("type", "size", "offset").map(url::queryParameter))
                .containsExactly("alphabeticalByName", "2", "4")
                .inOrder()
            assertThat(page.totalCount).isEqualTo(7)
            // A full page does not know the end: the screens show the count without a total (R8).
            assertThat(page.totalKnown).isFalse()
            val first = page.items.first()
            assertThat(first.id).isEqualTo(id("al/5d3c1a2b4e6f7a8b9c0d1e2f3a4b5c6d"))
            assertThat(first.labels.map { it.name }).containsExactly("Test Label")
            assertThat(first.genres.map { it.name }).containsExactly("Ambient")
        }

    @Test
    fun `a short page of albums is the last`() =
        runTest {
            enqueue("get_album_list2/page.json")

            assertThat((source.albums(server, 0, 500) as MqResult.Success).value.totalCount).isEqualTo(2)
        }

    @Test
    fun `tracks page through search3 with an empty query, songs only`() =
        runTest {
            enqueue("search3/songs_page.json")

            val page = (source.tracks(server, 500, 500) as MqResult.Success).value

            val url = query()
            assertThat(url.encodedPath).isEqualTo("/rest/search3")
            assertThat(listOf("query", "artistCount", "albumCount", "songCount", "songOffset").map(url::queryParameter))
                .containsExactly("", "0", "0", "500", "500")
                .inOrder()
            assertThat(page.totalCount).isEqualTo(502)
            val (hiRes, surround) = page.items
            assertThat(hiRes.audioFormat).isEqualTo(AudioFormat("flac", 96000, 24, 2, 768))
            assertThat(hiRes.artists.map { it.name }).containsExactly("Test Artist", "Guest Singer").inOrder()
            assertThat(surround.audioFormat?.channels).isEqualTo(6)
        }

    @Test
    fun `playlists come from getPlaylists, entries from getPlaylist with their tracks as ids`() =
        runTest {
            enqueue("get_playlists/page.json")
            enqueue("get_playlist/entries.json")

            val playlists = (source.playlists(server, 0, 500) as MqResult.Success).value
            val playlistId = playlists.items.single().id
            val entries = source.playlistEntries(server, playlistId, 0, 500)

            assertThat(query().encodedPath).isEqualTo("/rest/getPlaylists")
            val url = query()
            assertThat(url.encodedPath).isEqualTo("/rest/getPlaylist")
            assertThat(url.queryParameter("id")).isEqualTo("0f1e2d3c-4b5a-6978-8796-a5b4c3d2e1f0")
            assertThat(entries)
                .isEqualTo(
                    MqResult.Success(
                        LibraryPage(
                            listOf(
                                PlaylistEntry(
                                    "s/f0e1d2c3b4a5968778695a4b3c2d1e0f",
                                    id("s/f0e1d2c3b4a5968778695a4b3c2d1e0f"),
                                ),
                                PlaylistEntry(
                                    "s/a1b2c3d4e5f60718293a4b5c6d7e8f90",
                                    id("s/a1b2c3d4e5f60718293a4b5c6d7e8f90"),
                                ),
                                PlaylistEntry(
                                    "s/f0e1d2c3b4a5968778695a4b3c2d1e0f",
                                    id("s/f0e1d2c3b4a5968778695a4b3c2d1e0f"),
                                ),
                            ),
                            3,
                        ),
                    ),
                )
        }

    @Test
    fun `an id of another kind is not found without asking`() =
        runTest {
            assertThat(source.playlist(server, id("al/x"))).isEqualTo(MqResult.Failure(MqError.NotFound))
            assertThat(mock.requestCount).isEqualTo(0)
        }

    @Test
    fun `cover urls carry the id and a rounded size, never credentials`() {
        val url = source.imageUrl("http://nas:4533/", Artwork("al-1_0", ""), 333).toHttpUrl()

        assertThat(url.encodedPath).isEqualTo("/rest/getCoverArt")
        assertThat(url.queryParameter("id")).isEqualTo("al-1_0")
        assertThat(url.queryParameter("size")).isEqualTo("400")
        assertThat(
            listOf("u", "t", "s", "p", "apiKey").map(url::queryParameter),
        ).containsExactly(null, null, null, null, null)
    }

    @Test
    fun `a cover is fetched with the interceptor's credentials, and an error body is not an image`() =
        runTest {
            mock.enqueue(MockResponse(200, headersOf("Content-Type", "image/jpeg"), "jpeg"))
            mock.enqueue(
                MockResponse(
                    200,
                    headersOf("Content-Type", "text/xml"),
                    javaClass.getResource("/subsonic/get_cover_art/missing.xml")!!.readText(),
                ),
            )

            assertThat((source.image(server.connection.baseUrl, Artwork("al-1_0", ""), 300) as MqResult.Success).value)
                .isEqualTo("jpeg".toByteArray())
            assertThat(source.image(server.connection.baseUrl, Artwork("none", ""), 300))
                .isEqualTo(MqResult.Failure(MqError.NotFound))

            val sent = query()
            assertThat(sent.queryParameter("u")).isEqualTo("mq")
            assertThat(sent.queryParameter("t")).isNotNull()
            assertThat(builtUrls.none { "t=" in it || "u=" in it }).isTrue()
        }

    @Test
    fun `no url the library calls build carries credentials`() =
        runTest {
            enqueue("get_artists/page.json")
            enqueue("get_album_list2/page.json")
            enqueue("search3/songs_page.json")

            source.albumArtists(server, 0, 500)
            source.albums(server, 0, 500)
            source.tracks(server, 0, 500)

            assertThat(builtUrls).hasSize(3)
            builtUrls.forEach { built ->
                assertThat(
                    listOf("u", "t", "s", "p").map(built.toHttpUrl()::queryParameter),
                ).containsExactly(null, null, null, null)
            }
        }
}
