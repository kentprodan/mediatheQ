package io.github.kentprodan.mediatheq.feature.playlist

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.android.tools.screenshot.PreviewTest
import io.github.kentprodan.mediatheq.core.data.SmartPreset
import io.github.kentprodan.mediatheq.core.designsystem.component.MqDialogContent
import io.github.kentprodan.mediatheq.core.designsystem.preview.MqPreviews
import io.github.kentprodan.mediatheq.core.designsystem.theme.MediatheqTheme
import io.github.kentprodan.mediatheq.core.model.MediaId
import io.github.kentprodan.mediatheq.core.model.SmartField
import io.github.kentprodan.mediatheq.core.model.SmartLimit
import io.github.kentprodan.mediatheq.core.model.SmartLimitUnit
import io.github.kentprodan.mediatheq.core.model.SmartOp
import io.github.kentprodan.mediatheq.core.model.SmartPlaylist
import io.github.kentprodan.mediatheq.core.model.SmartRule
import io.github.kentprodan.mediatheq.core.model.SmartSort
import io.github.kentprodan.mediatheq.core.ui.preview.PreviewData

private val smart =
    SmartPlaylist(
        id = 1,
        name = "Loved rock",
        rules =
            listOf(
                SmartRule(SmartField.Genre, SmartOp.OneOf, listOf("Rock", "Metal")),
                SmartRule(SmartField.TrackStars, SmartOp.AtLeast, listOf("4")),
                SmartRule(SmartField.Year, SmartOp.Between, listOf("1990", "1999")),
                SmartRule(SmartField.Favorite, SmartOp.Yes),
            ),
        sort = SmartSort.Plays,
        descending = true,
        limit = SmartLimit(SmartLimitUnit.Tracks, 50),
    )

private val tracks =
    List(
        4,
    ) { i -> PreviewData.track.copy(id = MediaId(PreviewData.track.id.serverId, "t$i"), artwork = PreviewData.artwork) }

/** The rules' current result: no drag handles, More holds the rules and Update now. */
@PreviewTest
@MqPreviews
@Composable
fun SmartPlaylistPageScreenshot() =
    MediatheqTheme {
        SmartPlaylistScreen(SmartPlaylistUiState.Content(smart, tracks, tracks[1].id.itemId), {}, {}, {})
    }

@PreviewTest
@MqPreviews
@Composable
fun SmartPlaylistEmptyScreenshot() =
    MediatheqTheme { SmartPlaylistScreen(SmartPlaylistUiState.Content(smart, emptyList()), {}, {}, {}) }

/** Four kinds of rule, a sort with its direction, a limit and the live count. */
@PreviewTest
@MqPreviews
@Composable
fun SmartPlaylistEditorScreenshot() =
    MediatheqTheme {
        SmartPlaylistEditorScreen(
            SmartEditorUiState(smart, count = 42, genres = listOf("Jazz", "Metal", "Rock")),
            onAction = {},
            onClose = {},
        )
    }

/** A new one: Save is off until it has a name and a rule. */
@PreviewTest
@MqPreviews
@Composable
fun SmartPlaylistEditorNewScreenshot() =
    MediatheqTheme {
        SmartPlaylistEditorScreen(
            SmartEditorUiState(SmartPlaylist(name = "")),
            onAction = {},
            onClose = {},
        )
    }

/** The onboarding step (#697): all checked, one added already (checked and disabled), Add and Skip. */
@PreviewTest
@MqPreviews
@Composable
fun SmartPresetsOnboardingScreenshot() =
    MediatheqTheme {
        SmartPresetsScreen(
            SmartPresetsUiState(
                SmartPreset.entries.map {
                    SmartPresetsUiState.Row(it, present = it == SmartPreset.Favorites, checked = true)
                },
            ),
            onAction = {},
            onBack = null,
        )
    }

/** The server copy was deleted (#698): the page says so once, with Recreate and Keep on phone only. */
@PreviewTest
@MqPreviews
@Composable
fun SmartPlaylistServerCopyLostScreenshot() =
    MediatheqTheme {
        MqDialogContent(
            title = stringResource(R.string.smart_server_copy_lost_title),
            confirmLabel = stringResource(R.string.smart_server_copy_recreate),
            onConfirm = {},
            dismissLabel = stringResource(R.string.smart_server_copy_keep_phone),
            onDismiss = {},
        ) {
            Text(stringResource(R.string.smart_server_copy_lost_body))
        }
    }
