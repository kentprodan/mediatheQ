package io.github.kentprodan.mediatheq.core.model

/**
 * A smart playlist (#695): rules over the synced library, evaluated on the phone, the same for Jellyfin and Navidrome
 * and offline. [match] joins the rules (one level, no nested groups); an empty rule list matches every track.
 */
data class SmartPlaylist(
    val id: Long = 0,
    val name: String,
    val match: SmartMatch = SmartMatch.All,
    val rules: List<SmartRule> = emptyList(),
    val sort: SmartSort = SmartSort.Random,
    val descending: Boolean = false,
    /** `null`: every matching track. */
    val limit: SmartLimit? = null,
    /** The server playlist kept in step with this one (#698); `null` = phone only. */
    val serverCopy: MediaId? = null,
    /** The server copy was deleted by someone: the page tells once. */
    val serverCopyLost: Boolean = false,
    /** Downloaded (#699): its tracks stay downloaded as the rules change. */
    val downloaded: Boolean = false,
) {
    /** The same rules, order and limit: what the playlist is, whatever its name or server copy. */
    fun sameRulesAs(other: SmartPlaylist): Boolean =
        match == other.match && rules == other.rules && sort == other.sort && descending == other.descending &&
            limit == other.limit
}

enum class SmartMatch { All, Any }

/**
 * One rule: [field] compared by [op] with [values]. Text and lists take their strings, numbers their numbers as text
 * (two for [SmartOp.Between]), days for the date operators, stars (0.5 steps) for the ratings; Yes / No and Unrated
 * take none.
 */
data class SmartRule(
    val field: SmartField,
    val op: SmartOp,
    val values: List<String> = emptyList(),
)

enum class SmartField(
    val kind: SmartFieldKind,
) {
    Title(SmartFieldKind.Text),
    Album(SmartFieldKind.Text),

    /** Any of the track's artists (featuring included) or the album artist. */
    Artist(SmartFieldKind.Text),
    Genre(SmartFieldKind.List),
    Label(SmartFieldKind.List),
    Year(SmartFieldKind.Number),

    /** In seconds. */
    Duration(SmartFieldKind.Number),
    Plays(SmartFieldKind.Number),
    LastPlayed(SmartFieldKind.Date),
    Added(SmartFieldKind.Date),
    Favorite(SmartFieldKind.YesNo),

    /** The track's own stars; the album's are never used in their place. */
    TrackStars(SmartFieldKind.Stars),
    AlbumStars(SmartFieldKind.Stars),
    Codec(SmartFieldKind.Text),
    BitDepth(SmartFieldKind.Number),

    /** In Hz. */
    SampleRate(SmartFieldKind.Number),
    Atmos(SmartFieldKind.YesNo),
}

enum class SmartFieldKind(
    val ops: List<SmartOp>,
) {
    Text(listOf(SmartOp.Is, SmartOp.IsNot, SmartOp.Contains, SmartOp.StartsWith)),
    List(listOf(SmartOp.Is, SmartOp.IsNot, SmartOp.OneOf)),
    Number(listOf(SmartOp.Between, SmartOp.Greater, SmartOp.Less)),
    Date(listOf(SmartOp.InLast, SmartOp.NotInLast)),
    YesNo(listOf(SmartOp.Yes, SmartOp.No)),
    Stars(listOf(SmartOp.AtLeast, SmartOp.Greater, SmartOp.Equal, SmartOp.AtMost, SmartOp.Unrated)),
}

enum class SmartOp {
    Is,
    IsNot,
    Contains,
    StartsWith,
    OneOf,
    Between,
    Greater,
    Less,
    InLast,
    NotInLast,
    Yes,
    No,
    AtLeast,
    Equal,
    AtMost,
    Unrated,
}

enum class SmartSort { Random, Plays, LastPlayed, Added, Year, TrackStars, Artist, Title }

/** How long the list may get: [count] tracks, hours or gigabytes. */
data class SmartLimit(
    val unit: SmartLimitUnit,
    val count: Int,
)

enum class SmartLimitUnit { Tracks, Hours, Gigabytes }
