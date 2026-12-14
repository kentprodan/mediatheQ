package io.github.kentprodan.mediatheq.feature.playlist

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.kentprodan.mediatheq.core.designsystem.component.MqDialog
import io.github.kentprodan.mediatheq.core.designsystem.component.MqEmptyState
import io.github.kentprodan.mediatheq.core.designsystem.component.MqPlayShuffleButtons
import io.github.kentprodan.mediatheq.core.designsystem.component.plusBottomBars
import io.github.kentprodan.mediatheq.core.designsystem.icon.MqIcons
import io.github.kentprodan.mediatheq.core.designsystem.theme.MediatheqSpacing
import io.github.kentprodan.mediatheq.core.ui.OverflowMenu
import io.github.kentprodan.mediatheq.core.ui.TrackRow
import io.github.kentprodan.mediatheq.core.ui.formatTotalDuration
import io.github.kentprodan.mediatheq.core.ui.formatTrackCount

@Composable
internal fun SmartPlaylistRoute(
    id: Long,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    viewModel: SmartPlaylistViewModel =
        hiltViewModel<SmartPlaylistViewModel, SmartPlaylistViewModel.Factory>(key = "smart$id") { it.create(id) },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(state) { if (state == SmartPlaylistUiState.Gone) onBack() }
    SmartPlaylistScreen(state, viewModel::onAction, onBack, onEdit)
}

/**
 * Stateless smart playlist page (#696): name and counts in the bar, Play and Shuffle, then the matched tracks. More
 * holds Edit rules, Update now, Download, Rename and Delete; the rules decide the tracks, so there is no reordering.
 */
@Composable
fun SmartPlaylistScreen(
    state: SmartPlaylistUiState,
    onAction: (SmartPlaylistAction) -> Unit,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val content = state as? SmartPlaylistUiState.Content
    var dialog by rememberSaveable { mutableStateOf<PlaylistDialog?>(null) }
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    Scaffold(
        modifier = modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text(content?.playlist?.name.orEmpty(), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                subtitle = {
                    if (content != null) {
                        Text(
                            listOfNotNull(
                                stringResource(R.string.smart_subtitle),
                                formatTrackCount(content.tracks.size),
                                formatTotalDuration(content.duration).takeIf { content.tracks.isNotEmpty() },
                            ).joinToString(" · "),
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(MqIcons.ArrowBack, contentDescription = stringResource(R.string.playlist_back))
                    }
                },
                actions = {
                    if (content != null) {
                        OverflowMenu(stringResource(R.string.smart_more)) { close ->
                            MenuItem(R.string.smart_edit_rules, MqIcons.Tune) { close().also { onEdit() } }
                            MenuItem(R.string.smart_refresh, MqIcons.Refresh) {
                                close().also { onAction(SmartPlaylistAction.Refresh) }
                            }
                            val downloaded = content.playlist.downloaded
                            MenuItem(
                                if (downloaded) R.string.smart_remove_download else R.string.smart_download,
                                if (downloaded) MqIcons.Delete else MqIcons.Download,
                            ) {
                                close().also { onAction(SmartPlaylistAction.SetDownloaded(!downloaded)) }
                            }
                            val onServer = content.playlist.serverCopy != null
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.smart_server_copy)) },
                                onClick = { close().also { onAction(SmartPlaylistAction.SetServerCopy(!onServer)) } },
                                leadingIcon = { Icon(MqIcons.Lan, contentDescription = null) },
                                trailingIcon = { Switch(checked = onServer, onCheckedChange = null) },
                            )
                            MenuItem(R.string.playlist_rename, MqIcons.Edit) {
                                close().also { dialog = PlaylistDialog.Rename }
                            }
                            MenuItem(R.string.playlist_delete_confirm, MqIcons.Delete) {
                                close().also { dialog = PlaylistDialog.Delete }
                            }
                        }
                    }
                },
                scrollBehavior = scrollBehavior,
            )
        },
        contentWindowInsets = WindowInsets(0),
    ) { padding ->
        if (content != null) {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding =
                    PaddingValues(
                        top = padding.calculateTopPadding(),
                        bottom = MediatheqSpacing.l,
                    ).plusBottomBars(),
            ) {
                item(key = "buttons") {
                    MqPlayShuffleButtons(
                        enabled = content.tracks.isNotEmpty(),
                        onPlay = { onAction(SmartPlaylistAction.Play) },
                        onShuffle = { onAction(SmartPlaylistAction.Shuffle) },
                    )
                }
                if (content.tracks.isEmpty()) {
                    item(key = "empty") {
                        MqEmptyState(
                            MqIcons.Tune,
                            stringResource(R.string.smart_empty_title),
                            body = stringResource(R.string.smart_empty_body),
                            actionLabel = stringResource(R.string.smart_edit_rules),
                            onAction = onEdit,
                        )
                    }
                }
                itemsIndexed(content.tracks, key = {
                    _,
                    track,
                    ->
                    track.id.toString()
                }, contentType = { _, _ -> "track" }) { index, track ->
                    TrackRow(
                        track,
                        onClick = { onAction(SmartPlaylistAction.PlayTrack(index)) },
                        showCover = true,
                        isCurrent = track.id.itemId == content.currentTrackId,
                        onRate = { onAction(SmartPlaylistAction.RateTrack(track, it)) },
                    )
                }
            }
        }
    }
    if (content != null) {
        when (dialog) {
            PlaylistDialog.Rename -> {
                val field = rememberTextFieldState(content.playlist.name)
                MqDialog(
                    title = stringResource(R.string.playlist_rename),
                    confirmLabel = stringResource(R.string.playlist_save),
                    onConfirm = {
                        onAction(SmartPlaylistAction.Rename(field.text.toString()))
                        dialog = null
                    },
                    dismissLabel = stringResource(R.string.playlist_cancel),
                    onDismiss = { dialog = null },
                    confirmEnabled = field.text.isNotBlank(),
                ) {
                    OutlinedTextField(
                        field,
                        label = { Text(stringResource(R.string.playlist_name)) },
                        lineLimits = TextFieldLineLimits.SingleLine,
                    )
                }
            }

            PlaylistDialog.Delete -> {
                var alsoServer by rememberSaveable { mutableStateOf(false) }
                MqDialog(
                    title = stringResource(R.string.playlist_delete_title, content.playlist.name),
                    confirmLabel = stringResource(R.string.playlist_delete_confirm),
                    onConfirm = {
                        onAction(SmartPlaylistAction.Delete(alsoServer))
                        dialog = null
                    },
                    dismissLabel = stringResource(R.string.playlist_cancel),
                    onDismiss = { dialog = null },
                ) {
                    Column {
                        Text(stringResource(R.string.smart_delete_body), style = MaterialTheme.typography.bodyMedium)
                        if (content.playlist.serverCopy != null) {
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .toggleable(alsoServer, role = Role.Checkbox) { alsoServer = it }
                                    .padding(vertical = MediatheqSpacing.s),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(checked = alsoServer, onCheckedChange = null)
                                Text(
                                    stringResource(R.string.smart_delete_server_copy),
                                    Modifier.padding(start = MediatheqSpacing.m),
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                        }
                    }
                }
            }

            null -> {
                Unit
            }
        }
        if (content.playlist.serverCopyLost) {
            MqDialog(
                title = stringResource(R.string.smart_server_copy_lost_title),
                confirmLabel = stringResource(R.string.smart_server_copy_recreate),
                onConfirm = { onAction(SmartPlaylistAction.AnswerServerCopyLost(recreate = true)) },
                dismissLabel = stringResource(R.string.smart_server_copy_keep_phone),
                onDismiss = { onAction(SmartPlaylistAction.AnswerServerCopyLost(recreate = false)) },
            ) {
                Text(stringResource(R.string.smart_server_copy_lost_body), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun MenuItem(
    label: Int,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
) {
    DropdownMenuItem(
        text = { Text(stringResource(label)) },
        onClick = onClick,
        leadingIcon = { Icon(icon, contentDescription = null) },
    )
}
