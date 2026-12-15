package io.github.kentprodan.mediatheq.feature.onboarding.login

import io.github.kentprodan.mediatheq.core.navigation.OnboardingQuickConnectKey

/**
 * The sign-in form. In onboarding a successful sign-in switches the whole app to the shell; inside the app (#147) it
 * sets [done] and the screen goes back.
 */
data class LoginUiState(
    val serverName: String,
    val userName: String = "",
    val password: String = "",
    val submitting: Boolean = false,
    val error: LoginError? = null,
    val quickConnect: QuickConnectAvailability = QuickConnectAvailability.Checking,
    val nextKey: OnboardingQuickConnectKey? = null,
    val done: Boolean = false,
)

enum class LoginError { WrongCredentials, Unreachable, Storage, Other }

/** [Hidden]: the provider has no Quick Connect (Subsonic, #250). */
enum class QuickConnectAvailability { Checking, Available, Disabled, Hidden }

sealed interface LoginAction {
    data class UserNameChanged(
        val userName: String,
    ) : LoginAction

    data class PasswordChanged(
        val password: String,
    ) : LoginAction

    data object Submit : LoginAction

    data object OpenQuickConnect : LoginAction

    data object NavigationHandled : LoginAction
}
