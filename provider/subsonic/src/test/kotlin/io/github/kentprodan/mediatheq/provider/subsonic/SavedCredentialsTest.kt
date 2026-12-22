package io.github.kentprodan.mediatheq.provider.subsonic

import com.google.common.truth.Truth.assertThat
import io.github.kentprodan.mediatheq.core.model.ServerId
import io.github.kentprodan.mediatheq.core.server.ServerConnection
import io.github.kentprodan.mediatheq.core.server.SignedInServer
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Test

class SavedCredentialsTest {
    private val servers =
        listOf(
            SignedInServer(ServerConnection("http://nas:8096", "d", "jellyfin-token"), ServerId("0f1e"), "u1"),
            SignedInServer(ServerConnection("http://nas:4533/nd/", "d", "pw"), ServerId("sub-1"), "mq"),
        )
    private val source = savedCredentials { servers }

    @Test
    fun `a request to a saved subsonic server gets its user and password`() {
        val credentials = source.credentialsFor("http://nas:4533/nd/rest/getCoverArt?id=1".toHttpUrl())!!

        assertThat(credentials.userName).isEqualTo("mq")
        assertThat(credentials.secret).isEqualTo("pw")
        assertThat(credentials.baseUrl).isEqualTo("http://nas:4533/nd/".toHttpUrl())
    }

    @Test
    fun `a jellyfin server or another address gets nothing`() {
        assertThat(source.credentialsFor("http://nas:8096/rest/ping".toHttpUrl())).isNull()
        assertThat(source.credentialsFor("http://other:4533/nd/rest/ping".toHttpUrl())).isNull()
    }
}
