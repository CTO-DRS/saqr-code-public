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

/** The agent (chat) pane of the IDE: builds the chat state from the session and wires the composer, voice and budget gate. */
@Composable
internal fun IdeAgentPane(
    ws: Workspace, st: IdeUiState, pendingImages: SnapshotStateList<ImagePart>, ideVoice: IdeVoice,
    sendRef: Array<((String) -> Unit)?>, top: Dp,
    submit: (String) -> Unit, beforeFirstBackgroundRun: () -> Unit, askRestore: (String?) -> Unit,
    onImageAction: (ImageAction) -> Unit, onManageProviders: () -> Unit,
) {
    val ctx = LocalContext.current
    val settings = SaqrApp.instance.settings
    val version by settings.version.collectAsState()
    val voice = ideVoice.voice; val speaker = ideVoice.speaker; val continuous = ideVoice.continuous; val voiceLang = ideVoice.voiceLang
    fun onMic() = ideVoice.onMic()
    fun onMicLongPress() = ideVoice.onMicLongPress()
    version
    val def = Providers.byId(settings.activeProvider)
    val cfg = settings.config(def.id)
    val prices = remember(version) { settings.prices() }
    val month = remember(ws.agent.usageVersion) { ws.agent.ledger.month() }
    val session = ws.agent.sessionUsage.toMap()
    val sessionTotal = session.values.fold(Usage.ZERO) { a, b -> a + b }
    val reviewTotal = ws.agent.reviewUsage.values.fold(Usage.ZERO) { a, b -> a + b }
    val plannerTotal = ws.agent.plannerUsage.values.fold(Usage.ZERO) { a, b -> a + b }
    val state = ChatUiState(
        items = ws.agent.items, running = ws.agent.running, step = ws.agent.step, maxSteps = ws.agent.maxSteps,
        contextTokens = ws.agent.contextTokens, contextWindow = def.contextWindow, providerId = def.id,
        model = cfg.model, models = (listOf(cfg.model) + def.suggestedModels).filter { it.isNotBlank() }.distinct(),
        ready = settings.activeReady(),
        projectFiles = {
            Tools.listFiles(ws.dir, ".", true, 200).lines().filter { !it.endsWith("/") && !it.contains("(skipped)") && it.isNotBlank() }
                .map { it.substringBeforeLast(" (") }
        },
        customCommands = settings.customCommands,
        sessionTokens = sessionTotal.total, sessionCost = com.ctodrs.saqrcode.core.agent.PriceTable.cost(session, prices),
        usageEstimated = sessionTotal.estimated,
        reviewTokens = reviewTotal.total, reviewCost = com.ctodrs.saqrcode.core.agent.PriceTable.cost(ws.agent.reviewUsage.toMap(), prices),
        plannerTokens = plannerTotal.total, plannerCost = com.ctodrs.saqrcode.core.agent.PriceTable.cost(ws.agent.plannerUsage.toMap(), prices),
        budget = settings.monthlyBudget,
        monthSpent = com.ctodrs.saqrcode.core.agent.PriceTable.cost(month, prices) ?: 0.0,
        todaySpent = com.ctodrs.saqrcode.core.agent.PriceTable.cost(ws.agent.ledger.day(), prices) ?: 0.0,
        dailyBudget = settings.dailyBudget,
        pendingImages = pendingImages.toList(), imageToCode = st.imageToCode,
        voice = com.ctodrs.saqrcode.features.chat.presentation.VoiceUi(voice.available || continuous.available, voice.listening || continuous.listening, voiceLang, if (voice.listening) voice.level else continuous.level),
        speakingKey = speaker.speakingKey,
        queued = ws.agent.queuedCount,
    )
    sendRef[0] = { text ->
        if (voice.listening) voice.cancel()
        val local = SlashCommands.parse(text, state.customCommands)?.command?.action == SlashCommand.Action.CLEAR
        if (!local) {
            val hit = Budget.confirmation(state.monthSpent, state.budget, state.todaySpent, state.dailyBudget)
            if (hit != null) { st.budgetKind = hit; st.budgetPending = text }
            else { beforeFirstBackgroundRun(); submit(text) }
        } else submit(text)
        st.input = ""
    }
    Box(Modifier.imePadding()) {
        ChatContent(
            state, st.input, { st.input = it },
            onSend = { sendRef[0]?.invoke(st.input) },
            onStop = { ws.agent.stop() },
            onDecide = { a, ok -> ws.agent.decide(a, ok) },
            onPickModel = { settings.setModel(def.id, it) }, onManageProviders = onManageProviders, topInset = top,
            onAnswer = { a, skip -> ws.agent.answer(a, skip) },
            onDecidePlan = { pr, ok -> ws.agent.decidePlan(pr, ok) },
            onMeter = { st.showUsage = true },
            onQueue = { if (ws.agent.enqueue(st.input)) st.input = "" else android.widget.Toast.makeText(ctx, R.string.queue_full, android.widget.Toast.LENGTH_SHORT).show() },
            onRestore = { askRestore(it.checkpointId) },
            onImageAction = { onImageAction(it) },
            onRemoveImage = { i -> if (i in pendingImages.indices) pendingImages.removeAt(i); if (pendingImages.isEmpty()) st.imageToCode = false },
            onMic = { onMic() }, onMicLongPress = { onMicLongPress() },
            onSpeak = { a -> speaker.toggle(a.key, a.text) },
            onResumeTask = { beforeFirstBackgroundRun(); ws.agent.resumeInterrupted() },
            workspaceDir = ws.dir,
            onRegenerate = { beforeFirstBackgroundRun(); ws.agent.regenerate() },
            onEditResend = { u, txt -> beforeFirstBackgroundRun(); ws.agent.editAndResend(u, txt) },
            onSwitchBranch = { u, d -> ws.agent.switchBranch(u, d) },
            agentStatus = {
                // SAQR AI phase 1: read-only view of the event board for this project
                val board by com.ctodrs.saqrcode.service.AgentRuntime.board.collectAsState()
                val runs by com.ctodrs.saqrcode.service.AgentRuntime.state.collectAsState()
                val project = ws.agent.projectName
                com.ctodrs.saqrcode.features.chat.ui.components.AgentStatusCard(board.forProject(project), runs.firstOrNull { it.project == project })
                // SAQR AI phase 3: the parent chat follows its delegations here
                if (project == com.ctodrs.saqrcode.core.agent.delegation.ParentChat.NAME) DelegationPane()
                // SAQR AI phase 5: the shared cloud computer live in the chat (every machine in the parent chat)
                CloudHubPane(if (project == com.ctodrs.saqrcode.core.agent.delegation.ParentChat.NAME) null else project)
            },
        )
    }
}

/** SAQR AI phase 3: the parent chat's delegation cards and their controls. */
@androidx.compose.runtime.Composable
private fun DelegationPane() {
    val rt = com.ctodrs.saqrcode.service.AgentRuntime
    val all by rt.delegations.collectAsState()
    androidx.compose.runtime.LaunchedEffect(Unit) { rt.delegator } // first sight: load the ledger (and recover after a restart)
    val runs by rt.state.collectAsState()
    val now = remember(all, runs) { System.currentTimeMillis() }
    fun pendingApproval(project: String) = Workspace.peek(project)?.agent?.items
        ?.lastOrNull { it is com.ctodrs.saqrcode.core.agent.ChatItem.Approval && it.decision == null } as com.ctodrs.saqrcode.core.agent.ChatItem.Approval?
    com.ctodrs.saqrcode.features.chat.ui.components.DelegationCards(
        com.ctodrs.saqrcode.core.agent.delegation.DelegationView.visible(all, now),
        inlineApproval = { it.status == com.ctodrs.saqrcode.core.agent.delegation.Delegation.Status.WAITING_APPROVAL && pendingApproval(it.project) != null },
        onAction = { d, a ->
            val dl = rt.delegator
            when (a) {
                com.ctodrs.saqrcode.core.agent.delegation.DelegationView.Action.APPROVE -> pendingApproval(d.project)?.let { Workspace.peek(d.project)?.agent?.decide(it, true) }
                com.ctodrs.saqrcode.core.agent.delegation.DelegationView.Action.REJECT -> pendingApproval(d.project)?.let { Workspace.peek(d.project)?.agent?.decide(it, false) }
                com.ctodrs.saqrcode.core.agent.delegation.DelegationView.Action.OPEN -> com.ctodrs.saqrcode.navigation.AppNav.go(com.ctodrs.saqrcode.navigation.Routes.project(d.project))
                com.ctodrs.saqrcode.core.agent.delegation.DelegationView.Action.STOP -> dl.pause(d.id)
                com.ctodrs.saqrcode.core.agent.delegation.DelegationView.Action.RESUME -> dl.resume(d.id)
                com.ctodrs.saqrcode.core.agent.delegation.DelegationView.Action.RETRY -> dl.retry(d.id)
                com.ctodrs.saqrcode.core.agent.delegation.DelegationView.Action.CANCEL -> dl.cancel(d.id)
            }
        },
    )
}
