package io.github.kentprodan.mediatheq.feature.widget

import android.view.KeyEvent
import com.google.common.truth.Truth.assertThat
import io.github.kentprodan.mediatheq.core.playback.WidgetNowPlaying
import org.junit.Test

class PlayPauseKeyTest {
    @Test
    fun `pause while playing, play when paused or nothing is loaded`() {
        val song = WidgetNowPlaying("Strobe", "deadmau5", null, isPlaying = true)

        assertThat(playPauseKey(song)).isEqualTo(KeyEvent.KEYCODE_MEDIA_PAUSE)
        assertThat(playPauseKey(song.copy(isPlaying = false))).isEqualTo(KeyEvent.KEYCODE_MEDIA_PLAY)
        assertThat(playPauseKey(null)).isEqualTo(KeyEvent.KEYCODE_MEDIA_PLAY)
    }
}
