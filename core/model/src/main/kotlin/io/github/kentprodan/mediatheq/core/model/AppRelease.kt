package io.github.kentprodan.mediatheq.core.model

/** A published version of the app (distribution, owner 2026-12-13): its [version] ("0.2.0") and its [page] to open. */
data class AppRelease(
    val version: String,
    val page: String,
)
