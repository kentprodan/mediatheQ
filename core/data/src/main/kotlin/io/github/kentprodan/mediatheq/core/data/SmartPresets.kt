package io.github.kentprodan.mediatheq.core.data

import io.github.kentprodan.mediatheq.core.datastore.LibraryPreferencesStore
import io.github.kentprodan.mediatheq.core.model.SmartField
import io.github.kentprodan.mediatheq.core.model.SmartLimit
import io.github.kentprodan.mediatheq.core.model.SmartLimitUnit
import io.github.kentprodan.mediatheq.core.model.SmartOp
import io.github.kentprodan.mediatheq.core.model.SmartPlaylist
import io.github.kentprodan.mediatheq.core.model.SmartRule
import io.github.kentprodan.mediatheq.core.model.SmartSort
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import javax.inject.Inject

/** The default smart playlists (#697); the screen names them in the phone's language. */
enum class SmartPreset(
    private val rules: List<SmartRule>,
    private val sort: SmartSort,
    private val descending: Boolean = false,
    private val limit: SmartLimit? = null,
) {
    MostPlayed(
        listOf(rule(SmartField.Plays, SmartOp.Greater, "0")),
        SmartSort.Plays,
        true,
        SmartLimit(SmartLimitUnit.Tracks, 50),
    ),
    RecentlyAdded(listOf(rule(SmartField.Added, SmartOp.InLast, "30")), SmartSort.Added, true),
    LongForgotten(
        listOf(rule(SmartField.Plays, SmartOp.Greater, "4"), rule(SmartField.LastPlayed, SmartOp.NotInLast, "180")),
        SmartSort.Random,
    ),
    NeverPlayed(
        listOf(rule(SmartField.Plays, SmartOp.Less, "1")),
        SmartSort.Random,
        limit = SmartLimit(SmartLimitUnit.Tracks, 100),
    ),
    Unrated(listOf(SmartRule(SmartField.TrackStars, SmartOp.Unrated)), SmartSort.Random),
    Favorites(listOf(SmartRule(SmartField.Favorite, SmartOp.Yes)), SmartSort.Added, true),
    RarelyPlayed(listOf(SmartRule(SmartField.Plays, SmartOp.Between, listOf("1", "2"))), SmartSort.Random),
    ;

    fun playlist(name: String): SmartPlaylist =
        SmartPlaylist(name = name, rules = rules, sort = sort, descending = descending, limit = limit)

    /** [playlist] is this preset, whatever its name: added already (an edited one no longer counts). */
    fun isIn(playlist: SmartPlaylist): Boolean = playlist.copy(id = 0, name = "") == playlist(name = "")
}

private fun rule(
    field: SmartField,
    op: SmartOp,
    value: String,
) = SmartRule(field, op, listOf(value))

/** Whether the presets page still has to be shown once (#697): to new and to existing installs alike. */
class SmartPresetOffer
    @Inject
    constructor(
        private val store: LibraryPreferencesStore,
    ) {
        val pending: Flow<Boolean> = store.values.map { it.smartPresetsOffered != true }.distinctUntilChanged()

        suspend fun done() = store.setSmartPresetsOffered()
    }
