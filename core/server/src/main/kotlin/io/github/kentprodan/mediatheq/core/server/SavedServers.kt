package io.github.kentprodan.mediatheq.core.server

/** Every saved account with its token, kept in memory, so OkHttp's threads can read it (the Subsonic credentials). */
fun interface SavedServers {
    fun signedIn(): List<SignedInServer>
}
