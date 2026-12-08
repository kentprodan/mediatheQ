package io.github.kentprodan.mediatheq.tv

import android.content.Intent
import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import dagger.hilt.android.AndroidEntryPoint
import io.github.kentprodan.mediatheq.core.data.SessionState
import io.github.kentprodan.mediatheq.core.data.SyncIdleGate
import io.github.kentprodan.mediatheq.core.designsystem.tv.MediatheqTvTheme
import io.github.kentprodan.mediatheq.core.navigation.Navigator
import io.github.kentprodan.mediatheq.core.navigation.OnboardingServerKey
import io.github.kentprodan.mediatheq.core.navigation.ProfilesKey
import io.github.kentprodan.mediatheq.core.playback.EXTRA_OPEN_PLAYER
import io.github.kentprodan.mediatheq.core.playback.RemoteControl
import io.github.kentprodan.mediatheq.feature.tv.onboarding.tvOnboardingEntries
import io.github.kentprodan.mediatheq.feature.tv.onboarding.tvProfilesEntries
import io.github.kentprodan.mediatheq.tv.navigation.TvShellRoute
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * The TV app's one activity (ADR 0038): onboarding while signed out (ADR 0040), the shell once signed in (ADR 0041). A 401 signs out in the repository (ADR 0036), and the onboarding starts again at the server.
 * shortcut: no Android 17 local network permission gate (the Streamer runs Android 14); port the phone's
 * LocalNetworkGate when a TV runs Android 17.
 */
@AndroidEntryPoint
class TvActivity : ComponentActivity() {
    @Inject lateinit var remoteControl: RemoteControl

    @Inject lateinit var syncIdle: SyncIdleGate

    // The launcher's Now Playing card (the session activity) asks for the player; single task, so a running app
    // gets it in onNewIntent (#240).
    private val openPlayer = MutableStateFlow(false)

    // A system search suggestion (#386): the page it names.
    private val openPage = MutableStateFlow<NavKey?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) {
            openPlayer.value = intent.wantsPlayer()
            openWatchNext(intent)
            openPage.value = intent.page()
        }
        setContent {
            val player by openPlayer.collectAsStateWithLifecycle()
            val page by openPage.collectAsStateWithLifecycle()
            MediatheqTvTheme {
                TvApp(player, onPlayerOpened = { openPlayer.value = false }, page, onPageOpened = {
                    openPage.value =
                        null
                })
            }
        }
    }

    // Someone is using the app: the library sync waits (#506).
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        syncIdle.onKey()
        return super.dispatchKeyEvent(event)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (intent.wantsPlayer()) openPlayer.value = true
        openWatchNext(intent)
        intent.page()?.let { openPage.value = it }
    }

    private fun Intent.page(): NavKey? =
        if (flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) null else parseOpenUri(data)

    /** A Continue watching card of the Google TV home (#386): it plays from its position and the player opens. */
    private fun openWatchNext(intent: Intent) {
        if (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return
        val (id, position) = parseWatchNextUri(intent.data) ?: return
        lifecycleScope.launch { remoteControl.play(id, position) }
    }

    // Recents relaunches with the intent that first started the app: not a new request for the player.
    private fun Intent.wantsPlayer() =
        getBooleanExtra(EXTRA_OPEN_PLAYER, false) && flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY == 0
}

@Composable
private fun TvApp(
    openPlayer: Boolean,
    onPlayerOpened: () -> Unit,
    openPage: NavKey? = null,
    onPageOpened: () -> Unit = {},
    viewModel: TvMainViewModel = hiltViewModel(),
) {
    val session by viewModel.session.collectAsStateWithLifecycle()
    val profiles by viewModel.showProfiles.collectAsStateWithLifecycle()
    when (session) {
        null -> {
            Unit
        }

        is SessionState.LoggedOut -> {
            TvOnboardingHost()
        }

        is SessionState.LoggedIn -> {
            if (profiles) {
                TvProfilesHost(viewModel::profileUsed, viewModel::closeProfiles)
            } else {
                TvShellRoute(
                    openPlayer,
                    onPlayerOpened,
                    openPage,
                    onPageOpened,
                    onSwitchProfile = viewModel::openProfiles,
                )
            }
        }
    }
}

/** "Who's watching?" (#433) with its own back stack for adding a profile; Back on the picker keeps the profile. */
@Composable
private fun TvProfilesHost(
    onUse: () -> Unit,
    onClose: () -> Unit,
) {
    val backStack = rememberNavBackStack(ProfilesKey)
    val navigator = remember(backStack) { StackNavigator(backStack) }
    NavDisplay(
        backStack = backStack,
        onBack = { if (!navigator.back()) onClose() },
        entryDecorators =
            listOf(rememberSaveableStateHolderNavEntryDecorator(), rememberViewModelStoreNavEntryDecorator()),
        entryProvider = entryProvider { tvProfilesEntries(navigator, onUse, onClose) },
    )
}

/** Signed-out flow with its own back stack: server -> Quick Connect -> password. Back goes one screen back. */
@Composable
internal fun TvOnboardingHost() {
    val backStack = rememberNavBackStack(OnboardingServerKey)
    val navigator = remember(backStack) { StackNavigator(backStack) }
    NavDisplay(
        backStack = backStack,
        onBack = { navigator.back() },
        entryDecorators =
            listOf(rememberSaveableStateHolderNavEntryDecorator(), rememberViewModelStoreNavEntryDecorator()),
        entryProvider = entryProvider { tvOnboardingEntries(navigator) },
    )
}

/** [Navigator] over a single back stack; Back on the first screen leaves the app. */
private class StackNavigator(
    private val backStack: NavBackStack<NavKey>,
) : Navigator {
    override fun navigateTo(key: NavKey) {
        backStack.add(key)
    }

    override fun back(): Boolean {
        if (backStack.size <= 1) return false
        backStack.removeAt(backStack.lastIndex)
        return true
    }
}
