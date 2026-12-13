package io.github.kentprodan.mediatheq.core.data

import com.google.common.truth.Truth.assertThat
import io.github.kentprodan.mediatheq.core.common.AppLog
import io.github.kentprodan.mediatheq.core.common.MqError
import io.github.kentprodan.mediatheq.core.common.MqResult
import io.github.kentprodan.mediatheq.core.database.entity.SeasonEntity
import io.github.kentprodan.mediatheq.core.database.entity.SeasonStaging
import io.github.kentprodan.mediatheq.core.database.entity.SeriesStaging
import io.github.kentprodan.mediatheq.core.database.entity.UserDataColumns
import io.github.kentprodan.mediatheq.core.database.entity.VideoStaging
import io.github.kentprodan.mediatheq.core.database.entity.VideoStreamStaging
import io.github.kentprodan.mediatheq.core.database.entity.VideoUserColumns
import io.github.kentprodan.mediatheq.core.datastore.AccountStore
import io.github.kentprodan.mediatheq.core.datastore.StoredAccount
import io.github.kentprodan.mediatheq.core.model.Artwork
import io.github.kentprodan.mediatheq.core.model.Chapter
import io.github.kentprodan.mediatheq.core.model.DownloadState
import io.github.kentprodan.mediatheq.core.model.ImageType
import io.github.kentprodan.mediatheq.core.model.MediaId
import io.github.kentprodan.mediatheq.core.model.MediaSegment
import io.github.kentprodan.mediatheq.core.model.MediaStreamInfo
import io.github.kentprodan.mediatheq.core.model.PlayerExtras
import io.github.kentprodan.mediatheq.core.model.SegmentType
import io.github.kentprodan.mediatheq.core.model.Series
import io.github.kentprodan.mediatheq.core.model.ServerId
import io.github.kentprodan.mediatheq.core.model.StreamType
import io.github.kentprodan.mediatheq.core.model.TrickplayInfo
import io.github.kentprodan.mediatheq.core.model.UserData
import io.github.kentprodan.mediatheq.core.model.Video
import io.github.kentprodan.mediatheq.core.model.VideoFormat
import io.github.kentprodan.mediatheq.core.model.VideoKind
import io.github.kentprodan.mediatheq.core.model.VideoRange
import io.github.kentprodan.mediatheq.core.server.ServerCapabilities
import io.github.kentprodan.mediatheq.core.testing.FakeDownloadRepository
import io.github.kentprodan.mediatheq.core.testing.FakeLibraryPreferencesRepository
import io.github.kentprodan.mediatheq.core.testing.FakeLibrarySource
import io.github.kentprodan.mediatheq.core.testing.FakeNetworkMonitor
import io.github.kentprodan.mediatheq.core.testing.FakePlaybackSource
import io.github.kentprodan.mediatheq.core.testing.FakeSessionRepository
import io.github.kentprodan.mediatheq.core.testing.FakeTokenCipher
import io.github.kentprodan.mediatheq.core.testing.FakeUserDataSink
import io.github.kentprodan.mediatheq.core.testing.InMemoryPreferencesDataStore
import io.github.kentprodan.mediatheq.core.testing.inMemoryDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Test
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

class DefaultVideoRepositoryTest {
    private val database = inMemoryDatabase()
    private val preferences = FakeLibraryPreferencesRepository()
    private val accountStore = AccountStore(InMemoryPreferencesDataStore(), FakeTokenCipher())
    private val source = FakeLibrarySource()
    private val downloads = FakeDownloadRepository()
    private val repository =
        DefaultVideoRepository(
            database.videoDao(),
            OfflineFilter(preferences, FakeNetworkMonitor()) { downloads },
            ServerCapabilities(video = true),
            source,
            accountStore,
            DefaultUserDataRepository(
                database.userDataDao(),
                FakeUserDataSink(),
                accountStore,
                FakeSessionRepository(),
                CoroutineScope(Dispatchers.Unconfined),
                AppLog.None,
            ),
            FakePlaybackSource(),
        )
    private val server = ServerId("s")

    private fun id(value: String) = MediaId(server, value)

    @After
    fun close() = database.close()

    private val movie =
        Video(
            id("m1"),
            VideoKind.Movie,
            "Moșoi",
            year = 2020,
            duration = 90.minutes,
            genres = listOf("Comedy", "Drama"),
            studios = listOf("Legendary", "Warner Bros."),
            logo = Artwork("m1", "l1", "hash", ImageType.Logo),
            thumb = Artwork("m1", "t1", null, ImageType.Thumb),
            format = VideoFormat("hevc", 3840, 2160, VideoRange.DolbyVision, 20_000),
            userData = UserData(played = false, playbackPosition = 12.minutes, playedPercentage = 13.3),
        )

    private suspend fun library() {
        val dao = database.syncDao()
        dao.stageVideos(
            listOf(
                movie,
                Video(id("m2"), VideoKind.Movie, "Alpha", year = 2024, userData = UserData(played = true)),
                Video(id("e1"), VideoKind.Episode, "Pilot", seriesId = id("sr1"), seasonId = id("se1")),
            ).map { VideoStaging(it.toEntity()) },
        )
        dao.stageVideoStreams(
            movie
                .copy(streams = listOf(MediaStreamInfo(3, StreamType.Subtitle, "subrip", "eng", isExternal = true)))
                .streamRows()
                .map(::VideoStreamStaging),
        )
        dao.stageSeries(
            listOf(
                SeriesStaging(
                    Series(
                        id("sr1"),
                        "Show",
                        studios = listOf("HBO"),
                        logo = Artwork("sr1", "sl1", null, ImageType.Logo),
                        thumb = Artwork("sr1", "st1", null, ImageType.Thumb),
                        userData = UserData(unplayedCount = 5),
                    ).toEntity(),
                ),
            ),
        )
        dao.stageSeasons(listOf(SeasonStaging(SeasonEntity("s", "se1", "sr1", "Season 1", 1))))
        dao.swap(1, "s", "u")
    }

    @Test
    fun `a movie keeps every field through the database`() =
        runTest {
            library()

            assertThat(repository.video(id("m1")).first()).isEqualTo(movie)
            assertThat(repository.series(id("sr1")).first()?.studios).containsExactly("HBO")
            assertThat(
                repository.series(id("sr1")).first()?.logo,
            ).isEqualTo(Artwork("sr1", "sl1", null, ImageType.Logo))
            assertThat(
                repository.series(id("sr1")).first()?.thumb,
            ).isEqualTo(Artwork("sr1", "st1", null, ImageType.Thumb))
            assertThat(
                repository
                    .streams(id("m1"))
                    .first()
                    .single()
                    .isExternal,
            ).isTrue()
        }

    @Test
    fun `lists sort and filter, counts follow`() =
        runTest {
            library()

            assertThat(repository.movies(VideoSort.Name, unwatched = false).first().map { it.title })
                .containsExactly("Alpha", "Moșoi")
                .inOrder()
            assertThat(
                repository.movies(VideoSort.Year, unwatched = true).first().map { it.title },
            ).containsExactly("Moșoi")
            assertThat(
                repository
                    .series(VideoSort.Name, unwatched = false)
                    .first()
                    .single()
                    .userData.unplayedCount,
            ).isEqualTo(5)
            assertThat(repository.movieCount.first()).isEqualTo(2)
            assertThat(repository.seriesCount.first()).isEqualTo(1)
            assertThat(repository.seasons(id("sr1")).first().map { it.id }).containsExactly(id("se1"))
            assertThat(repository.episodes(id("se1")).first().map { it.id }).containsExactly(id("e1"))
            assertThat(repository.series(id("sr1")).first()?.title).isEqualTo("Show")
        }

    @Test
    fun `offline mode lists no videos, since none is downloaded yet`() =
        runTest {
            library()
            preferences.setOfflineMode(true)

            assertThat(repository.movies(VideoSort.Name, unwatched = false).first()).isEmpty()
            assertThat(repository.movieCount.first()).isEqualTo(0)
            assertThat(repository.seriesCount.first()).isEqualTo(0)
        }

    @Test
    fun `offline mode lists the downloaded movie, and the series and season of a downloaded episode`() =
        runTest {
            library()
            downloads.downloadVideos(
                listOf(VideoToDownload(movie.id, movie.title), VideoToDownload(id("e1"), "Pilot")),
                DownloadOrigin.Single,
            )
            downloads.videoDownloads.value =
                downloads.videoDownloads.value.map { it.copy(state = DownloadState.Completed) }
            preferences.setOfflineMode(true)

            assertThat(
                repository.movies(VideoSort.Name, unwatched = false).first().map { it.id },
            ).containsExactly(movie.id)
            assertThat(repository.seriesCount.first()).isEqualTo(1)
            assertThat(repository.seasons(id("sr1")).first().map { it.id }).containsExactly(id("se1"))
            assertThat(repository.episodes(id("se1")).first().map { it.id }).containsExactly(id("e1"))
        }

    @Test
    fun `search finds movies, series and episodes without diacritics, offline only downloaded ones`() =
        runTest {
            library()

            val online = (repository.search("mosoi", 10) as MqResult.Success).value
            assertThat(online.movies.map { it.id }).containsExactly(id("m1"))
            assertThat((repository.search("show", 10) as MqResult.Success).value.series.map { it.id })
                .containsExactly(id("sr1"))
            assertThat((repository.search("pil", 10) as MqResult.Success).value.episodes.map { it.id })
                .containsExactly(id("e1"))
            // Typed FTS syntax is plain text.
            assertThat(repository.search("\"-mosoi", 10)).isInstanceOf(MqResult.Success::class.java)
            assertThat((repository.search("  ", 10) as MqResult.Success).value.isEmpty()).isTrue()

            downloads.downloadVideos(listOf(VideoToDownload(id("e1"), "Pilot")), DownloadOrigin.Single)
            downloads.videoDownloads.value =
                downloads.videoDownloads.value.map { it.copy(state = DownloadState.Completed) }
            preferences.setOfflineMode(true)

            assertThat((repository.search("mosoi", 10) as MqResult.Success).value.isEmpty()).isTrue()
            assertThat((repository.search("show", 10) as MqResult.Success).value.series.map { it.id })
                .containsExactly(id("sr1"))
        }

    @Test
    fun `offline, the next episode is the next downloaded one`() =
        runTest {
            fun episode(
                value: String,
                number: Int,
            ) = Video(
                id(value),
                VideoKind.Episode,
                value,
                seriesId = id("sr1"),
                seasonId = id("se1"),
                seasonNumber = 1,
                episodeNumber = number,
            )
            database.syncDao().stageVideos(
                listOf(episode("e1", 1), episode("e2", 2), episode("e3", 3)).map { VideoStaging(it.toEntity()) },
            )
            database.syncDao().stageSeries(listOf(SeriesStaging(Series(id("sr1"), "Show").toEntity())))
            database.syncDao().stageSeasons(listOf(SeasonStaging(SeasonEntity("s", "se1", "sr1", "Season 1", 1))))
            database.syncDao().swap(1, "s", "u")
            // Offline the playing episode is a downloaded one too.
            downloads.downloadVideos(
                listOf(VideoToDownload(id("e1"), "e1"), VideoToDownload(id("e3"), "e3")),
                DownloadOrigin.Single,
            )
            downloads.videoDownloads.value =
                downloads.videoDownloads.value.map { it.copy(state = DownloadState.Completed) }

            assertThat(repository.nextEpisode(id("e1"))?.id).isEqualTo(id("e2"))
            preferences.setOfflineMode(true)
            assertThat(repository.nextEpisode(id("e1"))?.id).isEqualTo(id("e3"))
        }

    @Test
    fun `refreshing Continue watching writes the server's resume points into the rows`() =
        runTest {
            database.syncDao().stageVideos(listOf(VideoStaging(movie.toEntity())))
            database.syncDao().swap(1, "s", "user-1")
            accountStore.save(StoredAccount("http://nas:8096", server, "Home", "user-1", "Ana", accessToken = "token"))
            source.resumeAnswer =
                MqResult.Success(
                    mapOf(
                        movie.id to UserData(playbackPosition = 20.minutes, playedPercentage = 20.0),
                        id("unknown") to UserData(playbackPosition = 5.minutes),
                    ),
                )

            repository.refreshResume()

            val watching = repository.continueWatching(20).first()
            assertThat(watching.map { it.id }).containsExactly(movie.id)
            assertThat(watching.single().userData.playbackPosition).isEqualTo(20.minutes)
        }

    @Test
    fun `extras and segments are asked once per session, a failure is asked again, offline asks nothing`() =
        runTest {
            accountStore.save(StoredAccount("http://nas:8096", server, "Home", "user-1", "Ana", accessToken = "token"))
            val intro = MediaSegment(SegmentType.Intro, 0.minutes, 1.minutes)
            source.extrasAnswer = MqResult.Failure(MqError.Network)
            assertThat(repository.playerExtras(movie.id)).isEqualTo(PlayerExtras())
            source.extrasAnswer = MqResult.Success(PlayerExtras(listOf(Chapter(0, 0.minutes, "One"))))
            source.segmentsAnswer = MqResult.Success(listOf(intro))

            repeat(2) {
                assertThat(repository.playerExtras(movie.id).chapters).hasSize(1)
                assertThat(repository.segments(movie.id)).containsExactly(intro)
            }

            assertThat(source.calls.filter { it.startsWith("extras") }).hasSize(2)
            assertThat(source.calls.filter { it.startsWith("segments") }).hasSize(1)
            preferences.setOfflineMode(true)
            assertThat(repository.segments(id("other"))).isEmpty()
            assertThat(source.calls.filter { it == "segments other" }).isEmpty()
        }

    @Test
    fun `the tiles' and chapter pictures' addresses are filled, the tiles with the login header`() =
        runTest {
            accountStore.save(StoredAccount("http://nas:8096", server, "Home", "user-1", "Ana", accessToken = "token"))
            val tiles = TrickplayInfo("s", 320, 180, 10, 10, 250, 10.seconds)
            source.extrasAnswer =
                MqResult.Success(PlayerExtras(listOf(Chapter(0, 0.minutes, "One", imageTag = "t")), tiles))

            val extras = repository.playerExtras(movie.id)

            assertThat(extras.trickplay!!.tileUrls).hasSize(3)
            assertThat(extras.trickplay!!.tileUrls.first()).startsWith("http://nas:8096/")
            assertThat(extras.trickplay!!.headers).isNotEmpty()
            assertThat(extras.chapters.single().imageUrl).isNotNull()
        }

    @Test
    fun `a watched movie started again is in Continue watching`() =
        runTest {
            val again =
                movie.toEntity().copy(
                    userData = UserDataColumns(played = true, playCount = 8),
                    videoUser = VideoUserColumns(positionMillis = 720_000),
                )
            database.syncDao().stageVideos(listOf(VideoStaging(again)))
            database.syncDao().swap(1, "s", "user-1")

            assertThat(repository.continueWatching(20).first().map { it.id }).containsExactly(movie.id)
        }

    @Test
    fun `a movie no longer halfway on the server leaves Continue watching`() =
        runTest {
            database.syncDao().stageVideos(
                listOf(VideoStaging(movie.toEntity().copy(videoUser = VideoUserColumns(positionMillis = 600_000)))),
            )
            database.syncDao().swap(1, "s", "user-1")
            accountStore.save(StoredAccount("http://nas:8096", server, "Home", "user-1", "Ana", accessToken = "token"))
            assertThat(repository.continueWatching(20).first()).hasSize(1)
            source.resumeAnswer = MqResult.Success(emptyMap())

            repository.refreshResume()

            assertThat(repository.continueWatching(20).first()).isEmpty()
        }
}
