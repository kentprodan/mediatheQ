package io.github.kentprodan.mediatheq.core.data

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test
import kotlin.time.Duration.Companion.seconds

class SyncIdleGateTest {
    @Test
    fun `off, as on the phone, it never waits`() =
        runTest {
            val gate = SyncIdleGate().apply { setForeground(true) }
            var passed = false
            launch {
                gate.await()
                passed = true
            }
            runCurrent()

            assertThat(passed).isTrue()
        }

    @Test
    fun `on TV it waits until no key for 20 seconds, each key starting the wait again (#506)`() =
        runTest {
            val gate = SyncIdleGate().apply { setForeground(true) }
            gate.enable()
            var passed = false
            launch {
                gate.await()
                passed = true
            }
            runCurrent()
            repeat(3) {
                advanceTimeBy(15.seconds)
                gate.onKey()
                runCurrent()
            }
            assertThat(passed).isFalse()

            advanceTimeBy(21.seconds)
            assertThat(passed).isTrue()
        }

    @Test
    fun `leaving the app ends the wait at once`() =
        runTest {
            val gate = SyncIdleGate().apply { setForeground(true) }
            gate.enable()
            var passed = false
            launch {
                gate.await()
                passed = true
            }
            runCurrent()

            gate.setForeground(false)
            runCurrent()

            assertThat(passed).isTrue()
        }
}
