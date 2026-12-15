package io.github.kentprodan.mediatheq.core.data.provider

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.github.kentprodan.mediatheq.core.common.getOrNull
import io.github.kentprodan.mediatheq.core.datastore.AccountStore
import io.github.kentprodan.mediatheq.core.model.ProviderKind
import io.github.kentprodan.mediatheq.core.server.ServerCapabilities
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
internal object CapabilitiesModule {
    /**
     * What the active account's provider can do (a Navidrome account has no video), for the app mode, the video
     * repository and the sync. A switch of account restarts the app (ADR 0036), so one value per process holds.
     * shortcut: read once at the first injection and kept, so a first sign-in keeps Jellyfin's until the next start;
     * the libraries plan makes it follow the active library.
     */
    @Provides
    @Singleton
    fun capabilities(
        registry: ProviderRegistry,
        accountStore: AccountStore,
    ): ServerCapabilities =
        runBlocking {
            accountStore.account
                .first()
                .getOrNull()
                ?.serverId
        }?.let(registry::capabilities)
            ?: registry[ProviderKind.Jellyfin].capabilities
}
