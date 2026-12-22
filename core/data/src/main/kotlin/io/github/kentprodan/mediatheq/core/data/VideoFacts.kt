package io.github.kentprodan.mediatheq.core.data

import io.github.kentprodan.mediatheq.core.model.MediaStreamInfo
import io.github.kentprodan.mediatheq.core.model.StreamType
import io.github.kentprodan.mediatheq.core.model.Video
import io.github.kentprodan.mediatheq.core.model.VideoRange
import java.util.Locale

/**
 * The format line of a video page (#273, the TV's #427): "4K · HEVC · HDR10 · 5.1" from its one video stream and its default (else
 * first) audio stream; `null` when nothing is known.
 */
fun formatLine(
    video: Video,
    streams: List<MediaStreamInfo>,
): String? {
    val format = video.format
    val resolution =
        format?.let {
            val width = it.width ?: 0
            val height = it.height ?: 0
            when {
                width >= 3800 || height >= 2100 -> "4K"
                width >= 1900 || height >= 1000 -> "1080p"
                width >= 1200 || height >= 700 -> "720p"
                height > 0 -> "SD"
                else -> null
            }
        }
    val codec = format?.codec?.let(::videoCodecName)
    val range = format?.range?.takeIf { it != VideoRange.Sdr }?.let(::rangeName)
    val audio = streams.filter { it.type == StreamType.Audio }
    val channels = (audio.firstOrNull { it.isDefault } ?: audio.firstOrNull())?.channels?.let(::channelsName)
    return listOfNotNull(resolution, codec, range, channels).joinToString(" · ").ifEmpty { null }
}

/** The movie page's "Important information" (owner 2026-12-14): every fact of the file, one line each. */
data class FileFacts(
    val video: List<String>,
    val audio: List<String>,
    val subtitles: List<String>,
)

/**
 * The file's facts: the video (size and aspect, codec and profile and bit depth, range, frame rate and bitrate, file
 * size), each audio stream (language, codec, channels, bitrate, sample rate) and each subtitle (language, codec);
 * [default] and [forced] are the words for those flags. Missing facts are left out.
 */
fun fileFacts(
    video: Video,
    streams: List<MediaStreamInfo>,
    default: String,
    forced: String,
): FileFacts {
    val format = video.format
    val videoLines =
        listOfNotNull(
            line(format?.width?.let { w -> format.height?.let { h -> "$w × $h" } }, format?.aspectRatio),
            line(format?.codec?.let(::videoCodecName), format?.profile, format?.bitDepth?.let { "$it-bit" }),
            format?.range?.let(::rangeName),
            line(
                format?.frameRate?.let { String.format(Locale.ROOT, "%.3f", it).trimEnd('0').trimEnd('.') + " fps" },
                format?.bitrateKbps?.let(::bitrateName),
            ),
            video.sizeBytes?.takeIf { it > 0 }?.let { String.format(Locale.ROOT, "%.1f GB", it / 1e9) },
        )
    val audio =
        streams.filter { it.type == StreamType.Audio }.map {
            line(
                languageName(it.language),
                it.codec?.let(::audioCodecName),
                it.channels?.let(::channelsName),
                it.bitrateKbps?.let(::bitrateName),
                it.sampleRate?.let { rate ->
                    String.format(Locale.ROOT, "%.1f kHz", rate / 1000.0).replace(".0 ", " ")
                },
                default.takeIf { _ -> it.isDefault },
            ) ?: it.displayTitle.orEmpty()
        }
    val subtitles =
        streams.filter { it.type == StreamType.Subtitle }.map {
            line(languageName(it.language) ?: it.title, it.codec?.uppercase(), forced.takeIf { _ -> it.isForced })
                ?: it.displayTitle.orEmpty()
        }
    return FileFacts(videoLines, audio, subtitles)
}

private fun line(vararg parts: String?): String? = parts.filterNotNull().joinToString(" · ").ifEmpty { null }

private fun videoCodecName(codec: String): String =
    when (val it = codec.lowercase()) {
        "hevc", "h265" -> "HEVC"
        "h264", "avc" -> "H.264"
        "av1" -> "AV1"
        "vp9" -> "VP9"
        else -> it.uppercase()
    }

private fun audioCodecName(codec: String): String =
    when (val it = codec.lowercase()) {
        "eac3" -> "E-AC-3"
        "ac3" -> "AC-3"
        "truehd" -> "TrueHD"
        "opus" -> "Opus"
        else -> it.uppercase()
    }

private fun rangeName(range: VideoRange): String =
    when (range) {
        VideoRange.Hdr10 -> "HDR10"
        VideoRange.Hdr10Plus -> "HDR10+"
        VideoRange.Hlg -> "HLG"
        VideoRange.DolbyVision -> "Dolby Vision"
        VideoRange.Sdr -> "SDR"
    }

private fun channelsName(channels: Int): String =
    when (channels) {
        1 -> "Mono"
        2 -> "Stereo"
        6 -> "5.1"
        8 -> "7.1"
        else -> "$channels ch"
    }

private fun bitrateName(kbps: Int): String =
    if (kbps >= 1000) String.format(Locale.ROOT, "%.1f Mb/s", kbps / 1000.0) else "$kbps kb/s"

/** How many subtitle files sit beside the video (shown as "2 subtitle files"). */
fun externalSubtitles(streams: List<MediaStreamInfo>): Int =
    streams.count { it.type == StreamType.Subtitle && it.isExternal }
