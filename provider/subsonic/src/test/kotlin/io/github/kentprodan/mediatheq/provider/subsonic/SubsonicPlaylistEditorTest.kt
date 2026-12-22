package io.github.kentprodan.mediatheq.provider.subsonic

import com.google.common.truth.Truth.assertThat
import io.github.kentprodan.mediatheq.core.common.MqResult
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

/** Contract tests of playlist edits (#254); fixtures hand-written in Navidrome 0.65.0's shape. */
class SubsonicPlaylistEditorTest {
    @get:Rule
    val serverRule = MockWebServerRule()
    private val mock get() = serverRule.server

    private val editor =
        SubsonicPlaylistEditor(SubsonicHttp(mediatheqOkHttpClient(), MediatheqJson, Dispatchers.Unconfined), maxIds = 2)

    private val serverId = ServerId("sub-1")
    private val server get() = SignedInServer(ServerConnection(mock.url("/").toString(), "d", "pw"), serverId, "mq")
    private val playlist = MediaId(serverId, "pl/p1")

    private fun id(raw: String) = MediaId(serverId, raw)

    private fun MockWebServer.next() = takeRequest(5, TimeUnit.SECONDS)!!.url

    private fun enqueue(path: String) =
        mock.enqueue(MockResponse(code = 200, body = javaClass.getResource("/subsonic/$path")!!.readText()))

    @Test
    fun `create makes an empty playlist and returns its id`() =
        runTest {
            enqueue("create_playlist/created.json")

            val created = editor.create(server, "New Mix")

            val url = mock.next()
            assertThat(url.encodedPath).isEqualTo("/rest/createPlaylist")
            assertThat(url.queryParameter("name")).isEqualTo("New Mix")
            assertThat(url.queryParameter("songId")).isNull()
            assertThat(created).isEqualTo(MqResult.Success(id("pl/9a8b7c6d-5e4f-3a2b-1c0d-e9f8a7b6c5d4")))
        }

    @Test
    fun `rename and delete name the playlist`() =
        runTest {
            enqueue("update_playlist/ok.json")
            enqueue("update_playlist/ok.json")

            editor.rename(server, playlist, "Better")
            editor.deletePlaylist(server, playlist)

            val rename = mock.next()
            assertThat(rename.encodedPath).isEqualTo("/rest/updatePlaylist")
            assertThat(
                listOf("playlistId", "name").map(rename::queryParameter),
            ).containsExactly("p1", "Better").inOrder()
            val delete = mock.next()
            assertThat(delete.encodedPath).isEqualTo("/rest/deletePlaylist")
            assertThat(delete.queryParameter("id")).isEqualTo("p1")
        }

    @Test
    fun `tracks are added in order, a few ids per request`() =
        runTest {
            repeat(2) { enqueue("update_playlist/ok.json") }

            editor.add(server, playlist, listOf("t1", "t2", "t3").map { id("s/$it") })

            assertThat(mock.next().queryParameterValues("songIdToAdd")).containsExactly("t1", "t2").inOrder()
            assertThat(mock.next().queryParameterValues("songIdToAdd")).containsExactly("t3")
        }

    @Test
    fun `a removal drops every copy of the track as the server has it now, in one request`() =
        runTest {
            enqueue("get_playlist/entries.json")
            enqueue("update_playlist/ok.json")

            editor.remove(server, playlist, listOf("s/f0e1d2c3b4a5968778695a4b3c2d1e0f"))

            assertThat(mock.next().encodedPath).isEqualTo("/rest/getPlaylist")
            val url = mock.next()
            assertThat(url.queryParameter("playlistId")).isEqualTo("p1")
            assertThat(url.queryParameterValues("songIndexToRemove")).containsExactly("2", "0").inOrder()
        }

    @Test
    fun `a move takes the first copy of the track and rewrites the whole order`() =
        runTest {
            enqueue("get_playlist/entries.json")
            enqueue("update_playlist/ok.json")

            editor.move(server, playlist, entryId = "s/f0e1d2c3b4a5968778695a4b3c2d1e0f", newIndex = 2)

            assertThat(mock.next().encodedPath).isEqualTo("/rest/getPlaylist")
            val url = mock.next()
            assertThat(url.encodedPath).isEqualTo("/rest/createPlaylist")
            assertThat(url.queryParameter("playlistId")).isEqualTo("p1")
            assertThat(url.queryParameterValues("songId"))
                .containsExactly(
                    "a1b2c3d4e5f60718293a4b5c6d7e8f90",
                    "f0e1d2c3b4a5968778695a4b3c2d1e0f",
                    "f0e1d2c3b4a5968778695a4b3c2d1e0f",
                ).inOrder()
        }
}
