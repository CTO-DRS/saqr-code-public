package com.ctodrs.saqrcode.features.ide.ui.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.SaqrApp
import com.ctodrs.saqrcode.core.agent.Budget
import com.ctodrs.saqrcode.core.agent.ChatItem
import com.ctodrs.saqrcode.core.agent.Checkpoints
import com.ctodrs.saqrcode.core.agent.ImagePart
import com.ctodrs.saqrcode.core.agent.SlashCommand
import com.ctodrs.saqrcode.core.agent.SlashCommands
import com.ctodrs.saqrcode.core.agent.SlashContext
import com.ctodrs.saqrcode.core.agent.Stack
import com.ctodrs.saqrcode.core.agent.StackDetector
import com.ctodrs.saqrcode.core.agent.Tools
import com.ctodrs.saqrcode.core.agent.Usage
import com.ctodrs.saqrcode.core.agent.Vision
import com.ctodrs.saqrcode.designsystem.components.buttons.IconButtonVariant
import com.ctodrs.saqrcode.designsystem.components.buttons.SaqrIconButton
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.designsystem.icons.SIcon
import com.ctodrs.saqrcode.designsystem.theme.Radius
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.Sp
import com.ctodrs.saqrcode.features.build.ui.screens.BuildPane
import com.ctodrs.saqrcode.features.chat.data.ImageCodec
import com.ctodrs.saqrcode.features.chat.presentation.ChatUiState
import com.ctodrs.saqrcode.features.chat.presentation.formatUsd
import com.ctodrs.saqrcode.features.chat.ui.components.ImageAction
import com.ctodrs.saqrcode.features.chat.ui.components.PlanPillContent
import com.ctodrs.saqrcode.features.chat.ui.dialogs.RestoreConfirmDialog
import com.ctodrs.saqrcode.features.chat.ui.dialogs.VisionWarningDialog
import com.ctodrs.saqrcode.features.chat.ui.screens.ChatContent
import com.ctodrs.saqrcode.features.chat.ui.sheets.CheckpointsSheet
import com.ctodrs.saqrcode.features.chat.ui.sheets.UsageSheet
import com.ctodrs.saqrcode.features.chat.ui.sheets.UsageSummary
import com.ctodrs.saqrcode.features.editor.ui.components.PreviewPane
import com.ctodrs.saqrcode.features.ide.presentation.Pane
import com.ctodrs.saqrcode.features.ide.presentation.Workspace
import com.ctodrs.saqrcode.features.ide.presentation.paneSettingsKey
import com.ctodrs.saqrcode.features.ide.ui.bars.IdeFrame
import com.ctodrs.saqrcode.features.ide.ui.bars.IdeTopBar
import com.ctodrs.saqrcode.features.ide.ui.bars.PaneTitle
import com.ctodrs.saqrcode.features.terminal.ui.screens.TerminalPane
import com.ctodrs.saqrcode.services.ai.Providers
import com.ctodrs.saqrcode.designsystem.components.BatteryDialog
import com.ctodrs.saqrcode.features.ide.ui.dialogs.CommandPaletteDialog
import com.ctodrs.saqrcode.features.ide.domain.PaletteKind
import com.ctodrs.saqrcode.features.ide.domain.PaletteLogic
import com.ctodrs.saqrcode.shared.settings.SettingsKeys
import com.ctodrs.saqrcode.shared.util.toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
internal fun ChatOverflow(onCheckpoints: () -> Unit, onUsage: () -> Unit, onNewChat: () -> Unit, onSessions: () -> Unit = {}, onMemory: () -> Unit = {}, onRules: () -> Unit = {}) {
    val c = Saqr.colors
    var open by remember { mutableStateOf(false) }
    Box {
        SaqrIconButton(Lucide.EllipsisVertical, stringResource(R.string.more), { open = true }, variant = IconButtonVariant.Ghost)
        androidx.compose.material3.DropdownMenu(open, { open = false }, Modifier.background(c.surface2)) {
            androidx.compose.material3.DropdownMenuItem(
                text = { Text(stringResource(R.string.sessions), style = Saqr.type.label, color = c.text1) },
                leadingIcon = { SIcon(Lucide.MessagesSquare, size = 16.dp, tint = c.accentText) },
                onClick = { open = false; onSessions() },
            )
            androidx.compose.material3.DropdownMenuItem(
                text = { Text(stringResource(R.string.checkpoints), style = Saqr.type.label, color = c.text1) },
                leadingIcon = { SIcon(Lucide.History, size = 16.dp, tint = c.accentText) },
                onClick = { open = false; onCheckpoints() },
            )
            androidx.compose.material3.DropdownMenuItem(
                text = { Text(stringResource(R.string.usage_title), style = Saqr.type.label, color = c.text1) },
                leadingIcon = { SIcon(Lucide.Zap, size = 16.dp, tint = c.accentText) },
                onClick = { open = false; onUsage() },
            )
            androidx.compose.material3.DropdownMenuItem(
                text = { Text(stringResource(R.string.memory_title), style = Saqr.type.label, color = c.text1) },
                leadingIcon = { SIcon(Lucide.BookMarked, size = 16.dp, tint = c.accentText) },
                onClick = { open = false; onMemory() },
            )
            androidx.compose.material3.DropdownMenuItem(
                text = { Text(stringResource(R.string.rules_title), style = Saqr.type.label, color = c.text1) },
                leadingIcon = { SIcon(Lucide.ListChecks, size = 16.dp, tint = c.accentText) },
                onClick = { open = false; onRules() },
            )
            androidx.compose.material3.DropdownMenuItem(
                text = { Text(stringResource(R.string.clear_chat), style = Saqr.type.label, color = c.text1) },
                leadingIcon = { SIcon(Lucide.MessageSquarePlus, size = 16.dp, tint = c.text2) },
                onClick = { open = false; onNewChat() },
            )
        }
    }
}
