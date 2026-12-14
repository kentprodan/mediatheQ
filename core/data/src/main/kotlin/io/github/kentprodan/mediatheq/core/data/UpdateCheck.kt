package io.github.kentprodan.mediatheq.core.data

import io.github.kentprodan.mediatheq.core.common.MqResult
import io.github.kentprodan.mediatheq.core.model.AppRelease
import io.github.kentprodan.mediatheq.core.server.AppReleaseSource
import kotlinx.coroutines.flow.first
import javax.inject.Inject

/** The update check (distribution, owner 2026-12-13): a newer release than the running one, unless turned off. */
class UpdateCheck
    @Inject
    constructor(
        private val releases: AppReleaseSource,
        private val preferences: LibraryPreferencesRepository,
    ) {
        /** The release to offer instead of [current] (the app's version name); `null` when off, none or unreachable. */
        suspend fun newer(current: String): AppRelease? {
            if (!preferences.preferences
                    .first()
                    .advanced.checkUpdates
            ) {
                return null
            }
            val latest = (releases.latest() as? MqResult.Success)?.value ?: return null
            return latest.takeIf { isNewerVersion(it.version, current) }
        }
    }

/**
 * Whether [candidate] ("0.10.0") is after [current] ("0.9.2-daily"): number by number; anything after a `-` is left
 * out, so a daily build of 0.2.0 is not offered 0.2.0. A part that is no number counts as 0.
 */
fun isNewerVersion(
    candidate: String,
    current: String,
): Boolean {
    fun parts(version: String) = version.substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }
    val a = parts(candidate)
    val b = parts(current)
    for (i in 0 until maxOf(a.size, b.size)) {
        val x = a.getOrElse(i) { 0 }
        val y = b.getOrElse(i) { 0 }
        if (x != y) return x > y
    }
    return false
}
