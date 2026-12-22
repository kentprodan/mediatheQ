package io.github.kentprodan.mediatheq.core.designsystem.tv.component

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.lazy.LazyListPrefetchStrategy
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.layout.LazyLayoutCacheWindow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember

/**
 * The state of a TV column of rows: the rows a screen below (and half a screen above) stay composed, also at rest. The
 * default prefetch starts only once the column scrolls, so each Down composed the row coming in during the scroll's
 * first frames (measured on the emulator, 2026-12-15).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun rememberMqTvRowsState(): LazyListState =
    rememberLazyListState(cacheWindow = remember { LazyLayoutCacheWindow(aheadFraction = 1f, behindFraction = 0.5f) })

/**
 * The state of one row in such a column: when the column composes it ahead, all the cards it shows are composed too
 * (#700), not the default two. The count is the row's own: set on the column it does nothing.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun rememberMqTvRowState(): LazyListState =
    rememberLazyListState(prefetchStrategy = remember { LazyListPrefetchStrategy(ROW_CARDS) })

// The most a row shows (six cards per screen) plus the one peeking.
private const val ROW_CARDS = 7
