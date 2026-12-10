package com.ctodrs.saqrcode.features.chat.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.designsystem.components.pressable
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.designsystem.icons.ProviderBadge
import com.ctodrs.saqrcode.designsystem.icons.SIcon
import com.ctodrs.saqrcode.designsystem.theme.Radius
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.Sp
import com.ctodrs.saqrcode.features.chat.presentation.ChatUiState

/**
 * The sky-design edge tab: a slim floating handle on the screen's trailing edge (it mirrors to the
 * natural side in RTL) that opens the same model/agent picker as the composer.
 */
@Composable
internal fun AgentSwitchTab(state: ChatUiState, onPickModel: (String) -> Unit, onManageProviders: () -> Unit, modifier: Modifier = Modifier) {
    val c = Saqr.colors
    var menu by remember { mutableStateOf(false) }
    val edge = RoundedCornerShape(topStart = Radius.lg, bottomStart = Radius.lg)
    Box(modifier) {
        Column(
            Modifier.minimumInteractiveComponentSize().clip(edge).background(c.glass).border(1.dp, c.border, edge)
                .pressable(role = Role.Button, onClickLabel = stringResource(R.string.manage_providers)) { menu = true }
                .padding(vertical = Sp.md, horizontal = Sp.xs),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Sp.xs),
        ) {
            ProviderBadge(state.providerId, 22.dp)
            SIcon(Lucide.ChevronsUpDown, size = 14.dp, tint = c.text3)
        }
        DropdownMenu(menu, { menu = false }, Modifier.background(c.surface2)) {
            ModelMenuItems(state, onPickModel, onManageProviders) { menu = false }
        }
    }
}
