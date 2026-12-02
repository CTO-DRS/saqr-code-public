package com.ctodrs.saqrcode.features.ide.ui.dialogs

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
import com.ctodrs.saqrcode.designsystem.components.PillIcon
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
import com.ctodrs.saqrcode.features.ide.ui.components.IdeDrawer
import com.ctodrs.saqrcode.features.terminal.ui.screens.TerminalPane
import com.ctodrs.saqrcode.services.ai.Providers
import com.ctodrs.saqrcode.shared.components.BatteryDialog
import com.ctodrs.saqrcode.shared.components.CommandPaletteDialog
import com.ctodrs.saqrcode.shared.components.PaletteKind
import com.ctodrs.saqrcode.shared.components.PaletteLogic
import com.ctodrs.saqrcode.shared.settings.SettingsKeys
import com.ctodrs.saqrcode.shared.util.toast
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** v0.1.14 «قارن»: ask two models the same question and show both answers with time, tokens and cost. */
@Composable
internal fun DuelDialog(question: String, settings: com.ctodrs.saqrcode.data.SettingsStore, onDismiss: () -> Unit) {
    val c = Saqr.colors
    val duel = com.ctodrs.saqrcode.core.agent.ModelDuel
    val prices = remember { settings.prices() }
    val curId = settings.activeProvider
    val opponents = remember {
        com.ctodrs.saqrcode.services.ai.Providers.all.filter { it.id != curId && settings.providerConfigured(it.id) }
    }
    var oppId by remember { mutableStateOf(opponents.firstOrNull()?.id) }
    var sideA by remember { mutableStateOf(com.ctodrs.saqrcode.core.agent.ModelDuel.Side(curId, settings.config(curId).model)) }
    var sideB by remember { mutableStateOf<com.ctodrs.saqrcode.core.agent.ModelDuel.Side?>(null) }

    suspend fun runSide(def: com.ctodrs.saqrcode.services.ai.ProviderDef): com.ctodrs.saqrcode.core.agent.ModelDuel.Side {
        val cfg = settings.config(def.id)
        val t0 = System.currentTimeMillis()
        return try {
            val client = com.ctodrs.saqrcode.services.ai.LlmClient(def, cfg.baseUrl, cfg.model, settings.apiKey(def.id))
            val listener = object : com.ctodrs.saqrcode.services.ai.StreamListener {
                override fun onText(delta: String) {}
            }
            val turn = client.complete(
                "You are a helpful coding assistant inside the Saqr Code app. Answer directly and concisely, in the language the question is written in (Arabic dialects included). No tools are available.",
                listOf(com.ctodrs.saqrcode.services.ai.Msg.User(question)), emptyList(), listener)
            com.ctodrs.saqrcode.core.agent.ModelDuel.Side(def.id, cfg.model, turn.text, System.currentTimeMillis() - t0, turn.usage)
        } catch (e: Exception) {
            com.ctodrs.saqrcode.core.agent.ModelDuel.Side(def.id, cfg.model, elapsedMs = System.currentTimeMillis() - t0, error = e.message ?: e.javaClass.simpleName)
        }
    }

    LaunchedEffect(oppId) {
        sideA = com.ctodrs.saqrcode.core.agent.ModelDuel.Side(curId, settings.config(curId).model)
        sideB = oppId?.let { com.ctodrs.saqrcode.core.agent.ModelDuel.Side(it, settings.config(it).model) }
        kotlinx.coroutines.coroutineScope {
            val a = async { runSide(com.ctodrs.saqrcode.services.ai.Providers.byId(curId)) }
            val b = oppId?.let { id -> async { runSide(com.ctodrs.saqrcode.services.ai.Providers.byId(id)) } }
            sideA = a.await()
            sideB = b?.await()
        }
    }

    @Composable
    fun SideCard(side: com.ctodrs.saqrcode.core.agent.ModelDuel.Side) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(Radius.md)).background(c.surface2).padding(Sp.md), verticalArrangement = Arrangement.spacedBy(Sp.xs)) {
            Text(com.ctodrs.saqrcode.features.chat.presentation.ltr(duel.label(side)), style = Saqr.type.monoSmall, color = c.accentText)
            val stats = duel.statsOf(side, prices)
            if (stats.isNotBlank()) Text(com.ctodrs.saqrcode.features.chat.presentation.ltr(stats), style = Saqr.type.caption, color = c.text3)
            when {
                side.error != null -> Text(side.error, style = Saqr.type.bodySmall, color = c.danger)
                side.running -> Text(stringResource(R.string.duel_running), style = Saqr.type.bodySmall, color = c.text2)
                else -> androidx.compose.foundation.text.selection.SelectionContainer {
                    Text(side.text, style = Saqr.type.bodySmall, color = c.text1)
                }
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss, containerColor = c.surface1,
        icon = { SIcon(Lucide.GitCompare, size = 24.dp, tint = c.accentText) },
        title = { Text(stringResource(R.string.duel_title), style = Saqr.type.title2) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(Sp.sm)) {
                Text(question, style = Saqr.type.bodySmall, color = c.text2, maxLines = 3)
                SideCard(sideA)
                if (opponents.isEmpty()) {
                    Text(stringResource(R.string.duel_no_opponent), style = Saqr.type.bodySmall, color = c.text3)
                } else {
                    var picker by remember { mutableStateOf(false) }
                    Box {
                        Row(Modifier.fillMaxWidth().minimumInteractiveComponentSize().clip(RoundedCornerShape(Radius.sm))
                            .clickable(onClickLabel = stringResource(R.string.duel_vs)) { picker = true }.padding(horizontal = Sp.sm),
                            verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(R.string.duel_vs), style = Saqr.type.label, color = c.text2)
                            Spacer(Modifier.width(Sp.xs))
                            Text(oppId ?: "", style = Saqr.type.monoSmall, color = c.accentText)
                        }
                        androidx.compose.material3.DropdownMenu(picker, { picker = false }, Modifier.background(c.surface2)) {
                            opponents.forEach { d ->
                                androidx.compose.material3.DropdownMenuItem(
                                    text = { Text(d.id, style = Saqr.type.label, color = c.text1) },
                                    onClick = { picker = false; oppId = d.id },
                                )
                            }
                        }
                    }
                    sideB?.let { SideCard(it) }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.close), color = c.accentText) } },
    )
}
