package io.github.kentprodan.mediatheq.provider.subsonic

import io.github.kentprodan.mediatheq.core.server.ServerConnection
import okhttp3.FormBody
import okhttp3.HttpUrl
import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response
import javax.inject.Inject

/**
 * The only code that writes Subsonic credentials (ADR 0046, R1): adds `u`, `t`, `s` (or `apiKey`) to `rest/` requests
 * of a signed-in server, at request time, so no URL the app keeps, logs or caches holds them. API calls of
 * [SubsonicHttp] go as a POST form when the server lists `formPost`; Coil and Media3 requests stay GET (they may resend
 * with `Range`) and get query parameters (R5).
 */
class SubsonicAuthInterceptor
    @Inject
    constructor(
        private val source: SubsonicCredentialSource,
    ) : Interceptor {
        override fun intercept(chain: Interceptor.Chain): Response {
            val request = chain.request()
            val login = request.tag(SubsonicLogin::class)
            val credentials =
                if (login != null) {
                    SubsonicCredentials(request.url, login.userName, login.secret, login.apiKey, formPost = false)
                        .takeIf { "/rest/" in request.url.encodedPath }
                } else {
                    source.credentialsFor(request.url)?.takeIf { it.matches(request.url) }
                }
            if (credentials == null) return chain.proceed(request)
            val params = parameters(credentials)
            val apiCall = request.tag(ServerConnection::class) != null && request.method == "GET"
            return chain.proceed(
                if (credentials.formPost &&
                    apiCall
                ) {
                    asForm(request, params)
                } else {
                    withQuery(request, params)
                },
            )
        }

        private fun parameters(credentials: SubsonicCredentials): List<Pair<String, String>> {
            if (credentials.apiKey) return listOf("apiKey" to credentials.secret)
            val salt = newSalt()
            return listOf("u" to credentials.userName, "t" to subsonicToken(credentials.secret, salt), "s" to salt)
        }

        private fun withQuery(
            request: Request,
            params: List<Pair<String, String>>,
        ): Request {
            val url =
                request.url
                    .newBuilder()
                    .apply { params.forEach { (k, v) -> addQueryParameter(k, v) } }
                    .build()
            return request.newBuilder().url(url).build()
        }

        private fun asForm(
            request: Request,
            params: List<Pair<String, String>>,
        ): Request {
            val form = FormBody.Builder()
            val url = request.url
            for (i in 0 until url.querySize) form.add(url.queryParameterName(i), url.queryParameterValue(i).orEmpty())
            params.forEach { (k, v) -> form.add(k, v) }
            return request
                .newBuilder()
                .url(url.newBuilder().query(null).build())
                .post(form.build())
                .build()
        }
    }

private fun SubsonicCredentials.matches(url: HttpUrl): Boolean =
    url.scheme == baseUrl.scheme && url.host == baseUrl.host && url.port == baseUrl.port &&
        url.encodedPath.startsWith(baseUrl.encodedPath.removeSuffix("/") + "/rest/")
