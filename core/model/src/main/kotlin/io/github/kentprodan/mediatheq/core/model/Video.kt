package io.github.kentprodan.mediatheq.core.model

import kotlin.time.Duration
import kotlin.time.Instant

enum class VideoKind { Movie, Episode }

/** The dynamic range of a video stream; Dolby Vision wins over the HDR10 or HLG base layer it carries. */
enum class VideoRange { Sdr, Hdr10, Hdr10Plus, Hlg, DolbyVision }

/** The format of a video's one video stream (ADR 0048: folded into the video row). */
data class VideoFormat(
    val codec: String,
    val width: Int? = null,
    val height: Int? = null,
    val range: VideoRange = VideoRange.Sdr,
    val bitrateKbps: Int? = null,
    /** Frames per second as the server measured them (#631, the display mode chosen before playback). */
    val frameRate: Float? = null,
    /** The codec profile ("Main 10", "High"), the bit depth and the aspect ratio ("16:9"): the movie page's file facts. */
    val profile: String? = null,
    val bitDepth: Int? = null,
    val aspectRatio: String? = null,
)

enum class StreamType { Audio, Subtitle }

/** An audio or subtitle stream of a video, by its index in the file (subtitle files beside it included). */
data class MediaStreamInfo(
    val index: Int,
    val type: StreamType,
    val codec: String? = null,
    val language: String? = null,
    val title: String? = null,
    val displayTitle: String? = null,
    val channels: Int? = null,
    /** An audio stream's bitrate and sample rate (the movie page's file facts). */
    val bitrateKbps: Int? = null,
    val sampleRate: Int? = null,
    val isDefault: Boolean = false,
    val isForced: Boolean = false,
    val isExternal: Boolean = false,
)

/** A plain text subtitle stream, which can show as the second track (#635); bitmap and styled ones cannot. */
fun MediaStreamInfo.isTextSubtitle(): Boolean =
    type == StreamType.Subtitle && codec?.lowercase() in setOf("subrip", "srt", "webvtt", "vtt", "mov_text", "ttml")

/** A movie or an episode (one table, ADR 0048); the series fields are `null` for a movie. */
data class Video(
    val id: MediaId,
    val kind: VideoKind,
    val title: String,
    val sortName: String = title,
    val overview: String? = null,
    val year: Int? = null,
    val premiereDate: Instant? = null,
    val dateAdded: Instant? = null,
    val duration: Duration = Duration.ZERO,
    val seriesId: MediaId? = null,
    val seriesName: String? = null,
    val seasonId: MediaId? = null,
    val seasonNumber: Int? = null,
    val episodeNumber: Int? = null,
    val genres: List<String> = emptyList(),
    /** Studio names (#522): the Movies Studios tab. */
    val studios: List<String> = emptyList(),
    val tagline: String? = null,
    val officialRating: String? = null,
    /** The public rating, 0-10 (#426: the TV's Rating sort, the movie page). */
    val communityRating: Double? = null,
    /** The critics' score, 0-100 (Rotten Tomatoes on Jellyfin; the TV cards). */
    val criticRating: Int? = null,
    val format: VideoFormat? = null,
    val sizeBytes: Long? = null,
    val artwork: Artwork? = null,
    val backdrop: Artwork? = null,
    /** The title as an image (#523); a movie's only, never an episode's. */
    val logo: Artwork? = null,
    /** The 16:9 picture with the title art (#605), for horizontal cards. */
    val thumb: Artwork? = null,
    val userData: UserData = UserData(),
    /** Filled by the sync and by `VideoRepository.streams`; list reads leave it empty. */
    val streams: List<MediaStreamInfo> = emptyList(),
)

data class Series(
    val id: MediaId,
    val title: String,
    val sortName: String = title,
    val overview: String? = null,
    val year: Int? = null,
    val dateAdded: Instant? = null,
    val genres: List<String> = emptyList(),
    /** Studios and networks (#522): the Series Networks tab. */
    val studios: List<String> = emptyList(),
    val communityRating: Double? = null,
    /** The critics' score, 0-100 (Rotten Tomatoes on Jellyfin; the TV cards). */
    val criticRating: Int? = null,
    val artwork: Artwork? = null,
    val backdrop: Artwork? = null,
    /** The title as an image (#523). */
    val logo: Artwork? = null,
    /** The 16:9 picture with the title art (#605). */
    val thumb: Artwork? = null,
    val userData: UserData = UserData(),
    /** "TV-14", "16"; the age gate (#434) reads it for the series' episodes too. */
    val officialRating: String? = null,
)

/** A collection of movies (a Jellyfin BoxSet, #426), e.g. a film series. */
data class VideoCollection(
    val id: MediaId,
    val title: String,
    val sortName: String = title,
    val overview: String? = null,
    val year: Int? = null,
    val dateAdded: Instant? = null,
    val artwork: Artwork? = null,
    val backdrop: Artwork? = null,
)

data class Season(
    val id: MediaId,
    val seriesId: MediaId,
    val title: String,
    val number: Int? = null,
    val artwork: Artwork? = null,
    val userData: UserData = UserData(),
)
