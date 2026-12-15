package io.github.kentprodan.mediatheq.provider.subsonic

import com.google.common.truth.Truth.assertThat
import io.github.kentprodan.mediatheq.provider.subsonic.dto.ExtensionDto
import org.junit.Test

class SubsonicExtensionsTest {
    @Test
    fun `unknown extensions are ignored and missing ones are off`() {
        val extensions =
            listOf(
                ExtensionDto("songLyrics", listOf(1)),
                ExtensionDto("somethingNew", listOf(3)),
            ).toExtensions()
        assertThat(extensions).isEqualTo(SubsonicExtensions(songLyrics = true))
    }

    @Test
    fun `sonic similarity is recognized`() {
        assertThat(listOf(ExtensionDto("sonicSimilarity", listOf(1))).toExtensions().sonicSimilarity).isTrue()
    }
}
