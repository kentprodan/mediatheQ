package io.github.kentprodan.mediatheq.core.data.provider

import com.google.common.truth.Truth.assertThat
import io.github.kentprodan.mediatheq.core.common.MqError
import io.github.kentprodan.mediatheq.core.common.MqResult
import io.github.kentprodan.mediatheq.core.datastore.SavedAccount
import io.github.kentprodan.mediatheq.core.model.Artwork
import io.github.kentprodan.mediatheq.core.model.Chapter
import io.github.kentprodan.mediatheq.core.model.MediaId
import io.github.kentprodan.mediatheq.core.model.ProviderKind
import io.github.kentprodan.mediatheq.core.model.ServerId
import io.github.kentprodan.mediatheq.core.server.LibrarySource
import io.github.kentprodan.mediatheq.core.server.LiveEvents
import io.github.kentprodan.mediatheq.core.server.LyricsSource
import io.github.kentprodan.mediatheq.core.server.MediaServer
import io.github.kentprodan.mediatheq.core.server.PlaybackSource
import io.github.kentprodan.mediatheq.core.server.PlaylistEditor
import io.github.kentprodan.mediatheq.core.server.ServerCapabilities
import io.github.kentprodan.mediatheq.core.server.ServerConnection
import io.github.kentprodan.mediatheq.core.server.SignedInServer
import io.github.kentprodan.mediatheq.core.server.UserDataSink
import io.github.kentprodan.mediatheq.core.testing.FakeAuthSource
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.lang.reflect.Proxy
import kotlin.time.Duration

/** Each call reaches the provider of its own server (ADR 0043 amended). */
class RoutingSourcesTest {
    /** "<provider>.<method>" for every call a provider received. */
    private val calls = mutableListOf<String>()

    /** An implementation of [T] that records its calls under [tag] and answers a neutral value. */
    private inline fun <reified T> recorder(tag: String): T =
        Proxy.newProxyInstance(T::class.java.classLoader, arrayOf(T::class.java)) { _, method, _ ->
            calls += "$tag.${method.name}"
            when (method.returnType) {
                String::class.java -> ""
                Map::class.java -> emptyMap<String, String>()
                Flow::class.java -> emptyFlow<Nothing>()
                else -> MqResult.Failure(MqError.Client(0))
            }
        } as T

    private fun server(
        kind: ProviderKind,
        tag: String,
    ) = MediaServer(
        kind,
        ServerCapabilities(video = kind == ProviderKind.Jellyfin),
        FakeAuthSource(),
        recorder<LibrarySource>(tag),
        recorder<PlaybackSource>(tag),
        recorder<UserDataSink>(tag),
        recorder<PlaylistEditor>(tag),
        recorder<LyricsSource>(tag),
        recorder<LiveEvents>(tag),
    )

    private val jellyfinId = ServerId("0f1e2d3c4b5a69788796a5b4c3d2e1f0")
    private val subsonicId = ServerId("sub-1")
    private val saved =
        listOf(
            SavedAccount("a", "http://a:8096", jellyfinId, "J", "u", "U"),
            SavedAccount(
                "b",
                "http://b:4533",
                subsonicId,
                "N",
                "u",
                "U",
                alternateUrls = listOf("http://100.1.2.3:4533"),
            ),
        )
    private val registry =
        ProviderRegistry(
            mapOf(
                ProviderKind.Jellyfin to server(ProviderKind.Jellyfin, "j"),
                ProviderKind.Subsonic to server(ProviderKind.Subsonic, "s"),
            ),
        ) { saved }

    private val library = RoutingLibrarySource(registry)
    private val playback = RoutingPlaybackSource(registry)
    private val userData = RoutingUserDataSink(registry)
    private val playlists = RoutingPlaylistEditor(registry)
    private val lyrics = RoutingLyricsSource(registry)
    private val live = RoutingLiveEvents(registry)

    private fun signedIn(id: ServerId) = SignedInServer(ServerConnection("http://x", "d", "t"), id, "u")

    private suspend fun everyInterface(id: ServerId) {
        val server = signedIn(id)
        val item = MediaId(id, "i")
        library.albums(server, 0, 10)
        playback.streamHeaders(server)
        userData.setFavorite(server, item, true)
        playlists.create(server, "p")
        lyrics.lyrics(server, item)
        live.events(server)
    }

    @Test
    fun `a subsonic server's calls reach only the subsonic provider`() =
        runTest {
            everyInterface(subsonicId)

            assertThat(calls)
                .containsExactly("s.albums", "s.streamHeaders", "s.setFavorite", "s.create", "s.lyrics", "s.events")
                .inOrder()
        }

    @Test
    fun `a jellyfin server's calls reach only the jellyfin provider`() =
        runTest {
            everyInterface(jellyfinId)

            assertThat(calls)
                .containsExactly("j.albums", "j.streamHeaders", "j.setFavorite", "j.create", "j.lyrics", "j.events")
                .inOrder()
        }

    @Test
    fun `a call with only a base url and an item goes by the item's server`() {
        library.chapterImageUrl("http://b:4533", MediaId(subsonicId, "v"), Chapter(0, Duration.ZERO, null), 300)

        assertThat(calls).containsExactly("s.chapterImageUrl")
    }

    @Test
    fun `image urls follow the account of the base url`() =
        runTest {
            val art = Artwork("i", "t")
            library.imageUrl("http://b:4533", art, 300)
            library.imageUrl("http://100.1.2.3:4533/", art, 300)
            library.imageUrl("http://a:8096", art, 300)
            library.imageUrl("http://unknown", art, 300)
            library.image("http://b:4533", art, 300)

            assertThat(
                calls,
            ).containsExactly("s.imageUrl", "s.imageUrl", "j.imageUrl", "j.imageUrl", "s.image").inOrder()
        }

    @Test
    fun `capabilities are the provider's`() {
        assertThat(registry.capabilities(subsonicId).video).isFalse()
        assertThat(registry.capabilities(jellyfinId).video).isTrue()
    }
}
