package io.github.kentprodan.mediatheq.core.server

import io.github.kentprodan.mediatheq.core.common.MqResult
import io.github.kentprodan.mediatheq.core.model.AppRelease

/** Where the app's releases are published (GitHub Releases). Nothing about the user leaves the device. */
interface AppReleaseSource {
    /** The newest published release; `null` when there is none yet. */
    suspend fun latest(): MqResult<AppRelease?>
}
