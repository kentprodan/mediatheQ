package io.github.kentprodan.mediatheq

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.core.net.toUri
import io.github.kentprodan.mediatheq.core.model.AppRelease
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.filterNotNull

/** A newer release (distribution) once in [snackbar], Open shows its page in the browser; [onShown] clears it. */
@Composable
internal fun UpdateMessage(
    updates: Flow<AppRelease?>,
    onShown: () -> Unit,
    snackbar: SnackbarHostState,
) {
    val resources = LocalResources.current
    val context = LocalContext.current
    val currentOnShown by rememberUpdatedState(onShown)
    LaunchedEffect(updates, snackbar, resources) {
        updates.filterNotNull().collect { release ->
            currentOnShown()
            val answer =
                snackbar.showSnackbar(
                    resources.getString(R.string.update_available, release.version),
                    actionLabel = resources.getString(R.string.update_open),
                    withDismissAction = true,
                    duration = SnackbarDuration.Long,
                )
            if (answer == SnackbarResult.ActionPerformed) {
                try {
                    context.startActivity(Intent(Intent.ACTION_VIEW, release.page.toUri()))
                } catch (_: ActivityNotFoundException) {
                }
            }
        }
    }
}
