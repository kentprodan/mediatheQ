package io.github.kentprodan.mediatheq.provider.github

import io.github.kentprodan.mediatheq.core.common.MqError
import io.github.kentprodan.mediatheq.core.common.MqResult
import io.github.kentprodan.mediatheq.core.model.AppRelease
import io.github.kentprodan.mediatheq.core.server.AppReleaseSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import javax.inject.Inject

/**
 * The repository's latest release (`releases/latest`, drafts and pre-releases left out); 404 = none yet. One request,
 * no retry: the next start asks again. The plain OkHttp client, so no media server token goes along.
 */
internal class GitHubReleaseSource(
    private val client: OkHttpClient,
    private val base: HttpUrl,
) : AppReleaseSource {
    @Inject
    constructor(client: OkHttpClient) : this(client, "https://api.github.com/".toHttpUrl())

    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun latest(): MqResult<AppRelease?> =
        withContext(Dispatchers.IO) {
            try {
                val request =
                    Request
                        .Builder()
                        .url(base.newBuilder().addPathSegments("repos/$REPOSITORY/releases/latest").build())
                        .header("Accept", "application/vnd.github+json")
                        .header("User-Agent", "mediatheQ")
                        .build()
                client.newCall(request).execute().use { response ->
                    when {
                        response.isSuccessful -> {
                            val release =
                                runCatching { json.decodeFromString<GitHubRelease>(response.body.string()) }
                                    .getOrNull()
                            MqResult.Success(
                                release?.let { AppRelease(it.tag.removePrefix("v"), it.page) },
                            )
                        }

                        response.code == NOT_FOUND -> {
                            MqResult.Success(null)
                        }

                        response.code >= SERVER_ERROR -> {
                            MqResult.Failure(MqError.Server(response.code))
                        }

                        else -> {
                            MqResult.Failure(MqError.Client(response.code, null))
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: IOException) {
                MqResult.Failure(MqError.Network)
            }
        }

    private companion object {
        const val REPOSITORY = "kentprodan/mediatheQ"
        const val NOT_FOUND = 404
        const val SERVER_ERROR = 500
    }
}

@Serializable
internal data class GitHubRelease(
    @SerialName("tag_name") val tag: String,
    @SerialName("html_url") val page: String,
)
