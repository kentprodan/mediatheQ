package io.github.kentprodan.mediatheq.provider.subsonic

import com.google.common.truth.Truth.assertThat
import io.github.kentprodan.mediatheq.core.common.MqError
import org.junit.Test

class SubsonicErrorTest {
    @Test
    fun `subsonic error codes map to MqError`() {
        assertThat(subsonicError(0, "m")).isEqualTo(MqError.Client(0, "m"))
        listOf(10, 20, 30, 43, 99).forEach { assertThat(subsonicError(it, "m")).isEqualTo(MqError.Client(it, "m")) }
        // 44 is an invalid API key: wrong credentials like 40 (R3).
        listOf(40, 41, 42, 44).forEach { assertThat(subsonicError(it, "m")).isEqualTo(MqError.Unauthorized) }
        assertThat(subsonicError(50, "m")).isEqualTo(MqError.Forbidden)
        assertThat(subsonicError(70, "m")).isEqualTo(MqError.NotFound)
    }
}
