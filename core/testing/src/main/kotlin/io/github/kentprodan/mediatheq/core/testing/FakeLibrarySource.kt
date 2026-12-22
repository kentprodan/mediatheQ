package io.github.kentprodan.mediatheq.core.testing

import io.github.kentprodan.mediatheq.core.common.MqError
import io.github.kentprodan.mediatheq.core.common.MqResult
import io.github.kentprodan.mediatheq.core.model.Album
import io.github.kentprodan.mediatheq.core.model.Artist
import io.github.kentprodan.mediatheq.core.model.Artwork
import io.github.kentprodan.mediatheq.core.model.Chapter
import io.github.kentprodan.mediatheq.core.model.ImageType
import io.github.kentprodan.mediatheq.core.model.MediaId
import io.github.kentprodan.mediatheq.core.model.MediaSegment
import io.github.kentprodan.mediatheq.core.model.Person
import io.github.kentprodan.mediatheq.core.model.PlayerExtras
import io.github.kentprodan.mediatheq.core.model.Playlist
import io.github.kentprodan.mediatheq.core.model.PlaylistEntry
import io.github.kentprodan.mediatheq.core.model.Season
import io.github.kentprodan.mediatheq.core.model.Series
import io.github.kentprodan.mediatheq.core.model.Track
import io.github.kentprodan.mediatheq.core.model.TrickplayInfo
import io.github.kentprodan.mediatheq.core.model.UserData
import io.github.kentprodan.mediatheq.core.model.Video
import io.github.kentprodan.mediatheq.core.model.VideoCollection
import io.github.kentprodan.mediatheq.core.server.LibraryPage
import io.github.kentprodan.mediatheq.core.server.LibrarySource
import io.github.kentprodan.mediatheq.core.server.SignedInServer
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

/**
 * [LibrarySource] over in-memory lists. [calls] records every request as "albums@500"; [failAt] fails the call with
 * that number (1-based) with [failure]; [throwAt] throws [thrown] there instead (a bug, not a server answer);
 * [pauseAt] suspends that call until [resume] completes, ignoring cancellation with [pauseIgnoresCancel] (like a blocking
 * HTTP call already sent); [holdAt] does the same for a second call, until [release].
 */
class FakeLibrarySource : LibrarySource {
    var albumArtists: List<Artist> = emptyList()
    var albums: List<Album> = emptyList()
    var tracks: List<Track> = emptyList()
    var playlists: List<Playlist> = emptyList()
    var entries: Map<MediaId, List<PlaylistEntry>> = emptyMap()
    var movies: List<Video> = emptyList()
    var series: List<Series> = emptyList()
    var seasons: List<Season> = emptyList()
    var episodes: List<Video> = emptyList()
    var collections: List<VideoCollection> = emptyList()
    var collectionItems: Map<MediaId, List<MediaId>> = emptyMap()

    /** Collection item id -> error its items request answers with. */
    var collectionErrors: Map<String, MqError> = emptyMap()

    val calls = mutableListOf<String>()
    var failAt: Int? = null
    var failure: MqError = MqError.Network
    var throwAt: Int? = null
    var thrown: Exception = IllegalStateException("unexpected answer")
    var pauseAt: Int? = null
    var pauseIgnoresCancel = false
    var holdAt: Int? = null
    val held = CompletableDeferred<Unit>()
    val release = CompletableDeferred<Unit>()
    val paused = CompletableDeferred<Unit>()
    val resume = CompletableDeferred<Unit>()

    /** Playlist item id -> error its entries request answers with. */
    var playlistErrors: Map<String, MqError> = emptyMap()

    /** Listings (e.g. "albums") whose reported total is one more than they return, like an item lost between pages. */
    var shortListings: Set<String> = emptySet()

    /** Listings that, like Subsonic's, do not know their size: one more than seen while pages come full (#251). */
    var openEndedListings: Set<String> = emptySet()

    override suspend fun albumArtists(
        server: SignedInServer,
        startIndex: Int,
        limit: Int,
    ) = page("albumArtists", albumArtists, startIndex, limit)

    override suspend fun albums(
        server: SignedInServer,
        startIndex: Int,
        limit: Int,
    ) = page("albums", albums, startIndex, limit)

    override suspend fun tracks(
        server: SignedInServer,
        startIndex: Int,
        limit: Int,
    ) = page("tracks", tracks, startIndex, limit)

    override suspend fun playlists(
        server: SignedInServer,
        startIndex: Int,
        limit: Int,
    ) = page("playlists", playlists, startIndex, limit)

    override suspend fun movies(
        server: SignedInServer,
        startIndex: Int,
        limit: Int,
    ) = page("movies", movies, startIndex, limit)

    override suspend fun series(
        server: SignedInServer,
        startIndex: Int,
        limit: Int,
    ) = page("series", series, startIndex, limit)

    override suspend fun seasons(
        server: SignedInServer,
        startIndex: Int,
        limit: Int,
    ) = page("seasons", seasons, startIndex, limit)

    override suspend fun episodes(
        server: SignedInServer,
        startIndex: Int,
        limit: Int,
    ) = page("episodes", episodes, startIndex, limit)

    override suspend fun collections(
        server: SignedInServer,
        startIndex: Int,
        limit: Int,
    ) = page("collections", collections, startIndex, limit)

    override suspend fun collectionItems(
        server: SignedInServer,
        collectionId: MediaId,
        startIndex: Int,
        limit: Int,
    ): MqResult<LibraryPage<MediaId>> {
        val error = collectionErrors[collectionId.itemId]
        if (error !=
            null
        ) {
            return MqResult.Failure(error).also { calls += "collection:${collectionId.itemId}@$startIndex" }
        }
        return page("collection:${collectionId.itemId}", collectionItems[collectionId].orEmpty(), startIndex, limit)
    }

    /** Answers from [playlists]; a missing one is `NotFound`. Recorded as "playlist:<id>". */
    override suspend fun playlist(
        server: SignedInServer,
        playlistId: MediaId,
    ): MqResult<Playlist> {
        calls += "playlist:${playlistId.itemId}"
        val error = playlistErrors[playlistId.itemId]
        if (error != null) return MqResult.Failure(error)
        return playlists.firstOrNull { it.id == playlistId }?.let { MqResult.Success(it) }
            ?: MqResult.Failure(MqError.NotFound)
    }

    /** `baseUrl|itemId|tag|width`, easy to assert on. */
    override fun imageUrl(
        baseUrl: String,
        artwork: Artwork,
        widthPx: Int,
    ) = "$baseUrl|${artwork.itemId}|${artwork.tag}|$widthPx" +
        if (artwork.type == ImageType.Primary) "" else "|${artwork.type}"

    /** Image requests as "itemId|tag|width"; [imageFailure] makes them fail. */
    val imageCalls = mutableListOf<String>()
    var imageFailure: MqError? = null

    override suspend fun image(
        baseUrl: String,
        artwork: Artwork,
        widthPx: Int,
    ): MqResult<ByteArray> {
        imageCalls += "${artwork.itemId}|${artwork.tag}|$widthPx"
        return imageFailure?.let { MqResult.Failure(it) } ?: MqResult.Success("cover ${artwork.itemId}".toByteArray())
    }

    override suspend fun playlistEntries(
        server: SignedInServer,
        playlistId: MediaId,
        startIndex: Int,
        limit: Int,
    ): MqResult<LibraryPage<PlaylistEntry>> {
        val error = playlistErrors[playlistId.itemId]
        if (error != null) return MqResult.Failure(error).also { calls += "entries:${playlistId.itemId}@$startIndex" }
        return page("entries:${playlistId.itemId}", entries[playlistId].orEmpty(), startIndex, limit)
    }

    private suspend fun <T> page(
        name: String,
        all: List<T>,
        startIndex: Int,
        limit: Int,
    ): MqResult<LibraryPage<T>> {
        calls += "$name@$startIndex"
        if (calls.size == pauseAt) {
            paused.complete(Unit)
            if (pauseIgnoresCancel) withContext(NonCancellable) { resume.await() } else resume.await()
        }
        if (calls.size == holdAt) {
            held.complete(Unit)
            release.await()
        }
        if (calls.size == throwAt) throw thrown
        if (calls.size == failAt) return MqResult.Failure(failure)
        val items = all.drop(startIndex).take(limit)
        val total =
            when (name) {
                in openEndedListings -> startIndex + items.size + if (items.size >= limit) 1 else 0
                in shortListings -> all.size + 1
                else -> all.size
            }
        return MqResult.Success(LibraryPage(items, total))
    }

    /** What [playerExtras] and [segments] answer (#277). */
    var extrasAnswer: MqResult<PlayerExtras> = MqResult.Success(PlayerExtras())
    var segmentsAnswer: MqResult<List<MediaSegment>> = MqResult.Success(emptyList())

    override suspend fun playerExtras(
        server: SignedInServer,
        videoId: MediaId,
    ): MqResult<PlayerExtras> {
        calls += "extras ${videoId.itemId}"
        return extrasAnswer
    }

    override suspend fun segments(
        server: SignedInServer,
        videoId: MediaId,
    ): MqResult<List<MediaSegment>> {
        calls += "segments ${videoId.itemId}"
        return segmentsAnswer
    }

    override fun trickplayTileUrl(
        baseUrl: String,
        videoId: MediaId,
        trickplay: TrickplayInfo,
        index: Int,
    ) = "$baseUrl/trickplay/${videoId.itemId}/${trickplay.width}/$index.jpg"

    override fun chapterImageUrl(
        baseUrl: String,
        videoId: MediaId,
        chapter: Chapter,
        widthPx: Int,
    ) = chapter.imageTag?.let { "$baseUrl/chapter/${videoId.itemId}/${chapter.index}" }

    /** What [resumeVideos] answers. */
    var resumeAnswer: MqResult<Map<MediaId, UserData>> = MqResult.Success(emptyMap())

    /** What [instantMix] answers; every call is recorded as `mix:<seed>@<limit>`. */
    var mixAnswer: MqResult<List<MediaId>> = MqResult.Success(emptyList())

    override suspend fun instantMix(
        server: SignedInServer,
        seed: MediaId,
        limit: Int,
    ): MqResult<List<MediaId>> {
        calls += "mix:${seed.itemId}@$limit"
        return mixAnswer
    }

    /** What [similarAlbums] answers; every call is recorded as `similar:<album>@<limit>`. */
    var similarAnswer: MqResult<List<MediaId>> = MqResult.Success(emptyList())

    /** Item -> its cast and crew; similar videos by item. */
    var people: Map<MediaId, List<Person>> = emptyMap()
    var similarVideos: Map<MediaId, List<MediaId>> = emptyMap()

    /** Search answers by query; a person's items by person. */
    var peopleFound: Map<String, List<Person>> = emptyMap()
    var itemsOfPerson: Map<MediaId, List<MediaId>> = emptyMap()

    override suspend fun searchPeople(
        server: SignedInServer,
        query: String,
        limit: Int,
    ): MqResult<List<Person>> = MqResult.Success(peopleFound[query].orEmpty().take(limit))

    override suspend fun personItems(
        server: SignedInServer,
        personId: MediaId,
    ): MqResult<List<MediaId>> = MqResult.Success(itemsOfPerson[personId].orEmpty())

    override suspend fun people(
        server: SignedInServer,
        itemId: MediaId,
    ): MqResult<List<Person>> = MqResult.Success(people[itemId].orEmpty()).also { calls += "people:${itemId.itemId}" }

    override suspend fun similarVideos(
        server: SignedInServer,
        itemId: MediaId,
        limit: Int,
    ): MqResult<List<MediaId>> =
        MqResult.Success(similarVideos[itemId].orEmpty().take(limit)).also { calls += "similarVideos:${itemId.itemId}" }

    override suspend fun similarAlbums(
        server: SignedInServer,
        albumId: MediaId,
        limit: Int,
    ): MqResult<List<MediaId>> {
        calls += "similar:${albumId.itemId}@$limit"
        return similarAnswer
    }

    /** What [similarArtists] answers. */
    var similarArtistsAnswer: MqResult<List<MediaId>> = MqResult.Success(emptyList())

    override suspend fun similarArtists(
        server: SignedInServer,
        artistId: MediaId,
        limit: Int,
    ): MqResult<List<MediaId>> {
        calls += "similarArtists:${artistId.itemId}@$limit"
        return similarArtistsAnswer
    }

    override suspend fun resumeVideos(
        server: SignedInServer,
        limit: Int,
    ): MqResult<Map<MediaId, UserData>> {
        calls += "resume@$limit"
        return resumeAnswer
    }
}
