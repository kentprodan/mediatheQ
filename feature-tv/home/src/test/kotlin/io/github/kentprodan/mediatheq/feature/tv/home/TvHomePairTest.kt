package io.github.kentprodan.mediatheq.feature.tv.home

import com.google.common.truth.Truth.assertThat
import io.github.kentprodan.mediatheq.core.data.HomeItems
import io.github.kentprodan.mediatheq.core.data.TvCardScore
import io.github.kentprodan.mediatheq.core.model.HomeSection
import io.github.kentprodan.mediatheq.core.model.MediaId
import io.github.kentprodan.mediatheq.core.model.ServerId
import io.github.kentprodan.mediatheq.core.model.Video
import io.github.kentprodan.mediatheq.core.model.VideoKind
import org.junit.Test

class TvHomePairTest {
    private fun id(value: String) = MediaId(ServerId("s"), value)

    private fun row(
        section: HomeSection,
        vararg videos: Video,
    ) = TvHomeRow(section, HomeItems.Videos(videos.toList(), wide = true))

    private val movie = Video(id("m"), VideoKind.Movie, "Heat")
    private val episode = Video(id("e1"), VideoKind.Episode, "E1", seriesId = id("show"))
    private val sameShow = Video(id("e2"), VideoKind.Episode, "E2", seriesId = id("show"))
    private val otherShow = Video(id("e3"), VideoKind.Episode, "E3", seriesId = id("other"))

    @Test
    fun `the pair is Continue watching then Next up, one card per series`() {
        val rows =
            listOf(row(HomeSection.ContinueWatching, movie, episode), row(HomeSection.NextUp, sameShow, otherShow))

        val pair = topPair(rows)

        assertThat((pair?.items as HomeItems.Videos).videos).containsExactly(movie, episode, otherShow).inOrder()
    }

    @Test
    fun `apart, the pair is Continue watching only, and nothing when it is empty`() {
        val rows = listOf(row(HomeSection.ContinueWatching, movie), row(HomeSection.NextUp, otherShow))

        assertThat((topPair(rows, merge = false)?.items as HomeItems.Videos).videos).containsExactly(movie)
        assertThat(topPair(listOf(row(HomeSection.NextUp, otherShow)), merge = false)).isNull()
    }

    @Test
    fun `the score is the chosen one, else the other, else none`() {
        assertThat(score(TvCardScore.Critics, 91, 8.04)).isEqualTo("🍅 91%")
        assertThat(score(TvCardScore.Public, 91, 8.04)).isEqualTo("IMDb 8.0")
        assertThat(score(TvCardScore.Critics, null, 8.04)).isEqualTo("IMDb 8.0")
        assertThat(score(TvCardScore.Off, 91, 8.04)).isNull()
        assertThat(score(TvCardScore.Public, null, null)).isNull()
    }
}
