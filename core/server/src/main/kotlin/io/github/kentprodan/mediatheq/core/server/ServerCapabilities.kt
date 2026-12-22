package io.github.kentprodan.mediatheq.core.server

/**
 * What a provider's servers can do (ADR 0043, #249). The defaults are Jellyfin's; another provider states each field
 * that differs.
 */
data class ServerCapabilities(
    /** Movies, series and episodes: the video sync steps and the Library's video tiles. */
    val video: Boolean,
    /** Quick Connect sign-in; without it the onboarding shows only the password form. */
    val quickConnect: Boolean = true,
    /** The server pushes changes ([LiveEvents]); without it the app syncs when the last sync is stale. */
    val liveEvents: Boolean = true,
    /** Lyrics with timestamps can come from the server. */
    val syncedLyrics: Boolean = true,
    /** Rating steps on the server: 10 (half stars) or 5 (whole stars). */
    val ratingSteps: Int = 10,
    /** Playback progress is reported while playing, not only start and stop. */
    val reportsProgress: Boolean = true,
    /** The server says which tracks are spatial (Dolby Atmos); without it the app does not know. */
    val spatialAudioInfo: Boolean = true,
    /** A converted stream can be sought. */
    val seekableConversions: Boolean = true,
    /** The most item ids one request may carry. */
    val maxIdsPerRequest: Int = 200,
)
