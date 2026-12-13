package io.github.kentprodan.mediatheq.core.data

import io.github.kentprodan.mediatheq.core.database.entity.SmartMatchRow
import io.github.kentprodan.mediatheq.core.model.SmartField
import io.github.kentprodan.mediatheq.core.model.SmartLimit
import io.github.kentprodan.mediatheq.core.model.SmartLimitUnit
import io.github.kentprodan.mediatheq.core.model.SmartMatch
import io.github.kentprodan.mediatheq.core.model.SmartOp
import io.github.kentprodan.mediatheq.core.model.SmartPlaylist
import io.github.kentprodan.mediatheq.core.model.SmartRule
import io.github.kentprodan.mediatheq.core.model.SmartSort
import kotlin.random.Random
import kotlin.time.Duration.Companion.days
import kotlin.time.Instant

/** A query and its arguments, in order. */
internal data class SmartSql(
    val sql: String,
    val args: List<Any>,
)

/**
 * The one query that finds a smart playlist's tracks (#695): its rules on `track` and its joins, in the playlist's
 * sort. A rule that cannot be read (a number that is not one, no value) is left out; no rule left matches every track.
 * Days count back from [now].
 */
internal fun smartQuery(
    playlist: SmartPlaylist,
    now: Instant,
): SmartSql {
    val args = mutableListOf<Any>()
    val conditions =
        playlist.rules.mapNotNull { rule ->
            val own = mutableListOf<Any>()
            condition(rule, now, own)?.also { args.addAll(own) }
        }
    val where =
        if (conditions.isEmpty()) {
            "1"
        } else {
            conditions.joinToString(if (playlist.match == SmartMatch.All) " AND " else " OR ") { "($it)" }
        }
    val direction = if (playlist.descending) "DESC" else "ASC"
    val order =
        when (playlist.sort) {
            // The random order is kept in Kotlin (stableOrder); the query only needs a fixed one.
            SmartSort.Random -> "t.id"

            SmartSort.Plays -> "t.play_count $direction"

            SmartSort.LastPlayed -> "t.last_played_at $direction"

            SmartSort.Added -> "t.date_added $direction"

            SmartSort.Year -> "al.year $direction"

            SmartSort.TrackStars -> "t.rating $direction"

            SmartSort.Artist -> "$FIRST_ARTIST COLLATE NOCASE $direction"

            SmartSort.Title -> "t.sort_name COLLATE NOCASE $direction"
        }
    val sql =
        "SELECT t.id AS id, t.duration_ms AS duration_ms, t.size_bytes AS size_bytes FROM track t " +
            "LEFT JOIN album al ON al.server_id = t.server_id AND al.id = t.album_id " +
            "WHERE $where ORDER BY $order, t.sort_name COLLATE NOCASE, t.id"
    return SmartSql(sql, args)
}

private fun condition(
    rule: SmartRule,
    now: Instant,
    args: MutableList<Any>,
): String? {
    val first = rule.values.firstOrNull()?.trim()
    return when (rule.field) {
        SmartField.Title -> text("t.title", rule.op, first, args)
        SmartField.Album -> text("t.album_title", rule.op, first, args)
        SmartField.Codec -> text("t.codec", rule.op, first, args)
        SmartField.Artist -> artist(rule.op, first, args)
        SmartField.Genre -> named(GENRE, rule.op, rule.values, args)
        SmartField.Label -> named(LABEL, rule.op, rule.values, args)
        SmartField.Year -> number("al.year", rule, 1, args)
        SmartField.Duration -> number("t.duration_ms", rule, 1000, args)
        SmartField.Plays -> number("t.play_count", rule, 1, args)
        SmartField.BitDepth -> number("t.bit_depth", rule, 1, args)
        SmartField.SampleRate -> number("t.sample_rate", rule, 1, args)
        SmartField.LastPlayed -> date("t.last_played_at", rule.op, first, now, args)
        SmartField.Added -> date("t.date_added", rule.op, first, now, args)
        SmartField.Favorite -> yesNo(rule.op, "t.is_favorite = 1", "t.is_favorite = 0")
        SmartField.Atmos -> yesNo(rule.op, ATMOS, "t.spatial_format IS NULL OR NOT ($ATMOS)")
        SmartField.TrackStars -> stars("t.rating", rule.op, first, args)
        SmartField.AlbumStars -> stars("al.rating", rule.op, first, args)
    }
}

/** A text column; Is not also keeps the tracks without the value. */
private fun text(
    column: String,
    op: SmartOp,
    value: String?,
    args: MutableList<Any>,
): String? {
    if (value.isNullOrEmpty()) return null
    return when (op) {
        SmartOp.IsNot -> {
            args += value
            "$column IS NULL OR $column <> ? COLLATE NOCASE"
        }

        else -> {
            textMatch(column, op, value, args)
        }
    }
}

/** A positive text match: Is, Contains or Starts with, case ignored. */
private fun textMatch(
    column: String,
    op: SmartOp,
    value: String,
    args: MutableList<Any>,
): String? {
    val escaped = value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")
    return when (op) {
        SmartOp.Is -> "$column = ? COLLATE NOCASE".also { args += value }
        SmartOp.Contains -> "$column LIKE ? ESCAPE '\\'".also { args += "%$escaped%" }
        SmartOp.StartsWith -> "$column LIKE ? ESCAPE '\\'".also { args += "$escaped%" }
        else -> null
    }
}

/** Any of the track's artists (featuring included) or its album's; Is not: none of them is the name. */
private fun artist(
    op: SmartOp,
    value: String?,
    args: MutableList<Any>,
): String? {
    if (value.isNullOrEmpty()) return null
    val positive = if (op == SmartOp.IsNot) SmartOp.Is else op
    val trackArgs = mutableListOf<Any>()
    val match = textMatch("a.name", positive, value, trackArgs) ?: return null
    args.addAll(trackArgs + trackArgs)
    val any =
        "EXISTS (SELECT 1 FROM track_artist ta JOIN artist a ON a.server_id = ta.server_id AND a.id = ta.artist_id " +
            "WHERE ta.server_id = t.server_id AND ta.track_id = t.id AND $match) OR " +
            "EXISTS (SELECT 1 FROM album_artist aa " +
            "JOIN artist a ON a.server_id = aa.server_id AND a.id = aa.artist_id " +
            "WHERE aa.server_id = t.server_id AND aa.album_id = t.album_id AND $match)"
    return if (op == SmartOp.IsNot) "NOT ($any)" else any
}

/** A genre or label by name: the track's own genres and its album's; Is not: none of them. */
private fun named(
    from: String,
    op: SmartOp,
    values: List<String>,
    args: MutableList<Any>,
): String? {
    val names = values.map { it.trim() }.filter { it.isNotEmpty() }
    if (names.isEmpty()) return null
    val picked = if (op == SmartOp.OneOf) names else names.take(1)
    val marks = picked.joinToString(", ") { "?" }
    val exists = from.replace("#", "IN ($marks)")
    args.addAll(List(from.count { it == '#' }) { picked }.flatten())
    return when (op) {
        SmartOp.Is, SmartOp.OneOf -> exists
        SmartOp.IsNot -> "NOT ($exists)"
        else -> null
    }
}

private fun number(
    column: String,
    rule: SmartRule,
    scale: Long,
    args: MutableList<Any>,
): String? {
    val numbers = rule.values.map { it.trim().toDoubleOrNull() ?: return null }

    fun arg(n: Double) = if (scale == 1L) n else n * scale
    return when (rule.op) {
        SmartOp.Between -> {
            if (numbers.size < 2) return null
            args += arg(minOf(numbers[0], numbers[1]))
            args += arg(maxOf(numbers[0], numbers[1]))
            "$column BETWEEN ? AND ?"
        }

        SmartOp.Greater -> {
            "$column > ?".also { args += arg(numbers.firstOrNull() ?: return null) }
        }

        SmartOp.Less -> {
            "$column < ?".also { args += arg(numbers.firstOrNull() ?: return null) }
        }

        else -> {
            null
        }
    }
}

/** Played or added in the last days, or not: never played counts as not in the last days. */
private fun date(
    column: String,
    op: SmartOp,
    value: String?,
    now: Instant,
    args: MutableList<Any>,
): String? {
    val days = value?.toIntOrNull()?.takeIf { it >= 0 } ?: return null
    args += (now - days.days).toEpochMilliseconds()
    return when (op) {
        SmartOp.InLast -> "$column >= ?"
        SmartOp.NotInLast -> "$column IS NULL OR $column < ?"
        else -> null.also { args.removeAt(args.lastIndex) }
    }
}

private fun yesNo(
    op: SmartOp,
    yes: String,
    no: String,
): String? =
    when (op) {
        SmartOp.Yes -> yes
        SmartOp.No -> no
        else -> null
    }

/** Stars (0.5 steps) on the server's 0-10 rating, one half star = 1; Unrated: no rating. */
private fun stars(
    column: String,
    op: SmartOp,
    value: String?,
    args: MutableList<Any>,
): String? {
    if (op == SmartOp.Unrated) return "$column IS NULL"
    val rating = (value?.toDoubleOrNull() ?: return null) * 2
    args += rating
    return when (op) {
        SmartOp.AtLeast -> "$column >= ?"
        SmartOp.Greater -> "$column > ?"
        SmartOp.Equal -> "ROUND($column) = ROUND(?)"
        SmartOp.AtMost -> "$column <= ?"
        else -> null.also { args.removeAt(args.lastIndex) }
    }
}

/**
 * The matches in the playlist's order and within its limit. A random order stays put (#695): the tracks of [previous]
 * that still match keep their places, new ones are shuffled with [seed] and go last.
 */
internal fun smartOrder(
    playlist: SmartPlaylist,
    matches: List<SmartMatchRow>,
    previous: List<String>,
    seed: Long,
): List<String> {
    val ordered =
        if (playlist.sort == SmartSort.Random) {
            val byId = matches.associateBy { it.id }
            val kept = previous.mapNotNull(byId::get)
            val keptIds = kept.mapTo(HashSet()) { it.id }
            kept + matches.filter { it.id !in keptIds }.shuffled(Random(seed))
        } else {
            matches
        }
    return limited(ordered, playlist.limit).map { it.id }
}

private fun limited(
    rows: List<SmartMatchRow>,
    limit: SmartLimit?,
): List<SmartMatchRow> {
    if (limit == null) return rows
    if (limit.unit == SmartLimitUnit.Tracks) return rows.take(limit.count.coerceAtLeast(0))
    val max =
        if (limit.unit == SmartLimitUnit.Hours) limit.count * HOUR_MILLIS else limit.count * GIGABYTE
    var total = 0L
    return rows.takeWhile { row ->
        total += if (limit.unit == SmartLimitUnit.Hours) row.durationMillis else row.sizeBytes ?: 0
        total <= max
    }
}

private const val HOUR_MILLIS = 3_600_000L
private const val GIGABYTE = 1_000_000_000L
private const val ATMOS = "t.spatial_format = 'DolbyAtmos'"

// A track's first credited artist, for the Artist sort.
private const val FIRST_ARTIST =
    "(SELECT a.sort_name FROM track_artist ta JOIN artist a ON a.server_id = ta.server_id AND a.id = ta.artist_id " +
        "WHERE ta.server_id = t.server_id AND ta.track_id = t.id ORDER BY ta.position LIMIT 1)"

// '#' is where the names go, once per lookup: the track's genres, then its album's.
private const val GENRE =
    "EXISTS (SELECT 1 FROM track_genre g WHERE g.server_id = t.server_id AND g.track_id = t.id " +
        "AND g.genre_name COLLATE NOCASE #) OR EXISTS (SELECT 1 FROM album_genre g WHERE g.server_id = t.server_id " +
        "AND g.album_id = t.album_id AND g.genre_name COLLATE NOCASE #)"

private const val LABEL =
    "EXISTS (SELECT 1 FROM album_label l WHERE l.server_id = t.server_id AND l.album_id = t.album_id " +
        "AND l.label_name COLLATE NOCASE #)"
