package io.github.kentprodan.mediatheq.provider.subsonic

import okhttp3.HttpUrl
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
