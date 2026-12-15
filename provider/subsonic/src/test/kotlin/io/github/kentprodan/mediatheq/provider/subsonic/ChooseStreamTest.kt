package io.github.kentprodan.mediatheq.provider.subsonic

import com.google.common.truth.Truth.assertThat
import io.github.kentprodan.mediatheq.core.model.DeviceProfile
import io.github.kentprodan.mediatheq.core.model.TranscodingTarget
import io.github.kentprodan.mediatheq.provider.subsonic.dto.SongDto
import org.junit.Test
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

class ChooseStreamTest {
    private val opus256 = TranscodingTarget("mp4", "opus", 256_000, 2, segmented = true)
    private val phone =
        DeviceProfile(listOf("flac", "mp3", "m4a", "ogg"), listOf("flac", "mp3", "aac", "vorbis"), opus256, null)
    private val flac = SongDto(id = "s1", suffix = "flac", bitRate = 1411, size = 5_000)

    @Test
    fun `a file the device plays goes as it is`() {
        assertThat(chooseStream(flac, phone)).isEqualTo(StreamPlan.Raw)
    }

    @Test
    fun `over the bitrate cap it is converted at the cap`() {
        assertThat(chooseStream(flac, phone.copy(maxStreamingBitrate = 128_000)))
            .isEqualTo(StreamPlan.Convert("opus", 128))
    }

    @Test
    fun `under the cap it still goes as it is`() {
        assertThat(chooseStream(flac.copy(suffix = "mp3", bitRate = 320), phone.copy(maxStreamingBitrate = 320_000)))
            .isEqualTo(StreamPlan.Raw)
    }

    @Test
    fun `a codec the device does not list is converted at the target's bitrate`() {
        assertThat(chooseStream(flac.copy(suffix = "eac3"), phone)).isEqualTo(StreamPlan.Convert("opus", 256))
        assertThat(chooseStream(flac.copy(suffix = "opus"), phone)).isEqualTo(StreamPlan.Convert("opus", 256))
    }

    @Test
    fun `a file without a suffix is converted`() {
        assertThat(chooseStream(flac.copy(suffix = null), phone)).isEqualTo(StreamPlan.Convert("opus", 256))
    }

    @Test
    fun `a converted download profile never plays raw`() {
        val download =
            DeviceProfile(emptyList(), emptyList(), TranscodingTarget("ogg", "opus", 192_000, 2), 192_000)

        assertThat(chooseStream(flac, download)).isEqualTo(StreamPlan.Convert("opus", 192))
    }

    @Test
    fun `a file of unknown bitrate is converted under a cap`() {
        assertThat(chooseStream(flac.copy(bitRate = null), phone.copy(maxStreamingBitrate = 128_000)))
            .isEqualTo(StreamPlan.Convert("opus", 128))
    }

    @Test
    fun `a play counts once half the track or 4 minutes were heard`() {
        assertThat(countsAsPlayed(29.seconds, 1.minutes)).isFalse()
        assertThat(countsAsPlayed(30.seconds, 1.minutes)).isTrue()
        assertThat(countsAsPlayed(2.minutes, 6.minutes)).isFalse()
        assertThat(countsAsPlayed(3.minutes, 6.minutes)).isTrue()
        assertThat(countsAsPlayed(3.minutes + 59.seconds, 12.minutes)).isFalse()
        assertThat(countsAsPlayed(4.minutes, 12.minutes)).isTrue()
        assertThat(countsAsPlayed(4.minutes, null)).isTrue()
        assertThat(countsAsPlayed(3.minutes, null)).isFalse()
    }
}
