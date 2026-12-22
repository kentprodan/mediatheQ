package io.github.kentprodan.mediatheq.core.data.provider

import com.google.common.truth.Truth.assertThat
import io.github.kentprodan.mediatheq.core.datastore.AccountStore
import io.github.kentprodan.mediatheq.core.datastore.StoredAccount
import io.github.kentprodan.mediatheq.core.model.ServerId
import io.github.kentprodan.mediatheq.core.testing.FakeTokenCipher
import io.github.kentprodan.mediatheq.core.testing.InMemoryPreferencesDataStore
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Test

class AccountDirectoryTest {
    @Test
    fun `the saved accounts are there before the first collection ran (a cold start's first request)`() =
        runTest {
            val store = AccountStore(InMemoryPreferencesDataStore(), FakeTokenCipher())
            store.save(StoredAccount("http://nas:4533", ServerId("sub-1"), "Navidrome", "mq", "mq", "pw"))
            // A scope that never runs: stateIn has not collected anything yet.
            val directory = AccountDirectory(store, TestScope(StandardTestDispatcher()))

            assertThat(directory.signedIn().map { it.connection.accessToken }).containsExactly("pw")
            assertThat(directory.saved().map { it.serverId }).containsExactly(ServerId("sub-1"))
        }
}
