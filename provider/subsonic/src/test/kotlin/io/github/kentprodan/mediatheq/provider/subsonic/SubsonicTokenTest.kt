package io.github.kentprodan.mediatheq.provider.subsonic

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.security.MessageDigest

class SubsonicTokenTest {
    @Test
    fun `token is md5 of password and salt as in the Subsonic API example`() {
        assertThat(subsonicToken("sesame", "c19b2d")).isEqualTo("26719a1196d2a940705a59634eb18eab")
    }

    @Test
    fun `a non ASCII password is hashed as UTF-8`() {
        val expected =
            MessageDigest.getInstance("MD5").digest("pâtéabcdef".toByteArray(Charsets.UTF_8)).joinToString("") {
                "%02x".format(it)
            }
        assertThat(subsonicToken("pâté", "abcdef")).isEqualTo(expected)
    }

    @Test
    fun `salts are 16 hex characters and never repeat`() {
        val salts = List(100) { newSalt() }
        salts.forEach { assertThat(it).matches("[0-9a-f]{16}") }
        assertThat(salts.toSet()).hasSize(100)
    }
}
