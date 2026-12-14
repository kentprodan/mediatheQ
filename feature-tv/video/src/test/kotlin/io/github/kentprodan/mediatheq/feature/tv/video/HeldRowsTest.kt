package io.github.kentprodan.mediatheq.feature.tv.video

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class HeldRowsTest {
    @Test
    fun `a hold moves one row at a time first, then two, then four`() {
        assertThat((0..3).map(::heldRows)).containsExactly(0, 0, 0, 0)
        assertThat(heldRows(4)).isEqualTo(2)
        assertThat(heldRows(11)).isEqualTo(2)
        assertThat(heldRows(12)).isEqualTo(4)
    }
}
