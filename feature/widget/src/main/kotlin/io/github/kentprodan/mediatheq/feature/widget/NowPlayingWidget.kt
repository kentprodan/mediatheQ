package io.github.kentprodan.mediatheq.feature.widget

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.view.KeyEvent
import androidx.annotation.OptIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.actionSendBroadcast
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.action.actionStartService
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.media3.common.util.UnstableApi
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.toBitmap
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import io.github.kentprodan.mediatheq.core.playback.EXTRA_OPEN_PLAYER
import io.github.kentprodan.mediatheq.core.playback.MediatheqMediaButtonReceiver
import io.github.kentprodan.mediatheq.core.playback.MediatheqPlaybackService
import io.github.kentprodan.mediatheq.core.playback.NowPlayingWidgetState
import io.github.kentprodan.mediatheq.core.playback.WidgetNowPlaying
import io.github.kentprodan.mediatheq.core.designsystem.R as DesignR

/**
 * The home screen player (owner 2026-12-13): the cover, title and artist (a tap opens the player), then previous,
 * play / pause and next as media buttons, so with the app closed play resumes the saved queue (#43). Reads
 * [NowPlayingWidgetState]; the service tells it of every change.
 */
class NowPlayingWidget : GlanceAppWidget() {
    override suspend fun provideGlance(
        context: Context,
        id: GlanceId,
    ) {
        val state = EntryPointAccessors.fromApplication(context, WidgetEntryPoint::class.java).nowPlaying()
        provideContent {
            GlanceTheme {
                val now by state.current.collectAsState()
                var cover by remember { mutableStateOf<Bitmap?>(null) }
                LaunchedEffect(now?.artwork) { cover = now?.artwork?.let { loadCover(context, it) } }
                NowPlayingContent(now, cover)
            }
        }
    }
}

class NowPlayingWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = NowPlayingWidget()
}

@EntryPoint
@InstallIn(SingletonComponent::class)
internal interface WidgetEntryPoint {
    fun nowPlaying(): NowPlayingWidgetState
}

@Composable
private fun NowPlayingContent(
    now: WidgetNowPlaying?,
    cover: Bitmap?,
) {
    val context = LocalContext.current
    val open =
        context.packageManager
            .getLaunchIntentForPackage(context.packageName)
            ?.putExtra(EXTRA_OPEN_PLAYER, true)
    Row(
        GlanceModifier
            .fillMaxSize()
            .appWidgetBackground()
            .cornerRadius(28.dp)
            .background(GlanceTheme.colors.widgetBackground)
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            GlanceModifier.defaultWeight().let { if (open != null) it.clickable(actionStartActivity(open)) else it },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(
                if (cover != null) ImageProvider(cover) else ImageProvider(DesignR.drawable.mq_ic_play_arrow),
                contentDescription = null,
                modifier =
                    GlanceModifier
                        .size(
                            48.dp,
                        ).cornerRadius(12.dp)
                        .background(GlanceTheme.colors.secondaryContainer),
            )
            Spacer(GlanceModifier.width(12.dp))
            Column(GlanceModifier.defaultWeight()) {
                Text(
                    now?.title ?: context.getString(R.string.widget_nothing_playing),
                    maxLines = 1,
                    style = TextStyle(color = GlanceTheme.colors.onSurface, fontWeight = FontWeight.Medium),
                )
                Text(
                    now?.subtitle ?: context.getString(R.string.widget_resume),
                    maxLines = 1,
                    style = TextStyle(color = GlanceTheme.colors.onSurfaceVariant),
                )
            }
        }
        // Previous and next need the running service; with nothing loaded only play (resume) shows.
        if (now != null) {
            Button(
                DesignR.drawable.mq_ic_skip_previous_filled,
                R.string.widget_previous,
                KeyEvent.KEYCODE_MEDIA_PREVIOUS,
            )
        }
        val key = playPauseKey(now)
        if (key == KeyEvent.KEYCODE_MEDIA_PAUSE) {
            Button(DesignR.drawable.mq_ic_pause_filled, R.string.widget_pause, key)
        } else {
            Button(DesignR.drawable.mq_ic_play_arrow_filled, R.string.widget_play, key)
        }
        if (now !=
            null
        ) {
            Button(DesignR.drawable.mq_ic_skip_next_filled, R.string.widget_next, KeyEvent.KEYCODE_MEDIA_NEXT)
        }
    }
}

@Composable
private fun Button(
    icon: Int,
    label: Int,
    key: Int,
) {
    val context = LocalContext.current
    val description = context.getString(label)
    Image(
        ImageProvider(icon),
        contentDescription = description,
        colorFilter = ColorFilter.tint(GlanceTheme.colors.onSurface),
        modifier =
            GlanceModifier
                .size(48.dp)
                .padding(12.dp)
                .clickable(mediaButton(context, key))
                .semantics { contentDescription = description },
    )
}

/** Pause while something plays; else play, which also resumes the saved queue with the service stopped (#43). */
internal fun playPauseKey(now: WidgetNowPlaying?): Int =
    if (now?.isPlaying == true) KeyEvent.KEYCODE_MEDIA_PAUSE else KeyEvent.KEYCODE_MEDIA_PLAY

/**
 * Play goes to the app's media button receiver, which starts the service with the saved queue when it is stopped
 * (#43); Media3's receiver ignores every other key (a foreground start must play), so pause, previous and next go to
 * the running service itself.
 */
@OptIn(UnstableApi::class)
private fun mediaButton(
    context: Context,
    key: Int,
): Action {
    val intent =
        Intent(Intent.ACTION_MEDIA_BUTTON).putExtra(Intent.EXTRA_KEY_EVENT, KeyEvent(KeyEvent.ACTION_DOWN, key))
    return if (key == KeyEvent.KEYCODE_MEDIA_PLAY) {
        actionSendBroadcast(intent.setClass(context, MediatheqMediaButtonReceiver::class.java))
    } else {
        actionStartService(intent.setClass(context, MediatheqPlaybackService::class.java))
    }
}

private suspend fun loadCover(
    context: Context,
    uri: String,
): Bitmap? {
    val request =
        ImageRequest
            .Builder(context)
            .data(uri)
            .size(COVER_PX)
            .allowHardware(false)
            .build()
    return (SingletonImageLoader.get(context).execute(request) as? SuccessResult)?.image?.toBitmap()
}

private const val COVER_PX = 192
