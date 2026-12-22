package io.github.kentprodan.mediatheq.core.server

import io.github.kentprodan.mediatheq.core.model.ProviderKind

/** Everything one provider kind offers, registered by its module (ADR 0043). */
data class MediaServer(
    val kind: ProviderKind,
    val capabilities: ServerCapabilities,
    val auth: AuthSource,
    val library: LibrarySource,
    val playback: PlaybackSource,
    val userData: UserDataSink,
    val playlists: PlaylistEditor,
    val lyrics: LyricsSource,
    val live: LiveEvents,
)
