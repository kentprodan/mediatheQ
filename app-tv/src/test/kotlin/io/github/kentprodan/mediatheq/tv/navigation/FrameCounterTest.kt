package io.github.kentprodan.mediatheq.tv.navigation

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class FrameCounterTest {
    @Test
    fun `a second of frames is reported once, frames over one refresh count as slow`() {
        val reports = mutableListOf<Pair<Int, Int>>()
        val counter = FrameCounter { frames, slow -> reports += frames to slow }
        val frame = 16_666_667L
        // 60 frames at 60 Hz, two of them taking two refreshes.
        repeat(60) { i -> counter.frame(if (i % 30 == 0) 2 * frame else frame / 2, 60f, i * frame) }
        assertThat(reports).isEmpty()

        counter.frame(frame / 2, 60f, 60 * frame)

        assertThat(reports).containsExactly(61 to 2)
    }
}
