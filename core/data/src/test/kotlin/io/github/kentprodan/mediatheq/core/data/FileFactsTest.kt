package io.github.kentprodan.mediatheq.core.data

import com.google.common.truth.Truth.assertThat
import io.github.kentprodan.mediatheq.core.model.MediaId
import io.github.kentprodan.mediatheq.core.model.MediaStreamInfo
import io.github.kentprodan.mediatheq.core.model.ServerId
import io.github.kentprodan.mediatheq.core.model.StreamType
import io.github.kentprodan.mediatheq.core.model.Video
import io.github.kentprodan.mediatheq.core.model.VideoFormat
import io.github.kentprodan.mediatheq.core.model.VideoKind
import io.github.kentprodan.mediatheq.core.model.VideoRange
import org.junit.Test
import java.util.Locale

class FileFactsTest {
    @Test
    fun `every fact of the file, one line each, missing ones left out`() {
        Locale.setDefault(Locale.ENGLISH)
        val movie =
            Video(
                MediaId(ServerId("s"), "m"),
                VideoKind.Movie,
                "Dune",
                format =
                    VideoFormat(
                        "hevc",
                        3840,
                        1604,
                        VideoRange.DolbyVision,
                        23_946,
                        23.976025f,
                        "Main 10",
                        10,
                        "2.40:1",
                    ),
                sizeBytes = 61_200_000_000,
            )
        val streams =
            listOf(
                MediaStreamInfo(
                    1,
                    StreamType.Audio,
                    "truehd",
                    "eng",
                    channels = 8,
                    bitrateKbps = 4_100,
                    sampleRate = 48_000,
                    isDefault = true,
                ),
                MediaStreamInfo(
                    2,
                    StreamType.Audio,
                    "ac3",
                    "ron",
                    channels = 6,
                    bitrateKbps = 640,
                    sampleRate = 44_100,
                ),
                MediaStreamInfo(3, StreamType.Subtitle, "subrip", "eng", isForced = true),
                MediaStreamInfo(4, StreamType.Subtitle, displayTitle = "Unknown"),
            )

        val facts = fileFacts(movie, streams, default = "Default", forced = "Forced")

        assertThat(facts.video)
            .containsExactly(
                "3840 × 1604 · 2.40:1",
                "HEVC · Main 10 · 10-bit",
                "Dolby Vision",
                "23.976 fps · 23.9 Mb/s",
                "61.2 GB",
            ).inOrder()
        assertThat(facts.audio)
            .containsExactly(
                "English · TrueHD · 7.1 · 4.1 Mb/s · 48 kHz · Default",
                "Romanian · AC-3 · 5.1 · 640 kb/s · 44.1 kHz",
            ).inOrder()
        assertThat(facts.subtitles).containsExactly("English · SUBRIP · Forced", "Unknown").inOrder()
    }
}
