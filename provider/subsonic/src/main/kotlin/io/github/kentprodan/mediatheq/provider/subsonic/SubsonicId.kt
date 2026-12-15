package io.github.kentprodan.mediatheq.provider.subsonic

import io.github.kentprodan.mediatheq.core.model.MediaId
import io.github.kentprodan.mediatheq.core.model.ServerId

/**
 * Subsonic ids inside the app carry their kind (subsonic skill, plan section 5): the server's API takes `id`, `albumId`
 * or `artistId` by kind, and genres and labels have only names.
 */
internal enum class SubsonicId(
    val prefix: String,
) {
    Song("s/"),
    Album("al/"),
    Artist("ar/"),
    Playlist("pl/"),
    Genre("ge/"),
    Label("lb/"),
    ;

    fun of(
        serverId: ServerId,
        raw: String,
    ) = MediaId(serverId, prefix + raw)

    companion object {
        /** The server's id of [id], without the kind; `null` when [id] is not of [kind]. */
        fun raw(
            id: MediaId,
            kind: SubsonicId,
        ): String? = id.itemId.takeIf { it.startsWith(kind.prefix) }?.removePrefix(kind.prefix)
    }
}
