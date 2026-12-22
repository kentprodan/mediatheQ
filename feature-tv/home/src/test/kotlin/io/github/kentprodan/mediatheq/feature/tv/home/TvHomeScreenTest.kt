package io.github.kentprodan.mediatheq.feature.tv.home

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.NativeKeyEvent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performKeyPress
import androidx.compose.ui.test.pressKey
import com.google.common.truth.Truth.assertThat
import io.github.kentprodan.mediatheq.core.data.HomeItems
import io.github.kentprodan.mediatheq.core.data.TvCardStyle
import io.github.kentprodan.mediatheq.core.data.TvCarousel
import io.github.kentprodan.mediatheq.core.designsystem.tv.MediatheqTvTheme
import io.github.kentprodan.mediatheq.core.designsystem.tv.component.MqTvButton
import io.github.kentprodan.mediatheq.core.model.Album
import io.github.kentprodan.mediatheq.core.model.Artist
import io.github.kentprodan.mediatheq.core.model.HomeSection
import io.github.kentprodan.mediatheq.core.model.MediaId
import io.github.kentprodan.mediatheq.core.model.ServerId
import io.github.kentprodan.mediatheq.core.model.Video
import io.github.kentprodan.mediatheq.core.model.VideoKind
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

// A 1080p TV; plain Application, the screen gets fixed state. A remote, not a finger: D-pad keys.
@RunWith(RobolectricTestRunner::class)
@Config(application = Application::class, qualifiers = "w960dp-h540dp-land-television-xhdpi")
class TvHomeScreenTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private fun id(value: String) = MediaId(ServerId("s"), value)

    private val ada = Artist(id("ar"), "Ada")

    // More than fit on the screen, so the row can scroll the focused card to its line.
    private val albums = (1..12).map { Album(id("al$it"), "Album $it", listOf(ada)) }
    private val favorites = (1..6).map { Album(id("fa$it"), "Favorite $it", listOf(ada)) }
    private val actions = mutableListOf<TvHomeAction>()
    private val opened = mutableListOf<MediaId>()

    private val twoRows =
        TvHomeUiState.Content(
            listOf(
                TvHomeRow(HomeSection.RecentlyAddedAlbums, HomeItems.Albums(albums)),
                TvHomeRow(HomeSection.FavoriteAlbums, HomeItems.Albums(favorites)),
            ),
        )

    private fun show(
        state: TvHomeUiState = twoRows,
        // The carousel is on the Music page's Home only (owner 2026-12-14).
        music: Boolean = state is TvHomeUiState.Content && state.carousel != TvCarousel.Off,
    ) {
        composeRule.setContent {
            MediatheqTvTheme {
                TvHomeScreen(
                    state,
                    { actions += it },
                    TvHomeNavigation(onOpenAlbum = { opened += it }, onOpenArtist = { opened += it }),
                    music = music,
                )
            }
        }
    }

    private fun press(keys: List<Key>) = composeRule.onRoot().performKeyInput { keys.forEach { pressKey(it) } }

    @Test
    fun `Home opens on the first card, D-pad right moves to the next, select opens the album`() {
        show()

        composeRule.onNodeWithContentDescription("Album 1", substring = true).assertIsFocused()
        press(listOf(Key.DirectionRight))
        composeRule.onNodeWithContentDescription("Album 2", substring = true).assertIsFocused()

        press(listOf(Key.DirectionCenter))
        assertThat(opened).containsExactly(id("al2"))
    }

    @Test
    fun `wide rows of different card sizes keep the card left on each trip down and back up`() {
        fun videos(prefix: String) = (1..12).map { Video(id("$prefix$it"), VideoKind.Movie, "$prefix $it") }
        show(
            TvHomeUiState.Content(
                listOf(
                    TvHomeRow(HomeSection.ContinueWatching, HomeItems.Videos(videos("Resume"), wide = true)),
                    TvHomeRow(HomeSection.NextUp, HomeItems.Videos(videos("Next"), wide = true)),
                ),
                cardStyles =
                    mapOf(
                        HomeSection.ContinueWatching to TvCardStyle.Compact,
                        HomeSection.NextUp to TvCardStyle.Compact,
                    ),
                cardsPerScreen = mapOf(HomeSection.ContinueWatching to 3, HomeSection.NextUp to 4),
            ),
        )
        press(listOf(Key.DirectionRight, Key.DirectionRight))
        composeRule.mainClock.advanceTimeBy(1_000)
        composeRule.onNodeWithText("Resume 3").assertIsFocused()

        repeat(3) {
            press(listOf(Key.DirectionDown))
            composeRule.mainClock.advanceTimeBy(1_000)
            press(listOf(Key.DirectionUp))
            composeRule.mainClock.advanceTimeBy(1_000)
            composeRule.onNodeWithText("Resume 3").assertIsFocused()
        }
    }

    @Test
    fun `going down a row and back up returns to the same card`() {
        show()

        press(listOf(Key.DirectionRight, Key.DirectionRight))
        composeRule.onNodeWithContentDescription("Album 3", substring = true).assertIsFocused()
        press(listOf(Key.DirectionDown))
        composeRule.onNodeWithContentDescription("Album 3", substring = true).assertIsNotFocused()
        press(listOf(Key.DirectionUp))

        composeRule.onNodeWithContentDescription("Album 3", substring = true).assertIsFocused()
    }

    @Test
    fun `the menu key opens Play, Shuffle and Add to queue, and Play plays the album`() {
        show()

        press(listOf(Key.Menu))
        listOf("Play", "Shuffle", "Add to queue").forEach { composeRule.onNodeWithText(it).assertExists() }
        composeRule.onNodeWithText("Play").assertIsFocused()

        // The menu is a dialog, its own window: the key goes to it.
        composeRule.onNodeWithText("Play").performKeyInput { pressKey(Key.DirectionCenter) }
        assertThat(actions).containsExactly(TvHomeAction.Play(TvHomeTarget.Album(id("al1"))))
        composeRule.onNodeWithText("Shuffle").assertDoesNotExist()
    }

    @Test
    fun `an album's menu has Go to artist, which opens its album artist`() {
        show()

        press(listOf(Key.Menu))
        composeRule.onNodeWithText("Go to artist").assertExists()
        composeRule.onNodeWithText("Play").performKeyInput {
            repeat(3) { pressKey(Key.DirectionDown) }
            pressKey(Key.DirectionCenter)
        }

        assertThat(opened).containsExactly(ada.id)
    }

    @Test
    fun `a long press opens the menu, and letting go of select does not press Play`() {
        show()

        composeRule.onRoot().performKeyInput {
            keyDown(Key.DirectionCenter)
            advanceEventTime(1_000)
        }
        listOf("Play", "Shuffle", "Add to queue").forEach { composeRule.onNodeWithText(it).assertExists() }
        // On a TV the held key's repeats and its release go to the menu's window.
        val play = composeRule.onNodeWithText("Play")
        play.performKeyPress(center(NativeKeyEvent.ACTION_DOWN, repeat = 3))
        play.performKeyPress(center(NativeKeyEvent.ACTION_UP))

        assertThat(actions).isEmpty()
        assertThat(opened).isEmpty()
        composeRule.onNodeWithText("Shuffle").assertExists()
    }

    @Test
    fun `moving along a row keeps the focused card in the first place`() {
        show()

        repeat(4) {
            press(listOf(Key.DirectionRight))
            composeRule.mainClock.advanceTimeBy(1_000)
        }

        val card =
            composeRule
                .onNodeWithContentDescription(
                    "Album 5",
                    substring = true,
                ).assertIsFocused()
                .fetchSemanticsNode()
        // Where the first card sits (the row's 48 dp start margin); the focus scale grows it a few dp around its center.
        val left = card.boundsInRoot.left / composeRule.density.density
        assertThat(left).isWithin(8f).of(48f)
    }

    private val withCarousel =
        twoRows.copy(
            carousel = TvCarousel.Card,
            featuredSection = HomeSection.RecentlyAddedAlbums,
            featured = albums.take(3).map(Featured::AlbumItem),
        )

    @Test
    fun `with the carousel Home opens on its Play, the carousel stays in view and Play plays the slide (#521)`() {
        show(withCarousel)

        val play = composeRule.onNodeWithText("Play").assertIsFocused()
        // The slide's title above Play is still on screen: focusing Play did not scroll the carousel away.
        composeRule.onNodeWithText("Album 1").assertIsDisplayed()
        play.performKeyInput { pressKey(Key.DirectionCenter) }

        assertThat(actions).containsExactly(TvHomeAction.Play(TvHomeTarget.Album(id("al1"))))
    }

    private val fourRows =
        twoRows.copy(
            rows =
                twoRows.rows +
                    listOf(HomeSection.LastPlayedAlbums, HomeSection.MostPlayedAlbums).map {
                        TvHomeRow(it, HomeItems.Albums(albums))
                    },
        )

    @Test
    fun `Home scrolls as little as it can, the next row peeks below the focused one, its title in view (#601)`() {
        show(fourRows)

        press(listOf(Key.DirectionDown))
        composeRule.mainClock.advanceTimeBy(1_000)
        composeRule.onNodeWithContentDescription("Favorite 1", substring = true).assertIsFocused()
        // Scrolled only so far that the row fits with the next one peeking: it sits low, not pulled to the top.
        val title = composeRule.onNodeWithText("Favorite albums").assertIsDisplayed().fetchSemanticsNode()
        val height =
            composeRule
                .onRoot()
                .fetchSemanticsNode()
                .size.height
        assertThat(title.boundsInRoot.top / height).isGreaterThan(0.2f)
        // The next row's title is on screen under the focused row.
        composeRule.onNodeWithText("Last played albums").assertIsDisplayed()

        press(listOf(Key.DirectionUp))
        composeRule.mainClock.advanceTimeBy(1_000)
        composeRule.onNodeWithText("Recently added albums").assertIsDisplayed()
    }

    @Test
    fun `the carousel is not pinned, it scrolls away as the rows come up, and back with Up (#601)`() {
        show(withCarousel.copy(rows = fourRows.rows, carousel = TvCarousel.Immersive))

        repeat(2) {
            press(listOf(Key.DirectionDown))
            composeRule.mainClock.advanceTimeBy(1_000)
        }
        composeRule.onNodeWithText("Play").assertIsNotDisplayed()

        repeat(3) {
            press(listOf(Key.DirectionUp))
            composeRule.mainClock.advanceTimeBy(1_000)
        }
        composeRule.onNodeWithText("Play").assertIsFocused().assertIsDisplayed()
        // The whole slide came back, its title above Play included.
        composeRule.onNodeWithText("Album 1").assertIsDisplayed()
    }

    @Test
    fun `Left on a later slide goes back a slide, only the first slide lets focus out to the left (#569)`() {
        composeRule.setContent {
            MediatheqTvTheme {
                Row {
                    // Stands in for the menu at the left of the screen.
                    MqTvButton("Menu", {})
                    TvHomeScreen(withCarousel, { actions += it }, TvHomeNavigation(), music = true)
                }
            }
        }
        composeRule.onNodeWithText("Play").assertIsFocused()

        press(listOf(Key.DirectionRight))
        composeRule.mainClock.advanceTimeBy(1_000)
        press(listOf(Key.DirectionRight))
        composeRule.mainClock.advanceTimeBy(1_000)
        press(listOf(Key.DirectionLeft))
        composeRule.mainClock.advanceTimeBy(1_000)

        composeRule.onNodeWithText("Menu").assertIsNotFocused()
        composeRule.onNodeWithText("Play").assertIsFocused().performKeyInput { pressKey(Key.DirectionCenter) }
        assertThat(actions).containsExactly(TvHomeAction.Play(TvHomeTarget.Album(id("al2"))))
        press(listOf(Key.DirectionLeft, Key.DirectionLeft))
        composeRule.onNodeWithText("Menu").assertIsFocused()
    }

    @Test
    fun `the carousel moves on about every 8 s while the focus is on the rows, and stays put while it has it (#600)`() {
        show(withCarousel)
        composeRule.mainClock.advanceTimeBy(20_000)

        press(listOf(Key.DirectionDown))
        composeRule.mainClock.advanceTimeBy(8_500)
        press(listOf(Key.DirectionUp))
        composeRule.mainClock.advanceTimeBy(1_000)

        composeRule.onNodeWithText("Play").assertIsFocused().performKeyInput { pressKey(Key.DirectionCenter) }
        assertThat(actions).containsExactly(TvHomeAction.Play(TvHomeTarget.Album(id("al2"))))
    }

    @Test
    fun `Right then Left at once keeps the focus on the carousel (#600)`() {
        show(withCarousel)

        press(listOf(Key.DirectionRight))
        composeRule.mainClock.advanceTimeBy(100)
        press(listOf(Key.DirectionLeft))
        composeRule.mainClock.advanceTimeBy(2_000)

        composeRule.onNodeWithText("Play").assertIsFocused().performKeyInput { pressKey(Key.DirectionCenter) }
        assertThat(actions).containsExactly(TvHomeAction.Play(TvHomeTarget.Album(id("al1"))))
    }

    @Test
    fun `D-pad down leaves the carousel for the first row (#521)`() {
        show(withCarousel)

        press(listOf(Key.DirectionDown))

        composeRule.onNodeWithContentDescription("Album 1", substring = true).assertIsFocused()
    }

    @Test
    fun `an immersive row shows the focused card's details only once the focus rests (#521)`() {
        // Rows below, so the list can scroll the immersive row as far as the focus asks.
        val below =
            listOf(HomeSection.LastPlayedAlbums, HomeSection.MostPlayedAlbums).map {
                TvHomeRow(it, HomeItems.Albums(albums))
            }
        show(twoRows.copy(rows = twoRows.rows + below, immersiveRows = setOf(HomeSection.FavoriteAlbums)))
        composeRule.mainClock.autoAdvance = false

        press(listOf(Key.DirectionDown))
        composeRule.mainClock.advanceTimeBy(200)
        composeRule.onNodeWithText("Favorite 1").assertDoesNotExist()
        composeRule.mainClock.advanceTimeBy(800)

        // The details at the top of the row are on screen: the row, not only its card, was brought into view.
        composeRule.onNodeWithText("Favorite 1").assertIsDisplayed()
    }

    @Test
    fun `an immersive row never shows the card of the row the focus came from (#521)`() {
        show(twoRows.copy(immersiveRows = setOf(HomeSection.RecentlyAddedAlbums, HomeSection.FavoriteAlbums)))
        composeRule.mainClock.autoAdvance = false
        composeRule.mainClock.advanceTimeBy(1_000)
        composeRule.onNodeWithText("Album 1").assertExists()

        press(listOf(Key.DirectionDown))
        // The first row's details faded out, the focus has not rested on the new card yet.
        composeRule.mainClock.advanceTimeBy(400)
        composeRule.onNodeWithText("Album 1").assertDoesNotExist()
        composeRule.mainClock.advanceTimeBy(600)

        composeRule.onNodeWithText("Favorite 1").assertExists()
    }

    private fun center(
        action: Int,
        repeat: Int = 0,
    ) = KeyEvent(NativeKeyEvent(0L, 0L, action, NativeKeyEvent.KEYCODE_DPAD_CENTER, repeat))
}
