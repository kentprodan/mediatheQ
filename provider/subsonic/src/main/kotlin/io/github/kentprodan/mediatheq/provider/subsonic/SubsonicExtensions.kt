package io.github.kentprodan.mediatheq.provider.subsonic

import io.github.kentprodan.mediatheq.provider.subsonic.dto.ExtensionDto

/** The OpenSubsonic extensions the app uses, as the server lists them; #249 maps them into `ServerCapabilities`. */
data class SubsonicExtensions(
    val songLyrics: Boolean = false,
    val formPost: Boolean = false,
    val transcodeOffset: Boolean = false,
    val transcoding: Boolean = false,
    val playbackReport: Boolean = false,
    val apiKeyAuthentication: Boolean = false,
    val topSongsByArtistId: Boolean = false,
    val sonicSimilarity: Boolean = false,
)

/** Names the app does not know are ignored. */
internal fun List<ExtensionDto>.toExtensions(): SubsonicExtensions {
    val names = mapTo(HashSet()) { it.name }
    return SubsonicExtensions(
        songLyrics = "songLyrics" in names,
        formPost = "formPost" in names,
        transcodeOffset = "transcodeOffset" in names,
        transcoding = "transcoding" in names,
        playbackReport = "playbackReport" in names,
        apiKeyAuthentication = "apiKeyAuthentication" in names,
        topSongsByArtistId = "topSongsByArtistId" in names,
        sonicSimilarity = "sonicSimilarity" in names,
    )
}
