package io.github.kentprodan.mediatheq.feature.playlist

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.kentprodan.mediatheq.core.data.SmartPreset
import io.github.kentprodan.mediatheq.core.designsystem.component.bottomBarsPadding
import io.github.kentprodan.mediatheq.core.designsystem.icon.MqIcons
import io.github.kentprodan.mediatheq.core.designsystem.theme.MediatheqSpacing

/**
 * The smart playlist presets (#697). [onBack] `null` = the onboarding step after sign-in (Skip instead of Back); it
 * closes itself through the stored flag, Settings by [onBack].
 */
@Composable
fun SmartPresetsRoute(
    onBack: (() -> Unit)?,
    viewModel: SmartPresetsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(state.done) { if (state.done) onBack?.invoke() }
    SmartPresetsScreen(state, viewModel::onAction, onBack)
}

/** A checklist of the presets, all checked, those added already checked and disabled; then Add (and Skip). */
@Composable
fun SmartPresetsScreen(
    state: SmartPresetsUiState,
    onAction: (SmartPresetsAction) -> Unit,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val names = SmartPreset.entries.associateWith { stringResource(it.label) }
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.smart_presets_title)) },
                navigationIcon = {
                    if (onBack != null) {
                        IconButton(onClick = onBack) {
                            Icon(MqIcons.ArrowBack, contentDescription = stringResource(R.string.playlist_back))
                        }
                    }
                },
            )
        },
        contentWindowInsets = if (onBack == null) WindowInsets.safeDrawing else WindowInsets(0),
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .then(if (onBack != null) Modifier.bottomBarsPadding() else Modifier)
                .verticalScroll(rememberScrollState()),
        ) {
            Text(
                stringResource(R.string.smart_presets_body),
                Modifier.padding(horizontal = MediatheqSpacing.l, vertical = MediatheqSpacing.s),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            state.rows.forEach { row ->
                ListItem(
                    headlineContent = { Text(names.getValue(row.preset)) },
                    supportingContent = {
                        Text(stringResource(if (row.present) R.string.smart_presets_added else row.preset.description))
                    },
                    leadingContent = {
                        Checkbox(
                            checked = row.checked,
                            onCheckedChange = null,
                            enabled = !row.present,
                        )
                    },
                    modifier =
                        Modifier.toggleable(
                            value = row.checked,
                            enabled = !row.present,
                            role = Role.Checkbox,
                            onValueChange = { onAction(SmartPresetsAction.Toggle(row.preset)) },
                        ),
                )
            }
            Column(
                Modifier.fillMaxWidth().padding(MediatheqSpacing.l),
                verticalArrangement = Arrangement.spacedBy(MediatheqSpacing.s),
            ) {
                Button(
                    onClick = { onAction(SmartPresetsAction.Add(names)) },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = state.canAdd,
                ) {
                    Text(stringResource(R.string.smart_presets_add))
                }
                if (onBack == null) {
                    TextButton(onClick = { onAction(SmartPresetsAction.Skip) }, modifier = Modifier.fillMaxWidth()) {
                        Text(stringResource(R.string.smart_presets_skip))
                    }
                }
            }
        }
    }
}

private val SmartPreset.label: Int
    get() =
        when (this) {
            SmartPreset.MostPlayed -> R.string.smart_preset_most_played
            SmartPreset.RecentlyAdded -> R.string.smart_preset_recently_added
            SmartPreset.LongForgotten -> R.string.smart_preset_long_forgotten
            SmartPreset.NeverPlayed -> R.string.smart_preset_never_played
            SmartPreset.Unrated -> R.string.smart_preset_unrated
            SmartPreset.Favorites -> R.string.smart_preset_favorites
            SmartPreset.RarelyPlayed -> R.string.smart_preset_rarely_played
        }

private val SmartPreset.description: Int
    get() =
        when (this) {
            SmartPreset.MostPlayed -> R.string.smart_preset_most_played_body
            SmartPreset.RecentlyAdded -> R.string.smart_preset_recently_added_body
            SmartPreset.LongForgotten -> R.string.smart_preset_long_forgotten_body
            SmartPreset.NeverPlayed -> R.string.smart_preset_never_played_body
            SmartPreset.Unrated -> R.string.smart_preset_unrated_body
            SmartPreset.Favorites -> R.string.smart_preset_favorites_body
            SmartPreset.RarelyPlayed -> R.string.smart_preset_rarely_played_body
        }
