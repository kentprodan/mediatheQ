package io.github.kentprodan.mediatheq.core.server

/**
 * One page of a paged server listing; [totalCount] is the size of the whole listing, or, when not [totalKnown] (a
 * Subsonic full page, R8), one more than seen so far.
 */
data class LibraryPage<T>(
    val items: List<T>,
    val totalCount: Int,
    val totalKnown: Boolean = true,
)
