package io.github.kentprodan.mediatheq.core.datastore

import com.google.common.truth.Truth.assertThat
import io.github.kentprodan.mediatheq.core.model.ProviderKind
import io.github.kentprodan.mediatheq.core.model.ServerId
import org.junit.Test

class AccountProviderTest {
    private fun stored(serverId: String) = StoredAccount("http://h", ServerId(serverId), "S", "u", "U", "t")

    @Test
    fun `an account's provider follows its server id, so accounts saved before providers are Jellyfin`() {
        assertThat(stored("0f1e2d3c4b5a69788796a5b4c3d2e1f0").provider).isEqualTo(ProviderKind.Jellyfin)
        assertThat(stored("sub-1").provider).isEqualTo(ProviderKind.Subsonic)
        assertThat(
            SavedAccount("id", "http://h", ServerId("sub-1"), "S", "u", "U").provider,
        ).isEqualTo(ProviderKind.Subsonic)
    }
}
