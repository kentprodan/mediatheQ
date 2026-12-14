package io.github.kentprodan.mediatheq.core.testing

import io.github.kentprodan.mediatheq.core.common.MqResult
import io.github.kentprodan.mediatheq.core.model.AppRelease
import io.github.kentprodan.mediatheq.core.server.AppReleaseSource

class FakeAppReleaseSource : AppReleaseSource {
    /** What every request answers; [asked] counts them. */
    var answer: MqResult<AppRelease?> = MqResult.Success(null)
    var asked = 0

    override suspend fun latest(): MqResult<AppRelease?> {
        asked++
        return answer
    }
}
