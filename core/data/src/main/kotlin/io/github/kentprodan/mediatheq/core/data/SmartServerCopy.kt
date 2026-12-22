package io.github.kentprodan.mediatheq.core.data

import io.github.kentprodan.mediatheq.core.common.MqError
import io.github.kentprodan.mediatheq.core.common.MqResult
import io.github.kentprodan.mediatheq.core.model.MediaId
import kotlinx.coroutines.flow.first

/**
 * Brings the server copy [copy] in step with [desired] (#698) through the playlist edit path (its offline queue and
 * read-backs): removes first, then adds, then moves; sends nothing when it already matches. `false` = deleted on the
 * server.
 */
internal suspend fun mirror(
    playlists: PlaylistRepository,
    copy: MediaId,
    desired: List<MediaId>,
): Boolean {
    if ((playlists.refresh(copy) as? MqResult.Failure)?.error == MqError.NotFound) return false
    val items = playlists.allItems(copy).first()
    // Just-added entries have no server id yet: their read-back comes, and the next refresh finishes the job.
    if (items.any { it.isPending }) return true
    val (drop, add) = serverCopyDiff(items, desired)
    if (drop.isNotEmpty()) playlists.remove(copy, drop)
    if (add.isNotEmpty()) playlists.add(copy, add)
    var now = playlists.allItems(copy).first()
    if (now.any { it.isPending }) return true
    // The prefix before index i is in place: the track wanted there comes from further down.
    for (i in desired.indices) {
        if (i >= now.size || now[i].track.id == desired[i]) continue
        val from = now.indexOfFirst { it.track.id == desired[i] }
        if (from <= i) continue
        playlists.move(copy, now[from], now[i])
        // Read again: a move renumbers the positions the next one is looked up by.
        now = playlists.allItems(copy).first()
    }
    return true
}

/**
 * The entries to remove and the tracks to append so [items] holds the [desired] tracks once each. A track there twice
 * goes and comes back once: Jellyfin removes every copy of a track (R13).
 */
internal fun serverCopyDiff(
    items: List<PlaylistItem>,
    desired: List<MediaId>,
): Pair<Set<String>, List<MediaId>> {
    val wanted = desired.toSet()
    val twice =
        items
            .groupingBy { it.track.id }
            .eachCount()
            .filterValues { it > 1 }
            .keys
    val drop = items.filter { it.track.id !in wanted || it.track.id in twice }
    val kept = (items - drop.toSet()).mapTo(HashSet()) { it.track.id }
    return drop.mapTo(LinkedHashSet()) { it.entryId } to desired.filter { it !in kept }
}
