package io.github.kentprodan.mediatheq.provider.subsonic

import io.github.kentprodan.mediatheq.core.model.DeviceProfile
import io.github.kentprodan.mediatheq.provider.subsonic.dto.SongDto
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

/** How a song is asked of the server: the file as it is, or converted to [format] at [maxBitRateKbps]. */
internal sealed interface StreamPlan {
    data object Raw : StreamPlan

    data class Convert(
        val format: String,
        val maxBitRateKbps: Int,
    ) : StreamPlan
}

/**
 * The server does not choose (unlike Jellyfin's PlaybackInfo, ADR 0045): the file goes as it is when its container and
 * codec are in [profile] and it fits the cap, else it is converted to the profile's target at the lower bitrate.
 */
internal fun chooseStream(
    song: SongDto,
    profile: DeviceProfile,
): StreamPlan {
    val suffix = song.suffix?.lowercase()
    val codec = suffix?.let(CODEC_BY_SUFFIX::get)
    val cap = profile.maxStreamingBitrate
    val fits = cap == null || song.bitRate?.let { it * 1000 <= cap } == true
    if (suffix in profile.directPlayContainers && codec in profile.directPlayCodecs && fits) return StreamPlan.Raw
    val bitrate = listOfNotNull(profile.transcoding.bitrate, cap).min()
    return StreamPlan.Convert(profile.transcoding.codec, bitrate / 1000)
}

/** A play counts once half the track or 4 minutes were heard (Last.fm's rule); unknown length: 4 minutes. */
internal fun countsAsPlayed(
    position: Duration,
    duration: Duration?,
): Boolean = position >= listOfNotNull(duration?.div(2), 4.minutes).min()

// Subsonic names no codec: the suffix stands in. Ambiguous ones take the common codec (m4a = AAC, ogg = Vorbis).
private val CODEC_BY_SUFFIX =
    mapOf(
        "flac" to "flac",
        "mp3" to "mp3",
        "m4a" to "aac",
        "m4b" to "aac",
        "mp4" to "aac",
        "aac" to "aac",
        "ogg" to "vorbis",
        "oga" to "vorbis",
        "opus" to "opus",
        "webm" to "opus",
        "wav" to "pcm_s16le",
        "ac3" to "ac3",
        "eac3" to "eac3",
    )
