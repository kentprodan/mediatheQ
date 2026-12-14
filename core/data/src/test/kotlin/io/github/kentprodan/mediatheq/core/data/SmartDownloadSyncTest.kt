package io.github.kentprodan.mediatheq.core.data

import com.google.common.truth.Truth.assertThat
import io.github.kentprodan.mediatheq.core.model.MediaId
import io.github.kentprodan.mediatheq.core.model.ServerId
import io.github.kentprodan.mediatheq.core.model.Track
import io.github.kentprodan.mediatheq.core.testing.FakeDownloadRepository
import kotlinx.coroutines.test.runTest
import org.junit.Test
import kotlin.time.Duration

class SmartDownloadSyncTest {
    private val server = ServerId("s")
    private val downloads = FakeDownloadRepository()
    private val sync = SmartDownloadSync { downloads }

    private fun track(id: String) = Track(MediaId(server, id), id, emptyList(), Duration.ZERO)

    private fun downloaded() = downloads.downloads.value.map { it.track.id.itemId }

    @Test
    fun `new matches download, old ones go, a track a downloaded album shares stays`() =
        runTest {
            sync.keep(1, listOf(track("a"), track("b")))
            downloads.download(listOf(track("b")), DownloadOrigin.Album(MediaId(server, "album")))

            sync.keep(1, listOf(track("c")))

            assertThat(downloaded()).containsExactly("b", "c")
            assertThat(
                downloads.downloads.value
                    .first { it.track.id.itemId == "b" }
                    .origins,
            ).containsExactly(DownloadOrigin.Album(MediaId(server, "album")))

            sync.release(1)

            assertThat(downloaded()).containsExactly("b")
        }

    @Test
    fun `an unchanged list downloads and removes nothing more`() =
        runTest {
            sync.keep(1, listOf(track("a")))
            val before = downloads.downloads.value

            sync.keep(1, listOf(track("a")))

            assertThat(downloads.downloads.value).isEqualTo(before)
        }
}
