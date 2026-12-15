package io.github.kentprodan.mediatheq.feature.onboarding.picker

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.navigation3.runtime.EntryProviderScope
import androidx.navigation3.runtime.NavKey
import io.github.kentprodan.mediatheq.core.model.ProviderKind
import io.github.kentprodan.mediatheq.core.navigation.Navigator
import io.github.kentprodan.mediatheq.core.navigation.OnboardingProviderKey
import io.github.kentprodan.mediatheq.core.navigation.OnboardingServerKey
import io.github.kentprodan.mediatheq.core.ui.ProviderPickerBody
import io.github.kentprodan.mediatheq.feature.onboarding.OnboardingLayout
import io.github.kentprodan.mediatheq.feature.onboarding.R

/** First run (#250): the kind of server, a tap goes on to its address. Stateless. */
@Composable
fun ProviderPickerScreen(
    onPick: (ProviderKind) -> Unit,
    modifier: Modifier = Modifier,
) {
    OnboardingLayout(
        title = stringResource(R.string.onboarding_welcome),
        body = stringResource(R.string.onboarding_provider_body),
        modifier = modifier,
    ) { ProviderPickerBody(onPick) }
}

/** Registers the first-run picker. */
fun EntryProviderScope<NavKey>.providerPickerEntry(navigator: Navigator) {
    entry<OnboardingProviderKey> { ProviderPickerScreen(onPick = { navigator.navigateTo(OnboardingServerKey(it)) }) }
}
