package io.github.kentprodan.mediatheq.core.data.provider

import io.github.kentprodan.mediatheq.core.datastore.SavedAccount
import io.github.kentprodan.mediatheq.core.model.ProviderKind
import io.github.kentprodan.mediatheq.core.model.ServerId
import io.github.kentprodan.mediatheq.core.server.MediaServer
import io.github.kentprodan.mediatheq.core.server.ServerCapabilities
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The providers the app was built with, by kind (ADR 0043). A call finds its provider through its server: the
 * [ServerId] (Subsonic ids are `sub-<uuid>`, ADR 0044) or, for image URLs that carry only an address, the saved
 * account at that address.
 */
@Singleton
class ProviderRegistry(
    private val servers: Map<ProviderKind, MediaServer>,
    private val savedAccounts: () -> List<SavedAccount>,
) {
    @Inject
    constructor(
        servers: Set<@JvmSuppressWildcards MediaServer>,
        accounts: AccountDirectory,
    ) : this(servers.associateBy { it.kind }, accounts::saved)

    /** The provider of [kind]; every build registers Jellyfin. */
    operator fun get(kind: ProviderKind): MediaServer = servers[kind] ?: servers.getValue(ProviderKind.Jellyfin)

    fun of(serverId: ServerId): MediaServer = get(ProviderKind.of(serverId))

    fun capabilities(serverId: ServerId): ServerCapabilities = of(serverId).capabilities

    /** The provider of the saved account at [baseUrl] (main or other address, #382); Jellyfin when none is. */
    fun forBaseUrl(baseUrl: String): MediaServer {
        val address = baseUrl.trimEnd('/')
        val account =
            savedAccounts().firstOrNull { saved ->
                (listOf(saved.baseUrl) + saved.alternateUrls).any { it.trimEnd('/') == address }
            }
        return account?.let { of(it.serverId) } ?: get(ProviderKind.Jellyfin)
    }
}
