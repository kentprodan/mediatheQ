package io.github.kentprodan.mediatheq.feature.widget

import android.content.Context
import androidx.glance.appwidget.updateAll
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import io.github.kentprodan.mediatheq.core.common.ApplicationScope
import io.github.kentprodan.mediatheq.core.playback.NowPlayingWatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@Module
@InstallIn(SingletonComponent::class)
internal object WidgetModule {
    /** Every change of the current item redraws the placed widgets. */
    @Provides
    @IntoSet
    fun widgetWatcher(
        @ApplicationContext context: Context,
        @ApplicationScope scope: CoroutineScope,
    ): NowPlayingWatcher = NowPlayingWatcher { scope.launch { NowPlayingWidget().updateAll(context) } }
}
