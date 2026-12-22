package io.github.kentprodan.mediatheq.feature.onboarding.server

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.kentprodan.mediatheq.core.common.MqError
import io.github.kentprodan.mediatheq.core.data.ServerCheck
import io.github.kentprodan.mediatheq.core.data.SessionRepository
import io.github.kentprodan.mediatheq.core.data.SessionState
import io.github.kentprodan.mediatheq.core.model.ProviderKind
import io.github.kentprodan.mediatheq.core.navigation.OnboardingLoginKey
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel(assistedFactory = ServerViewModel.Factory::class)
class ServerViewModel
    @AssistedInject
    constructor(
        @Assisted private val provider: ProviderKind,
        private val sessionRepository: SessionRepository,
    ) : ViewModel() {
        private val form = MutableStateFlow(ServerUiState(provider = provider))

        val uiState: StateFlow<ServerUiState> = form.asStateFlow()

        init {
            viewModelScope.launch {
                sessionRepository.session.collect { session ->
                    form.update { it.copy(notice = (session as? SessionState.LoggedOut)?.reason) }
                }
            }
        }

        fun onAction(action: ServerAction) {
            when (action) {
                is ServerAction.AddressChanged -> form.update { it.copy(address = action.address, error = null) }
                ServerAction.Connect -> connect()
                ServerAction.NavigationHandled -> form.update { it.copy(nextKey = null) }
            }
        }

        private fun connect() {
            if (form.value.checking) return
            form.update { it.copy(checking = true, error = null) }
            viewModelScope.launch {
                val check = sessionRepository.checkServer(form.value.address, provider)
                form.update {
                    when (check) {
                        is ServerCheck.Supported -> {
                            it.copy(
                                checking = false,
                                nextKey = OnboardingLoginKey(check.baseUrl, check.info.name, provider = provider),
                            )
                        }

                        else -> {
                            it.copy(checking = false, error = check.toError())
                        }
                    }
                }
            }
        }

        @AssistedFactory
        interface Factory {
            fun create(provider: ProviderKind): ServerViewModel
        }
    }

private fun ServerCheck.toError(): ServerError =
    when (this) {
        is ServerCheck.Supported -> {
            error("not an error")
        }

        is ServerCheck.Unsupported -> {
            ServerError.Unsupported(info.version)
        }

        ServerCheck.InvalidAddress -> {
            ServerError.InvalidAddress
        }

        ServerCheck.CleartextNotAllowed -> {
            ServerError.CleartextNotAllowed
        }

        // Only when editing an account's address.
        ServerCheck.OtherServer -> {
            ServerError.Other
        }

        is ServerCheck.Failed -> {
            when (error) {
                MqError.Network -> ServerError.Unreachable
                is MqError.Unknown -> ServerError.NotThisProvider
                else -> ServerError.Other
            }
        }
    }
