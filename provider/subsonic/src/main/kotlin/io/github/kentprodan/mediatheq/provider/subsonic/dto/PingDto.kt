package io.github.kentprodan.mediatheq.provider.subsonic.dto

import kotlinx.serialization.Serializable

/** The `subsonic-response` fields every answer carries; OpenSubsonic servers add the last three. */
@Serializable
internal data class PingDto(
    val status: String,
    val version: String,
    val type: String? = null,
    val serverVersion: String? = null,
    val openSubsonic: Boolean? = null,
)
