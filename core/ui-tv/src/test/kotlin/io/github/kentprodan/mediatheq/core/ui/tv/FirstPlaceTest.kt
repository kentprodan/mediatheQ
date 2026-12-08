package io.github.kentprodan.mediatheq.core.ui.tv

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class FirstPlaceTest {
    @Test
    fun `the focused card scrolls to the row's start margin, from either side`() {
        val spec = firstPlace(start = 48f)

        assertThat(spec.calculateScrollDistance(offset = 500f, size = 200f, containerSize = 1920f)).isEqualTo(452f)
        assertThat(spec.calculateScrollDistance(offset = -100f, size = 200f, containerSize = 1920f)).isEqualTo(-148f)
    }
}
