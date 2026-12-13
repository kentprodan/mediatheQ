package io.github.kentprodan.mediatheq.feature.playlist

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.kentprodan.mediatheq.core.designsystem.component.plusBottomBars
import io.github.kentprodan.mediatheq.core.designsystem.icon.MqIcons
import io.github.kentprodan.mediatheq.core.designsystem.theme.MediatheqSpacing
import io.github.kentprodan.mediatheq.core.model.SmartField
import io.github.kentprodan.mediatheq.core.model.SmartFieldKind
import io.github.kentprodan.mediatheq.core.model.SmartLimit
import io.github.kentprodan.mediatheq.core.model.SmartLimitUnit
import io.github.kentprodan.mediatheq.core.model.SmartMatch
import io.github.kentprodan.mediatheq.core.model.SmartOp
import io.github.kentprodan.mediatheq.core.model.SmartRule
import io.github.kentprodan.mediatheq.core.model.SmartSort
import io.github.kentprodan.mediatheq.core.ui.formatTrackCount

@Composable
internal fun SmartPlaylistEditorRoute(
    id: Long,
    onClose: () -> Unit,
    viewModel: SmartPlaylistEditorViewModel =
        hiltViewModel<SmartPlaylistEditorViewModel, SmartPlaylistEditorViewModel.Factory>(key = "smartEditor$id") {
            it.create(id)
        },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LaunchedEffect(state.saved) { if (state.saved) onClose() }
    SmartPlaylistEditorScreen(state, viewModel::onAction, onClose)
}

/**
 * Stateless smart playlist editor (#696), full screen: name, match all / any, the rules (field, condition, value),
 * order and limit, and a live count of the matching tracks. Save needs a name and a rule.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SmartPlaylistEditorScreen(
    state: SmartEditorUiState,
    onAction: (SmartEditorAction) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val draft = state.draft
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = {
                    Text(stringResource(if (draft.id == 0L) R.string.smart_new_title else R.string.smart_edit_title))
                },
                navigationIcon = {
                    IconButton(onClick = onClose) {
                        Icon(MqIcons.Close, contentDescription = stringResource(R.string.smart_close))
                    }
                },
                actions = {
                    TextButton(onClick = { onAction(SmartEditorAction.Save) }, enabled = state.canSave) {
                        Text(stringResource(R.string.playlist_save))
                    }
                },
            )
        },
        contentWindowInsets = WindowInsets(0),
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding =
                PaddingValues(
                    start = MediatheqSpacing.l,
                    end = MediatheqSpacing.l,
                    top = padding.calculateTopPadding(),
                    bottom = MediatheqSpacing.l,
                ).plusBottomBars(),
            verticalArrangement = Arrangement.spacedBy(MediatheqSpacing.m),
        ) {
            item(key = "name") {
                OutlinedTextField(
                    draft.name,
                    onValueChange = { onAction(SmartEditorAction.SetName(it)) },
                    Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.playlist_name)) },
                    singleLine = true,
                )
            }
            item(key = "count") {
                Text(
                    state.count?.let { formatTrackCount(it) } ?: stringResource(R.string.smart_counting),
                    Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                if (!state.canSave) {
                    Text(
                        stringResource(R.string.smart_save_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            item(key = "match") {
                Section(R.string.smart_match) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(MediatheqSpacing.s)) {
                        SmartMatch.entries.forEach { match ->
                            Choice(
                                selected = draft.match == match,
                                onClick = { onAction(SmartEditorAction.SetMatch(match)) },
                                label = { Text(stringResource(match.label)) },
                            )
                        }
                    }
                }
            }
            item(key = "rulesTitle") { SectionTitle(R.string.smart_rules) }
            itemsIndexed(draft.rules) { index, rule ->
                RuleCard(index, rule, state, onAction)
            }
            item(key = "addRule") {
                FilledTonalButton(onClick = { onAction(SmartEditorAction.AddRule) }) {
                    Icon(MqIcons.Add, contentDescription = null)
                    Text(stringResource(R.string.smart_add_rule), Modifier.padding(start = MediatheqSpacing.s))
                }
            }
            item(key = "order") {
                Section(R.string.smart_order) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(MediatheqSpacing.s),
                        itemVerticalAlignment = Alignment.CenterVertically,
                    ) {
                        Picker(
                            SmartSort.entries,
                            draft.sort,
                            { stringResource(it.label) },
                            { onAction(SmartEditorAction.SetSort(it)) },
                        )
                        if (draft.sort != SmartSort.Random) {
                            Choice(
                                selected = draft.descending,
                                onClick = { onAction(SmartEditorAction.SetDescending(!draft.descending)) },
                                label = { Text(stringResource(R.string.smart_descending)) },
                            )
                        }
                    }
                }
            }
            item(key = "limit") {
                Section(R.string.smart_limit) {
                    LimitEditor(draft.limit) { onAction(SmartEditorAction.SetLimit(it)) }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RuleCard(
    index: Int,
    rule: SmartRule,
    state: SmartEditorUiState,
    onAction: (SmartEditorAction) -> Unit,
) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, shape = MaterialTheme.shapes.large) {
        Column(
            Modifier.fillMaxWidth().padding(MediatheqSpacing.m),
            verticalArrangement = Arrangement.spacedBy(MediatheqSpacing.s),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                FlowRow(
                    Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(MediatheqSpacing.s),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    Picker(SmartField.entries, rule.field, { stringResource(it.label) }, {
                        onAction(SmartEditorAction.SetField(index, it))
                    })
                    Picker(rule.field.kind.ops, rule.op, { stringResource(it.label) }, {
                        onAction(SmartEditorAction.SetOp(index, it))
                    })
                }
                IconButton(onClick = { onAction(SmartEditorAction.RemoveRule(index)) }) {
                    Icon(MqIcons.Delete, contentDescription = stringResource(R.string.smart_remove_rule))
                }
            }
            ValueEditor(rule, state) { onAction(SmartEditorAction.SetValues(index, it)) }
        }
    }
}

/** The value part of a rule, by the field's kind; library lists for genres and labels. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ValueEditor(
    rule: SmartRule,
    state: SmartEditorUiState,
    onValues: (List<String>) -> Unit,
) {
    val first = rule.values.getOrElse(0) { "" }
    when (rule.field.kind) {
        SmartFieldKind.Text -> {
            ValueField(R.string.smart_value, first, KeyboardType.Text) { onValues(listOf(it)) }
        }

        SmartFieldKind.List -> {
            val options = if (rule.field == SmartField.Genre) state.genres else state.labels
            if (options.isEmpty()) {
                ValueField(R.string.smart_value, first, KeyboardType.Text) { onValues(listOf(it)) }
            } else if (rule.op == SmartOp.OneOf) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(MediatheqSpacing.s)) {
                    options.forEach { option ->
                        val on = option in rule.values
                        Choice(
                            selected = on,
                            onClick = { onValues(if (on) rule.values - option else rule.values + option) },
                            label = { Text(option) },
                        )
                    }
                }
            } else {
                Picker(options, first.takeIf { it in options }, { it ?: stringResource(R.string.smart_value) }, {
                    onValues(listOfNotNull(it))
                })
            }
        }

        SmartFieldKind.Number -> {
            if (rule.op == SmartOp.Between) {
                Row(horizontalArrangement = Arrangement.spacedBy(MediatheqSpacing.s)) {
                    val second = rule.values.getOrElse(1) { "" }
                    ValueField(
                        R.string.smart_from,
                        first,
                        KeyboardType.Number,
                        Modifier.weight(1f),
                    ) { onValues(listOf(it, second)) }
                    ValueField(
                        R.string.smart_to,
                        second,
                        KeyboardType.Number,
                        Modifier.weight(1f),
                    ) { onValues(listOf(first, it)) }
                }
            } else {
                ValueField(R.string.smart_value, first, KeyboardType.Number) { onValues(listOf(it)) }
            }
        }

        SmartFieldKind.Date -> {
            ValueField(R.string.smart_days, first, KeyboardType.Number) { onValues(listOf(it)) }
        }

        SmartFieldKind.Stars -> {
            if (rule.op != SmartOp.Unrated) {
                Picker(STAR_STEPS, first.takeIf { it in STAR_STEPS }, { it ?: stringResource(R.string.smart_stars) }, {
                    onValues(listOfNotNull(it))
                })
            }
        }

        SmartFieldKind.YesNo -> {
            Unit
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LimitEditor(
    limit: SmartLimit?,
    onLimit: (SmartLimit?) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(MediatheqSpacing.s)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(MediatheqSpacing.s)) {
            Choice(selected = limit == null, onClick = { onLimit(null) }, label = {
                Text(stringResource(R.string.smart_limit_none))
            })
            SmartLimitUnit.entries.forEach { unit ->
                Choice(
                    selected = limit?.unit == unit,
                    onClick = { onLimit(SmartLimit(unit, limit?.count ?: DEFAULT_LIMIT)) },
                    label = { Text(stringResource(unit.label)) },
                )
            }
        }
        if (limit != null) {
            ValueField(R.string.smart_limit_count, limit.count.toString(), KeyboardType.Number) { text ->
                text.toIntOrNull()?.takeIf { it > 0 }?.let { onLimit(limit.copy(count = it)) }
            }
        }
    }
}

@Composable
private fun ValueField(
    @StringRes label: Int,
    value: String,
    keyboard: KeyboardType,
    modifier: Modifier = Modifier.fillMaxWidth(),
    onValue: (String) -> Unit,
) {
    OutlinedTextField(
        value,
        onValueChange = onValue,
        modifier,
        label = { Text(stringResource(label)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = keyboard),
    )
}

/** A chip showing the choice, opening a menu of [options]. */
@Composable
private fun <T> Picker(
    options: List<T>,
    selected: T,
    name: @Composable (T) -> String,
    onPick: (T & Any) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        FilterChip(
            selected = false,
            onClick = { open = true },
            label = { Text(name(selected)) },
            trailingIcon = { Icon(MqIcons.KeyboardArrowDown, contentDescription = null) },
        )
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            options.forEach { option ->
                if (option != null) {
                    DropdownMenuItem(
                        text = { Text(name(option)) },
                        onClick = {
                            open = false
                            onPick(option)
                        },
                        trailingIcon =
                            if (option ==
                                selected
                            ) {
                                ({ Icon(MqIcons.Check, contentDescription = null) })
                            } else {
                                null
                            },
                    )
                }
            }
        }
    }
}

@Composable
private fun Section(
    @StringRes title: Int,
    content: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(MediatheqSpacing.s)) {
        SectionTitle(title)
        content()
    }
}

@Composable
private fun SectionTitle(
    @StringRes title: Int,
) {
    Text(
        stringResource(title),
        Modifier.semantics { heading() },
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

private const val DEFAULT_LIMIT = 50

/** Star values in half steps, as the rules store them. */
private val STAR_STEPS = (1..10).map { (it / 2.0).toString().removeSuffix(".0") }

private val SmartMatch.label: Int
    get() =
        when (this) {
            SmartMatch.All -> R.string.smart_match_all
            SmartMatch.Any -> R.string.smart_match_any
        }

private val SmartLimitUnit.label: Int
    get() =
        when (this) {
            SmartLimitUnit.Tracks -> R.string.smart_limit_tracks
            SmartLimitUnit.Hours -> R.string.smart_limit_hours
            SmartLimitUnit.Gigabytes -> R.string.smart_limit_gigabytes
        }

private val SmartSort.label: Int
    get() =
        when (this) {
            SmartSort.Random -> R.string.smart_sort_random
            SmartSort.Plays -> R.string.smart_sort_plays
            SmartSort.LastPlayed -> R.string.smart_sort_last_played
            SmartSort.Added -> R.string.smart_sort_added
            SmartSort.Year -> R.string.smart_sort_year
            SmartSort.TrackStars -> R.string.smart_sort_track_stars
            SmartSort.Artist -> R.string.smart_sort_artist
            SmartSort.Title -> R.string.smart_sort_title
        }

private val SmartField.label: Int
    get() =
        when (this) {
            SmartField.Title -> R.string.smart_field_title
            SmartField.Album -> R.string.smart_field_album
            SmartField.Artist -> R.string.smart_field_artist
            SmartField.Genre -> R.string.smart_field_genre
            SmartField.Label -> R.string.smart_field_label
            SmartField.Year -> R.string.smart_field_year
            SmartField.Duration -> R.string.smart_field_duration
            SmartField.Plays -> R.string.smart_field_plays
            SmartField.LastPlayed -> R.string.smart_field_last_played
            SmartField.Added -> R.string.smart_field_added
            SmartField.Favorite -> R.string.smart_field_favorite
            SmartField.TrackStars -> R.string.smart_field_track_stars
            SmartField.AlbumStars -> R.string.smart_field_album_stars
            SmartField.Codec -> R.string.smart_field_codec
            SmartField.BitDepth -> R.string.smart_field_bit_depth
            SmartField.SampleRate -> R.string.smart_field_sample_rate
            SmartField.Atmos -> R.string.smart_field_atmos
        }

private val SmartOp.label: Int
    get() =
        when (this) {
            SmartOp.Is -> R.string.smart_op_is
            SmartOp.IsNot -> R.string.smart_op_is_not
            SmartOp.Contains -> R.string.smart_op_contains
            SmartOp.StartsWith -> R.string.smart_op_starts_with
            SmartOp.OneOf -> R.string.smart_op_one_of
            SmartOp.Between -> R.string.smart_op_between
            SmartOp.Greater -> R.string.smart_op_greater
            SmartOp.Less -> R.string.smart_op_less
            SmartOp.InLast -> R.string.smart_op_in_last
            SmartOp.NotInLast -> R.string.smart_op_not_in_last
            SmartOp.Yes -> R.string.smart_op_yes
            SmartOp.No -> R.string.smart_op_no
            SmartOp.AtLeast -> R.string.smart_op_at_least
            SmartOp.Equal -> R.string.smart_op_equal
            SmartOp.AtMost -> R.string.smart_op_at_most
            SmartOp.Unrated -> R.string.smart_op_unrated
        }

/** A choice chip; the selected one carries a check, so the choice is never shown by color alone. */
@Composable
private fun Choice(
    selected: Boolean,
    onClick: () -> Unit,
    label: @Composable () -> Unit,
) = FilterChip(
    selected = selected,
    onClick = onClick,
    label = label,
    leadingIcon = if (selected) ({ Icon(MqIcons.Check, contentDescription = null) }) else null,
)
