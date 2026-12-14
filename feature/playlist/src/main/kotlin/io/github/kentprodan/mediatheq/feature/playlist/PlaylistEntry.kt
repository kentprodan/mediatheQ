package io.github.kentprodan.mediatheq.feature.playlist

import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import io.github.kentprodan.mediatheq.core.navigation.AddToPlaylistKey
import io.github.kentprodan.mediatheq.core.navigation.Navigator
import io.github.kentprodan.mediatheq.core.navigation.PlaylistKey
import io.github.kentprodan.mediatheq.core.navigation.SmartPlaylistEditorKey
import io.github.kentprodan.mediatheq.core.navigation.SmartPlaylistKey
import io.github.kentprodan.mediatheq.core.navigation.SmartPresetsKey

/** Registers the playlist page and the smart playlist page and editor (#696). */
fun EntryProviderScope<NavKey>.playlistEntry(navigator: Navigator) {
    entry<PlaylistKey> { key ->
        PlaylistRoute(
            key.id,
            onBack = { navigator.back() },
            onAddToPlaylist = { navigator.navigateTo(AddToPlaylistKey(it)) },
        )
    }
    entry<SmartPlaylistKey> { key ->
        SmartPlaylistRoute(
            key.id,
            onBack = { navigator.back() },
            onEdit = { navigator.navigateTo(SmartPlaylistEditorKey(key.id)) },
        )
    }
    entry<SmartPlaylistEditorKey> { key -> SmartPlaylistEditorRoute(key.id, onClose = { navigator.back() }) }
    entry<SmartPresetsKey> { SmartPresetsRoute(onBack = { navigator.back() }) }
}
