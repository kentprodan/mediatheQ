package io.github.kentprodan.mediatheq.provider.subsonic

import io.github.kentprodan.mediatheq.core.common.IoDispatcher
import io.github.kentprodan.mediatheq.core.common.MqError
import io.github.kentprodan.mediatheq.core.common.MqResult
import io.github.kentprodan.mediatheq.core.model.LyricLine
import io.github.kentprodan.mediatheq.core.model.Lyrics
import io.github.kentprodan.mediatheq.core.model.MediaId
import io.github.kentprodan.mediatheq.core.server.LyricsSource
import io.github.kentprodan.mediatheq.core.server.SignedInServer
import io.github.kentprodan.mediatheq.provider.subsonic.dto.LyricsResponseDto
import io.github.kentprodan.mediatheq.provider.subsonic.dto.StructuredLyricsDto
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import javax.inject.Inject
import kotlin.time.Duration.Companion.milliseconds

/** Lyrics from `getLyricsBySongId` (OpenSubsonic `songLyrics`, #253): synced ones first, else the first entry. */
class SubsonicLyricsSource internal constructor(
    private val http: SubsonicHttp,
) : LyricsSource {
    @Inject
    constructor(
        okHttpClient: OkHttpClient,
        json: Json,
        @IoDispatcher ioDispatcher: CoroutineDispatcher,
    ) : this(SubsonicHttp(okHttpClient, json, ioDispatcher))

    override suspend fun lyrics(
        server: SignedInServer,
        trackId: MediaId,
    ): MqResult<Lyrics?> {
        val id = SubsonicId.raw(trackId, SubsonicId.Song) ?: return MqResult.Success(null)
        val result =
            http.get(server.connection, "getLyricsBySongId", LyricsResponseDto.serializer(), listOf("id" to id)) {
                Found(
                    it.lyricsList
                        ?.structuredLyrics
                        .orEmpty()
                        .pick()
                        ?.toLyrics(),
                )
            }
        // shortcut: a server without songLyrics should answer not found (code 70); others are real errors. Gate on the
        // extension once it is stored per account.
        return when (result) {
            is MqResult.Success -> MqResult.Success(result.value.lyrics)
            is MqResult.Failure -> if (result.error == MqError.NotFound) MqResult.Success(null) else result
        }
    }

    // shortcut: the user's language is not weighed (a file has one entry per language at most); add it when asked.
    private fun List<StructuredLyricsDto>.pick() =
        firstOrNull { it.synced && it.line.isNotEmpty() } ?: firstOrNull { it.line.isNotEmpty() }

    private fun StructuredLyricsDto.toLyrics(): Lyrics =
        Lyrics(
            line.map { line ->
                LyricLine(
                    line.value,
                    line.start?.takeIf { synced }?.let { (it - offset).coerceAtLeast(0).milliseconds },
                )
            },
        )

    /** `map` must not return `null` for "no lyrics": that means an unusable answer. */
    private class Found(
        val lyrics: Lyrics?,
    )
}
