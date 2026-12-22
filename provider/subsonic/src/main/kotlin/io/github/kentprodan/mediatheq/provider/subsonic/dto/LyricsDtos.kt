package io.github.kentprodan.mediatheq.provider.subsonic.dto

import kotlinx.serialization.Serializable

/** `getLyricsBySongId` (OpenSubsonic `songLyrics`). */
@Serializable
internal data class LyricsResponseDto(
    val lyricsList: LyricsListDto? = null,
)

@Serializable
internal data class LyricsListDto(
    val structuredLyrics: List<StructuredLyricsDto> = emptyList(),
)

@Serializable
internal data class StructuredLyricsDto(
    val lang: String? = null,
    val synced: Boolean = false,
    /** Milliseconds; positive shows the lines sooner. */
    val offset: Long = 0,
    val line: List<LyricLineDto> = emptyList(),
)

@Serializable
internal data class LyricLineDto(
    val value: String = "",
    /** Milliseconds from the start; only in synced lyrics. */
    val start: Long? = null,
)
