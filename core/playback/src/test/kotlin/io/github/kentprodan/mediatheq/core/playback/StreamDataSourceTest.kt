package io.github.kentprodan.mediatheq.core.playback

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSourceUtil
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.CacheWriter
import androidx.media3.datasource.cache.ContentMetadata
import androidx.media3.datasource.cache.ContentMetadataMutations
import androidx.media3.datasource.cache.NoOpCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.test.utils.FakeDataSet
import androidx.media3.test.utils.FakeDataSource
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import io.github.kentprodan.mediatheq.core.common.CONVERTED_DOWNLOAD
import io.github.kentprodan.mediatheq.core.data.StreamingQuality
import io.github.kentprodan.mediatheq.core.data.TrackDownload
import io.github.kentprodan.mediatheq.core.model.DownloadKey
import io.github.kentprodan.mediatheq.core.model.DownloadState
import io.github.kentprodan.mediatheq.core.model.MediaId
import io.github.kentprodan.mediatheq.core.model.PlayMethod
import io.github.kentprodan.mediatheq.core.model.ServerId
import io.github.kentprodan.mediatheq.core.model.SubtitleDelivery
import io.github.kentprodan.mediatheq.core.model.SubtitleMethod
import io.github.kentprodan.mediatheq.core.model.Track
import io.github.kentprodan.mediatheq.core.testing.FakeAudioPreferencesRepository
import io.github.kentprodan.mediatheq.core.testing.FakeDownloadRepository
import io.github.kentprodan.mediatheq.core.testing.FakeNetworkMonitor
import io.github.kentprodan.mediatheq.core.testing.FakePlaybackRepository
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody.Companion.asResponseBody
import okhttp3.ResponseBody.Companion.toResponseBody
import okio.Buffer
import org.junit.After
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.nio.file.Files
import kotlin.time.Duration.Companion.minutes

@UnstableApi
@RunWith(RobolectricTestRunner::class)
class StreamDataSourceTest {
    private val itemId = MediaId(ServerId("server-1"), "t1")
    private val bytes = ByteArray(1_000) { it.toByte() }
    private val repository = FakePlaybackRepository()
    private val network = FakeNetworkMonitor()
    private val audioPreferences = FakeAudioPreferencesRepository()
    private val resolver = StreamResolver(repository, { setOf("audio/flac") }, network, audioPreferences)
    private val downloads = FakeDownloadRepository()

    /** Every request that reaches the network, answered with 10 bytes instead (without a length when [chunked]). */
    private val requests = mutableListOf<Request>()
    private var chunked = false
    private val client =
        OkHttpClient
            .Builder()
            .addInterceptor { chain ->
                requests += chain.request()
                Response
                    .Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .apply { if (!chunked) header("Content-Length", "10") }
                    .body(
                        if (chunked) {
                            Buffer().write(ByteArray(10)).asResponseBody(null, -1)
                        } else {
                            ByteArray(10).toResponseBody()
                        },
                    ).build()
            }.build()
    private val database = StandaloneDatabaseProvider(ApplicationProvider.getApplicationContext())
    private val cache = SimpleCache(Files.createTempDirectory("downloads").toFile(), NoOpCacheEvictor(), database)
    private val streamingCache =
        SimpleCache(
            Files.createTempDirectory("media").toFile(),
            ResizableLruCacheEvictor(gibibytes(2)),
            database,
        )
    private val factory =
        streamDataSourceFactory(client, resolver, downloads, cache, streamingCache, network::isOnline)

    @After
    fun release() {
        cache.release()
        streamingCache.release()
    }

    /** Reads the track to the end the way the player loads it. */
    private fun play(): ByteArray {
        val spec =
            DataSpec
                .Builder()
                .setUri(trackUri(itemId))
                .setFlags(DataSpec.FLAG_DONT_CACHE_IF_LENGTH_UNKNOWN or DataSpec.FLAG_ALLOW_CACHE_FRAGMENTATION)
                .build()
        val source = factory.createDataSource()
        return try {
            DataSourceUtil.readToEnd(source.apply { open(spec) })
        } finally {
            source.close()
        }
    }

    @Test
    fun `replaying a streamed original needs no network, also offline`() {
        play()
        network.online.value = false

        assertThat(play()).hasLength(10)
        assertThat(requests).hasSize(1)
        assertThat(repository.streamRequests).hasSize(1)
        // Reported as a direct play of its own session, not the server stream of the first play.
        assertThat(resolver.current(itemId)?.url).isEmpty()
    }

    @Test
    fun `a converted stream is never kept in the cache`() {
        repository.playMethod = PlayMethod.Transcode
        chunked = true

        play()

        assertThat(streamingCache.cacheSpace).isEqualTo(0)
    }

    @Test
    fun `a partial copy of a file changed on the server is dropped, never mixed with the new one`() {
        play()
        // The cache knows 20 bytes but holds 10: it was cut, and the server now says the file has 10.
        streamingCache.applyContentMetadataMutations(
            originalCacheKey(itemId),
            ContentMetadataMutations().also { ContentMetadataMutations.setContentLength(it, 20) },
        )
        repository.sizeBytes = 10

        assertThat(play()).hasLength(10)
        assertThat(requests).hasSize(2)
    }

    @Test
    fun `a downloaded track plays from the device without the server, also offline`() {
        download()
        network.online.value = false

        val read = DataSourceUtil.readToEnd(factory.createDataSource().apply { open(DataSpec(trackUri(itemId))) })

        assertThat(read).isEqualTo(bytes)
        assertThat(repository.streamRequests).isEmpty()
        assertThat(resolver.current(itemId)?.playSessionId).isNotEmpty()
    }

    @Test
    fun `a converted download plays offline and is known as converted`() {
        download(converted = true)
        network.online.value = false

        factory.createDataSource().open(DataSpec(trackUri(itemId)))

        assertThat(resolver.isConvertedDownload(itemId)).isTrue()
        assertThat(resolver.current(itemId)?.playMethod).isEqualTo(PlayMethod.DirectPlay)
    }

    @Test
    fun `a converted download is known as converted online too`() {
        download(converted = true)

        factory.createDataSource().open(DataSpec(trackUri(itemId)))

        assertThat(resolver.isConvertedDownload(itemId)).isTrue()
        assertThat(repository.streamRequests).isEmpty()
    }

    @Test
    fun `an original download is not converted`() {
        download()

        factory.createDataSource().open(DataSpec(trackUri(itemId)))

        assertThat(resolver.isConvertedDownload(itemId)).isFalse()
    }

    @Test
    fun `a track still downloading streams from the server, never from its partial copy`() {
        download(DownloadState.Downloading(0.5f))

        val read = DataSourceUtil.readToEnd(factory.createDataSource().apply { open(DataSpec(trackUri(itemId))) })

        assertThat(read).hasLength(10)
        assertThat(repository.streamRequests).hasSize(1)
        assertThat(requests.single().url.toString()).isEqualTo("http://nas/${itemId.itemId}")
    }

    @Test
    fun `a download reads the original file of its key, with the auth header`() {
        val source = downloadDataSourceFactory(client, resolver, cache).createDataSource()

        source.open(
            DataSpec
                .Builder()
                .setUri("mediatheq://download")
                .setKey(downloadCacheKey(itemId))
                .build(),
        )

        assertThat(requests.single().url.toString()).isEqualTo("http://nas/${itemId.itemId}")
        assertThat(requests.single().header("Authorization")).isEqualTo("fake")
    }

    private fun openDownload(position: Long = 0) =
        downloadDataSourceFactory(client, resolver, cache).createDataSource().open(
            DataSpec
                .Builder()
                .setUri("mediatheq://download")
                .setKey(downloadCacheKey(itemId))
                .setPosition(position)
                .build(),
        )

    @Test
    fun `a download records whether it is the original or the server's conversion`() {
        openDownload()
        assertThat(cache.isConvertedDownload(downloadCacheKey(itemId))).isFalse()

        repository.playMethod = PlayMethod.Transcode
        openDownload()
        assertThat(cache.isConvertedDownload(downloadCacheKey(itemId))).isTrue()
    }

    @Test
    fun `a converted download records its bitrate (a Subsonic Opus 192 file)`() {
        audioPreferences.preferences.value =
            audioPreferences.preferences.value.copy(downloadQuality = StreamingQuality.Kbps192)
        repository.playMethod = PlayMethod.Transcode

        openDownload()

        assertThat(cache.convertedDownloadKbps(downloadCacheKey(itemId))).isEqualTo(192)
    }

    @Test
    fun `an original download continues where it stopped`() {
        openDownload()

        // The fake server cannot answer from a position; what matters is that the source asks it.
        val failure = runCatching { openDownload(position = 500) }.exceptionOrNull()

        assertThat(failure).isNotInstanceOf(StreamUnavailableException::class.java)
        assertThat(requests).hasSize(2)
    }

    @Test
    fun `a converted download never continues a partial copy, it has to start over`() {
        repository.playMethod = PlayMethod.Transcode

        assertThrows(StreamUnavailableException::class.java) { openDownload(position = 500) }
        assertThat(requests).isEmpty()
    }

    @Test
    fun `an original never continues a copy that began as a conversion`() {
        cache.applyContentMetadataMutations(
            downloadCacheKey(itemId),
            ContentMetadataMutations().set(CONVERTED_DOWNLOAD, 1L),
        )

        assertThrows(StreamUnavailableException::class.java) { openDownload(position = 500) }
        // Refused before asking the server: every automatic retry would open a play session for nothing.
        assertThat(repository.streamRequests).isEmpty()
    }

    @Test
    fun `a converted file of unknown length is complete in the cache with its length, so it seeks offline`() {
        val key = downloadCacheKey(itemId)
        val server = FakeDataSet().apply { newDefaultData().setSimulateUnknownLength(true).appendReadData(bytes) }
        val spec =
            DataSpec
                .Builder()
                .setUri("mediatheq://download")
                .setKey(key)
                .build()

        CacheWriter(CacheDataSource(cache, FakeDataSource(server)), spec, null, null).cache()

        assertThat(cache.isCached(key, 0, bytes.size.toLong())).isTrue()
        assertThat(ContentMetadata.getContentLength(cache.getContentMetadata(key))).isEqualTo(bytes.size.toLong())
    }

    @Test
    fun `a download without a track key fails`() {
        val source = downloadDataSourceFactory(client, resolver, cache).createDataSource()

        assertThrows(
            StreamUnavailableException::class.java,
        ) { source.open(DataSpec(Uri.parse("mediatheq://download"))) }
        assertThat(requests).isEmpty()
    }

    @Test
    fun `a replay after the network turned metered reuses the stream the item started with`() {
        play()
        network.metered = true
        repository.playMethod = PlayMethod.Transcode
        repository.segmented = true

        play()

        assertThat(repository.streamRequests).hasSize(1)
    }

    @Test
    fun `a playlist never reaches the file source, it fails clearly instead`() {
        repository.playMethod = PlayMethod.Transcode
        repository.segmented = true

        assertThrows(StreamUnavailableException::class.java) { play() }
        assertThat(requests).isEmpty()
    }

    @Test
    fun `offline a track that is not downloaded fails without asking the server`() {
        network.online.value = false

        assertThrows(OfflineException::class.java) {
            factory.createDataSource().open(DataSpec(trackUri(itemId)))
        }
        assertThat(repository.streamRequests).isEmpty()
        assertThat(requests).isEmpty()
    }

    @Test
    fun `a downloaded video and its subtitle play from the download cache, never the network`() {
        val video = MediaId(ServerId("server-1"), "v1")
        val subtitle = "WEBVTT 1".toByteArray()

        fun store(
            key: String,
            data: ByteArray,
        ) {
            val spec =
                DataSpec
                    .Builder()
                    .setUri("https://nas/$key")
                    .setKey(key)
                    .build()
            CacheWriter(CacheDataSource(cache, FakeDataSource(FakeDataSet().setData(spec.uri, data))), spec, null, null)
                .cache()
        }
        store(video.toString(), bytes)
        store(DownloadKey.Subtitle(video, 4).toString(), subtitle)
        val local = downloadedVideoDataSource(cache)

        fun read(uri: String): ByteArray {
            val source = local.createDataSource()
            return try {
                DataSourceUtil.readToEnd(source.apply { open(DataSpec(Uri.parse(uri))) })
            } finally {
                source.close()
            }
        }

        assertThat(read(localVideoUri(video))).isEqualTo(bytes)
        assertThat(read(localSubtitleUri(video, 4))).isEqualTo(subtitle)
        // A subtitle that was never downloaded fails instead of asking the server.
        assertThrows(Exception::class.java) { read(localSubtitleUri(video, 5)) }
        assertThat(requests).isEmpty()
        val configuration =
            sideLoadedSubtitles(
                listOf(SubtitleDelivery(4, SubtitleMethod.External, url = localSubtitleUri(video, 4), codec = "vtt")),
                chosen = 4,
            ).single()
        assertThat(configuration.uri.toString()).isEqualTo("mediatheq://sub/$video/4")
        assertThat(configuration.selectionFlags).isEqualTo(C.SELECTION_FLAG_DEFAULT)
    }

    /** What `:core:download` leaves behind: the file under the track's key, and the track in [state]. */
    private fun download(
        state: DownloadState = DownloadState.Completed,
        converted: Boolean = false,
    ) {
        val upstream = FakeDataSource(FakeDataSet().setData(trackUri(itemId), bytes))
        val spec =
            DataSpec
                .Builder()
                .setUri(trackUri(itemId))
                .setKey(downloadCacheKey(itemId))
                .build()
        CacheWriter(CacheDataSource(cache, upstream), spec, null, null).cache()
        if (converted) {
            cache.applyContentMetadataMutations(spec.key!!, ContentMetadataMutations().set(CONVERTED_DOWNLOAD, 1L))
        }
        downloads.downloads.value =
            listOf(TrackDownload(Track(itemId, "Track", emptyList(), 3.minutes), state))
    }
}
