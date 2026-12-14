package io.github.kentprodan.mediatheq.core.designsystem.tv.component

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

/** A TV grid's state that keeps about two screens ahead composed (#507), so posters are ready before they scroll in. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun rememberMqTvGridState(): LazyGridState {
    val window = remember { LazyLayoutCacheWindow(aheadFraction = AHEAD, behindFraction = BEHIND) }
    return rememberLazyGridState(cacheWindow = window)
}

private const val AHEAD = 2f
private const val BEHIND = 0.5f
