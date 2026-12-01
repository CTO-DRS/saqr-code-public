package com.ctodrs.saqrcode.features.ide.ui.sections

import androidx.activity.compose.ManagedActivityResultLauncher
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
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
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
import com.ctodrs.saqrcode.features.ide.presentation.IdeUiState
import com.ctodrs.saqrcode.features.ide.presentation.Pane
import com.ctodrs.saqrcode.features.ide.presentation.Workspace
import com.ctodrs.saqrcode.features.ide.presentation.paneSettingsKey
import com.ctodrs.saqrcode.features.ide.ui.bars.IdeFrame
import com.ctodrs.saqrcode.features.ide.ui.bars.IdeTopBar
import com.ctodrs.saqrcode.features.ide.ui.bars.PaneTitle
import com.ctodrs.saqrcode.features.ide.ui.components.ChatOverflow
import com.ctodrs.saqrcode.features.ide.ui.components.IdeDrawer
import com.ctodrs.saqrcode.features.ide.ui.dialogs.DuelDialog
import com.ctodrs.saqrcode.features.ide.ui.dialogs.RulesDialog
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

/** Everything the IDE shows above its panes: sheets (checkpoints, sessions, memory, usage), dialogs and the command palette. */
@Composable
internal fun IdeOverlays(
    ws: Workspace, st: IdeUiState, ideVoice: IdeVoice,
    askRestore: (String?) -> Unit, sendWithImages: (String, Boolean) -> Unit, submit: (String) -> Unit,
    beforeFirstBackgroundRun: () -> Unit, onSettings: () -> Unit,
    onFeatureSettings: (String) -> Unit = { onSettings() },
) {
    val ctx = LocalContext.current
    val settings = SaqrApp.instance.settings
    val version by settings.version.collectAsState()
    val speaker = ideVoice.speaker
    val micPermission = ideVoice.micPermission
    fun sendWithImagesLocal(text: String, withImages: Boolean = true) = sendWithImages(text, withImages)
    if (st.showCheckpoints) {
        val points = remember(ws.agent.items.size) { ws.agent.checkpoints.list() }
        CheckpointsSheet(points, remember(points) { ws.agent.checkpoints.sizeBytes() },
            onPick = { st.showCheckpoints = false; askRestore(it.id) }, onDismiss = { st.showCheckpoints = false })
    }
    if (st.showSessions) {
        com.ctodrs.saqrcode.features.chat.ui.sheets.SessionsSheet(ws.agent, onOpened = { speaker.stop(); ws.tab = Pane.AGENT }, onDismiss = { st.showSessions = false })
    }
    // v0.1.14 «قارن»: the model-comparison duel dialog.
    st.duelQuestion?.let { q -> DuelDialog(q, settings, onDismiss = { st.duelQuestion = null }) }
    // v0.1.13: edit the project's AGENTS.md rules (seeded from the template when missing).
    if (st.showRules) {
        RulesDialog(java.io.File(ws.dir, com.ctodrs.saqrcode.core.agent.ProjectRules.FILE), onDismiss = { st.showRules = false })
    }
    // v0.13: the project's memory bank — what Saqr remembers about this user and project.
    if (st.showMemory) {
        com.ctodrs.saqrcode.features.chat.ui.sheets.MemorySheet(ws.agent, globalEnabled = settings.globalMemory, onDismiss = { st.showMemory = false })
    }
    // v0.12: the command palette — files, slash commands, settings destinations and sessions.
    if (st.showPalette) {
        val paletteItems = remember(st.showPalette) {
            val files = runCatching {
                com.ctodrs.saqrcode.core.agent.Tools.listFiles(ws.dir, ".", true, 400)
                    .lines().filter { !it.endsWith("/") && !it.contains("(skipped)") && it.isNotBlank() }
                    .map { it.substringBeforeLast(" (") }
            }.getOrDefault(emptyList())
            PaletteLogic.build(files, SlashCommands.all(settings.customCommands))
        }
        CommandPaletteDialog(
            visible = st.showPalette,
            onDismiss = { st.showPalette = false },
            items = paletteItems,
            onSelect = { item ->
                st.showPalette = false
                when (item.kind) {
                    PaletteKind.FILE -> ws.open(item.key)
                    PaletteKind.COMMAND -> st.input = "/" + item.key + " "
                    PaletteKind.SETTING -> if (item.key.isBlank()) onSettings() else onFeatureSettings(item.key)
                    PaletteKind.SESSION -> { ws.tab = Pane.AGENT; st.showSessions = true }
                }
            },
        )
    }
    if (st.micRationale) {
        val c = Saqr.colors
        AlertDialog(
            onDismissRequest = { st.micRationale = false }, containerColor = c.surface1,
            icon = { SIcon(Lucide.Mic, size = 24.dp, tint = c.accentText) },
            title = { Text(stringResource(R.string.mic_rationale_title), style = Saqr.type.title2) },
            text = { Text(stringResource(R.string.mic_rationale_body), style = Saqr.type.body) },
            confirmButton = { TextButton(onClick = { st.micRationale = false; micPermission.launch(android.Manifest.permission.RECORD_AUDIO) }) { Text(stringResource(R.string.allow), color = c.accentText) } },
            dismissButton = { TextButton(onClick = { st.micRationale = false }) { Text(stringResource(R.string.not_now), color = c.text2) } },
        )
    }
    if (st.micDenied) {
        val c = Saqr.colors
        AlertDialog(
            onDismissRequest = { st.micDenied = false }, containerColor = c.surface1,
            icon = { SIcon(Lucide.Mic, size = 24.dp, tint = c.danger) },
            title = { Text(stringResource(R.string.mic_denied_title), style = Saqr.type.title2) },
            text = { Text(stringResource(R.string.mic_denied_body), style = Saqr.type.body) },
            confirmButton = { TextButton(onClick = {
                st.micDenied = false
                runCatching { ctx.startActivity(android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:" + ctx.packageName))) }
            }) { Text(stringResource(R.string.open_app_settings), color = c.accentText) } },
            dismissButton = { TextButton(onClick = { st.micDenied = false }) { Text(stringResource(R.string.cancel), color = c.text2) } },
        )
    }
    if (st.batteryDialog) BatteryDialog(onDismiss = { st.batteryDialog = false })
    if (st.showUsage) {
        version
        val summary = UsageSummary(
            ws.agent.sessionUsage.toMap(), ws.agent.ledger.day(), ws.agent.ledger.month(), settings.prices(), settings.monthlyBudget,
            dailyBudget = settings.dailyBudget,
            review = ws.agent.reviewUsage.toMap(), planner = ws.agent.plannerUsage.toMap(),
        )
        UsageSheet(summary, onDismiss = { st.showUsage = false }, runStats = { ws.agent.currentRunStats() }, running = ws.agent.running)
    }
    st.confirmRestore?.let { (p, plan) ->
        RestoreConfirmDialog(p, plan, onDismiss = { st.confirmRestore = null }, onConfirm = {
            if (!ws.agent.running) {
                ws.agent.restoreCheckpoint(p)
                ws.fsVersion++; ws.syncFromDisk()
            }
            st.confirmRestore = null
        })
    }
    st.visionPending?.let { text ->
        val def = Providers.byId(settings.activeProvider)
        val model = settings.config(def.id).model
        val suggestion = remember(model, version) { Vision.suggestSwitch(def.suggestedModels.filter { it != model }, settings.visionOverrides) }
        VisionWarningDialog(
            model, suggestion,
            onSwitch = { m -> settings.setModel(def.id, m); st.visionPending = null; sendWithImagesLocal(text) },
            onTextOnly = { st.visionPending = null; sendWithImagesLocal(text, withImages = false) },
            onDismiss = { st.visionPending = null; st.input = text },
        )
    }
    st.budgetPending?.let { text ->
        val c = Saqr.colors
        val daily = st.budgetKind == com.ctodrs.saqrcode.core.agent.Budget.Kind.DAILY
        val budget = (if (daily) settings.dailyBudget else settings.monthlyBudget) ?: 0.0
        val spent = com.ctodrs.saqrcode.core.agent.PriceTable.cost(
            if (daily) ws.agent.ledger.day() else ws.agent.ledger.month(), settings.prices()) ?: 0.0
        AlertDialog(
            onDismissRequest = { st.budgetPending = null; st.input = text },
            containerColor = c.surface1,
            icon = { SIcon(Lucide.TriangleAlert, size = 24.dp, tint = c.danger) },
            title = { Text(stringResource(if (daily) R.string.budget_daily_title else R.string.budget_confirm_title), style = Saqr.type.title2) },
            text = { Text(stringResource(if (daily) R.string.budget_daily_body else R.string.budget_confirm_body, com.ctodrs.saqrcode.features.chat.presentation.ltr(formatUsd(spent)), com.ctodrs.saqrcode.features.chat.presentation.ltr(formatUsd(budget))), style = Saqr.type.body) },
            confirmButton = { TextButton(onClick = { st.budgetPending = null; beforeFirstBackgroundRun(); submit(text) }) { Text(stringResource(R.string.send_anyway), color = c.danger) } },
            dismissButton = { TextButton(onClick = { st.budgetPending = null; st.input = text }) { Text(stringResource(R.string.cancel), color = c.text2) } },
        )
    }
}
