package io.github.kentprodan.mediatheq.core.data

import com.google.common.truth.Truth.assertThat
import io.github.kentprodan.mediatheq.core.datastore.LibraryPreferencesStore
import io.github.kentprodan.mediatheq.core.model.SmartField
import io.github.kentprodan.mediatheq.core.model.SmartLimit
import io.github.kentprodan.mediatheq.core.model.SmartLimitUnit
import io.github.kentprodan.mediatheq.core.model.SmartOp
import io.github.kentprodan.mediatheq.core.model.SmartPlaylist
import io.github.kentprodan.mediatheq.core.model.SmartRule
import io.github.kentprodan.mediatheq.core.model.SmartSort
import io.github.kentprodan.mediatheq.core.testing.InMemoryPreferencesDataStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Test

class SmartPresetsTest {
    @Test
    fun `presets give the agreed rules, sort and limit`() {
        assertThat(SmartPreset.MostPlayed.playlist("Most played")).isEqualTo(
            SmartPlaylist(
                name = "Most played",
                rules = listOf(SmartRule(SmartField.Plays, SmartOp.Greater, listOf("0"))),
                sort = SmartSort.Plays,
                descending = true,
                limit = SmartLimit(SmartLimitUnit.Tracks, 50),
            ),
        )
        assertThat(SmartPreset.LongForgotten.playlist("x").rules).containsExactly(
            SmartRule(SmartField.Plays, SmartOp.Greater, listOf("4")),
            SmartRule(SmartField.LastPlayed, SmartOp.NotInLast, listOf("180")),
        )
        assertThat(SmartPreset.NeverPlayed.playlist("x").limit).isEqualTo(SmartLimit(SmartLimitUnit.Tracks, 100))
        assertThat(
            SmartPreset.RarelyPlayed
                .playlist("x")
                .rules
                .single()
                .values,
        ).containsExactly("1", "2").inOrder()
    }

    @Test
    fun `a stored preset counts as added under any name, an edited one does not`() {
        val stored = SmartPreset.Favorites.playlist("Favorite").copy(id = 7, name = "Loved")

        assertThat(SmartPreset.Favorites.isIn(stored)).isTrue()
        assertThat(SmartPreset.Unrated.isIn(stored)).isFalse()
        assertThat(SmartPreset.Favorites.isIn(stored.copy(limit = SmartLimit(SmartLimitUnit.Tracks, 5)))).isFalse()
    }

    @Test
    fun `the page is offered until it was shown once`() =
        runTest {
            val offer = SmartPresetOffer(LibraryPreferencesStore(InMemoryPreferencesDataStore()))

            assertThat(offer.pending.first()).isTrue()
            offer.done()
            assertThat(offer.pending.first()).isFalse()
        }
}
