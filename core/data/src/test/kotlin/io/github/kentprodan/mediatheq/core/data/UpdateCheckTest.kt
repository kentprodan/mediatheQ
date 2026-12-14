package io.github.kentprodan.mediatheq.core.data

import com.google.common.truth.Truth.assertThat
import io.github.kentprodan.mediatheq.core.common.MqResult
import io.github.kentprodan.mediatheq.core.model.AppRelease
import io.github.kentprodan.mediatheq.core.testing.FakeAppReleaseSource
import io.github.kentprodan.mediatheq.core.testing.FakeLibraryPreferencesRepository
import kotlinx.coroutines.test.runTest
import org.junit.Test

class UpdateCheckTest {
    @Test
    fun `versions compare number by number, suffixes left out`() {
        assertThat(isNewerVersion("0.10.0", "0.9.2")).isTrue()
        assertThat(isNewerVersion("0.2.0", "0.1.0-daily")).isTrue()
        assertThat(isNewerVersion("0.2.0", "0.2.0-daily")).isFalse()
        assertThat(isNewerVersion("0.2", "0.2.0")).isFalse()
        assertThat(isNewerVersion("0.1.9", "0.2.0")).isFalse()
        assertThat(isNewerVersion("1.0.0", "0.9")).isTrue()
    }

    @Test
    fun `a newer release is offered, never while turned off`() =
        runTest {
            val releases = FakeAppReleaseSource().apply { answer = MqResult.Success(AppRelease("0.2.0", "page")) }
            val preferences = FakeLibraryPreferencesRepository()
            val check = UpdateCheck(releases, preferences)

            assertThat(check.newer("0.1.0")).isEqualTo(AppRelease("0.2.0", "page"))
            assertThat(check.newer("0.2.0")).isNull()

            preferences.preferences.value =
                preferences.preferences.value.let { it.copy(advanced = it.advanced.copy(checkUpdates = false)) }
            assertThat(check.newer("0.1.0")).isNull()
            assertThat(releases.asked).isEqualTo(2)
        }
}
