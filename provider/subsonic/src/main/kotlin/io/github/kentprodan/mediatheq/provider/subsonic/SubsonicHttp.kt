package io.github.kentprodan.mediatheq.provider.subsonic

import io.github.kentprodan.mediatheq.core.common.MqError
import io.github.kentprodan.mediatheq.core.common.MqResult
import io.github.kentprodan.mediatheq.core.server.ServerConnection
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException

/**
 * The one place Subsonic API calls are built, sent and mapped to [MqError] (subsonic skill). Adds `v`, `c` and `f`;
 * credentials are added later by [SubsonicAuthInterceptor] (ADR 0046). GETs are retried on network errors and 5xx.
 */
internal class SubsonicHttp(
    okHttpClient: OkHttpClient,
    val json: Json,
    private val ioDispatcher: CoroutineDispatcher,
) {
    // A redirect would carry the credentials (query or form) to wherever it points, another host too (R6).
    private val client =
        okHttpClient
            .newBuilder()
            .followRedirects(false)
            .followSslRedirects(false)
            .build()

    /**
     * GET `rest/<endpoint>` and parse the `subsonic-response` object with [serializer]; a `failed` status is the error
     * it names (R2), unless [acceptFailed]. Network and server failures are tried again unless [retry] is off (a
     * write that may have landed) (the envelope still says what the server is). [tag], when not null, rides on the request under its own class. [map] returning `null` means an
     * unusable response.
     */
    suspend fun <Dto, R : Any> get(
        connection: ServerConnection,
        endpoint: String,
        serializer: KSerializer<Dto>,
        query: List<Pair<String, String>> = emptyList(),
        tag: Any? = null,
        acceptFailed: Boolean = false,
        retry: Boolean = true,
        map: (Dto) -> R?,
    ): MqResult<R> {
        var attempt = 1
        while (true) {
            val result = send(connection, endpoint, query, tag, acceptFailed, serializer, map)
            val retryable = (result as? MqResult.Failure)?.error.let { it == MqError.Network || it is MqError.Server }
            if (!retry || !retryable || attempt == GET_ATTEMPTS) return result
            delay(RETRY_DELAY_MILLIS * attempt)
            attempt++
        }
    }

    /**
     * GET [url] as raw bytes (covers); the interceptor adds the credentials. A Subsonic error answers 200 with an XML or
     * JSON body instead of an image, so anything but an image is an error.
     */
    suspend fun bytes(url: String): MqResult<ByteArray> {
        val httpUrl = url.toHttpUrlOrNull() ?: return MqResult.Failure(MqError.Client(0, "invalid url"))
        return withContext(ioDispatcher) {
            try {
                client.newCall(Request.Builder().url(httpUrl).build()).execute().use { response ->
                    when {
                        !response.isSuccessful -> MqResult.Failure(httpError(response.code))
                        response.body.contentType()?.type != "image" -> MqResult.Failure(MqError.NotFound)
                        else -> MqResult.Success(response.body.bytes())
                    }
                }
            } catch (_: IOException) {
                MqResult.Failure(MqError.Network)
            }
        }
    }

    private suspend fun <Dto, R : Any> send(
        connection: ServerConnection,
        endpoint: String,
        query: List<Pair<String, String>>,
        tag: Any?,
        acceptFailed: Boolean,
        serializer: KSerializer<Dto>,
        map: (Dto) -> R?,
    ): MqResult<R> {
        val url =
            url(connection, endpoint, query) ?: return MqResult.Failure(MqError.Client(0, "invalid server address"))
        val request =
            Request
                .Builder()
                .url(url)
                .tag(ServerConnection::class, connection)
                .apply { if (tag != null) tag(tag.javaClass, tag) }
                .build()
        return withContext(ioDispatcher) {
            try {
                client.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) return@use MqResult.Failure(httpError(response.code))
                    parse(response.body.string(), endpoint, acceptFailed, serializer, map)
                }
            } catch (_: IOException) {
                MqResult.Failure(MqError.Network)
            } catch (e: SerializationException) {
                MqResult.Failure(MqError.Unknown(e))
            } catch (e: IllegalArgumentException) {
                // kotlinx.serialization reports some malformed JSON this way.
                MqResult.Failure(MqError.Unknown(e))
            }
        }
    }

    private fun <Dto, R : Any> parse(
        body: String,
        endpoint: String,
        acceptFailed: Boolean,
        serializer: KSerializer<Dto>,
        map: (Dto) -> R?,
    ): MqResult<R> {
        val envelope =
            json.parseToJsonElement(body).jsonObject[ENVELOPE] as? JsonObject
                ?: return MqResult.Failure(MqError.Unknown(UnexpectedResponse(endpoint)))
        if (!acceptFailed && envelope["status"]?.jsonPrimitive?.contentOrNull == "failed") {
            val error = envelope["error"] as? JsonObject
            return MqResult.Failure(
                subsonicError(
                    error?.get("code")?.jsonPrimitive?.intOrNull ?: 0,
                    error?.get("message")?.jsonPrimitive?.contentOrNull,
                ),
            )
        }
        val value = map(json.decodeFromJsonElement(serializer, envelope))
        return if (value !=
            null
        ) {
            MqResult.Success(value)
        } else {
            MqResult.Failure(MqError.Unknown(UnexpectedResponse(endpoint)))
        }
    }

    private fun url(
        connection: ServerConnection,
        endpoint: String,
        query: List<Pair<String, String>>,
    ): HttpUrl? =
        connection.baseUrl
            .toHttpUrlOrNull()
            ?.newBuilder()
            ?.addPathSegment("rest")
            ?.addPathSegment(endpoint)
            ?.apply { (STANDARD + query).forEach { (name, value) -> addQueryParameter(name, value) } }
            ?.build()

    private companion object {
        const val ENVELOPE = "subsonic-response"
        const val GET_ATTEMPTS = 3
        const val RETRY_DELAY_MILLIS = 500L
        val STANDARD = listOf("v" to API_VERSION, "c" to CLIENT_NAME, "f" to "json")
    }
}

/** The Subsonic API version the app speaks. */
internal const val API_VERSION = "1.16.1"

/** The `c` parameter: how the app shows on the server's Players page. */
internal const val CLIENT_NAME = "mediatheQ"
