package io.github.kentprodan.mediatheq.core.data.provider

import io.github.kentprodan.mediatheq.core.common.ApplicationScope
import io.github.kentprodan.mediatheq.core.common.getOrNull
import io.github.kentprodan.mediatheq.core.datastore.AccountStore
import io.github.kentprodan.mediatheq.core.datastore.SavedAccount
import io.github.kentprodan.mediatheq.core.server.SavedServers
import io.github.kentprodan.mediatheq.core.server.ServerConnection
import io.github.kentprodan.mediatheq.core.server.SignedInServer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject
import javax.inject.Singleton

/** The saved accounts kept in memory, for lookups that cannot wait for DataStore (OkHttp threads, image URLs). */
@Singleton
class AccountDirectory
    @Inject
    constructor(
        accountStore: AccountStore,
        @ApplicationScope scope: CoroutineScope,
    ) : SavedServers {
        // shortcut: empty until DataStore's first read (milliseconds after start); a request asked before that goes as
        // Jellyfin's, without Subsonic credentials. Read the accounts synchronously at start if that ever shows.
        private val accounts = accountStore.saved.stateIn(scope, SharingStarted.Eagerly, emptyList())
        private val servers =
            accountStore.accounts
                .map { result ->
                    result.getOrNull().orEmpty().map {
                        SignedInServer(
                            ServerConnection(it.baseUrl, deviceId = "", it.accessToken),
                            it.serverId,
                            it.userId,
                        )
                    }
                }.stateIn(scope, SharingStarted.Eagerly, emptyList())

        fun saved(): List<SavedAccount> = accounts.value

        override fun signedIn(): List<SignedInServer> = servers.value
    }
