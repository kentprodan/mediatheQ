package io.github.kentprodan.mediatheq.core.data

import com.google.common.truth.Truth.assertThat
import io.github.kentprodan.mediatheq.core.model.MediaId
import io.github.kentprodan.mediatheq.core.model.ServerId
import io.github.kentprodan.mediatheq.core.model.Track
import io.github.kentprodan.mediatheq.core.testing.FakePlaylistRepository
import kotlinx.coroutines.test.runTest
import org.junit.Test
import kotlin.time.Duration

class SmartServerCopyTest {
    private val server = ServerId("s")
    private val copy = MediaId(server, "p")
    private val playlists = FakePlaylistRepository().apply { addAppends = true }

    private fun id(track: String) = MediaId(server, track)

    private fun entries(vararg tracks: String) =
        tracks.mapIndexed { i, t -> PlaylistItem("e$i", i, Track(id(t), t, emptyList(), Duration.ZERO)) }

    private fun onServer() =
        playlists.items.value[copy]
            .orEmpty()
            .map { it.track.id.itemId }

    @Test
    fun `removes what no longer matches, adds the new tracks, then moves them into order`() =
        runTest {
            playlists.items.value = mapOf(copy to entries("a", "b", "c"))

            assertThat(mirror(playlists, copy, listOf("d", "c", "a").map(::id))).isTrue()

            assertThat(onServer()).containsExactly("d", "c", "a").inOrder()
            assertThat(playlists.calls.first()).isEqualTo("remove:p:e1")
            assertThat(playlists.calls[1]).isEqualTo("add:p:d")
        }

    @Test
    fun `several moves each start from where the last one left the playlist`() =
        runTest {
            playlists.items.value = mapOf(copy to entries("a", "b", "c"))

            mirror(playlists, copy, listOf("c", "b", "a").map(::id))

            assertThat(onServer()).containsExactly("c", "b", "a").inOrder()
        }

    @Test
    fun `a refresh with no changes sends nothing`() =
        runTest {
            playlists.items.value = mapOf(copy to entries("a", "b"))

            mirror(playlists, copy, listOf("a", "b").map(::id))
            mirror(playlists, copy, listOf("a", "b").map(::id))

            assertThat(playlists.calls).isEmpty()
        }

    @Test
    fun `a track there twice is removed and added back once`() {
        val (drop, add) = serverCopyDiff(entries("a", "b", "a"), listOf("a", "b").map(::id))

        assertThat(drop).containsExactly("e0", "e2")
        assertThat(add).containsExactly(id("a"))
    }

    @Test
    fun `a server copy deleted on the server reports it and sends nothing`() =
        runTest {
            playlists.gone += copy

            assertThat(mirror(playlists, copy, listOf(id("a")))).isFalse()
            assertThat(playlists.calls).isEmpty()
        }
}
