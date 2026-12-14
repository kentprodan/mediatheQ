package io.github.kentprodan.mediatheq.core.playback

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class NowPlayingWidgetStateTest {
    @Test
    fun `the widget is told once per change, not for the same item again`() {
        var told = 0
        val state = NowPlayingWidgetState(setOf(NowPlayingWatcher { told++ }))
        val song = WidgetNowPlaying("Strobe", "deadmau5", null, isPlaying = true)

        state.set(song)
        state.set(song)
        state.set(song.copy(isPlaying = false))
        state.set(null)

        assertThat(told).isEqualTo(3)
        assertThat(state.current.value).isNull()
    }
}
