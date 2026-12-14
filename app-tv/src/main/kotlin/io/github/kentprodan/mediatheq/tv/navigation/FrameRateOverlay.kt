package io.github.kentprodan.mediatheq.tv.navigation

import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.view.FrameMetrics
import android.view.Window
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text

/**
 * TV Settings -> Display -> Show frame rate (#510): frames drawn in the last second and how many took longer than one
 * refresh of the display, from the window's frame metrics. Registered only while shown: nothing runs while off.
 */
@Composable
internal fun FrameRateOverlay() {
    val window = LocalActivity.current?.window ?: return
    var line by remember { mutableStateOf("") }
    DisposableEffect(window) {
        val main = Handler(Looper.getMainLooper())
        val thread = HandlerThread("FrameRate").apply { start() }
        val counter = FrameCounter { frames, slow -> main.post { line = "$frames fps · $slow slow" } }
        val listener =
            Window.OnFrameMetricsAvailableListener { w, metrics, _ ->
                counter.frame(
                    metrics.getMetric(FrameMetrics.TOTAL_DURATION),
                    w.decorView.display?.refreshRate ?: DEFAULT_REFRESH,
                    System.nanoTime(),
                )
            }
        window.addOnFrameMetricsAvailableListener(listener, Handler(thread.looper))
        onDispose {
            window.removeOnFrameMetricsAvailableListener(listener)
            thread.quitSafely()
        }
    }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopEnd) {
        Text(
            line,
            Modifier
                .padding(16.dp)
                .background(Color.Black.copy(alpha = 0.6f))
                .padding(horizontal = 8.dp, vertical = 4.dp),
            color = Color.White,
            style = MaterialTheme.typography.labelMedium,
        )
    }
}

/** Counts frames per second and the slow ones (longer than one refresh); [report] gets each whole second. */
internal class FrameCounter(
    private val report: (frames: Int, slow: Int) -> Unit,
) {
    private var frames = 0
    private var slow = 0
    private var since = -1L

    fun frame(
        durationNanos: Long,
        refreshRate: Float,
        nowNanos: Long,
    ) {
        if (since < 0) since = nowNanos
        frames++
        if (durationNanos > NANOS_PER_SECOND / refreshRate) slow++
        if (nowNanos - since >= NANOS_PER_SECOND) {
            report(frames, slow)
            frames = 0
            slow = 0
            since = nowNanos
        }
    }
}

private const val NANOS_PER_SECOND = 1_000_000_000L
private const val DEFAULT_REFRESH = 60f
