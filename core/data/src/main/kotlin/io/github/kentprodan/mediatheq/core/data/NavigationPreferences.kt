package io.github.kentprodan.mediatheq.core.data

import io.github.kentprodan.mediatheq.core.model.AppMode
import io.github.kentprodan.mediatheq.core.model.HomeSection
import io.github.kentprodan.mediatheq.core.model.TvLogoSize
import io.github.kentprodan.mediatheq.core.model.TvTitlePage
import io.github.kentprodan.mediatheq.core.model.TvTitleStyle

/** A destination the main navigation can show (#122). */
enum class MainNavEntry {
    Home,
    Library,
    Albums,
    AlbumArtists,
    Genres,
    RecordLabels,
    Playlists,
    Tracks,
    Search,
    Downloads,

    /** The video grids as tabs of their own (#325), off by default. */
    Movies,
    Series,
    ;

    /**
     * Shown in [mode] (ADR 0051): the music lists only with music, Movies and Series only with video; Home, Library,
     * Search and Downloads always.
     */
    fun allowed(mode: AppMode): Boolean =
        when (this) {
            Home, Library, Search, Downloads -> true
            Albums, AlbumArtists, Genres, RecordLabels, Playlists, Tracks -> mode.music
            Movies, Series -> mode.video
        }
}

/** How the main navigation looks in portrait. With a FAB, the last entry becomes the FAB. */
enum class PortraitNavStyle { BottomBar, FloatingToolbar, FloatingToolbarWithFab }

/** How the main navigation looks in landscape. */
enum class LandscapeNavStyle { NavigationRail, SameAsPortrait }

/** What tapping a track in a list does. */
enum class TrackAction {
    /** The list becomes the queue, starting at the tapped track. */
    Play,
    PlayOnlyThis,
    PlayNext,
    AddToQueue,
}

/** Settings -> Interface -> Navigation and media start (#122). */
data class NavigationPreferences(
    /** Always valid: see [validNavEntries]. */
    val entries: List<MainNavEntry> = DEFAULT_ENTRIES,
    val portraitStyle: PortraitNavStyle = PortraitNavStyle.BottomBar,
    val landscapeStyle: LandscapeNavStyle = LandscapeNavStyle.NavigationRail,
    /** Of the navigation container's background, 0-100 in steps of [TRANSPARENCY_STEP]. */
    val transparencyPercent: Int = 0,
    val slowStartMessages: Boolean = true,
    val trackAction: TrackAction = TrackAction.Play,
    val expandPlayer: Boolean = false,
    /** TV (#444): a plain fast fade between pages instead of the standard fade and slight scale; the default (#509). */
    val simpleTransitions: Boolean = true,
    /** TV (#510): a corner overlay with frames per second and slow frames. */
    val showFrameRate: Boolean = false,
    /** TV (#521): the featured carousel at the top of Home. */
    val tvCarousel: TvCarousel = TvCarousel.Card,
    /**
     * TV (#575): the Home sections the carousel mixes, in order; `null` = the default (new movies, new episodes and
     * Continue watching with video, else new albums).
     */
    val tvCarouselSources: List<HomeSection>? = null,
    /** TV (#521): the carousel leaves out watched movies and episodes. */
    val tvCarouselSkipWatched: Boolean = true,
    /** TV (#521): Home rows shown as immersive lists (the focused card's backdrop and details behind the row). */
    val tvImmersiveRows: Set<HomeSection> = emptySet(),
    /** TV (#520): how the side menu opens. */
    val tvMenuStyle: TvMenuStyle = TvMenuStyle.Modal,
    /** TV (#523): the title of the detail pages; the logo by default. A page set on its own (#619) is in [tvTitles]. */
    val tvTitle: TvTitleStyle = TvTitleStyle.Logo,
    /** TV (#578): the logo title's size; a page set on its own (#619) is in [tvLogoSizes]. */
    val tvLogoSize: TvLogoSize = TvLogoSize.Medium,
    /** TV (#619): the title of each detail page; a page missing here keeps [tvTitle]. */
    val tvTitles: Map<TvTitlePage, TvTitleStyle> = emptyMap(),
    /** TV (#619): the logo size of each detail page; a page missing here keeps [tvLogoSize]. */
    val tvLogoSizes: Map<TvTitlePage, TvLogoSize> = emptyMap(),
    /** TV (#517): detail pages take their accent from the poster or cover; off keeps Iris. */
    val tvPosterAccent: Boolean = false,
    /** TV (owner 2026-12-14): Next up joins Continue watching in the two large cards on top of Home. */
    val tvMergeNextUp: Boolean = true,
    /** TV (owner 2026-12-14): the score under a movie's or a series' card. */
    val tvCardScore: TvCardScore = TvCardScore.Critics,
    /** TV (#518): the card variant a Home row uses; a row missing here keeps its own default. */
    val tvCardStyles: Map<HomeSection, TvCardStyle> = emptyMap(),
    /** TV (#604): how many cards of a Home row fit on screen ([CARDS_PER_SCREEN]); a row missing here keeps its default. */
    val tvCardsPerScreen: Map<HomeSection, Int> = emptyMap(),
    /**
     * TV (#621): the order of Home's rows, sections and genre rows together, as [tvRowId]s; empty = the sections'
     * order, then the genres. Rows missing here go last.
     */
    val tvRowOrder: List<String> = emptyList(),
    /** TV (#621): a genre row's card variant; a genre missing here shows posters. */
    val tvGenreCardStyles: Map<String, TvCardStyle> = emptyMap(),
    /** TV (#621): how many of a genre row's cards fit on screen; a genre missing here keeps the default. */
    val tvGenreCardsPerScreen: Map<String, Int> = emptyMap(),
    /** TV (#621): Home shows the music rows too; off, Home keeps to movies and series (with video only). */
    val tvHomeMusic: Boolean = true,
    /** TV (#622): the Music page's Home, set on its own. */
    val tvMusicHome: TvHomeLayout = TvHomeLayout(),
) {
    companion object {
        const val MAX_ENTRIES = 6
        const val TRANSPARENCY_STEP = 10
        val DEFAULT_ENTRIES =
            listOf(MainNavEntry.Home, MainNavEntry.Library, MainNavEntry.Search, MainNavEntry.Downloads)
    }
}

/** A TV Home row's id (#621): the section's name, or [GENRE_ROW] and the genre. */
fun tvRowId(section: HomeSection): String = section.name

fun tvRowId(genre: String): String = GENRE_ROW + genre

const val GENRE_ROW = "genre:"

/**
 * The ids of TV Home's rows (#621), [sections] (in their order) and [genres] together, in [tvOrder]'s order; rows it
 * does not name keep their default place after them.
 */
fun tvRowIds(
    sections: List<HomeSection>,
    genres: List<String>,
    tvOrder: List<String>,
): List<String> {
    val all = sections.map(::tvRowId) + genres.map(::tvRowId)
    val ordered = tvOrder.filter { it in all }.distinct()
    return ordered + all.filter { it !in ordered }
}

/** The title [page] shows (#619). */
fun NavigationPreferences.tvTitleOf(page: TvTitlePage): TvTitleStyle = tvTitles[page] ?: tvTitle

/** The logo size [page] shows (#619). */
fun NavigationPreferences.tvLogoSizeOf(page: TvTitlePage): TvLogoSize = tvLogoSizes[page] ?: tvLogoSize

/**
 * [entries] without repeats, with [MainNavEntry.Home] (added first when missing: Settings is reached from it) and at
 * most [NavigationPreferences.MAX_ENTRIES], dropping the extra ones at the end.
 */
fun validNavEntries(entries: List<MainNavEntry>): List<MainNavEntry> {
    val distinct = entries.distinct()
    val withHome = if (MainNavEntry.Home in distinct) distinct else listOf(MainNavEntry.Home) + distinct
    var others = 0
    return withHome.filter { it == MainNavEntry.Home || others++ < NavigationPreferences.MAX_ENTRIES - 1 }
}

/**
 * The entries the navigation shows in [mode] (ADR 0051): the chosen ones, or the defaults when [mode] drops any of them
 * (the choice stays stored, so switching back brings it back).
 */
fun NavigationPreferences.entriesFor(mode: AppMode): List<MainNavEntry> =
    if (entries.all { it.allowed(mode) }) entries else NavigationPreferences.DEFAULT_ENTRIES

/** [percent] clamped to 0-100 and rounded to the nearest step. */
fun validTransparency(percent: Int): Int {
    val step = NavigationPreferences.TRANSPARENCY_STEP
    return (percent.coerceIn(0, 100) + step / 2) / step * step
}

/** The guideline's TV card variants (#518), chosen per Home row. */
enum class TvCardStyle { Standard, Classic, Compact, WideStandard, WideClassic }

/**
 * The guideline's card layouts (#604): how many cards fill the row. The guideline's smallest card (124 dp) fits six,
 * not five: it was labelled 5, so a stored 5 is dropped and that row takes the default, the same width. One card per
 * screen is gone too (owner, #716): a stored 1 is dropped the same way.
 */
val CARDS_PER_SCREEN = listOf(2, 3, 4, 6)

/** TV Home's featured carousel (#521, Google TV guidelines): off, an inset card, or immersive (full width). */
enum class TvCarousel { Off, Card, Immersive }

/**
 * The TV side menu's style (#520, Google TV guidelines): Modal floats over the dimmed screen (the default), Standard
 * pushes the screen aside while open.
 */
enum class TvMenuStyle { Modal, Standard, Top }

/** The score under a TV card: the critics' (Rotten Tomatoes), the public one (IMDb on most servers), or none. */
enum class TvCardScore { Critics, Public, Off }

/** The TV carousel's sections when none are chosen (#575, owner): new movies, new episodes, Continue watching. */
val DefaultTvCarouselSources: List<HomeSection> =
    listOf(HomeSection.RecentlyAddedMovies, HomeSection.RecentlyAddedEpisodes, HomeSection.ContinueWatching)
