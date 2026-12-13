package io.github.kentprodan.mediatheq.core.data

import io.github.kentprodan.mediatheq.core.model.Video
import kotlin.time.Duration

/**
 * The episode to watch next (#273) from a series' [episodes] in watching order: the first one not watched after the last
 * watched one (one left halfway counts as not watched, and then resumes); the first episode when none was watched;
 * `null` when nothing follows the last watched one. An earlier unwatched episode (a gap) does not count: people skip
 * episodes on purpose.
 */
fun nextUp(episodes: List<Video>): Video? {
    val lastWatched = episodes.indexOfLast { it.userData.played }
    return episodes.drop(lastWatched + 1).firstOrNull { !it.userData.played }
}

/**
 * Next up across series (Home, #275) from [episodes] grouped by series in watching order: each started series' [nextUp]
 * (a series none of whose episodes was watched or begun is not in progress), the series played last first.
 */
fun nextUpPerSeries(episodes: List<Video>): List<Video> =
    episodes
        // Specials (season 0) are not part of the run of a series.
        .filter { it.seasonNumber != 0 }
        .groupBy { it.seriesId }
        .values
        .filter { series -> series.any { it.userData.played || it.userData.playbackPosition > Duration.ZERO } }
        .mapNotNull { series ->
            nextUp(series)
                // One left halfway is in Continue watching already (the server's NextUp has it the same way).
                ?.takeUnless { it.userData.playbackPosition > Duration.ZERO }
                ?.let { it to series.mapNotNull { e -> e.userData.lastPlayedAt }.maxOrNull() }
        }.sortedByDescending { it.second }
        .map { it.first }

/**
 * The episode after [current] in its series' [episodes] (watching order), for auto-play (#275): the next one of the
 * season, else the first of the next season; never a special (season 0); `null` after the last.
 */
fun nextEpisode(
    episodes: List<Video>,
    current: Video,
): Video? {
    val index = episodes.indexOfFirst { it.id == current.id }
    if (index < 0) return null
    return episodes.drop(index + 1).firstOrNull { it.seasonNumber != 0 }
}

/**
 * Where to start [video]: its resume point when it was left halfway, else from the start. A watched video started again
 * keeps its played flag on Jellyfin and gets a resume point too, so played alone does not hide it (the server clears the
 * point itself when a video is marked watched or played to the end).
 */
fun Video.resumePosition(): Duration = userData.playbackPosition.takeIf { it > Duration.ZERO } ?: Duration.ZERO
