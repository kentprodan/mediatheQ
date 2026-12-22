package io.github.kentprodan.mediatheq.provider.subsonic.dto

import kotlinx.serialization.Serializable

/** `getOpenSubsonicExtensions`: the envelope plus the extensions the server supports. */
@Serializable
internal data class ExtensionsDto(
    val status: String,
    val version: String,
    val type: String? = null,
    val serverVersion: String? = null,
    val openSubsonic: Boolean? = null,
    val openSubsonicExtensions: List<ExtensionDto> = emptyList(),
)

@Serializable
internal data class ExtensionDto(
    val name: String,
    val versions: List<Int> = emptyList(),
)
