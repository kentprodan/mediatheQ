package io.github.kentprodan.mediatheq.provider.github

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import io.github.kentprodan.mediatheq.core.server.AppReleaseSource

@Module
@InstallIn(SingletonComponent::class)
internal interface GitHubModule {
    @Binds
    fun releases(source: GitHubReleaseSource): AppReleaseSource
}
