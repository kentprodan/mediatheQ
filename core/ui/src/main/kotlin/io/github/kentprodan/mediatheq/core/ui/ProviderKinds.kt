package io.github.kentprodan.mediatheq.core.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import io.github.kentprodan.mediatheq.core.designsystem.component.MqDialog
import io.github.kentprodan.mediatheq.core.designsystem.icon.MqIcons
import io.github.kentprodan.mediatheq.core.model.ProviderKind

/** A provider's name (#250): the picker and the accounts list. */
@get:StringRes
val ProviderKind.label: Int
    get() =
        when (this) {
            ProviderKind.Jellyfin -> R.string.core_ui_provider_jellyfin
            ProviderKind.Subsonic -> R.string.core_ui_provider_subsonic
        }

/** One line on what a provider's server is. */
@get:StringRes
val ProviderKind.description: Int
    get() =
        when (this) {
            ProviderKind.Jellyfin -> R.string.core_ui_provider_jellyfin_description
            ProviderKind.Subsonic -> R.string.core_ui_provider_subsonic_description
        }

/** A provider's icon. */
val ProviderKind.icon: ImageVector
    @Composable get() =
        when (this) {
            ProviderKind.Jellyfin -> MqIcons.Lan
            ProviderKind.Subsonic -> MqIcons.MusicNote
        }

/** The providers the app supports, one row each; a tap picks it. */
@Composable
fun ProviderPickerBody(onPick: (ProviderKind) -> Unit) {
    Column {
        ProviderKind.entries.forEach { kind ->
            ListItem(
                headlineContent = { Text(stringResource(kind.label)) },
                supportingContent = { Text(stringResource(kind.description)) },
                leadingContent = { Icon(kind.icon, contentDescription = null) },
                colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                modifier = Modifier.clickable(role = Role.Button) { onPick(kind) },
            )
        }
    }
}

/** "Add media provider": [ProviderPickerBody] in a dialog with Cancel (Settings and Home's profiles). */
@Composable
fun ProviderPickerDialog(
    onPick: (ProviderKind) -> Unit,
    onDismiss: () -> Unit,
) {
    MqDialog(
        title = stringResource(R.string.core_ui_provider_add),
        confirmLabel = null,
        onConfirm = {},
        dismissLabel = stringResource(R.string.core_ui_provider_cancel),
        onDismiss = onDismiss,
    ) { ProviderPickerBody(onPick) }
}
