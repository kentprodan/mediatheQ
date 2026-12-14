package io.github.kentprodan.mediatheq.feature.tv.nowplaying

import com.google.common.truth.Truth.assertThat
import io.github.kentprodan.mediatheq.core.model.Album
import io.github.kentprodan.mediatheq.core.model.Artwork
import io.github.kentprodan.mediatheq.core.model.LyricLine
import io.github.kentprodan.mediatheq.core.model.Lyrics
import io.github.kentprodan.mediatheq.core.model.MediaId
import io.github.kentprodan.mediatheq.core.model.ServerId
import io.github.kentprodan.mediatheq.core.playback.NowPlayingItem
import io.github.kentprodan.mediatheq.core.playback.PlayerUiModel
import io.github.kentprodan.mediatheq.core.testing.FakeLibraryRepository
import io.github.kentprodan.mediatheq.core.testing.FakeLyricsRepository
import io.github.kentprodan.mediatheq.core.testing.FakePlaybackConnection
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test
import kotlin.time.Duration.Companion.seconds

class TvDreamModelTest {
    private val server = ServerId("s")
    private val playback = FakePlaybackConnection()
    private val library = FakeLibraryRepository()
    private val lyrics = FakeLyricsRepository()
    private val model = TvDreamModel(playback, library, lyrics)

    @Test
    fun `nothing playing shows the covers, music playing shows it with the line sung now`() =
        runTest {
            val cover = Artwork("a1", "t")
            library.albums.value =
                listOf(
                    Album(MediaId(server, "a1"), "Album", emptyList(), artwork = cover),
                    Album(MediaId(server, "a2"), "Bare", emptyList()),
                )
            val track = MediaId(server, "t1")
            lyrics.lyrics[track] = Lyrics(listOf(LyricLine("first", 0.seconds), LyricLine("second", 10.seconds)))
            val states = mutableListOf<TvDreamUiState>()
            backgroundScope.launch { model.state.toList(states) }
            runCurrent()
            assertThat(states.last()).isEqualTo(TvDreamUiState.Showcase(listOf(cover)))

            playback.state.value = PlayerUiModel(NowPlayingItem(track, "Song", "Artist", cover), isPlaying = true)
            runCurrent()
            assertThat(states.last()).isEqualTo(TvDreamUiState.NowPlaying("Song", "Artist", cover, "first"))

            playback.position.value = 12.seconds
            runCurrent()
            assertThat((states.last() as TvDreamUiState.NowPlaying).line).isEqualTo("second")

            playback.state.value = playback.state.value.copy(isPlaying = false)
            runCurrent()
            assertThat(states.last()).isInstanceOf(TvDreamUiState.Showcase::class.java)
        }
}
