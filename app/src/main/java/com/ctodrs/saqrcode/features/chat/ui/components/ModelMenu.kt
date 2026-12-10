package com.ctodrs.saqrcode.features.chat.ui.components

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.designsystem.icons.SIcon
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.features.chat.presentation.ChatUiState

/**
 * The model/agent picker menu content, shared by the composer, the sky header and the edge tab so
 * every entry point shows the same models and the same "manage providers" action.
 */
@Composable
internal fun ColumnScope.ModelMenuItems(state: ChatUiState, onPickModel: (String) -> Unit, onManageProviders: () -> Unit, dismiss: () -> Unit) {
    val c = Saqr.colors
    state.models.forEach { m ->
        DropdownMenuItem(
            text = { Text(m, style = Saqr.type.label, color = c.text1) },
            trailingIcon = { if (m == state.model) SIcon(Lucide.Check, size = 16.dp, tint = c.accentText) },
            onClick = { dismiss(); onPickModel(m) },
        )
    }
    HorizontalDivider(color = c.border)
    DropdownMenuItem(
        text = { Text(stringResource(R.string.manage_providers), style = Saqr.type.label, color = c.text1) },
        leadingIcon = { SIcon(Lucide.Settings, size = 16.dp) },
        onClick = { dismiss(); onManageProviders() },
    )
}
