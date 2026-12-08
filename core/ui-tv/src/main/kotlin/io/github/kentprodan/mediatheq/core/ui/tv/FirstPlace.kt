package io.github.kentprodan.mediatheq.core.ui.tv

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * A row of cards whose focused card stays in the first place, [start] in from the row's edge (its start padding), as
 * on Google TV's Home (owner 2026-11-28): the row slides under it, the card before peeking at the edge. Wraps the
 * horizontal list only: a vertical one inside would follow the same rule.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FirstPlace(
    start: Dp = 0.dp,
    row: @Composable () -> Unit,
) {
    val density = LocalDensity.current
    val spec = remember(density, start) { firstPlace(with(density) { start.toPx() }) }
    CompositionLocalProvider(LocalBringIntoViewSpec provides spec, content = row)
}

internal fun firstPlace(start: Float) =
    object : BringIntoViewSpec {
        override fun calculateScrollDistance(
            offset: Float,
            size: Float,
            containerSize: Float,
        ): Float = offset - start
    }
