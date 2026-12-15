package io.github.kentprodan.mediatheq.provider.subsonic

import io.github.kentprodan.mediatheq.core.common.MqError

/** A Subsonic `error.code` to [MqError] (ADR 0046; 44, an invalid API key, is wrong credentials: R3). */
internal fun subsonicError(
    code: Int,
    message: String?,
): MqError =
    when (code) {
        40, 41, 42, 44 -> MqError.Unauthorized
        50 -> MqError.Forbidden
        70 -> MqError.NotFound
        else -> MqError.Client(code, message)
    }

/** HTTP status to [MqError], for answers that never reached the Subsonic envelope. */
internal fun httpError(code: Int): MqError =
    when (code) {
        401 -> MqError.Unauthorized
        403 -> MqError.Forbidden
        404 -> MqError.NotFound
        in 500..599 -> MqError.Server(code)
        else -> MqError.Client(code)
    }

/** A 2xx response whose body is not what the endpoint documents. */
internal class UnexpectedResponse(
    endpoint: String,
) : Exception("Unexpected response from $endpoint")
