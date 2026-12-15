package io.github.kentprodan.mediatheq.core.navigation

import androidx.navigation3.runtime.NavKey
import io.github.kentprodan.mediatheq.core.model.ProviderKind
import kotlinx.serialization.Serializable

/** "Who's watching?" on TV (#433): the profiles (saved accounts) to pick from, or add one. */
@Serializable
data object ProfilesKey : NavKey

/** First run on the phone (#250): pick the kind of server, then [OnboardingServerKey]. */
@Serializable
data object OnboardingProviderKey : NavKey

/** Enter the address of a [provider] server. */
@Serializable
data class OnboardingServerKey(
    val provider: ProviderKind = ProviderKind.Jellyfin,
) : NavKey

/**
 * Adding an account from Settings -> Manage media providers (#147): the server address screen inside the app; a
 * successful sign-in returns to the providers page.
 */
@Serializable
data class AddAccountKey(
    val provider: ProviderKind = ProviderKind.Jellyfin,
) : NavKey

/**
 * Username + password login on a checked server. [returnSteps] > 0 when signing in from inside the app (#147): after
 * success the screen goes back that many steps; 0 in onboarding, where the app switches to the shell instead.
 */
@Serializable
data class OnboardingLoginKey(
    val baseUrl: String,
    val serverName: String,
    val returnSteps: Int = 0,
    val provider: ProviderKind = ProviderKind.Jellyfin,
    /** Prefilled when signing in again to a saved account. */
    val userName: String = "",
) : NavKey

/** Quick Connect login on a checked server; [returnSteps] as in [OnboardingLoginKey]. */
@Serializable
data class OnboardingQuickConnectKey(
    val baseUrl: String,
    val serverName: String,
    val returnSteps: Int = 0,
) : NavKey
