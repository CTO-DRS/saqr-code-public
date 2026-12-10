package com.ctodrs.saqrcode.features.chat.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.designsystem.components.SaqrMascot
import com.ctodrs.saqrcode.designsystem.components.pressable
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.designsystem.icons.SIcon
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.Sp
import com.ctodrs.saqrcode.features.chat.presentation.ChatUiState

/**
 * The sky-design in-chat header: the falcon mascot, a glass pill naming the active model (tap to
 * switch, same picker as the composer), and a live dot while the agent runs. Every action that was
 * reachable from the composer stays reachable; this only adds the reference's top-of-chat identity.
 */
@Composable
internal fun ChatSkyHeader(state: ChatUiState, onPickModel: (String) -> Unit, onManageProviders: () -> Unit, modifier: Modifier = Modifier) {
    val c = Saqr.colors
    var menu by remember { mutableStateOf(false) }
    Row(modifier.padding(horizontal = Sp.lg, vertical = Sp.xs), verticalAlignment = Alignment.CenterVertically) {
        SaqrMascot(34.dp, animate = false)
        Spacer(Modifier.width(Sp.sm))
        Box {
            Row(
                Modifier.heightIn(min = 36.dp).clip(CircleShape).background(c.glass).border(1.dp, c.border, CircleShape)
                    .pressable(role = Role.Button, onClickLabel = stringResource(R.string.manage_providers)) { menu = true }
                    .padding(horizontal = Sp.md),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Text(state.model.ifBlank { "—" }, style = Saqr.type.label, color = c.text1, maxLines = 1,
                        overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 150.dp))
                }
                Spacer(Modifier.width(6.dp))
                SIcon(Lucide.ChevronDown, size = 16.dp, tint = c.text3)
            }
            DropdownMenu(menu, { menu = false }, Modifier.background(c.surface2)) {
                ModelMenuItems(state, onPickModel, onManageProviders) { menu = false }
            }
        }
        if (state.running) {
            Spacer(Modifier.width(Sp.sm))
            Box(Modifier.size(8.dp).clip(CircleShape).background(c.accent))
        }
    }
}
