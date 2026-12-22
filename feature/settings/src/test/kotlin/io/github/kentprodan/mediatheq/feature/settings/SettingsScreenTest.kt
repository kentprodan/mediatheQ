package io.github.kentprodan.mediatheq.feature.settings

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.filterToOne
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isHeading
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import com.google.common.truth.Truth.assertThat
import io.github.kentprodan.mediatheq.core.data.AdvancedPreferences
import io.github.kentprodan.mediatheq.core.data.AlbumButton
import io.github.kentprodan.mediatheq.core.data.AlbumPagePreferences
import io.github.kentprodan.mediatheq.core.data.AppFont
import io.github.kentprodan.mediatheq.core.data.ArtistPagePreferences
import io.github.kentprodan.mediatheq.core.data.ArtistPlayAction
import io.github.kentprodan.mediatheq.core.data.AudioPreferences
import io.github.kentprodan.mediatheq.core.data.AutoActionsPreferences
import io.github.kentprodan.mediatheq.core.data.AutoDownloads
import io.github.kentprodan.mediatheq.core.data.AutoOffline
import io.github.kentprodan.mediatheq.core.data.BehaviorSwitch
import io.github.kentprodan.mediatheq.core.data.ColorSource
import io.github.kentprodan.mediatheq.core.data.FadeCurve
import io.github.kentprodan.mediatheq.core.data.GenrePagePreferences
import io.github.kentprodan.mediatheq.core.data.HomePreferences
import io.github.kentprodan.mediatheq.core.data.ImagePreferences
import io.github.kentprodan.mediatheq.core.data.KeepScreenOn
import io.github.kentprodan.mediatheq.core.data.LibraryHubStyle
import io.github.kentprodan.mediatheq.core.data.LibraryPagePreferences
import io.github.kentprodan.mediatheq.core.data.LibraryPreferences
import io.github.kentprodan.mediatheq.core.data.MainNavEntry
import io.github.kentprodan.mediatheq.core.data.MediaListPreferences
import io.github.kentprodan.mediatheq.core.data.NavigationPreferences
import io.github.kentprodan.mediatheq.core.data.NowPlayingColors
import io.github.kentprodan.mediatheq.core.data.NowPlayingPreferences
import io.github.kentprodan.mediatheq.core.data.PlayerBackground
import io.github.kentprodan.mediatheq.core.data.PlayerProgress
import io.github.kentprodan.mediatheq.core.data.PlaylistButton
import io.github.kentprodan.mediatheq.core.data.PlaylistHeaderBackground
import io.github.kentprodan.mediatheq.core.data.PlaylistPagePreferences
import io.github.kentprodan.mediatheq.core.data.RatingMode
import io.github.kentprodan.mediatheq.core.data.SearchPagePreferences
import io.github.kentprodan.mediatheq.core.data.StreamingQuality
import io.github.kentprodan.mediatheq.core.data.SwipeAction
import io.github.kentprodan.mediatheq.core.data.ThemeMode
import io.github.kentprodan.mediatheq.core.data.ThemePreferences
import io.github.kentprodan.mediatheq.core.data.TopButton
import io.github.kentprodan.mediatheq.core.data.TrackAction
import io.github.kentprodan.mediatheq.core.data.TransitionsPreferences
import io.github.kentprodan.mediatheq.core.designsystem.theme.MediatheqTheme
import io.github.kentprodan.mediatheq.core.designsystem.theme.MqSeedPresets
import io.github.kentprodan.mediatheq.core.model.AppMode
import io.github.kentprodan.mediatheq.core.model.HomeSection
import io.github.kentprodan.mediatheq.core.model.LibraryShortcut
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, qualifiers = "w412dp-h915dp-xxhdpi")
class SettingsScreenTest {
    // In Music mode the Home page lists the music sections; the video ones keep their place after them (#275).
    private val musicSections = HomeSection.entries.filter { it.allowed(AppMode.Music) }
    private val videoSections = HomeSection.entries.filterNot { it.allowed(AppMode.Music) }

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val actions = mutableListOf<SettingsAction>()
    private val events = mutableListOf<String>()
    private val opened = mutableListOf<SettingsPage>()

    private fun show(
        page: SettingsPage,
        content: SettingsUiState = SettingsUiState.Content(),
    ) {
        composeRule.setContent {
            MediatheqTheme {
                SettingsPageScreen(
                    page,
                    content,
                    { actions += it },
                    onOpenOutputs = { events += "outputs" },
                    onBack = { events += "back" },
                    onOpenTheme = { events += "theme" },
                    onOpenAdvanced = { events += "advanced" },
                    onOpenBehavior = { events += "behavior" },
                    onOpenDecoding = { events += "decoding" },
                    onOpenAutoActions = { events += "auto" },
                    onOpenTransitions = { events += "transitions" },
                    onOpenStoragePage = { opened += it },
                    onOpenHomeSection = { events += "section ${it.name}" },
                )
            }
        }
    }

    /** The titles of a page's rows, so every setting is on exactly one page. */
    private fun assertRows(vararg titles: String) {
        titles.forEach { title ->
            scrollTo(title)
            composeRule.onAllNodesWithText(title).assertCountEquals(1)
        }
    }

    private fun scrollTo(text: String) =
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(text, substring = true))

    @Test
    fun `each network has its own quality chips, the current one selected`() {
        show(
            SettingsPage.Decoding,
            SettingsUiState.Content(AudioPreferences(meteredQuality = StreamingQuality.Kbps128)),
        )

        // Mobile data first, then Wi-Fi.
        composeRule.onAllNodesWithText("128 kbps")[0].assertIsSelected()
        composeRule.onAllNodesWithText("Original")[1].assertIsSelected()
        composeRule.onAllNodesWithText("256 kbps")[1].performClick()

        assertThat(
            actions,
        ).containsExactly(SettingsAction.SetStreamingQuality(metered = false, StreamingQuality.Kbps256))
    }

    @Test
    fun `switches are whole rows with their state`() {
        show(SettingsPage.StorageMedia)
        scrollTo("Wi-Fi only")

        composeRule.onNode(isToggleable() and hasText("Wi-Fi only")).assertIsOn().performClick()

        assertThat(actions).containsExactly(SettingsAction.SetDownloadsUnmeteredOnly(false))
    }

    @Test
    fun `the offline mode switch sends its new state`() {
        show(SettingsPage.StorageGeneral)
        scrollTo("Offline mode")

        composeRule.onNode(isToggleable() and hasText("Offline mode")).assertIsOff().performClick()

        assertThat(actions).containsExactly(SettingsAction.SetOfflineMode(true))
    }

    @Test
    fun `the rating choice sends the mode`() {
        show(SettingsPage.Interface)
        scrollTo("Half stars")

        composeRule.onNodeWithText("Half stars").performClick()

        assertThat(actions).containsExactly(SettingsAction.SetRatingMode(RatingMode.HalfStars))
    }

    @Test
    fun `a server with whole stars only offers no half stars`() {
        show(SettingsPage.Interface, SettingsUiState.Content(library = LibraryPreferences(halfStarsAvailable = false)))
        scrollTo("Whole stars")

        composeRule.onNodeWithText("Half stars").assertDoesNotExist()
    }

    @Test
    fun `playback opens the output settings, and back works`() {
        show(SettingsPage.Playback)

        composeRule.onNode(hasText("Outputs") and hasClickAction()).performClick()
        composeRule.onNodeWithContentDescription("Back").performClick()

        assertThat(events).containsExactly("outputs", "back").inOrder()
    }

    @Test
    fun `each page holds its own settings`() {
        show(SettingsPage.Interface)
        assertRows("Theme", "Album grid columns", "Star ratings")
    }

    @Test
    fun `the playback hub holds its pages, normalization lives per output`() {
        show(SettingsPage.Playback)
        assertRows("Quality and transcoding", "Outputs")
        composeRule.onNodeWithText("Volume normalization").assertDoesNotExist()
    }

    @Test
    fun `the decoding page holds both bitrates and instant transcoding`() {
        show(SettingsPage.Decoding)
        assertRows("Mobile data quality", "Wi-Fi quality", "Always transcode")
    }

    @Test
    fun `the offline, cache and download hub opens its four pages`() {
        show(SettingsPage.Storage)
        listOf("General", "Media", "Playback", "Images").forEach {
            composeRule.onNode(hasText(it) and hasClickAction()).performClick()
        }

        assertThat(opened)
            .containsExactly(
                SettingsPage.StorageGeneral,
                SettingsPage.StorageMedia,
                SettingsPage.StoragePlayback,
                SettingsPage.StorageImages,
            ).inOrder()
    }

    @Test
    fun `each offline, cache and download page holds its own settings`() {
        show(SettingsPage.StorageGeneral)
        assertRows("Offline mode", "Automatic offline mode")
    }

    @Test
    fun `the media page holds the download settings`() {
        show(SettingsPage.StorageMedia)
        assertRows("Wi-Fi only", "Download quality", "Parallel downloads")
    }

    @Test
    fun `the playback page holds the cache with its intro`() {
        show(SettingsPage.StoragePlayback)
        assertRows("Streaming cache")
        composeRule.onNodeWithText("Downloads are separate", substring = true).assertExists()
    }

    @Test
    fun `the images page holds the three cover switches, off by default`() {
        show(SettingsPage.StorageImages)
        assertRows("Keep images offline", "Images on Wi-Fi only", "High quality images")
        composeRule.onNode(isToggleable() and hasText("High quality images")).assertIsOff().performClick()

        assertThat(actions).containsExactly(SettingsAction.SetImages(ImagePreferences(highQuality = true)))
    }

    @Test
    fun `automatic offline mode and download quality are choice dialogs`() {
        show(SettingsPage.StorageGeneral)
        composeRule.onNode(hasText("Automatic offline mode") and hasClickAction()).performClick()
        composeRule.onNodeWithText("Not on Wi-Fi").performClick()

        assertThat(actions).containsExactly(SettingsAction.SetAutoOffline(AutoOffline.NotOnWifi))
    }

    @Test
    fun `automatic downloads of favorites is a choice dialog, and its remove switch is off while disabled`() {
        show(SettingsPage.StorageMedia)
        scrollTo("Remove unfavorited downloads")
        composeRule.onNode(isToggleable() and hasText("Remove unfavorited downloads")).assertIsNotEnabled()

        composeRule.onNode(hasText("Download favorites") and hasClickAction()).performClick()
        composeRule.onNodeWithText("Favorite tracks and albums").performClick()

        assertThat(actions).containsExactly(SettingsAction.SetAutoDownloads(AutoDownloads.TracksAndAlbums))
    }

    @Test
    fun `the download quality dialog offers no 128 kbps, and max downloads are chips`() {
        show(SettingsPage.StorageMedia)
        composeRule.onNode(hasText("Download quality") and hasClickAction()).performClick()
        composeRule.onNodeWithText("128 kbps").assertDoesNotExist()
        composeRule.onNodeWithText("192 kbps").performClick()
        scrollTo("Parallel downloads")
        composeRule.onNodeWithText("4").performClick()

        assertThat(actions)
            .containsExactly(
                SettingsAction.SetDownloadQuality(StreamingQuality.Kbps192),
                SettingsAction.SetMaxParallelDownloads(4),
            ).inOrder()
    }

    @Test
    fun `the General page's Restore defaults resets offline mode and its automatic mode`() {
        restore(SettingsPage.StorageGeneral)
        assertThat(actions).containsExactly(SettingsAction.RestoreOfflineDefaults)
    }

    @Test
    fun `the Media page's Restore defaults resets the download settings`() {
        restore(SettingsPage.StorageMedia)
        assertThat(actions).containsExactly(SettingsAction.RestoreDownloadDefaults)
    }

    @Test
    fun `the Playback page's Restore defaults sets the cache back to 2 GB`() {
        restore(SettingsPage.StoragePlayback)
        assertThat(actions).containsExactly(SettingsAction.SetStreamingCacheGb(AudioPreferences.DEFAULT_CACHE_GB))
    }

    @Test
    fun `the Images page's Restore defaults resets the cover switches`() {
        restore(SettingsPage.StorageImages)
        assertThat(actions).containsExactly(SettingsAction.SetImages(null))
    }

    private fun restore(page: SettingsPage) {
        show(page)
        scrollTo("Restore defaults")
        composeRule.onNodeWithText("Restore defaults").performClick()
        composeRule.onNode(hasText("Restore") and hasClickAction()).performClick()
    }

    @Test
    fun `a page shows nothing until its settings are read`() {
        show(SettingsPage.Interface, SettingsUiState.Loading)

        composeRule.onNodeWithText("Theme").assertDoesNotExist()
    }

    @Test
    fun `group titles are headings`() {
        show(SettingsPage.Interface)

        composeRule.onNode(isHeading() and hasText("Appearance")).assertExists()
        // The page settings rows push Ratings below the fold.
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(isHeading() and hasText("Ratings"))
        composeRule.onNode(isHeading() and hasText("Ratings")).assertExists()
    }

    @Test
    fun `the interface page opens Theme, font and colors`() {
        show(SettingsPage.Interface)

        composeRule.onNodeWithText("Theme").performClick()

        assertThat(events).containsExactly("theme")
    }

    @Test
    fun `the theme page holds the theme, Now playing, typography and restore settings`() {
        show(SettingsPage.Theme)
        assertRows(
            "Light and dark",
            "Colors",
            "Current colors",
            "Player colors",
            "Keep app background",
            "Instant color changes",
            "Restore defaults",
        )
    }

    @Test
    fun `a theme choice sends every theme setting with the one changed`() {
        show(SettingsPage.Theme)

        composeRule.onNodeWithText("Black").performClick()

        assertThat(actions).containsExactly(SettingsAction.SetTheme(ThemePreferences(mode = ThemeMode.Black)))
    }

    @Test
    fun `the custom color shows only with the custom color source`() {
        show(SettingsPage.Theme)
        composeRule.onNodeWithContentDescription("Hue").assertDoesNotExist()

        composeRule.onNodeWithText("Custom color").performClick()
        assertThat(actions).containsExactly(SettingsAction.SetTheme(ThemePreferences(colorSource = ColorSource.Custom)))
    }

    @Test
    fun `a preset seed sets the custom color`() {
        val theme = ThemePreferences(colorSource = ColorSource.Custom)
        show(SettingsPage.Theme, SettingsUiState.Content(library = LibraryPreferences(theme = theme)))

        composeRule.onNodeWithContentDescription("Color 3 of 8").performClick()

        assertThat(actions).containsExactly(SettingsAction.SetTheme(theme.copy(customSeed = MqSeedPresets[2])))
    }

    @Test
    fun `the Now playing dialog shows the current choice, and a tap applies another and closes`() {
        show(SettingsPage.Theme)
        scrollTo("Player colors")

        composeRule.onNodeWithText("Player colors").performClick()
        composeRule.onNode(isSelectable() and hasText("Cover")).assertIsSelected()
        composeRule.onNodeWithText("Cover vibrant").performClick()

        assertThat(actions)
            .containsExactly(
                SettingsAction.SetTheme(ThemePreferences(nowPlayingColors = NowPlayingColors.CoverVibrant)),
            )
        composeRule.onNodeWithText("Cover vibrant").assertDoesNotExist()
    }

    @Test
    fun `the typography dialog sets the font`() {
        show(SettingsPage.Theme)
        scrollTo("Font")

        composeRule.onAllNodesWithText("Font").filterToOne(hasClickAction()).performClick()
        composeRule.onNodeWithText("Lato").performClick()

        assertThat(actions).containsExactly(SettingsAction.SetTheme(ThemePreferences(font = AppFont.Lato)))
    }

    @Test
    fun `restore defaults asks first, and Cancel changes nothing`() {
        show(SettingsPage.Theme)
        scrollTo("Restore defaults")

        composeRule.onNodeWithText("Restore defaults").performClick()
        composeRule.onNodeWithText("Restore all options on this page to their default value?").assertExists()
        composeRule.onNodeWithText("Cancel").performClick()

        assertThat(actions).isEmpty()
        composeRule.onNodeWithText("Restore all options on this page to their default value?").assertDoesNotExist()
    }

    @Test
    fun `restore defaults resets the page after confirming`() {
        show(SettingsPage.Theme)
        scrollTo("Restore defaults")

        composeRule.onNodeWithText("Restore defaults").performClick()
        // The group title says "Restore" too: the dialog's button is the clickable one.
        composeRule.onNode(hasText("Restore") and hasClickAction()).performClick()

        assertThat(actions).containsExactly(SettingsAction.RestoreThemeDefaults)
    }

    @Test
    fun `in the entries dialog Home cannot be unchecked and a tap toggles an entry`() {
        composeRule.setContent {
            MediatheqTheme {
                NavEntriesList(
                    navEntriesDraft(NavigationPreferences.DEFAULT_ENTRIES),
                    { actions += it },
                )
            }
        }

        composeRule.onNode(hasText("Home") and isToggleable()).assertIsNotEnabled()
        // The dialog's list scrolls: Tracks sits below the fold.
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Tracks"))
        composeRule.onNode(hasText("Tracks") and isToggleable()).assertIsOff().performClick()

        assertThat(actions).containsExactly(SettingsAction.ToggleNavEntry(MainNavEntry.Tracks))
    }

    @Test
    fun `the navigation page opens the entries dialog and sets a switch`() {
        show(SettingsPage.Navigation)

        composeRule.onNode(hasText("Tabs") and hasClickAction()).performClick()
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Open player on play"))
        composeRule.onNode(hasText("Open player on play") and isToggleable()).performClick()

        assertThat(actions)
            .containsExactly(
                SettingsAction.OpenNavEntries,
                SettingsAction.SetNavigation(NavigationPreferences(expandPlayer = true)),
            ).inOrder()
    }

    @Test
    fun `media lists switches and choice dialogs apply at once`() {
        show(SettingsPage.MediaLists)

        composeRule.onNode(hasText("Inverted sort arrows") and isToggleable()).performClick()
        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Swipe left"))
        composeRule.onNode(hasText("Swipe left") and hasClickAction()).performClick()
        composeRule.onNode(hasText("Disabled") and isSelectable()).performClick()

        assertThat(actions)
            .containsExactly(
                SettingsAction.SetMediaLists(MediaListPreferences(invertedSortArrows = true)),
                SettingsAction.SetMediaLists(MediaListPreferences(swipeLeft = SwipeAction.Disabled)),
            ).inOrder()
    }

    @Test
    fun `media lists hidden top buttons apply only with OK`() {
        show(SettingsPage.MediaLists)

        composeRule.onNode(hasText("Hidden top buttons") and hasClickAction()).performClick()
        composeRule.onNode(hasText("Shuffle") and isToggleable()).performClick()
        composeRule.onNodeWithText("Cancel").performClick()
        assertThat(actions).isEmpty()

        composeRule.onNode(hasText("Hidden top buttons") and hasClickAction()).performClick()
        composeRule.onNode(hasText("Shuffle") and isToggleable()).assertIsOff().performClick()
        composeRule.onNode(hasText("Play next") and isToggleable()).performClick()
        composeRule.onNodeWithText("OK").performClick()

        assertThat(actions)
            .containsExactly(
                SettingsAction.SetMediaLists(
                    // Play next starts hidden (#535): its tap shows it again.
                    MediaListPreferences(hiddenTopButtons = setOf(TopButton.AddToQueue, TopButton.Shuffle)),
                ),
            )
    }

    @Test
    fun `now playing switches and choice dialogs apply at once`() {
        show(SettingsPage.NowPlaying)

        composeRule.onNode(hasText("Floating mini player") and isToggleable()).performClick()
        composeRule.onNode(hasText("Background") and hasClickAction()).performClick()
        composeRule.onNode(hasText("Theme background") and isSelectable()).performClick()

        assertThat(actions)
            .containsExactly(
                SettingsAction.SetNowPlaying(NowPlayingPreferences(floatingMiniPlayer = false)),
                SettingsAction.SetNowPlaying(NowPlayingPreferences(background = PlayerBackground.Theme)),
            ).inOrder()
    }

    @Test
    fun `the stars row is off and disabled while ratings are off, the fallback while no waveform is used`() {
        val content = SettingsUiState.Content()
        show(
            SettingsPage.NowPlaying,
            content.copy(
                library =
                    content.library.copy(
                        ratingMode = RatingMode.Off,
                        nowPlaying = NowPlayingPreferences(progress = PlayerProgress.Basic),
                    ),
            ),
        )

        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Rating stars"))
        composeRule.onNode(hasText("Rating stars") and isToggleable()).assertIsOff().assertIsNotEnabled()
        composeRule.onNode(hasText("Ratings are off", substring = true)).assertExists()
        composeRule.onNode(hasText("Not used", substring = true)).assertExists()
    }

    @Test
    fun `a section's gear opens its own settings`() {
        show(SettingsPage.Home)

        composeRule.onNodeWithContentDescription("Settings for Favorite albums").performClick()

        assertThat(events).containsExactly("section FavoriteAlbums")
    }

    @Test
    fun `the eye hides or shows a section and TalkBack can move it`() {
        show(SettingsPage.Home)

        composeRule
            .onNodeWithContentDescription(
                "Show Favorite albums",
            ).assert(hasStateDescription("Shown"))
            .performClick()
        composeRule.onNodeWithContentDescription("Show Recently added tracks").performClick()
        // Rows come in Home's order: the second one moves up.
        val secondRow = composeRule.onAllNodes(hasCustomActions())[1].fetchSemanticsNode()
        secondRow.config[SemanticsActions.CustomActions].first { it.label == "Move up" }.action()

        val defaults = HomePreferences()
        assertThat(actions)
            .containsExactly(
                SettingsAction.SetHomeHidden(defaults.hidden + HomeSection.FavoriteAlbums),
                SettingsAction.SetHomeHidden(defaults.hidden - HomeSection.RecentlyAddedTracks),
                SettingsAction.SetHomeOrder(
                    listOf(musicSections[1], musicSections[0]) + musicSections.drop(2) + videoSections,
                ),
            ).inOrder()
    }

    @Test
    fun `reset active rows asks first`() {
        show(SettingsPage.Home)

        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Reset active rows"))
        composeRule.onNode(hasText("Reset active rows") and hasClickAction()).performClick()
        composeRule.onAllNodes(hasText("Reset active rows") and hasClickAction()).onLast().performClick()

        assertThat(actions).containsExactly(SettingsAction.ResetHomeRows)
    }

    private fun hasCustomActions() = SemanticsMatcher.keyIsDefined(SemanticsActions.CustomActions)

    private fun hasStateDescription(value: String) =
        SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, value)

    @Test
    fun `dragging a section by its handle saves the new order once, on drop`() {
        show(SettingsPage.Home)
        val first = composeRule.onAllNodes(hasCustomActions())[0]
        val rowHeight =
            first
                .fetchSemanticsNode()
                .size.height
                .toFloat()

        // The handle sits at the start of the row.
        first.performTouchInput {
            val handle = Offset(left + width * HANDLE_FRACTION, centerY)
            down(handle)
            moveBy(Offset(0f, rowHeight * 0.6f))
            moveBy(Offset(0f, rowHeight * 0.6f))
            up()
        }
        composeRule.waitForIdle()

        assertThat(actions)
            .containsExactly(
                SettingsAction.SetHomeOrder(
                    listOf(musicSections[1], musicSections[0]) + musicSections.drop(2) + videoSections,
                ),
            )
    }

    @Test
    fun `a drag that ends where it started saves nothing`() {
        show(SettingsPage.Home)

        composeRule.onAllNodes(hasCustomActions())[0].performTouchInput {
            val handle = Offset(left + width * HANDLE_FRACTION, centerY)
            down(handle)
            moveBy(Offset(0f, height * 0.2f))
            moveBy(Offset(0f, -height * 0.2f))
            up()
        }
        composeRule.waitForIdle()

        assertThat(actions).isEmpty()
    }

    @Test
    fun `the library page opens the organize dialog and applies a column choice at once`() {
        // Columns apply to the grid (the list is the default, #535).
        val grid = LibraryPreferences(libraryPage = LibraryPagePreferences(style = LibraryHubStyle.Grid))
        show(SettingsPage.Library, SettingsUiState.Content(library = grid))

        composeRule.onNode(hasText("Library shortcuts") and hasClickAction()).performClick()
        composeRule.onNode(hasText("2") and isSelectable()).performClick()

        assertThat(actions)
            .containsExactly(
                SettingsAction.OpenLibraryShortcuts,
                SettingsAction.SetLibraryPage(LibraryPagePreferences(style = LibraryHubStyle.Grid, columns = 2)),
            ).inOrder()
    }

    @Test
    fun `the library organize dialog checks, moves, and answers OK and Cancel`() {
        var draft by mutableStateOf(OrganizeDraft.of(LibraryShortcut.entries, LibraryShortcut.entries))
        composeRule.setContent {
            MediatheqTheme {
                LibraryShortcutsDialog(draft) { action ->
                    actions += action
                    if (action is SettingsAction.ToggleLibraryShortcut) draft = draft.toggle(action.shortcut)
                }
            }
        }

        composeRule.onNode(hasText("Tracks") and isToggleable()).assertIsOn().performClick()
        composeRule.onNode(hasText("Tracks") and isToggleable()).assertIsOff()
        val secondRow = composeRule.onAllNodes(hasCustomActions())[1].fetchSemanticsNode()
        secondRow.config[SemanticsActions.CustomActions].first { it.label == "Move up" }.action()
        composeRule.onNodeWithText("OK").performClick()
        composeRule.onNodeWithText("Cancel").performClick()

        assertThat(actions)
            .containsExactly(
                SettingsAction.ToggleLibraryShortcut(LibraryShortcut.Tracks),
                SettingsAction.MoveLibraryShortcut(1, 0),
                SettingsAction.ConfirmLibraryShortcuts,
                SettingsAction.DismissLibraryShortcuts,
            ).inOrder()
    }

    @Test
    fun `columns hide in the List style`() {
        show(
            SettingsPage.Library,
            SettingsUiState.Content(
                library = LibraryPreferences(libraryPage = LibraryPagePreferences(style = LibraryHubStyle.List)),
            ),
        )

        composeRule.onNodeWithText("Columns").assertDoesNotExist()
        composeRule.onNodeWithText("List").assertExists()
    }

    @Test
    fun `the album page switches apply at once and its order row opens the organize dialog`() {
        show(SettingsPage.Album)

        composeRule.onNode(hasText("Quality") and isToggleable()).performClick()
        composeRule.onNode(hasText("Section order") and hasClickAction()).performClick()

        assertThat(actions)
            .containsExactly(
                SettingsAction.SetAlbumPage(AlbumPagePreferences(showQuality = false)),
                SettingsAction.OpenAlbumSections,
            ).inOrder()
    }

    @Test
    fun `hidden album buttons are checked in the dialog and stored only with OK`() {
        show(SettingsPage.Album)

        composeRule.onNode(hasText("Hidden buttons") and hasClickAction()).performClick()
        composeRule.onNode(hasText("Resume") and isToggleable()).performClick()
        composeRule.onNode(hasText("Favorite") and isToggleable()).performClick()
        composeRule.onNodeWithText("OK").performClick()

        assertThat(actions)
            .containsExactly(
                SettingsAction.SetAlbumPage(
                    AlbumPagePreferences(
                        hiddenButtons =
                            AlbumPagePreferences().hiddenButtons + AlbumButton.Resume + AlbumButton.Favorite,
                    ),
                ),
            )
    }

    @Test
    fun `the artist page switches and columns apply at once and its order row opens the organize dialog`() {
        show(SettingsPage.Artist)

        composeRule.onNode(hasText("Appears on") and isToggleable()).performClick()
        composeRule.onNode(hasText("Section order") and hasClickAction()).performClick()
        composeRule.onNode(hasText("2") and hasClickAction()).performClick()

        assertThat(actions)
            .containsExactly(
                SettingsAction.SetArtistPage(ArtistPagePreferences(showAppearsOn = false)),
                SettingsAction.OpenArtistSections,
                SettingsAction.SetArtistPage(ArtistPagePreferences(albumColumns = 2)),
            ).inOrder()
    }

    @Test
    fun `the artist play action is chosen in its dialog`() {
        show(SettingsPage.Artist)

        composeRule.onNode(hasText("Play") and hasClickAction()).performClick()
        composeRule.onNodeWithText("All tracks shuffled").performClick()

        assertThat(actions)
            .containsExactly(
                SettingsAction.SetArtistPage(ArtistPagePreferences(playAction = ArtistPlayAction.AllShuffled)),
            )
    }

    @Test
    fun `the genre page switches apply at once and its dynamic colors are chosen in a dialog`() {
        show(SettingsPage.Genre)

        composeRule.onNode(hasText("Album artists") and isToggleable()).performClick()
        composeRule.onNode(hasText("Dynamic colors") and hasClickAction()).performClick()
        composeRule.onNodeWithText("From header image").performClick()

        assertThat(actions)
            .containsExactly(
                SettingsAction.SetGenrePage(GenrePagePreferences(showAlbumArtists = true)),
                SettingsAction.SetGenrePage(GenrePagePreferences(dynamicColors = true)),
            ).inOrder()
    }

    @Test
    fun `the playlist page background and hidden buttons are chosen in dialogs`() {
        show(SettingsPage.Playlist)

        composeRule.onNode(hasText("Header background") and hasClickAction()).performClick()
        composeRule.onNodeWithText("Image color (gradient)").performClick()
        composeRule.onNode(hasText("Hidden buttons") and hasClickAction()).performClick()
        composeRule.onNodeWithText("Favorite").performClick()
        composeRule.onNodeWithText("OK").performClick()

        assertThat(actions)
            .containsExactly(
                SettingsAction.SetPlaylistPage(
                    PlaylistPagePreferences(headerBackground = PlaylistHeaderBackground.ImageColor),
                ),
                SettingsAction.SetPlaylistPage(
                    PlaylistPagePreferences(
                        hiddenButtons =
                            PlaylistPagePreferences().hiddenButtons + PlaylistButton.Favorite,
                    ),
                ),
            ).inOrder()
    }

    @Test
    fun `the search page switches apply at once and the track action is chosen in a dialog`() {
        show(SettingsPage.Search)

        composeRule.onNode(hasText("Favorite button") and hasClickAction()).performClick()
        composeRule.onNode(hasText("Track tap") and hasClickAction()).performClick()
        composeRule.onNodeWithText("Play next").performClick()

        assertThat(actions)
            .containsExactly(
                SettingsAction.SetSearchPage(SearchPagePreferences(showFavorite = false)),
                SettingsAction.SetSearchPage(SearchPagePreferences(trackAction = TrackAction.PlayNext)),
            ).inOrder()
    }

    @Test
    fun `the advanced settings apply at once, a dialog choice and a switch`() {
        show(SettingsPage.Advanced)

        composeRule.onNode(hasText("Keep screen on") and hasClickAction()).performClick()
        composeRule.onNodeWithText("While Now Playing is open").performClick()
        composeRule.onNode(hasText("Hide status bar") and hasClickAction()).performClick()

        assertThat(actions)
            .containsExactly(
                SettingsAction.SetAdvanced(AdvancedPreferences(keepScreenOn = KeepScreenOn.NowPlaying)),
                SettingsAction.SetAdvanced(AdvancedPreferences(hideStatusBar = true)),
            ).inOrder()
    }

    @Test
    fun `Interface opens Advanced settings`() {
        show(SettingsPage.Interface)

        composeRule.onNode(hasScrollToNodeAction()).performScrollToNode(hasText("Advanced settings"))
        composeRule.onNode(hasText("Advanced settings") and hasClickAction()).performClick()

        assertThat(events).containsExactly("advanced")
    }

    @Test
    fun `the Playback hub opens its pages and the output settings`() {
        show(SettingsPage.Playback)

        composeRule.onNode(hasText("Quality and transcoding") and hasClickAction()).performClick()
        composeRule.onNode(hasText("Playback") and hasClickAction()).performClick()
        composeRule.onNode(hasText("Outputs") and hasClickAction()).performClick()

        assertThat(events).containsExactly("decoding", "behavior", "outputs").inOrder()
    }

    @Test
    fun `Bluetooth lyrics is off by default on the Playback page and applies at once`() {
        show(SettingsPage.PlaybackBehavior)
        scrollTo("Bluetooth lyrics")

        composeRule.onNode(isToggleable() and hasText("Bluetooth lyrics")).assertIsOff().performClick()

        assertThat(actions).containsExactly(SettingsAction.SetBehavior(BehaviorSwitch.BluetoothLyrics, true))
    }

    @Test
    fun `the Playback hub opens Transitions`() {
        show(SettingsPage.Playback)
        scrollTo("Transitions")

        composeRule.onNode(hasText("Transitions") and hasClickAction()).performClick()

        assertThat(events).containsExactly("transitions")
    }

    @Test
    fun `fades show Disabled or their length, and a slider saves its new length`() {
        show(
            SettingsPage.Transitions,
            SettingsUiState.Content(AudioPreferences(transitions = TransitionsPreferences(fadeOutMs = 300))),
        )
        assertRows("Fade in", "Fade out")
        // Fade in; crossfade, further down, is disabled too.
        composeRule.onAllNodesWithText("Disabled")[0].assertExists()
        composeRule.onNodeWithText("300 ms").assertExists()

        composeRule
            .onNodeWithContentDescription("Fade in")
            .performSemanticsAction(SemanticsActions.SetProgress) { it(500f) }

        assertThat(actions)
            .containsExactly(SettingsAction.SetTransitions(TransitionsPreferences(fadeInMs = 500, fadeOutMs = 300)))
    }

    @Test
    fun `crossfade shows its length in seconds, and its curves apply at once (#219)`() {
        val on = TransitionsPreferences(crossfadeMs = 6_000)
        show(SettingsPage.Transitions, SettingsUiState.Content(AudioPreferences(transitions = on)))
        scrollTo("Crossfade length")
        composeRule.onNodeWithText("6 s").assertExists()

        composeRule
            .onNodeWithContentDescription("Crossfade length")
            .performSemanticsAction(SemanticsActions.SetProgress) { it(9_000f) }
        scrollTo("Fade in curve")
        composeRule.onAllNodesWithText("Linear")[1].performClick()

        assertThat(actions)
            .containsExactly(
                SettingsAction.SetTransitions(on.copy(crossfadeMs = 9_000)),
                SettingsAction.SetTransitions(on.copy(fadeInCurve = FadeCurve.Linear)),
            ).inOrder()
    }

    @Test
    fun `with crossfade disabled its switch and curves are hidden`() {
        show(SettingsPage.Transitions)
        scrollTo("Crossfade length")

        composeRule.onNodeWithText("Smart fades").assertDoesNotExist()
        composeRule.onNodeWithText("Fade out curve").assertDoesNotExist()
    }

    @Test
    fun `fades restore their defaults after a confirmation`() {
        show(SettingsPage.Transitions)
        scrollTo("Restore defaults")
        composeRule.onNodeWithText("Restore defaults").performClick()
        composeRule.onNode(hasText("Restore") and hasClickAction()).performClick()

        assertThat(actions).containsExactly(SettingsAction.SetTransitions(null))
    }

    @Test
    fun `the Playback hub opens Automatic actions`() {
        show(SettingsPage.Playback)
        scrollTo("Automatic actions")

        composeRule.onNode(hasText("Automatic actions") and hasClickAction()).performClick()

        assertThat(events).containsExactly("auto")
    }

    @Test
    fun `automatic actions show their defaults, say Android's limit and apply at once`() {
        show(SettingsPage.AutoActions)
        assertRows(
            "Volume auto play / pause",
            "Headphone auto play",
            "Bluetooth auto play",
            "Pause playback on task removal",
            "Ignore remote stop command",
        )
        scrollTo("Volume auto play / pause")
        composeRule.onNode(isToggleable() and hasText("Volume auto play / pause")).assertIsOff()
        composeRule
            .onNode(isToggleable() and hasText("Headphone auto play"))
            .assertIsOn()
            .assert(hasText("for about 10 minutes after a pause", substring = true))
        scrollTo("Bluetooth auto play")
        composeRule.onNode(isToggleable() and hasText("Bluetooth auto play")).assertIsOff().performClick()
        scrollTo("Ignore remote stop command")
        composeRule.onNode(isToggleable() and hasText("Ignore remote stop command")).assertIsOn()

        assertThat(actions)
            .containsExactly(SettingsAction.SetAutoActions(AutoActionsPreferences(bluetoothPlay = true)))
    }

    @Test
    fun `automatic actions restore their defaults after a confirmation`() {
        show(
            SettingsPage.AutoActions,
            SettingsUiState.Content(AudioPreferences(autoActions = AutoActionsPreferences(true))),
        )
        scrollTo("Restore defaults")
        composeRule.onNodeWithText("Restore defaults").performClick()
        // The group title says "Restore" too: the dialog's button is the clickable one.
        composeRule.onNode(hasText("Restore") and hasClickAction()).performClick()

        assertThat(actions).containsExactly(SettingsAction.SetAutoActions(null))
    }

    @Test
    fun `decoding and behavior switches apply at once`() {
        show(SettingsPage.Decoding)
        composeRule.onNode(hasText("Always transcode") and hasClickAction()).performClick()
        composeRule.onAllNodesWithText("192 kbps")[0].performClick()

        assertThat(actions)
            .containsExactly(
                SettingsAction.SetForceInstantTranscoding(true),
                SettingsAction.SetStreamingQuality(metered = true, StreamingQuality.Kbps192),
            ).inOrder()
    }

    @Test
    fun `a playback behavior switch applies at once`() {
        show(SettingsPage.PlaybackBehavior)

        composeRule.onNode(hasText("Weighted shuffle") and hasClickAction()).performClick()

        assertThat(actions).containsExactly(SettingsAction.SetBehavior(BehaviorSwitch.WeightedShuffle, false))
    }
}

/** Where the drag handle is across a Home page row. */
private const val HANDLE_FRACTION = 0.06f
