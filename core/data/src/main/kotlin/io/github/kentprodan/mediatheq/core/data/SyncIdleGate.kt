package io.github.kentprodan.mediatheq.core.data

import android.os.Process
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import kotlinx.coroutines.withTimeoutOrNull
import java.util.concurrent.Executors
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration.Companion.seconds

/**
 * On TV (#506), a full sync the app starts by itself waits until nobody is using the app (it is in the background, or no
 * key was pressed for [IDLE_AFTER]) and runs at background thread priority, so it never competes with scrolling. Off on
 * the phone: there [await] returns at once.
 */
@Singleton
class SyncIdleGate
    @Inject
    constructor() {
        @Volatile private var enabled = false
        private val foreground = MutableStateFlow(false)
        private val keys = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

        /** Where a sync runs: a background priority thread once [enable]d, else the caller's own. */
        @Volatile var dispatcher: CoroutineDispatcher? = null
            private set

        /** Called once by the TV app, as it starts: in use until it says otherwise, so a sync due at start waits too. */
        fun enable() {
            enabled = true
            foreground.value = true
            dispatcher =
                Executors
                    .newSingleThreadExecutor { task ->
                        Thread({
                            Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND)
                            task.run()
                        }, "LibrarySync")
                    }.asCoroutineDispatcher()
        }

        fun setForeground(value: Boolean) {
            foreground.value = value
        }

        /** A key was pressed. */
        fun onKey() {
            keys.tryEmit(Unit)
        }

        /** Returns once the app is idle; at once while not [enable]d. */
        suspend fun await() {
            if (!enabled) return
            while (foreground.value) {
                val left = foreground.filter { !it }.map { }
                // Nothing for IDLE_AFTER: idle. A key starts the wait again; leaving the app ends it.
                withTimeoutOrNull(IDLE_AFTER) { merge(keys, left).first() } ?: return
            }
        }

        internal companion object {
            val IDLE_AFTER = 20.seconds
        }
    }
