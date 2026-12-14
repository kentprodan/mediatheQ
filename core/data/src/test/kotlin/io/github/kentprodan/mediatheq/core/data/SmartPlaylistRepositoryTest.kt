package io.github.kentprodan.mediatheq.core.data

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import io.github.kentprodan.mediatheq.core.database.entity.AlbumArtistEntity
import io.github.kentprodan.mediatheq.core.database.entity.AlbumArtistStaging
import io.github.kentprodan.mediatheq.core.database.entity.AlbumEntity
import io.github.kentprodan.mediatheq.core.database.entity.AlbumGenreEntity
import io.github.kentprodan.mediatheq.core.database.entity.AlbumGenreStaging
import io.github.kentprodan.mediatheq.core.database.entity.AlbumLabelEntity
import io.github.kentprodan.mediatheq.core.database.entity.AlbumLabelStaging
import io.github.kentprodan.mediatheq.core.database.entity.AlbumStaging
import io.github.kentprodan.mediatheq.core.database.entity.ArtistEntity
import io.github.kentprodan.mediatheq.core.database.entity.ArtistStaging
import io.github.kentprodan.mediatheq.core.database.entity.TrackArtistEntity
import io.github.kentprodan.mediatheq.core.database.entity.TrackArtistStaging
import io.github.kentprodan.mediatheq.core.database.entity.TrackEntity
import io.github.kentprodan.mediatheq.core.database.entity.TrackGenreEntity
import io.github.kentprodan.mediatheq.core.database.entity.TrackGenreStaging
import io.github.kentprodan.mediatheq.core.database.entity.TrackStaging
import io.github.kentprodan.mediatheq.core.database.entity.UserDataColumns
import io.github.kentprodan.mediatheq.core.model.MediaId
import io.github.kentprodan.mediatheq.core.model.ServerId
import io.github.kentprodan.mediatheq.core.model.SmartField
import io.github.kentprodan.mediatheq.core.model.SmartLimit
import io.github.kentprodan.mediatheq.core.model.SmartLimitUnit
import io.github.kentprodan.mediatheq.core.model.SmartMatch
import io.github.kentprodan.mediatheq.core.model.SmartOp
import io.github.kentprodan.mediatheq.core.model.SmartPlaylist
import io.github.kentprodan.mediatheq.core.model.SmartRule
import io.github.kentprodan.mediatheq.core.model.SmartSort
import io.github.kentprodan.mediatheq.core.testing.FakeDownloadRepository
import io.github.kentprodan.mediatheq.core.testing.FakeLibraryPreferencesRepository
import io.github.kentprodan.mediatheq.core.testing.FakeNetworkMonitor
import io.github.kentprodan.mediatheq.core.testing.FakePlaylistRepository
import io.github.kentprodan.mediatheq.core.testing.TestClock
import io.github.kentprodan.mediatheq.core.testing.inMemoryDatabase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Test
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

/**
 * Smart playlists (#695) on a small library:
 * - al1 "First" (1999, 4 stars, Sub Pop, Rock) by Ada: t1 "Alpha" (Ada) and t2 "Beta" (Ada feat. Bob);
 * - al2 "Second" (2015, unrated, Jazz) by Bob: t3 "Gam_ma" with no track artist.
 */
class SmartPlaylistRepositoryTest {
    private val database = inMemoryDatabase()
    private val now = Instant.fromEpochSeconds(0) + 1000.days
    private val serverPlaylists = FakePlaylistRepository().apply { addAppends = true }

    private val repository =
        DefaultSmartPlaylistRepository(
            database.smartPlaylistDao(),
            TestClock(now),
            OfflineFilter(FakeLibraryPreferencesRepository(), FakeNetworkMonitor()) { FakeDownloadRepository() },
            serverPlaylists,
        )

    @After
    fun close() = database.close()

    private fun ago(days: Int) = (now - days.days).toEpochMilliseconds()

    private suspend fun library(extra: List<TrackEntity> = emptyList()) {
        val sync = database.syncDao()
        sync.stageAlbumArtists(
            listOf(ArtistEntity("s", "ar1", "Ada", "Ada", true), ArtistEntity("s", "ar2", "Bob", "Bob", true))
                .map(::ArtistStaging),
        )
        sync.stageAlbums(
            listOf(
                AlbumEntity("s", "al1", "First", "First", year = 1999, userData = UserDataColumns(rating = 8.0)),
                AlbumEntity("s", "al2", "Second", "Second", year = 2015),
            ).map(::AlbumStaging),
        )
        sync.stageAlbumArtistLinks(
            listOf(AlbumArtistEntity("s", "al1", 0, "ar1"), AlbumArtistEntity("s", "al2", 0, "ar2"))
                .map(::AlbumArtistStaging),
        )
        sync.stageTracks(
            (
                listOf(
                    TrackEntity(
                        "s",
                        "t1",
                        "Alpha",
                        "Alpha",
                        albumId = "al1",
                        albumTitle = "First",
                        durationMillis = 200_000,
                        dateAddedMillis = ago(100),
                        codec = "flac",
                        sampleRateHz = 96_000,
                        bitDepth = 24,
                        spatialFormat = "DolbyAtmos",
                        sizeBytes = 600_000_000,
                        userData =
                            UserDataColumns(
                                isFavorite = true,
                                rating = 10.0,
                                playCount = 10,
                                lastPlayedAtMillis = ago(2),
                            ),
                    ),
                    TrackEntity(
                        "s",
                        "t2",
                        "Beta",
                        "Beta",
                        albumId = "al1",
                        albumTitle = "First",
                        durationMillis = 300_000,
                        dateAddedMillis = ago(1),
                        codec = "mp3",
                        sampleRateHz = 44_100,
                        bitDepth = 16,
                        sizeBytes = 500_000_000,
                    ),
                    TrackEntity(
                        "s",
                        "t3",
                        "Gam_ma",
                        "Gam_ma",
                        albumId = "al2",
                        albumTitle = "Second",
                        durationMillis = 100_000,
                        dateAddedMillis = ago(400),
                        codec = "flac",
                        sampleRateHz = 44_100,
                        bitDepth = 16,
                        sizeBytes = 300_000_000,
                        userData = UserDataColumns(rating = 6.0, playCount = 3, lastPlayedAtMillis = ago(40)),
                    ),
                ) + extra
            ).map(::TrackStaging),
        )
        sync.stageTrackArtistLinks(
            listOf(
                TrackArtistEntity("s", "t1", 0, "ar1"),
                TrackArtistEntity("s", "t2", 0, "ar1"),
                TrackArtistEntity("s", "t2", 1, "ar2"),
            ).map(::TrackArtistStaging),
        )
        sync.stageAlbumGenreLinks(
            listOf(AlbumGenreEntity("s", "al1", "g1", "Rock"), AlbumGenreEntity("s", "al2", "g2", "Jazz"))
                .map(::AlbumGenreStaging),
        )
        sync.stageTrackGenreLinks(listOf(TrackGenreEntity("s", "t3", "g3", "Bebop")).map(::TrackGenreStaging))
        sync.stageAlbumLabelLinks(listOf(AlbumLabelEntity("s", "al1", "l1", "Sub Pop")).map(::AlbumLabelStaging))
        sync.swap(1, "s", "user-1")
    }

    private suspend fun matches(
        vararg rules: SmartRule,
        match: SmartMatch = SmartMatch.All,
    ): Set<String> =
        repository.refresh(repository.save(SmartPlaylist(name = "x", match = match, rules = rules.toList()))).toSet()

    private fun rule(
        field: SmartField,
        op: SmartOp,
        vararg values: String,
    ) = SmartRule(field, op, values.toList())

    @Test
    fun `each field and operator matches its tracks`() =
        runTest {
            library()
            val cases =
                listOf(
                    rule(SmartField.Title, SmartOp.Is, "alpha") to setOf("t1"),
                    rule(SmartField.Title, SmartOp.IsNot, "Alpha") to setOf("t2", "t3"),
                    // '_' is a letter here, not a wildcard.
                    rule(SmartField.Title, SmartOp.Contains, "m_m") to setOf("t3"),
                    rule(SmartField.Title, SmartOp.Contains, "a_p") to emptySet(),
                    rule(SmartField.Title, SmartOp.StartsWith, "be") to setOf("t2"),
                    rule(SmartField.Album, SmartOp.Is, "Second") to setOf("t3"),
                    // Featuring and the album artist count.
                    rule(SmartField.Artist, SmartOp.Is, "Bob") to setOf("t2", "t3"),
                    rule(SmartField.Artist, SmartOp.IsNot, "Bob") to setOf("t1"),
                    rule(SmartField.Artist, SmartOp.Contains, "ad") to setOf("t1", "t2"),
                    // The track's genres and its album's.
                    rule(SmartField.Genre, SmartOp.Is, "rock") to setOf("t1", "t2"),
                    rule(SmartField.Genre, SmartOp.Is, "Bebop") to setOf("t3"),
                    rule(SmartField.Genre, SmartOp.IsNot, "Jazz") to setOf("t1", "t2"),
                    rule(SmartField.Genre, SmartOp.OneOf, "Bebop", "Rock") to setOf("t1", "t2", "t3"),
                    rule(SmartField.Label, SmartOp.Is, "Sub Pop") to setOf("t1", "t2"),
                    rule(SmartField.Label, SmartOp.IsNot, "Sub Pop") to setOf("t3"),
                    rule(SmartField.Year, SmartOp.Between, "2020", "2010") to setOf("t3"),
                    rule(SmartField.Year, SmartOp.Less, "2000") to setOf("t1", "t2"),
                    rule(SmartField.Duration, SmartOp.Greater, "250") to setOf("t2"),
                    rule(SmartField.Plays, SmartOp.Greater, "2") to setOf("t1", "t3"),
                    rule(SmartField.Plays, SmartOp.Less, "1") to setOf("t2"),
                    rule(SmartField.LastPlayed, SmartOp.InLast, "30") to setOf("t1"),
                    // Never played is not played in the last 30 days.
                    rule(SmartField.LastPlayed, SmartOp.NotInLast, "30") to setOf("t2", "t3"),
                    rule(SmartField.Added, SmartOp.InLast, "200") to setOf("t1", "t2"),
                    rule(SmartField.Added, SmartOp.NotInLast, "200") to setOf("t3"),
                    rule(SmartField.Favorite, SmartOp.Yes) to setOf("t1"),
                    rule(SmartField.Favorite, SmartOp.No) to setOf("t2", "t3"),
                    rule(SmartField.TrackStars, SmartOp.AtLeast, "3") to setOf("t1", "t3"),
                    rule(SmartField.TrackStars, SmartOp.Greater, "3") to setOf("t1"),
                    rule(SmartField.TrackStars, SmartOp.Equal, "3") to setOf("t3"),
                    rule(SmartField.TrackStars, SmartOp.AtMost, "3") to setOf("t3"),
                    rule(SmartField.TrackStars, SmartOp.Unrated) to setOf("t2"),
                    // Album stars never stand in for a track's own.
                    rule(SmartField.AlbumStars, SmartOp.AtLeast, "4") to setOf("t1", "t2"),
                    rule(SmartField.AlbumStars, SmartOp.Unrated) to setOf("t3"),
                    rule(SmartField.Codec, SmartOp.Is, "FLAC") to setOf("t1", "t3"),
                    rule(SmartField.BitDepth, SmartOp.Greater, "16") to setOf("t1"),
                    rule(SmartField.SampleRate, SmartOp.Between, "44100", "48000") to setOf("t2", "t3"),
                    rule(SmartField.Atmos, SmartOp.Yes) to setOf("t1"),
                    rule(SmartField.Atmos, SmartOp.No) to setOf("t2", "t3"),
                    // A rule that cannot be read is left out: every track.
                    rule(SmartField.Year, SmartOp.Greater, "soon") to setOf("t1", "t2", "t3"),
                )
            cases.forEach { (rule, expected) ->
                assertWithMessage("$rule").that(matches(rule)).isEqualTo(expected)
            }
        }

    @Test
    fun `all needs every rule, any one of them`() =
        runTest {
            library()
            val flac = rule(SmartField.Codec, SmartOp.Is, "flac")
            val favorite = rule(SmartField.Favorite, SmartOp.Yes)
            val beta = rule(SmartField.Title, SmartOp.Is, "Beta")

            assertThat(matches(flac, favorite)).containsExactly("t1")
            assertThat(matches(favorite, beta, match = SmartMatch.Any)).containsExactly("t1", "t2")
        }

    @Test
    fun `the sort orders the tracks and the limit cuts them by count, hours or size`() =
        runTest {
            library()

            suspend fun ordered(playlist: SmartPlaylist) = repository.refresh(repository.save(playlist))

            assertThat(ordered(SmartPlaylist(name = "p", sort = SmartSort.Plays, descending = true)))
                .containsExactly("t1", "t3", "t2")
                .inOrder()
            assertThat(ordered(SmartPlaylist(name = "a", sort = SmartSort.Added, descending = true)))
                .containsExactly("t2", "t1", "t3")
                .inOrder()
            assertThat(ordered(SmartPlaylist(name = "y", sort = SmartSort.Year)))
                .containsExactly("t1", "t2", "t3")
                .inOrder()
            // Unrated last when the best come first.
            assertThat(ordered(SmartPlaylist(name = "r", sort = SmartSort.TrackStars, descending = true)))
                .containsExactly("t1", "t3", "t2")
                .inOrder()
            // t3 has no track artist: its sort name is empty, first.
            assertThat(ordered(SmartPlaylist(name = "ar", sort = SmartSort.Artist)).first()).isEqualTo("t3")
            assertThat(
                ordered(
                    SmartPlaylist(name = "n", sort = SmartSort.Title, limit = SmartLimit(SmartLimitUnit.Tracks, 2)),
                ),
            ).containsExactly("t1", "t2")
                .inOrder()
            // 200 s + 300 s fit in under 10 minutes, not the third.
            assertThat(
                ordered(SmartPlaylist(name = "h", sort = SmartSort.Title, limit = SmartLimit(SmartLimitUnit.Hours, 0))),
            ).isEmpty()
            assertThat(
                ordered(
                    SmartPlaylist(name = "g", sort = SmartSort.Title, limit = SmartLimit(SmartLimitUnit.Gigabytes, 1)),
                ),
            ).containsExactly("t1")
        }

    @Test
    fun `a random order stays put across refreshes and a newly matching track goes last`() =
        runTest {
            library()
            val id = repository.save(SmartPlaylist(name = "mix"))
            val first = repository.refresh(id)
            assertThat(first).containsExactly("t1", "t2", "t3")
            assertThat(repository.refresh(id)).isEqualTo(first)

            library(listOf(TrackEntity("s", "t4", "Delta", "Delta", albumId = "al2")))

            val second = repository.refresh(id)
            assertThat(second.take(3)).isEqualTo(first)
            assertThat(second.last()).isEqualTo("t4")
        }

    @Test
    fun `the server copy is created once, follows renames, and turns off with a notice when deleted on the server`() =
        runTest {
            library()
            val id =
                repository.save(
                    SmartPlaylist(
                        name = "x",
                        sort = SmartSort.Title,
                        rules = listOf(rule(SmartField.Codec, SmartOp.Is, "flac")),
                    ),
                )
            val copy = MediaId(ServerId("s"), "server-copy")
            serverPlaylists.createdId = copy

            repository.setServerCopy(id, on = true)
            repository.setServerCopy(id, on = true)
            repository.rename(id, "Lossless")

            assertThat(serverPlaylists.calls.filter { it.startsWith("create") || it.startsWith("rename") })
                .containsExactly("create:x", "rename:server-copy:Lossless")
            assertThat(
                serverPlaylists.items.value[copy]!!.map {
                    it.track.title
                },
            ).isEqualTo(repository.tracks(id).first().map { it.id.itemId })
            serverPlaylists.gone += copy
            repository.refresh(id)
            assertThat(repository.playlist(id).first()!!.serverCopy).isNull()
            assertThat(repository.playlist(id).first()!!.serverCopyLost).isTrue()
            repository.answerServerCopyLost(id, recreate = false)
            assertThat(repository.playlist(id).first()!!.serverCopyLost).isFalse()
        }

    @Test
    fun `the page reads the stored tracks in order, the editor counts without storing, rename keeps the rules`() =
        runTest {
            library()
            val playlist =
                SmartPlaylist(
                    name = "x",
                    sort = SmartSort.Title,
                    rules = listOf(rule(SmartField.Codec, SmartOp.Is, "flac")),
                )
            val id = repository.save(playlist)

            assertThat(repository.tracks(id).first().map { it.title }).containsExactly("Alpha", "Gam_ma").inOrder()
            assertThat(repository.count(playlist.copy(rules = emptyList()))).isEqualTo(3)
            repository.rename(id, "Lossless")
            assertThat(repository.playlist(id).first()).isEqualTo(playlist.copy(id = id, name = "Lossless"))
        }

    @Test
    fun `the rules survive storage and an unknown rule from a later version is left out`() {
        val playlist =
            SmartPlaylist(
                name = "x",
                match = SmartMatch.Any,
                rules = listOf(rule(SmartField.Genre, SmartOp.OneOf, "Rock", "Jazz")),
                sort = SmartSort.LastPlayed,
                descending = true,
                limit = SmartLimit(SmartLimitUnit.Hours, 3),
            )
        assertThat(smartPlaylist(playlist.toJson())).isEqualTo(playlist.copy(name = ""))

        val later = """{"rules":[{"field":"Mood","op":"Is","values":["calm"]},{"field":"Favorite","op":"Yes"}]}"""
        assertThat(smartPlaylist(later).rules).containsExactly(SmartRule(SmartField.Favorite, SmartOp.Yes))
    }
}
