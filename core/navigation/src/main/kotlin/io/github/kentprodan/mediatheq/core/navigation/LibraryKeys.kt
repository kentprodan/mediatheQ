package io.github.kentprodan.mediatheq.core.navigation

import androidx.navigation3.runtime.NavKey
import io.github.kentprodan.mediatheq.core.model.HomeSection
import io.github.kentprodan.mediatheq.core.model.LibraryShortcut
import io.github.kentprodan.mediatheq.core.model.MediaId
import kotlinx.serialization.Serializable

/** An album's page (#11). */
@Serializable
data class AlbumKey(
    @Serializable(with = MediaIdSerializer::class) val id: MediaId,
    /** Which card opened it (#418): the cover flies back to that card, not to another one of the same album. */
    val coverOrigin: String? = null,
) : NavKey

/** An artist's page (#15). */
@Serializable
data class ArtistKey(
    @Serializable(with = MediaIdSerializer::class) val id: MediaId,
    /** Which card opened it (#681): the picture flies back to that card, not to another one of the same artist. */
    val coverOrigin: String? = null,
) : NavKey

/** Every played track of an artist, most played first: the artist page's "Show all" (#133). */
@Serializable
data class ArtistTopTracksKey(
    @Serializable(with = MediaIdSerializer::class) val id: MediaId,
) : NavKey

/** A genre's page (#130). */
@Serializable
data class GenreKey(
    @Serializable(with = MediaIdSerializer::class) val id: MediaId,
) : NavKey

/** Every track of a genre, most played first: the genre page's "Show all" (#134). */
@Serializable
data class GenreTopTracksKey(
    @Serializable(with = MediaIdSerializer::class) val id: MediaId,
) : NavKey

/** A record label's page (#131): its albums; [name] titles the page. */
@Serializable
data class RecordLabelKey(
    @Serializable(with = MediaIdSerializer::class) val id: MediaId,
    val name: String,
) : NavKey

/** A playlist's page (#16). */
@Serializable
data class PlaylistKey(
    @Serializable(with = MediaIdSerializer::class) val id: MediaId,
) : NavKey

/** A smart playlist's page (#696): the rules' current result. */
@Serializable
data class SmartPlaylistKey(
    val id: Long,
) : NavKey

/** The smart playlist editor (#696), full screen; [id] `0` = a new one. */
@Serializable
data class SmartPlaylistEditorKey(
    val id: Long = 0,
) : NavKey

/** The smart playlist presets (#697), from Settings. */
@Serializable
data object SmartPresetsKey : NavKey

/**
 * The "Add to playlist" dialog (#16) for [trackIds], in order. With no tracks it only creates an empty playlist.
 * shortcut: the ids live in the saved back stack (~70 bytes each); pass an album id instead if lists of thousands appear.
 */
@Serializable
data class AddToPlaylistKey(
    val trackIds: List<
        @Serializable(with = MediaIdSerializer::class)
        MediaId,
    >,
) : NavKey

/** A Library list opened from the hub (#129), on top of the Library tab: it has a Back button. */
@Serializable
data class LibraryListKey(
    val shortcut: LibraryShortcut,
) : NavKey

/** The albums of a year (#129); [year] `null` = albums without a year. */
@Serializable
data class YearKey(
    val year: Int?,
) : NavKey

/** A Home section's full list (#183), from its header on Home: a Library list in the section's order, with Back. */
@Serializable
data class HomeSectionListKey(
    val section: HomeSection,
) : NavKey

/** The Movies grid (#270), opened from the Library hub: it has a Back button. */
@Serializable
data object MoviesKey : NavKey

/** The Series grid (#270), opened from the Library hub. */
@Serializable
data object SeriesListKey : NavKey

/** A person's page (#432, TV): the movies and series of the library they are in. */
@Serializable
data class PersonKey(
    @Serializable(with = MediaIdSerializer::class) val id: MediaId,
    val name: String,
) : NavKey

/** One genre's or studio's movies or series (#522, TV): a card of the Genres or Studios / Networks tab. */
@Serializable
data class VideoGroupKey(
    val series: Boolean,
    val studio: Boolean,
    val name: String,
) : NavKey

/** One collection's movies (#426, TV). */
@Serializable
data class VideoCollectionKey(
    @Serializable(with = MediaIdSerializer::class) val id: MediaId,
) : NavKey

/** A movie's page (#270: a placeholder until #273). */
@Serializable
data class MovieKey(
    @Serializable(with = MediaIdSerializer::class) val id: MediaId,
) : NavKey

/** A series' page (#270: a placeholder until #273). */
@Serializable
data class SeriesKey(
    @Serializable(with = MediaIdSerializer::class) val id: MediaId,
) : NavKey

/**
 * The full-screen video player (ADR 0049), pushed on the current tab's stack: it plays [id] from [startPositionMs], or
 * with [attach] shows it as it plays (opened again from the mini player).
 */
@Serializable
data class VideoPlayerKey(
    @Serializable(with = MediaIdSerializer::class) val id: MediaId,
    val startPositionMs: Long = 0,
    val attach: Boolean = false,
) : NavKey
