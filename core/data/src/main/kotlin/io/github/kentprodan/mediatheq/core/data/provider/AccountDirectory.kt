package io.github.kentprodan.mediatheq.core.data.provider

import io.github.kentprodan.mediatheq.core.common.ApplicationScope
import io.github.kentprodan.mediatheq.core.common.getOrNull
import io.github.kentprodan.mediatheq.core.datastore.AccountStore
import io.github.kentprodan.mediatheq.core.datastore.SavedAccount
import io.github.kentprodan.mediatheq.core.server.SavedServers
import io.github.kentprodan.mediatheq.core.server.ServerConnection
import io.github.kentprodan.mediatheq.core.server.SignedInServer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.runBlocking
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
        private val savedFlow = accountStore.saved
        private val accounts = savedFlow.stateIn(scope, SharingStarted.Eagerly, null)
        private val serversFlow =
            accountStore.accounts.map { result ->
                result.getOrNull().orEmpty().map {
                    SignedInServer(ServerConnection(it.baseUrl, deviceId = "", it.accessToken), it.serverId, it.userId)
                }
            }
        private val servers = serversFlow.stateIn(scope, SharingStarted.Eagerly, null)

        fun saved(): List<SavedAccount> = accounts.orFirst(savedFlow)

        override fun signedIn(): List<SignedInServer> = servers.orFirst(serversFlow)

        // Before the first collection (a cold start's first requests) read DataStore once: without it a Subsonic call
        // would go without credentials and a 40 would sign the user out. Only callers off the main thread come here
        // that early (OkHttp, the sync).
        private fun <T> StateFlow<T?>.orFirst(source: Flow<T>): T = value ?: runBlocking { source.first() }
    }
