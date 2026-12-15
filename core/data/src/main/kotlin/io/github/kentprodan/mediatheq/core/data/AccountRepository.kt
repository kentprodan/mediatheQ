package io.github.kentprodan.mediatheq.core.data

import io.github.kentprodan.mediatheq.core.model.ProviderKind
import kotlinx.coroutines.flow.Flow

/**
 * The saved media server accounts (#147, ADR 0036): one is active, each keeps its own library, queue and downloads.
 * Signing in (also to a new account) goes through [SessionRepository].
 */
interface AccountRepository {
    /** Every account in the user's order; empty when signed out or unreadable. */
    val accounts: Flow<List<Account>>

    /** Makes [id] the active account: the app restarts on its library and queue. */
    suspend fun makeActive(id: String)

    /** Saves the order of [ids]. */
    suspend fun reorder(ids: List<String>)

    /**
     * Checks [address] and, when it is the same server, saves it as the account's address (library and token kept).
     * [ServerCheck.Supported] when saved; [ServerCheck.OtherServer] when another server answers.
     */
    suspend fun editAddress(
        id: String,
        address: String,
    ): ServerCheck

    /**
     * Sets the other addresses of [id] (#382), one per line of [text]: each must be an http(s) address; the account's
     * own address is left out. False when one is not an address (nothing is saved) or the disk fails.
     */
    suspend fun setAlternateAddresses(
        id: String,
        text: String,
    ): Boolean

    /**
     * Signs out of [id] and forgets it with its library, queue and waiting changes; [deleteDownloads] also deletes its
     * downloads unless another account uses the same server. The active one: another becomes active (restart), or the
     * app returns to onboarding when it was the last.
     */
    suspend fun remove(
        id: String,
        deleteDownloads: Boolean,
    )

    /** Deletes the databases no account owns (a removal cut short); call once at start. */
    suspend fun cleanUp()
}

/** One saved account; [id] is stable (its database's name). */
data class Account(
    val id: String,
    val serverName: String,
    val userName: String,
    val baseUrl: String,
    val active: Boolean,
    /** The last sync, `null` before the first one (#148). */
    val lastSync: SyncRecord? = null,
    /** False for an account restored from a backup or whose token was lost (#150): it needs a sign-in first. */
    val signedIn: Boolean = true,
    /** Other addresses of the same server (#382), tried when [baseUrl] does not answer. */
    val alternateUrls: List<String> = emptyList(),
    /** The user's picture on the server (#556), `null` when the server kind has none. */
    val imageUrl: String? = null,
    /** The kind of server (Jellyfin or Subsonic), read from its server id. */
    val provider: ProviderKind = ProviderKind.Jellyfin,
    /** What the server cannot do, for Settings -> Servers (#256). */
    val gaps: List<ServerGap> = emptyList(),
)
