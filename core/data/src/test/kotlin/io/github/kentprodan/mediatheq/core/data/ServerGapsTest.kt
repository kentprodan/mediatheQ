package io.github.kentprodan.mediatheq.core.data

import com.google.common.truth.Truth.assertThat
import io.github.kentprodan.mediatheq.core.server.ServerCapabilities
import org.junit.Test

class ServerGapsTest {
    private val full = ServerCapabilities(video = true)

    @Test
    fun `a server that can do everything lacks nothing`() {
        assertThat(full.gaps()).isEmpty()
    }

    @Test
    fun `each missing ability is one gap`() {
        assertThat(full.copy(liveEvents = false).gaps()).containsExactly(ServerGap.LiveUpdates)
        assertThat(full.copy(syncedLyrics = false).gaps()).containsExactly(ServerGap.SyncedLyrics)
        assertThat(full.copy(ratingSteps = 5).gaps()).containsExactly(ServerGap.HalfStars)
        assertThat(full.copy(spatialAudioInfo = false).gaps()).containsExactly(ServerGap.AtmosInfo)
        assertThat(full.copy(seekableConversions = false).gaps()).containsExactly(ServerGap.ConversionSeek)
    }

    @Test
    fun `navidrome lacks live updates, half stars, Atmos info and seeking in conversions`() {
        val navidrome =
            ServerCapabilities(
                video = false,
                liveEvents = false,
                ratingSteps = 5,
                spatialAudioInfo = false,
                seekableConversions = false,
            )

        assertThat(navidrome.gaps())
            .containsExactly(ServerGap.LiveUpdates, ServerGap.HalfStars, ServerGap.AtmosInfo, ServerGap.ConversionSeek)
            .inOrder()
    }
}
