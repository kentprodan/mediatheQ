package io.github.kentprodan.mediatheq.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.github.kentprodan.mediatheq.core.designsystem.icon.MqIcons
import io.github.kentprodan.mediatheq.core.model.SmartPlaylist

/** A smart playlist among the playlists (#696): the rules icon in place of a cover, "Smart playlist" under the name. */
@Composable
fun SmartPlaylistRow(
    playlist: SmartPlaylist,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    CoverRow(
        title = playlist.name,
        artwork = null,
        placeholderIcon = MqIcons.Tune,
        onClick = onClick,
        modifier = modifier,
        subtitle = stringResource(R.string.core_ui_smart_playlist),
    )
}
