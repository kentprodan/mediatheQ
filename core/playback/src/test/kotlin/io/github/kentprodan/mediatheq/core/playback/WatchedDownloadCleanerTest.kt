package io.github.kentprodan.mediatheq.core.playback

import com.google.common.truth.Truth.assertThat
import io.github.kentprodan.mediatheq.core.data.DownloadOrigin
import io.github.kentprodan.mediatheq.core.data.VideoDownload
import io.github.kentprodan.mediatheq.core.data.WatchedRemoval
import io.github.kentprodan.mediatheq.core.model.DownloadState
import io.github.kentprodan.mediatheq.core.model.MediaId
import io.github.kentprodan.mediatheq.core.model.ServerId
import io.github.kentprodan.mediatheq.core.model.UserData
import io.github.kentprodan.mediatheq.core.model.Video
import io.github.kentprodan.mediatheq.core.model.VideoKind
import io.github.kentprodan.mediatheq.core.testing.FakeDownloadRepository
import io.github.kentprodan.mediatheq.core.testing.FakePlaybackConnection
import io.github.kentprodan.mediatheq.core.testing.FakeVideoPreferencesRepository
import io.github.kentprodan.mediatheq.core.testing.FakeVideoRepository
import io.github.kentprodan.mediatheq.core.testing.TestClock
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes

@OptIn(ExperimentalCoroutinesApi::class)
class WatchedDownloadCleanerTest {
    private val movie = MediaId(ServerId("s"), "m1")
    private val clock = TestClock()
    private val downloads = FakeDownloadRepository()
    private val videos = FakeVideoRepository()
    private val preferences = FakeVideoPreferencesRepository()

    @Test
    fun `with Right away a download goes as soon as its video is watched, not at the next hourly pass (#490)`() =
        runTest {
            val downloaded = clock.now
            downloads.videoDownloads.value =
                listOf(
                    VideoDownload(
                        movie,
                        "Movie",
                        DownloadState.Completed,
                        origins = setOf(DownloadOrigin.Movie(movie)),
                        completedAt = downloaded,
                    ),
                )
            preferences.preferences.value =
                preferences.preferences.value.copy(
                    watchedRemoval = WatchedRemoval.Now,
                    watchedRemovalSince = downloaded - 1.hours,
                )
            videos.movies.value = listOf(Video(movie, VideoKind.Movie, "Movie"))
            val dispatcher = StandardTestDispatcher(testScheduler)
            WatchedDownloadCleaner(
                downloads,
                videos,
                preferences,
                FakePlaybackConnection(),
                clock,
                backgroundScope,
                dispatcher,
            ).start()
            runCurrent()
            assertThat(downloads.videoDownloads.value).hasSize(1)

            clock.now = downloaded + 2.minutes
            videos.movies.value =
                listOf(
                    Video(
                        movie,
                        VideoKind.Movie,
                        "Movie",
                        userData = UserData(played = true, lastPlayedAt = downloaded + 1.minutes),
                    ),
                )
            runCurrent()

            assertThat(downloads.videoDownloads.value).isEmpty()
        }
}
