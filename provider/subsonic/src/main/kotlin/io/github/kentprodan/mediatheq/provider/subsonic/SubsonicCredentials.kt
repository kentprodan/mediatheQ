package io.github.kentprodan.mediatheq.provider.subsonic

import io.github.kentprodan.mediatheq.core.model.ProviderKind
import io.github.kentprodan.mediatheq.core.server.SavedServers
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import java.security.MessageDigest
import java.security.SecureRandom

/**
 * A signed-in Subsonic account as the interceptor needs it: the server's [baseUrl], the user and the [secret] (the
 * password for token auth, or the API key when [apiKey]). [formPost]: the server takes parameters in a POST form body.
 */
data class SubsonicCredentials(
    val baseUrl: HttpUrl,
    val userName: String,
    val secret: String,
    val apiKey: Boolean,
    val formPost: Boolean,
) {
    override fun toString(): String =
        "SubsonicCredentials(baseUrl=$baseUrl, userName=$userName, apiKey=$apiKey, formPost=$formPost)"
}

/**
 * The saved Subsonic account whose server [url] points at, if any (#249 reads the accounts). Called for every request
 * of the shared client, on OkHttp's threads: an in-memory lookup, never a database or DataStore read.
 */
fun interface SubsonicCredentialSource {
    fun credentialsFor(url: HttpUrl): SubsonicCredentials?
}

/** A request tag carrying credentials of a sign-in, before an account exists; wins over the source. */
internal data class SubsonicLogin(
    val userName: String,
    val secret: String,
    val apiKey: Boolean,
) {
    override fun toString(): String = "SubsonicLogin(userName=$userName, apiKey=$apiKey)"
}

/** `md5(password + salt)` in lower-case hex, both UTF-8 (Subsonic token auth). */
internal fun subsonicToken(
    password: String,
    salt: String,
): String =
    MessageDigest
        .getInstance("MD5")
        .digest((password + salt).toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it) }

/** A fresh random salt: 16 hex characters. */
internal fun newSalt(): String {
    val bytes = ByteArray(SALT_BYTES).also(random::nextBytes)
    return bytes.joinToString("") { "%02x".format(it) }
}

private val random = SecureRandom()
private const val SALT_BYTES = 8

/** Credentials of the saved Subsonic account (its token is the password, ADR 0046) whose address [url] is under. */
internal fun savedCredentials(servers: SavedServers) =
    SubsonicCredentialSource { url ->
        servers.signedIn().firstNotNullOfOrNull { server ->
            val token = server.connection.accessToken
            val base = server.connection.baseUrl.toHttpUrlOrNull()
            if (ProviderKind.of(server.serverId) != ProviderKind.Subsonic || token == null ||
                base == null
            ) {
                return@firstNotNullOfOrNull null
            }
            // shortcut: password tokens and GET only; API keys and formPost per account come with #250 onboarding.
            SubsonicCredentials(base, server.userId, token, apiKey = false, formPost = false).takeIf {
                url.scheme == base.scheme && url.host == base.host && url.port == base.port
            }
        }
    }
