package io.github.kentprodan.mediatheq.core.testing

import io.github.kentprodan.mediatheq.core.model.ProviderKind
import io.github.kentprodan.mediatheq.core.server.AuthSource
import io.github.kentprodan.mediatheq.core.server.LibrarySource
import io.github.kentprodan.mediatheq.core.server.LiveEvents
import io.github.kentprodan.mediatheq.core.server.LyricsSource
import io.github.kentprodan.mediatheq.core.server.MediaServer
import io.github.kentprodan.mediatheq.core.server.PlaybackSource
import io.github.kentprodan.mediatheq.core.server.PlaylistEditor
import io.github.kentprodan.mediatheq.core.server.ServerCapabilities
import io.github.kentprodan.mediatheq.core.server.UserDataSink

/** A [MediaServer] of fakes; pass the ones a test looks at. */
@Suppress("FunctionName")
fun FakeMediaServer(
    kind: ProviderKind = ProviderKind.Jellyfin,
    capabilities: ServerCapabilities = ServerCapabilities(video = true),
    auth: AuthSource = FakeAuthSource(),
    library: LibrarySource = FakeLibrarySource(),
    playback: PlaybackSource = FakePlaybackSource(),
    userData: UserDataSink = FakeUserDataSink(),
    playlists: PlaylistEditor = FakePlaylistEditor(),
    lyrics: LyricsSource = FakeLyricsSource(),
    live: LiveEvents = FakeLiveEvents(),
) = MediaServer(kind, capabilities, auth, library, playback, userData, playlists, lyrics, live)
