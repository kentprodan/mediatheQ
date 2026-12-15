package io.github.kentprodan.mediatheq.tv.navigation

import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavKey
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import io.github.kentprodan.mediatheq.core.designsystem.tv.MqTvIcons
import io.github.kentprodan.mediatheq.core.designsystem.tv.component.mqTvPointer
import io.github.kentprodan.mediatheq.core.playback.PlayerUiModel
import io.github.kentprodan.mediatheq.core.ui.tv.MqTvAvatar
import io.github.kentprodan.mediatheq.core.ui.tv.MqTvCover
import io.github.kentprodan.mediatheq.tv.R

/**
 * Google TV's top navigation (owner, 2026-12-14): Home and the media kinds as text tabs at the left; at the right what
 * plays (music only), Search, Settings and the profile. The selected tab keeps its pill.
 */
@Composable
internal fun TvTopBar(
    selected: TvDestination,
    player: PlayerUiModel,
    onNavigate: (NavKey) -> Unit,
    destinations: List<TvDestination>,
    requesters: Map<TvDestination, FocusRequester>,
    userName: String?,
    userImage: String?,
    onProfile: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val side = setOf(TvDestination.Search, TvDestination.Settings, TvDestination.NowPlaying)
    Row(
        modifier.fillMaxWidth().padding(horizontal = 48.dp, vertical = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        destinations.filter { it !in side }.forEach { destination ->
            val isSelected = destination == selected
            Surface(
                onClick = { onNavigate(destination.key) },
                modifier =
                    Modifier
                        .focusRequester(requesters.getValue(destination))
                        .mqTvPointer()
                        .semantics { this.selected = isSelected },
                shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(50)),
                colors = entryColors(isSelected),
                scale = ClickableSurfaceDefaults.scale(focusedScale = 1.05f),
            ) {
                Text(
                    stringResource(destination.label),
                    Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
                    style = MaterialTheme.typography.titleSmall,
                )
            }
        }
        Spacer(Modifier.weight(1f))
        // Music only: a movie or an episode is never shown here.
        player.item?.takeUnless { it.isVideo }?.takeIf { TvDestination.NowPlaying in destinations }?.let { item ->
            val playState = stringResource(if (player.isPlaying) R.string.tv_playing else R.string.tv_paused)
            Surface(
                onClick = { onNavigate(TvDestination.NowPlaying.key) },
                modifier =
                    Modifier
                        .focusRequester(requesters.getValue(TvDestination.NowPlaying))
                        .mqTvPointer()
                        .semantics {
                            stateDescription = playState
                            this.selected = selected == TvDestination.NowPlaying
                        },
                shape = ClickableSurfaceDefaults.shape(RoundedCornerShape(50)),
                colors = entryColors(selected == TvDestination.NowPlaying, idle = true),
                scale = ClickableSurfaceDefaults.scale(focusedScale = 1.05f),
            ) {
                Row(
                    Modifier.padding(start = 8.dp, end = 16.dp, top = 8.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MqTvCover(item.artwork, MqTvIcons.MusicNote, Modifier.size(24.dp).clip(CircleShape))
                    // A fixed width: a long title scrolls instead of pushing the buttons.
                    Text(
                        item.title,
                        Modifier.width(NOW_PLAYING_WIDTH).basicMarquee(iterations = Int.MAX_VALUE),
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                    )
                }
            }
        }
        listOf(TvDestination.Search, TvDestination.Settings).filter { it in destinations }.forEach { destination ->
            val label = stringResource(destination.label)
            Surface(
                onClick = { onNavigate(destination.key) },
                modifier =
                    Modifier
                        .focusRequester(requesters.getValue(destination))
                        .mqTvPointer()
                        .semantics { this.selected = destination == selected },
                shape = ClickableSurfaceDefaults.shape(CircleShape),
                colors = entryColors(destination == selected, idle = true),
                scale = ClickableSurfaceDefaults.scale(focusedScale = 1.1f),
            ) {
                Icon(destination.icon, contentDescription = label, Modifier.padding(10.dp).size(24.dp))
            }
        }
        userName?.takeIf { it.isNotBlank() }?.let { name ->
            val label = stringResource(R.string.tv_nav_profile, name)
            Surface(
                onClick = onProfile,
                modifier = Modifier.mqTvPointer().semantics { contentDescription = label },
                shape = ClickableSurfaceDefaults.shape(CircleShape),
                colors = entryColors(selected = false),
                scale = ClickableSurfaceDefaults.scale(focusedScale = 1.1f),
            ) {
                MqTvAvatar(name, userImage, 32.dp, MaterialTheme.typography.labelMedium, Modifier.padding(6.dp))
            }
        }
    }
}

/** The title's room in the Now playing pill. */
private val NOW_PLAYING_WIDTH = 160.dp

/** The bar's height, the room the screen leaves under it while it shows. */
internal val TOP_BAR_HEIGHT = 84.dp
