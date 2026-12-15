package io.github.kentprodan.mediatheq.core.data

import com.google.common.truth.Truth.assertThat
import io.github.kentprodan.mediatheq.core.common.AppLog
import io.github.kentprodan.mediatheq.core.common.DEFAULT_DATABASE
import io.github.kentprodan.mediatheq.core.common.MqError
import io.github.kentprodan.mediatheq.core.common.MqResult
import io.github.kentprodan.mediatheq.core.database.entity.AlbumArtistEntity
import io.github.kentprodan.mediatheq.core.database.entity.AlbumArtistStaging
import io.github.kentprodan.mediatheq.core.database.entity.AlbumEntity
import io.github.kentprodan.mediatheq.core.database.entity.AlbumStaging
import io.github.kentprodan.mediatheq.core.database.entity.ArtistEntity
import io.github.kentprodan.mediatheq.core.database.entity.ArtistStaging
import io.github.kentprodan.mediatheq.core.database.entity.SyncStateEntity
import io.github.kentprodan.mediatheq.core.datastore.AccountStore
import io.github.kentprodan.mediatheq.core.datastore.StoredAccount
import io.github.kentprodan.mediatheq.core.datastore.StoredSyncRecord
import io.github.kentprodan.mediatheq.core.model.Album
import io.github.kentprodan.mediatheq.core.model.AppMode
import io.github.kentprodan.mediatheq.core.model.Artist
import io.github.kentprodan.mediatheq.core.model.Genre
import io.github.kentprodan.mediatheq.core.model.MediaId
import io.github.kentprodan.mediatheq.core.model.MediaStreamInfo
import io.github.kentprodan.mediatheq.core.model.Playlist
import io.github.kentprodan.mediatheq.core.model.PlaylistEntry
import io.github.kentprodan.mediatheq.core.model.RecordLabel
import io.github.kentprodan.mediatheq.core.model.Season
import io.github.kentprodan.mediatheq.core.model.Series
import io.github.kentprodan.mediatheq.core.model.ServerId
import io.github.kentprodan.mediatheq.core.model.StreamType
import io.github.kentprodan.mediatheq.core.model.SyncStep
import io.github.kentprodan.mediatheq.core.model.Track
import io.github.kentprodan.mediatheq.core.model.Video
import io.github.kentprodan.mediatheq.core.model.VideoCollection
import io.github.kentprodan.mediatheq.core.model.VideoKind
import io.github.kentprodan.mediatheq.core.server.ServerCapabilities
import io.github.kentprodan.mediatheq.core.testing.FakeAppLog
import io.github.kentprodan.mediatheq.core.testing.FakeAppModeRepository
import io.github.kentprodan.mediatheq.core.testing.FakeDownloadRepository
import io.github.kentprodan.mediatheq.core.testing.FakeLibraryPreferencesRepository
import io.github.kentprodan.mediatheq.core.testing.FakeLibrarySource
import io.github.kentprodan.mediatheq.core.testing.FakeNetworkMonitor
import io.github.kentprodan.mediatheq.core.testing.FakeSessionRepository
import io.github.kentprodan.mediatheq.core.testing.FakeTokenCipher
import io.github.kentprodan.mediatheq.core.testing.FakeUserDataSink
import io.github.kentprodan.mediatheq.core.testing.InMemoryPreferencesDataStore
import io.github.kentprodan.mediatheq.core.testing.TestClock
import io.github.kentprodan.mediatheq.core.testing.inMemoryDatabase
import io.github.kentprodan.mediatheq.core.testing.rows
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import org.junit.After
import org.junit.Test
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

class DefaultLibrarySyncRepositoryTest {
    private val server = ServerId("s")
    private val dispatcher = StandardTestDispatcher()
    private val database = inMemoryDatabase(dispatcher)
    private val preferences = InMemoryPreferencesDataStore()
    private val accountStore = AccountStore(preferences, FakeTokenCipher())
    private val session = FakeSessionRepository()
    private val clock = TestClock()
    private val source = FakeLibrarySource()
    private val library =
        DefaultLibraryRepository(
            database.libraryDao(),
            OfflineFilter(FakeLibraryPreferencesRepository(), FakeNetworkMonitor()) { FakeDownloadRepository() },
        ) { FakeDownloadRepository() }

    private fun id(value: String) = MediaId(server, value)

    private val artist = Artist(id("ar1"), "Subcarpați")

    @After
    fun close() = database.close()

    private fun fillSource(
        trackCount: Int = 1_200,
        albumTitle: String = "Satelit",
    ) {
        source.albumArtists = listOf(artist)
        source.albums =
            listOf(Album(id("al1"), albumTitle, listOf(artist)), Album(id("al2"), "Underground", listOf(artist)))
        source.tracks =
            List(trackCount) {
                Track(
                    id("t$it"),
                    "Track $it",
                    listOf(artist, Artist(id("feat"), "Guest")),
                    Duration.ZERO,
                    albumId = id("al1"),
                )
            }
        source.playlists = listOf(Playlist(id("p1"), "Drum"), Playlist(id("p2"), "Empty"))
        source.entries = mapOf(id("p1") to List(3) { PlaylistEntry("e$it", id("t$it")) })
    }

    private suspend fun signIn() =
        accountStore.save(StoredAccount("http://nas:8096", server, "Home", "user-1", "Ana", accessToken = "token"))

    private val userDataSink = FakeUserDataSink()

    /** Off for the music tests, whose call lists stop at the playlist entries. */
    private var capabilities = ServerCapabilities(video = false)

    /** Both: the capability alone decides whether video syncs, unless a test picks another mode. */
    private val appMode = FakeAppModeRepository(AppMode.Both)

    private fun userData(scope: CoroutineScope) =
        DefaultUserDataRepository(database.userDataDao(), userDataSink, accountStore, session, scope, AppLog.None)

    private fun TestScope.repository(scope: CoroutineScope = backgroundScope) =
        DefaultLibrarySyncRepository(
            source,
            accountStore,
            database.syncDao(),
            session,
            clock,
            scope,
            userData(scope),
            AppLog.None,
            capabilities,
            appMode,
            SyncIdleGate(),
        )

    private suspend fun count(table: String) =
        database
            .rows("SELECT COUNT(*) FROM $table")
            .single()
            .single()
            ?.toInt()

    @Test
    fun `a full sync fills the library, pages in order and records the time`() =
        runTest(dispatcher) {
            fillSource()
            signIn()
            val repository = repository()

            assertThat(repository.sync()).isEqualTo(MqResult.Success(Unit))

            assertThat(source.calls)
                .containsExactly(
                    "albumArtists@0",
                    "albums@0",
                    "tracks@0",
                    "tracks@500",
                    "tracks@1000",
                    "playlists@0",
                    "entries:p1@0",
                    "entries:p2@0",
                ).inOrder()
            assertThat(library.albums().first().map { it.title }).containsExactly("Satelit", "Underground").inOrder()
            assertThat(
                library
                    .albums()
                    .first()
                    .first()
                    .albumArtists,
            ).containsExactly(artist)
            assertThat(count("track")).isEqualTo(1_200)
            assertThat(count("playlist_entry")).isEqualTo(3)
            assertThat(database.rows("SELECT name, is_album_artist FROM artist ORDER BY id"))
                .containsExactly(listOf("Subcarpați", "1"), listOf("Guest", "0"))
            assertThat(repository.status.value).isEqualTo(SyncStatus.Idle(clock.now))
        }

    @Test
    fun `catching up syncs a library never synced or synced over 15 minutes ago, not one synced 14 minutes ago`() =
        runTest(dispatcher) {
            fillSource()
            signIn()
            val repository = repository()
            val syncs = { source.calls.count { it == "albumArtists@0" } }

            repository.catchUp()
            assertThat(syncs()).isEqualTo(1)

            clock.advanceBy(14.minutes)
            repository.catchUp()
            assertThat(syncs()).isEqualTo(1)

            clock.advanceBy(2.minutes)
            repository.catchUp()
            assertThat(syncs()).isEqualTo(2)
        }

    @Test
    fun `listings that do not know their size (subsonic) are read until a short page, each page once`() =
        runTest(dispatcher) {
            fillSource(trackCount = 1_000)
            source.openEndedListings = setOf("albums", "tracks")
            signIn()

            assertThat(repository().sync()).isEqualTo(MqResult.Success(Unit))

            assertThat(source.calls.filter { it.startsWith("albums") || it.startsWith("tracks") })
                .containsExactly("albums@0", "tracks@0", "tracks@500", "tracks@1000")
                .inOrder()
            assertThat(count("track")).isEqualTo(1_000)
            assertThat(count("album")).isEqualTo(2)
        }

    @Test
    fun `a full sync carries the genres of albums and tracks into the library and search`() =
        runTest(dispatcher) {
            fillSource(trackCount = 3)
            val rock = Genre(id("g-rock"), "Rock")
            source.albums = source.albums.map { it.copy(genres = listOf(rock)) }
            source.tracks =
                source.tracks.mapIndexed { i, track -> if (i == 0) track.copy(genres = listOf(rock)) else track }
            signIn()

            assertThat(repository().sync()).isEqualTo(MqResult.Success(Unit))

            val genre = library.genres().first().single()
            assertThat(genre.name).isEqualTo("Rock")
            assertThat(genre.albumCount).isEqualTo(2)
            assertThat(genre.trackCount).isEqualTo(1)
            assertThat(count("album_genre_staging")).isEqualTo(0)
            assertThat(count("track_genre_staging")).isEqualTo(0)
            assertThat(library.search("roc").let { (it as MqResult.Success).value.genres }).containsExactly(genre)
        }

    @Test
    fun `a full sync carries the albums' record labels into the library and search`() =
        runTest(dispatcher) {
            fillSource(trackCount = 10)
            val atlantic = RecordLabel(id("l-atl"), "Atlantic")
            source.albums =
                source.albums.mapIndexed { i, album -> if (i == 0) album.copy(labels = listOf(atlantic)) else album }
            signIn()

            assertThat(repository().sync()).isEqualTo(MqResult.Success(Unit))

            val label = library.recordLabels().first().single()
            assertThat(label.name).isEqualTo("Atlantic")
            assertThat(label.albumCount).isEqualTo(1)
            assertThat(library.labelAlbums(atlantic.id).first().map { it.id }).containsExactly(source.albums[0].id)
            assertThat(count("album_label_staging")).isEqualTo(0)
            assertThat(library.search("atl").let { (it as MqResult.Success).value.labels }).containsExactly(label)
        }

    @Test
    fun `readers keep the old library until the new one is complete`() =
        runTest(dispatcher) {
            fillSource()
            signIn()
            val repository = repository()
            repository.sync()
            fillSource(albumTitle = "Satelit (Deluxe)")
            source.calls.clear()
            source.pauseAt = 4

            val second = async { repository.sync() }
            source.paused.await()
            assertThat(library.albums().first().map { it.title }).contains("Satelit")
            assertThat(repository.status.value).isInstanceOf(SyncStatus.Running::class.java)

            source.resume.complete(Unit)
            second.await()
            assertThat(library.albums().first().map { it.title }).contains("Satelit (Deluxe)")
        }

    @Test
    fun `a sync writes its start, steps and result into the app's log`() =
        runTest(dispatcher) {
            fillSource()
            signIn()
            val log = FakeAppLog()
            val repository =
                DefaultLibrarySyncRepository(
                    source,
                    accountStore,
                    database.syncDao(),
                    session,
                    clock,
                    backgroundScope,
                    userData(backgroundScope),
                    log,
                    capabilities,
                    appMode,
                    SyncIdleGate(),
                )

            repository.sync()
            source.calls.clear()
            source.failAt = 1
            repository.sync()

            assertThat(log.lines.first()).isEqualTo("I Sync: Started")
            assertThat(log.lines).contains("I Sync: Step Albums")
            assertThat(log.lines.filter { it.startsWith("I Sync: Done: ") }).hasSize(1)
            assertThat(log.lines.last()).isEqualTo("W Sync: Failed: Network")
        }

    @Test
    fun `a failure keeps the old library and the checkpoint`() =
        runTest(dispatcher) {
            fillSource()
            signIn()
            val repository = repository()
            repository.sync()
            fillSource(albumTitle = "Changed")
            source.calls.clear()
            source.failAt = 4 // tracks@500

            val result = repository.sync()

            assertThat(result).isEqualTo(MqResult.Failure(MqError.Network))
            assertThat(repository.status.value).isEqualTo(SyncStatus.Failed(MqError.Network, clock.now))
            assertThat(library.albums().first().map { it.title }).contains("Satelit")
            val state = database.syncDao().state()
            assertThat(state?.checkpointStep).isEqualTo("Tracks")
            assertThat(state?.checkpointIndex).isEqualTo(500)
        }

    @Test
    fun `a finished sync records its time, track count and duration`() =
        runTest(dispatcher) {
            fillSource()
            signIn()
            val repository = repository()
            source.pauseAt = 3
            val sync = async { repository.sync() }
            source.paused.await()
            clock.advanceBy(24.seconds)
            source.resume.complete(Unit)
            sync.await()

            val record = StoredSyncRecord(clock.now, null, 1_200, 24.seconds)
            assertThat(accountStore.syncRecords.first()).containsExactly(DEFAULT_DATABASE, record)
        }

    @Test
    fun `a failed sync records its error`() =
        runTest(dispatcher) {
            fillSource()
            signIn()
            source.failAt = 4

            repository().sync()

            val record = StoredSyncRecord(clock.now, MqError.Network, 0, Duration.ZERO)
            assertThat(accountStore.syncRecords.first()).containsExactly(DEFAULT_DATABASE, record)
        }

    @Test
    fun `a record that cannot be written leaves the sync successful`() =
        runTest(dispatcher) {
            fillSource()
            signIn()
            preferences.failingWrites = true

            assertThat(repository().sync()).isEqualTo(MqResult.Success(Unit))
            assertThat(accountStore.syncRecords.first()).isEmpty()
        }

    @Test
    fun `a sync cancelled by signing out leaves no record`() =
        runTest(dispatcher) {
            fillSource()
            signIn()
            val repository = repository()
            source.pauseAt = 3
            repository.start()
            source.paused.await()

            accountStore.clear()
            repository.status.first { it == SyncStatus.Idle(null) }
            source.resume.complete(Unit)
            advanceUntilIdle()

            // Read raw: a record written for a removed account would come back when the same id signs in again.
            assertThat(
                preferences.current
                    .asMap()
                    .keys
                    .map { it.name }
                    .filter { it.startsWith("sync_record") },
            ).isEmpty()
        }

    @Test
    fun `a sync interrupted by process death resumes where it stopped`() =
        runTest(dispatcher) {
            fillSource()
            signIn()
            val firstLife = CoroutineScope(backgroundScope.coroutineContext + Job())
            source.pauseAt = 4
            firstLife.launch { repository(firstLife).sync() }
            source.paused.await()
            firstLife.cancel() // the process dies while tracks@500 is in flight

            val secondSource = FakeLibrarySource()
            val restarted =
                DefaultLibrarySyncRepository(
                    secondSource,
                    accountStore,
                    database.syncDao(),
                    session,
                    clock,
                    backgroundScope,
                    userData(backgroundScope),
                    AppLog.None,
                    capabilities,
                    appMode,
                    SyncIdleGate(),
                )
            secondSource.albumArtists = source.albumArtists
            secondSource.albums = source.albums
            secondSource.tracks = source.tracks
            secondSource.playlists = source.playlists
            secondSource.entries = source.entries

            assertThat(restarted.sync()).isEqualTo(MqResult.Success(Unit))
            assertThat(secondSource.calls.first()).isEqualTo("tracks@500")
            assertThat(count("track")).isEqualTo(1_200)
            assertThat(library.albums().first()).hasSize(2)
        }

    /** R16 on the server: albums credit "other", the album artist list has "listed", both named Satoshi. */
    private fun fillR16Source(into: FakeLibrarySource = source) {
        val credited = Artist(id("other"), "Satoshi")
        into.albumArtists = listOf(Artist(id("listed"), "Satoshi"))
        into.albums = listOf(Album(id("al373"), "+373", listOf(credited)))
        into.tracks = listOf(Track(id("t1"), "Song", listOf(credited), Duration.ZERO, albumId = id("al373")))
    }

    /** The live library as a build before #112 left it: the album linked to the credit-only "other". */
    private suspend fun oldUnmergedLibrary() {
        val dao = database.syncDao()
        dao.stageAlbumArtists(listOf(ArtistStaging(ArtistEntity("s", "listed", "Satoshi", "Satoshi", true))))
        dao.stageCreditedArtists(listOf(ArtistStaging(ArtistEntity("s", "other", "Satoshi", "Satoshi", false))))
        dao.stageAlbums(listOf(AlbumStaging(AlbumEntity("s", "al373", "+373", "+373"))))
        dao.stageAlbumArtistLinks(listOf(AlbumArtistStaging(AlbumArtistEntity("s", "al373", 0, "other"))))
        dao.copyArtists()
        dao.copyAlbums()
        dao.copyAlbumArtists()
        dao.clearStaging()
        dao.saveState(
            SyncStateEntity(
                lastFullSyncAtMillis = clock.now.toEpochMilliseconds(),
                ownerServerId = "s",
                ownerUserId = "user-1",
            ),
        )
    }

    @Test
    fun `R16 a full sync over a library from before the fix merges the same-name artists`() =
        runTest(dispatcher) {
            fillR16Source()
            signIn()
            oldUnmergedLibrary()
            assertThat(library.artistAlbums(id("listed")).first()).isEmpty()

            assertThat(repository().sync()).isEqualTo(MqResult.Success(Unit))

            assertThat(library.albumArtists().first().map { it.id }).containsExactly(id("listed"))
            assertThat(library.artistAlbums(id("listed")).first().map { it.title }).containsExactly("+373")
        }

    @Test
    fun `R16 a sync resumed from pages staged before the restart merges the same-name artists`() =
        runTest(dispatcher) {
            fillR16Source()
            signIn()
            val firstLife = CoroutineScope(backgroundScope.coroutineContext + Job())
            source.pauseAt = 3 // tracks@0: album artists and albums are staged
            firstLife.launch { repository(firstLife).sync() }
            source.paused.await()
            firstLife.cancel()
            val secondSource = FakeLibrarySource().also { fillR16Source(it) }

            val restarted =
                DefaultLibrarySyncRepository(
                    secondSource,
                    accountStore,
                    database.syncDao(),
                    session,
                    clock,
                    backgroundScope,
                    userData(backgroundScope),
                    AppLog.None,
                    capabilities,
                    appMode,
                    SyncIdleGate(),
                )

            assertThat(restarted.sync()).isEqualTo(MqResult.Success(Unit))
            assertThat(secondSource.calls.first()).isEqualTo("tracks@0")
            assertThat(library.albumArtists().first().map { it.id }).containsExactly(id("listed"))
            assertThat(library.artistAlbums(id("listed")).first().map { it.title }).containsExactly("+373")
        }

    @Test
    fun `a checkpoint older than an hour is thrown away`() =
        runTest(dispatcher) {
            fillSource()
            signIn()
            val repository = repository()
            source.failAt = 4
            repository.sync()
            source.failAt = null
            source.calls.clear()
            clock.advanceBy(2.hours)

            repository.sync()

            assertThat(source.calls.first()).isEqualTo("albumArtists@0")
        }

    @Test
    fun `a 401 signs out once and is not retried`() =
        runTest(dispatcher) {
            fillSource()
            signIn()
            source.failAt = 1
            source.failure = MqError.Unauthorized

            val result = repository().sync()

            assertThat(result).isEqualTo(MqResult.Failure(MqError.Unauthorized))
            assertThat(source.calls).hasSize(1)
            assertThat(session.session.value).isEqualTo(SessionState.LoggedOut(LogoutReason.SessionExpired))
        }

    @Test
    fun `two triggers at once run a single sync`() =
        runTest(dispatcher) {
            fillSource(trackCount = 10)
            signIn()
            val repository = repository()
            source.pauseAt = 1

            val first = async { repository.sync() }
            source.paused.await()
            val second = async { repository.sync() }
            yield()
            source.resume.complete(Unit)

            assertThat(first.await()).isEqualTo(MqResult.Success(Unit))
            assertThat(second.await()).isEqualTo(MqResult.Success(Unit))
            assertThat(source.calls.count { it == "albumArtists@0" }).isEqualTo(1)
        }

    @Test
    fun `a sync shows as running while its first request is still out`() =
        runTest(dispatcher) {
            fillSource(trackCount = 10)
            signIn()
            val repository = repository()
            source.pauseAt = 1

            val sync = async { repository.sync() }
            source.paused.await()

            assertThat(repository.status.value).isEqualTo(SyncStatus.Running(SyncStep.AlbumArtists, 0, 0))
            source.resume.complete(Unit)
            sync.await()
        }

    @Test
    fun `a resumed sync shows as running at its checkpoint while the first request is still out`() =
        runTest(dispatcher) {
            fillSource()
            signIn()
            val firstLife = CoroutineScope(backgroundScope.coroutineContext + Job())
            source.pauseAt = 4 // tracks@500
            firstLife.launch { repository(firstLife).sync() }
            source.paused.await()
            firstLife.cancel()
            source.calls.clear()
            source.pauseAt = null
            source.holdAt = 1
            val repository = repository()

            val sync = async { repository.sync() }
            source.held.await()

            assertThat(source.calls).containsExactly("tracks@500")
            assertThat(repository.status.value).isEqualTo(SyncStatus.Running(SyncStep.Tracks, 500, 0))
            source.release.complete(Unit)
            sync.await()
        }

    @Test
    fun `signing in starts the first sync`() =
        runTest(dispatcher) {
            fillSource(trackCount = 10)
            val repository = repository()
            repository.start()

            signIn()

            repository.status.first { it is SyncStatus.Idle && it.lastSyncedAt != null }
            assertThat(count("track")).isEqualTo(10)
        }

    @Test
    fun `a sync is due when never done, resumable, or over a day old`() =
        runTest(dispatcher) {
            val repository = repository()
            val account = "s" to "user-1"
            val dao = database.syncDao()
            assertThat(repository.isDue(account)).isTrue()

            dao.saveState(SyncStateEntity(lastFullSyncAtMillis = (clock.now - 23.hours).toEpochMilliseconds()))
            assertThat(repository.isDue(account)).isFalse()

            dao.saveState(SyncStateEntity(lastFullSyncAtMillis = (clock.now - 25.hours).toEpochMilliseconds()))
            assertThat(repository.isDue(account)).isTrue()

            val recent = (clock.now - 1.hours).toEpochMilliseconds()
            dao.saveState(
                SyncStateEntity(
                    lastFullSyncAtMillis = recent,
                    checkpointServerId = "s",
                    checkpointUserId = "user-1",
                    checkpointStartedAtMillis = recent,
                    checkpointStep = "Tracks",
                    checkpointIndex = 500,
                ),
            )
            assertThat(repository.isDue(account)).isTrue()
            assertThat(repository.isDue("s" to "someone-else")).isFalse()
        }

    @Test
    fun `adding another account beside the active one keeps the library`() =
        runTest(dispatcher) {
            fillSource(trackCount = 10)
            signIn()
            val repository = repository()
            repository.start()
            repository.status.first { it is SyncStatus.Idle && it.lastSyncedAt != null }
            val tracks = count("track")

            accountStore.save(
                StoredAccount("https://office.org", ServerId("other"), "Office", "u2", "Bo", "t2", "mediatheq-2.db"),
            )
            advanceUntilIdle()

            assertThat(tracks).isGreaterThan(0)
            assertThat(count("track")).isEqualTo(tracks)
        }

    @Test
    fun `signing out wipes the library, also a sync in flight`() =
        runTest(dispatcher) {
            fillSource()
            signIn()
            val repository = repository()
            source.pauseAt = 3
            repository.start()
            source.paused.await()

            accountStore.clear()
            repository.status.first { it == SyncStatus.Idle(null) }
            source.resume.complete(Unit)
            advanceUntilIdle()

            listOf("artist", "album", "track", "playlist_entry", "track_staging", "search", "sync_state").forEach {
                assertThat(count(it)).isEqualTo(0)
            }
            assertThat(repository.status.value).isEqualTo(SyncStatus.Idle(null))
        }

    @Test
    fun `R51 an unexpected failure in a sync does not stop the account watch, so signing out still wipes`() =
        runTest(dispatcher) {
            fillSource()
            signIn()
            val repository = repository()
            source.throwAt = 4
            repository.start()
            val failed = repository.status.first { it is SyncStatus.Failed } as SyncStatus.Failed
            assertThat(failed.error).isInstanceOf(MqError.Unknown::class.java)
            assertThat(count("track_staging")).isGreaterThan(0)

            accountStore.clear()
            repository.status.first { it == SyncStatus.Idle(null) }
            advanceUntilIdle()

            ALL_TABLES.forEach { assertThat(count(it)).isEqualTo(0) }
        }

    @Test
    fun `R51 a caller waiting on a sync that signing out cancels gets a failure, not a cancellation`() =
        runTest(dispatcher) {
            fillSource()
            signIn()
            val repository = repository()
            source.pauseAt = 3
            repository.start()
            source.paused.await()
            // Like live sync's loop: a cancellation thrown at it would end it for the app's lifetime.
            val waiting = async { runCatching { repository.sync() } }
            runCurrent()

            accountStore.clear()
            repository.status.first { it == SyncStatus.Idle(null) }
            source.resume.complete(Unit)
            advanceUntilIdle()

            assertThat(waiting.await().getOrNull()).isEqualTo(MqResult.Failure(MqError.Unauthorized))
        }

    @Test
    fun `R51 signing out and in again while a request is under way never mixes the two syncs`() =
        runTest(dispatcher) {
            fillSource()
            signIn()
            val repository = repository()
            // The fourth request (tracks@500) is a blocking HTTP call already sent: cancelling does not stop it.
            source.pauseAt = 4
            source.pauseIgnoresCancel = true
            // The next request (whichever sync makes it) waits too, so the wipe lands while a sync is mid-way.
            source.holdAt = 5
            repository.start()
            source.paused.await()

            accountStore.clear()
            runCurrent()
            signIn()
            val second = async { repository.sync() }
            runCurrent()
            source.resume.complete(Unit)
            runCurrent()
            source.release.complete(Unit)
            advanceUntilIdle()

            assertThat(second.await()).isEqualTo(MqResult.Success(Unit))
            assertThat(count("track")).isEqualTo(1_200)
            assertThat(count("album")).isEqualTo(2)
            STAGING_TABLES.forEach { assertThat(count(it)).isEqualTo(0) }
        }

    @Test
    fun `a playlist that is gone or hidden is kept empty and does not block the sync`() =
        runTest(dispatcher) {
            fillSource(trackCount = 10)
            source.playlistErrors = mapOf("p1" to MqError.NotFound)
            signIn()

            assertThat(repository().sync()).isEqualTo(MqResult.Success(Unit))
            assertThat(count("playlist")).isEqualTo(2)
            assertThat(count("playlist_entry")).isEqualTo(0)
        }

    @Test
    fun `a long playlist is read page by page`() =
        runTest(dispatcher) {
            fillSource(trackCount = 600)
            source.entries = mapOf(id("p1") to List(600) { PlaylistEntry("e$it", id("t$it")) })
            signIn()

            repository().sync()

            assertThat(source.calls).containsAtLeast("entries:p1@0", "entries:p1@500").inOrder()
            assertThat(database.rows("SELECT MAX(position), COUNT(*) FROM playlist_entry"))
                .containsExactly(listOf("599", "600"))
        }

    @Test
    fun `a sync interrupted during playlist entries resumes at that playlist`() =
        runTest(dispatcher) {
            fillSource(trackCount = 10)
            signIn()
            val firstLife = CoroutineScope(backgroundScope.coroutineContext + Job())
            source.pauseAt = 6 // albumArtists, albums, tracks, playlists, entries:p1, then entries:p2
            firstLife.launch { repository(firstLife).sync() }
            source.paused.await()
            firstLife.cancel()
            source.calls.clear()
            source.pauseAt = null

            repository().sync()

            assertThat(source.calls).containsExactly("entries:p2@0")
            assertThat(count("playlist_entry")).isEqualTo(3)
        }

    @Test
    fun `an empty library syncs to an empty library`() =
        runTest(dispatcher) {
            signIn()
            val repository = repository()

            assertThat(repository.sync()).isEqualTo(MqResult.Success(Unit))
            assertThat(count("album")).isEqualTo(0)
            assertThat(repository.status.value).isEqualTo(SyncStatus.Idle(clock.now))
        }

    @Test
    fun `a step that came back short is fetched once more`() =
        runTest(dispatcher) {
            fillSource(trackCount = 10)
            source.shortListings = setOf("albums")
            signIn()

            assertThat(repository().sync()).isEqualTo(MqResult.Success(Unit))
            assertThat(source.calls.count { it == "albums@0" }).isEqualTo(2)
            assertThat(count("album")).isEqualTo(2)
        }

    @Test
    fun `a step fetched once more drops the genre and label links staged by its first pass`() =
        runTest(dispatcher) {
            fillSource(trackCount = 10)
            source.albums =
                source.albums.map {
                    it.copy(genres = listOf(Genre(id("g-rock"), "Rock")), labels = listOf(RecordLabel(id("l-a"), "A")))
                }
            source.shortListings = setOf("albums")
            source.pauseAt = 2 // the first albums@0, already holding Rock
            signIn()
            val sync = backgroundScope.async { repository().sync() }
            source.paused.await()
            source.albums =
                source.albums.map {
                    it.copy(genres = listOf(Genre(id("g-jazz"), "Jazz")), labels = listOf(RecordLabel(id("l-b"), "B")))
                }
            source.resume.complete(Unit)

            assertThat(sync.await()).isEqualTo(MqResult.Success(Unit))
            assertThat(source.calls.count { it == "albums@0" }).isEqualTo(2)
            assertThat(library.genres().first().map { it.name }).containsExactly("Jazz")
            assertThat(library.recordLabels().first().map { it.name }).containsExactly("B")
        }

    @Test
    fun `a checkpoint with an unknown step starts over instead of crashing`() =
        runTest(dispatcher) {
            fillSource(trackCount = 10)
            signIn()
            database.syncDao().saveState(
                SyncStateEntity(
                    checkpointServerId = "s",
                    checkpointUserId = "user-1",
                    checkpointStartedAtMillis = clock.now.toEpochMilliseconds(),
                    checkpointStep = "RenamedStep",
                ),
            )

            assertThat(repository().sync()).isEqualTo(MqResult.Success(Unit))
            assertThat(source.calls.first()).isEqualTo("albumArtists@0")
        }

    @Test
    fun `another account never sees the previous library`() =
        runTest(dispatcher) {
            fillSource(trackCount = 10)
            signIn()
            val repository = repository()
            repository.sync()
            source.tracks = source.tracks.take(3)
            source.calls.clear()
            repository.start()

            accountStore.save(
                StoredAccount("http://nas:8096", server, "Home", "user-2", "Bob", accessToken = "token-2"),
            )

            repository.status.first { it is SyncStatus.Idle && source.calls.isNotEmpty() }
            assertThat(count("track")).isEqualTo(3)
            assertThat(database.syncDao().state()?.ownerUserId).isEqualTo("user-2")
        }

    @Test
    fun `a 401 during an automatic sync signs out with session expired and wipes the library`() =
        runTest(dispatcher) {
            fillSource(trackCount = 10)
            signIn()
            val sessions =
                DefaultSessionRepository(
                    {
                        io.github.kentprodan.mediatheq.core.testing
                            .FakeAuthSource()
                    },
                    accountStore,
                    io.github.kentprodan.mediatheq.core.testing
                        .FakeAccountDatabases(),
                    {},
                    io.github.kentprodan.mediatheq.core.testing
                        .FakeQueueRepository(),
                    dispatcher,
                    AppLog.None,
                )
            val repository =
                DefaultLibrarySyncRepository(
                    source,
                    accountStore,
                    database.syncDao(),
                    sessions,
                    clock,
                    backgroundScope,
                    userData(backgroundScope),
                    AppLog.None,
                    capabilities,
                    appMode,
                    SyncIdleGate(),
                )
            source.failAt = 3
            source.failure = MqError.Unauthorized

            repository.start()

            sessions.session.first { it == SessionState.LoggedOut(LogoutReason.SessionExpired) }
            repository.status.first { it == SyncStatus.Idle(null) }
            assertThat(count("track_staging")).isEqualTo(0)
            assertThat(count("sync_state")).isEqualTo(0)
        }

    private fun fillVideos() {
        val audio = MediaStreamInfo(1, StreamType.Audio, "eac3", "eng")
        source.movies = listOf(Video(id("m1"), VideoKind.Movie, "Moșoi", streams = listOf(audio)))
        source.series = listOf(Series(id("sr1"), "Show"))
        source.seasons = listOf(Season(id("se1"), id("sr1"), "Season 1", 1))
        source.episodes =
            List(600) {
                Video(id("e$it"), VideoKind.Episode, "Episode $it", seriesId = id("sr1"), seasonId = id("se1"))
            }
    }

    @Test
    fun `collections and their items are synced after the episodes, a gone collection keeps no items`() =
        runTest(dispatcher) {
            fillSource(trackCount = 3)
            fillVideos()
            source.collections =
                listOf(VideoCollection(id("c1"), "Alien Collection"), VideoCollection(id("c2"), "Gone"))
            source.collectionItems = mapOf(id("c1") to listOf(id("m1"), id("sr1")))
            source.collectionErrors = mapOf("c2" to MqError.NotFound)
            capabilities = ServerCapabilities(video = true)
            signIn()

            assertThat(repository().sync()).isEqualTo(MqResult.Success(Unit))

            assertThat(source.calls.dropWhile { !it.startsWith("collections") })
                .containsExactly("collections@0", "collection:c1@0", "collection:c2@0")
                .inOrder()
            assertThat(count("video_collection")).isEqualTo(2)
            assertThat(count("video_collection_item")).isEqualTo(2)
            assertThat(count("video_collection_staging")).isEqualTo(0)
        }

    @Test
    fun `with video the sync fetches movies, series, seasons and episodes after the music and swaps them in`() =
        runTest(dispatcher) {
            fillSource(trackCount = 3)
            fillVideos()
            capabilities = ServerCapabilities(video = true)
            signIn()

            assertThat(repository().sync()).isEqualTo(MqResult.Success(Unit))

            assertThat(source.calls.dropWhile { !it.startsWith("movies") })
                .containsExactly("movies@0", "series@0", "seasons@0", "episodes@0", "episodes@500", "collections@0")
                .inOrder()
            assertThat(count("video")).isEqualTo(601)
            assertThat(count("series")).isEqualTo(1)
            assertThat(count("season")).isEqualTo(1)
            assertThat(database.rows("SELECT video_id, codec FROM video_stream")).containsExactly(listOf("m1", "eac3"))
            assertThat(database.videoDao().searchVideos("mosoi*", "movie", 10, true, emptyList()).map { it.id })
                .containsExactly("m1")
            assertThat(count("track")).isEqualTo(3)
        }

    @Test
    fun `without video the sync never asks for videos`() =
        runTest(dispatcher) {
            fillSource(trackCount = 3)
            fillVideos()
            signIn()

            assertThat(repository().sync()).isEqualTo(MqResult.Success(Unit))

            assertThat(source.calls.filter { it.startsWith("movies") || it.startsWith("episodes") }).isEmpty()
            assertThat(count("video")).isEqualTo(0)
        }

    @Test
    fun `a sync stopped in the episodes resumes there, and a second sync changes nothing`() =
        runTest(dispatcher) {
            fillSource(trackCount = 3)
            fillVideos()
            capabilities = ServerCapabilities(video = true)
            signIn()
            val repository = repository()
            source.failAt = 11 // episodes@500, after 6 music calls, movies, series, seasons and episodes@0

            assertThat(repository.sync()).isInstanceOf(MqResult.Failure::class.java)
            source.calls.clear()
            source.failAt = null
            assertThat(repository.sync()).isEqualTo(MqResult.Success(Unit))

            assertThat(source.calls).containsExactly("episodes@500", "collections@0")
            assertThat(count("video")).isEqualTo(601)
            val before = database.rows("SELECT id, title FROM video ORDER BY id")
            assertThat(repository.sync()).isEqualTo(MqResult.Success(Unit))
            assertThat(database.rows("SELECT id, title FROM video ORDER BY id")).isEqualTo(before)
        }

    @Test
    fun `a sync stopped at the first movie page resumes there, without the playlist entries again`() =
        runTest(dispatcher) {
            fillSource(trackCount = 3)
            fillVideos()
            capabilities = ServerCapabilities(video = true)
            signIn()
            val repository = repository()
            source.failAt = 7 // movies@0, after the 6 music calls

            assertThat(repository.sync()).isInstanceOf(MqResult.Failure::class.java)
            source.calls.clear()
            source.failAt = null
            assertThat(repository.sync()).isEqualTo(MqResult.Success(Unit))

            assertThat(source.calls)
                .containsExactly("movies@0", "series@0", "seasons@0", "episodes@0", "episodes@500", "collections@0")
                .inOrder()
            assertThat(count("playlist_entry")).isEqualTo(3)
        }

    @Test
    fun `an episode lost between pages is fetched again from the start of its step`() =
        runTest(dispatcher) {
            fillSource(trackCount = 3)
            fillVideos()
            capabilities = ServerCapabilities(video = true)
            source.shortListings = setOf("episodes")
            signIn()

            assertThat(repository().sync()).isEqualTo(MqResult.Success(Unit))

            assertThat(source.calls.filter { it.startsWith("episodes") })
                .containsExactly("episodes@0", "episodes@500", "episodes@0", "episodes@500")
                .inOrder()
            assertThat(count("video")).isEqualTo(601)
        }

    @Test
    fun `Video mode fetches only the video steps and keeps the music library`() =
        runTest(dispatcher) {
            fillSource(trackCount = 3)
            fillVideos()
            capabilities = ServerCapabilities(video = true)
            signIn()
            val repository = repository()
            repository.sync()
            source.calls.clear()
            appMode.stored.value = AppMode.Video

            assertThat(repository.sync()).isEqualTo(MqResult.Success(Unit))

            assertThat(source.calls)
                .containsExactly("movies@0", "series@0", "seasons@0", "episodes@0", "episodes@500", "collections@0")
                .inOrder()
            assertThat(count("track")).isEqualTo(3)
            assertThat(count("playlist_entry")).isEqualTo(3)
            assertThat(count("search")).isGreaterThan(601)
        }

    @Test
    fun `Music mode on a video server skips the video steps and keeps the videos`() =
        runTest(dispatcher) {
            fillSource(trackCount = 3)
            fillVideos()
            capabilities = ServerCapabilities(video = true)
            signIn()
            val repository = repository()
            repository.sync()
            source.calls.clear()
            appMode.stored.value = AppMode.Music

            assertThat(repository.sync()).isEqualTo(MqResult.Success(Unit))

            assertThat(source.calls.filter { it.startsWith("movies") || it.startsWith("episodes") }).isEmpty()
            assertThat(count("video")).isEqualTo(601)
        }

    @Test
    fun `a Video-mode checkpoint is not resumed in Both, so the music is fetched again and kept`() =
        runTest(dispatcher) {
            fillSource(trackCount = 3)
            fillVideos()
            capabilities = ServerCapabilities(video = true)
            signIn()
            val repository = repository()
            appMode.stored.value = AppMode.Video
            source.failAt = 4 // episodes@500

            assertThat(repository.sync()).isInstanceOf(MqResult.Failure::class.java)
            source.calls.clear()
            source.failAt = null
            appMode.stored.value = AppMode.Both
            assertThat(repository.sync()).isEqualTo(MqResult.Success(Unit))

            assertThat(source.calls.first()).isEqualTo("albumArtists@0")
            assertThat(count("track")).isEqualTo(3)
            assertThat(count("video")).isEqualTo(601)
        }

    @Test
    fun `turning on a kind never synced syncs it, a synced one does nothing`() =
        runTest(dispatcher) {
            fillSource(trackCount = 3)
            fillVideos()
            capabilities = ServerCapabilities(video = true)
            signIn()
            val repository = repository()
            appMode.stored.value = AppMode.Music
            repository.sync()
            source.calls.clear()

            repository.syncNewKinds(AppMode.Music)
            assertThat(source.calls).isEmpty()

            appMode.stored.value = AppMode.Both
            repository.syncNewKinds(AppMode.Both)
            assertThat(count("video")).isEqualTo(601)
            source.calls.clear()

            repository.syncNewKinds(AppMode.Both)
            assertThat(source.calls).isEmpty()
        }

    @Test
    fun `without video capability turning on video syncs nothing`() =
        runTest(dispatcher) {
            fillSource(trackCount = 3)
            signIn()
            val repository = repository()
            repository.sync()
            source.calls.clear()

            repository.syncNewKinds(AppMode.Both)

            assertThat(source.calls).isEmpty()
        }

    @Test
    fun `an install from before the app mode counts its music as synced`() =
        runTest(dispatcher) {
            fillSource(trackCount = 3)
            signIn()
            val repository = repository()
            repository.sync()
            // Only row 0, as an install from before ADR 0051 left it.
            val dao = database.syncDao()
            val state = dao.state()!!
            dao.clearState()
            dao.saveState(state)
            source.calls.clear()

            repository.syncNewKinds(AppMode.Music)

            assertThat(source.calls).isEmpty()
        }

    @Test
    fun `a music sync running when Video is picked is stopped, and only the videos are fetched`() =
        runTest(dispatcher) {
            fillSource(trackCount = 3)
            fillVideos()
            capabilities = ServerCapabilities(video = true)
            signIn()
            val repository = repository()
            appMode.stored.value = AppMode.Music
            source.holdAt = 2 // albums@0
            val first = async { repository.sync() }
            source.held.await()

            appMode.stored.value = AppMode.Video
            repository.syncNewKinds(AppMode.Video)

            assertThat(first.await()).isInstanceOf(MqResult.Failure::class.java)
            assertThat(source.calls.drop(2))
                .containsExactly("movies@0", "series@0", "seasons@0", "episodes@0", "episodes@500", "collections@0")
                .inOrder()
            assertThat(count("track")).isEqualTo(0)
            assertThat(count("video")).isEqualTo(601)
        }

    @Test
    fun `music left out of the mode for days is due again when the mode brings it back`() =
        runTest(dispatcher) {
            fillSource(trackCount = 3)
            fillVideos()
            capabilities = ServerCapabilities(video = true)
            signIn()
            val repository = repository()
            repository.sync()
            appMode.stored.value = AppMode.Video
            clock.advanceBy(2.days)
            repository.sync()
            assertThat(repository.isDue("s" to "user-1")).isFalse()
            source.calls.clear()

            appMode.stored.value = AppMode.Both

            assertThat(repository.isDue("s" to "user-1")).isTrue()
            repository.syncNewKinds(AppMode.Both)
            assertThat(source.calls.first()).isEqualTo("albumArtists@0")
        }
}

private val STAGING_TABLES =
    listOf(
        "artist_staging",
        "album_staging",
        "album_artist_staging",
        "track_staging",
        "track_artist_staging",
        "playlist_staging",
        "playlist_entry_staging",
        "video_staging",
        "video_stream_staging",
        "series_staging",
        "season_staging",
    )

/** Every library table a sign-out empties (issue #51). */
private val ALL_TABLES =
    STAGING_TABLES +
        listOf(
            "artist",
            "album",
            "album_artist",
            "track",
            "track_artist",
            "playlist",
            "playlist_entry",
            "video",
            "video_stream",
            "series",
            "season",
            "search",
            "sync_state",
        )
