package io.github.kentprodan.mediatheq.core.data.provider

import io.github.kentprodan.mediatheq.core.common.ApplicationScope
import io.github.kentprodan.mediatheq.core.datastore.AccountStore
import io.github.kentprodan.mediatheq.core.datastore.SavedAccount
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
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
    ) {
        private val accounts = accountStore.saved.stateIn(scope, SharingStarted.Eagerly, emptyList())

        // shortcut: empty until DataStore's first read (milliseconds after start); an image URL asked before that is
        // Jellyfin's. Read the accounts synchronously at start if a Subsonic cover ever shows broken on a cold start.
        fun saved(): List<SavedAccount> = accounts.value
    }
