package io.github.kentprodan.mediatheq.provider.subsonic

import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import okhttp3.Interceptor

@Module
@InstallIn(SingletonComponent::class)
internal interface SubsonicModule {
    @Binds
    @IntoSet
    fun authInterceptor(interceptor: SubsonicAuthInterceptor): Interceptor

    companion object {
        // shortcut: no saved Subsonic accounts yet, so no request is authenticated from the source; #249 reads them.
        @Provides
        fun credentialSource(): SubsonicCredentialSource = SubsonicCredentialSource { null }
    }
}
