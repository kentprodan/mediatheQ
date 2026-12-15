package io.github.kentprodan.mediatheq.core.data.provider

import com.google.common.truth.Truth.assertThat
import io.github.kentprodan.mediatheq.core.datastore.AccountStore
import io.github.kentprodan.mediatheq.core.datastore.StoredAccount
import io.github.kentprodan.mediatheq.core.model.ProviderKind
import io.github.kentprodan.mediatheq.core.model.ServerId
import io.github.kentprodan.mediatheq.core.server.ServerCapabilities
import io.github.kentprodan.mediatheq.core.testing.FakeMediaServer
import io.github.kentprodan.mediatheq.core.testing.FakeTokenCipher
import io.github.kentprodan.mediatheq.core.testing.InMemoryPreferencesDataStore
import kotlinx.coroutines.test.runTest
import org.junit.Test

class CapabilitiesModuleTest {
    private val store = AccountStore(InMemoryPreferencesDataStore(), FakeTokenCipher())
    private val registry =
        ProviderRegistry(
            mapOf(
                ProviderKind.Jellyfin to FakeMediaServer(),
                ProviderKind.Subsonic to
                    FakeMediaServer(ProviderKind.Subsonic, ServerCapabilities(video = false, liveEvents = false)),
            ),
        ) { emptyList() }

    @Test
    fun `a Navidrome account has no video, so no app mode menu and no video sync`() =
        runTest {
            store.save(StoredAccount("http://nas:4533", ServerId("sub-1"), "Navidrome", "mq", "mq", "pw"))

            assertThat(CapabilitiesModule.capabilities(registry, store).video).isFalse()
        }

    @Test
    fun `a Jellyfin account, or none yet, has video`() =
        runTest {
            assertThat(CapabilitiesModule.capabilities(registry, store).video).isTrue()

            store.save(StoredAccount("http://nas:8096", ServerId("abc"), "Home", "u1", "Ana", accessToken = "t"))

            assertThat(CapabilitiesModule.capabilities(registry, store).video).isTrue()
        }
}
