package com.ctodrs.saqrcode.features.chat.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.key
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.core.agent.Budget
import com.ctodrs.saqrcode.core.agent.ChatItem
import com.ctodrs.saqrcode.core.agent.FollowUps
import com.ctodrs.saqrcode.core.agent.QuickReplies
import com.ctodrs.saqrcode.core.agent.SlashCommand
import com.ctodrs.saqrcode.core.agent.SlashCommands
import com.ctodrs.saqrcode.designsystem.components.EmptyState
import com.ctodrs.saqrcode.designsystem.components.SkyCanvas
import com.ctodrs.saqrcode.designsystem.components.Status
import com.ctodrs.saqrcode.designsystem.components.buttons.SaqrButton
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.Sp
import com.ctodrs.saqrcode.features.chat.domain.Sources
import com.ctodrs.saqrcode.features.chat.presentation.ChatUiState
import com.ctodrs.saqrcode.features.chat.ui.bars.ChatSearchOverlay
import com.ctodrs.saqrcode.features.chat.ui.bars.Composer
import com.ctodrs.saqrcode.features.chat.ui.bars.ListeningBar
import com.ctodrs.saqrcode.features.chat.ui.bars.SlashPopup
import com.ctodrs.saqrcode.features.chat.ui.components.BudgetBanner
import com.ctodrs.saqrcode.features.chat.ui.components.ChatRow
import com.ctodrs.saqrcode.features.chat.ui.components.DesertBanner
import com.ctodrs.saqrcode.features.chat.ui.components.ImageAction
import com.ctodrs.saqrcode.features.chat.ui.components.QuickReplyChips
import com.ctodrs.saqrcode.features.chat.ui.components.ReplyChips
import com.ctodrs.saqrcode.features.chat.ui.components.StepMeter
import com.ctodrs.saqrcode.features.chat.ui.components.WorkingRow

import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import com.ctodrs.saqrcode.features.chat.ui.components.AgentSwitchTab
import com.ctodrs.saqrcode.features.chat.ui.components.AssistantHeader
import com.ctodrs.saqrcode.features.chat.ui.components.ChatSkyHeader
import com.ctodrs.saqrcode.features.chat.ui.components.SkyWorkingOverlay
import com.ctodrs.saqrcode.features.chat.ui.components.ChatWelcome
import com.ctodrs.saqrcode.features.chat.ui.components.ScrollToBottomButton
@Composable
fun ChatContent(
    state: ChatUiState,
    input: String,
    onInput: (String) -> Unit,
    onSend: () -> Unit,
    onStop: () -> Unit,
    onDecide: (ChatItem.Approval, Boolean) -> Unit,
    onPickModel: (String) -> Unit,
    onManageProviders: () -> Unit,
    topInset: androidx.compose.ui.unit.Dp,
    listState: LazyListState = rememberLazyListState(),
    autoScroll: Boolean = true,
    onAnswer: (ChatItem.AskUser, Boolean) -> Unit = { _, _ -> },
    onDecidePlan: (ChatItem.PlanReview, Boolean) -> Unit = { _, _ -> },
    onMeter: () -> Unit = {},
    onQueue: () -> Unit = {},
    onRestore: (ChatItem.User) -> Unit = {},
    onImageAction: (ImageAction) -> Unit = {},
    onRemoveImage: (Int) -> Unit = {},
    onMic: () -> Unit = {},
    onMicLongPress: () -> Unit = {},
    onSpeak: ((ChatItem.Assistant) -> Unit)? = null,
    onResumeTask: () -> Unit = {},
    workspaceDir: java.io.File? = null,
    onRegenerate: (() -> Unit)? = null,
    onEditResend: ((ChatItem.User, String) -> Unit)? = null,
    onSwitchBranch: ((ChatItem.User, Int) -> Unit)? = null,
    /** SAQR AI phase 1: the live agent card (who works, its state and step), shown above the meter. */
    agentStatus: (@Composable () -> Unit)? = null,
) {
    val c = Saqr.colors
    var modelMenu by remember { mutableStateOf(false) }
    // turns that only called tools have no text: they stay in the session but are not shown
    val shown = state.items.filter { it !is ChatItem.Assistant || it.visible }
    val last = shown.lastOrNull()
    val lastAssistantIdx = shown.indexOfLast { it is ChatItem.Assistant }
    val lastLen = (last as? ChatItem.Assistant)?.text?.length ?: 0
    if (autoScroll) LaunchedEffect(shown.size, lastLen) {
        if (shown.isNotEmpty()) listState.scrollToItem(shown.size, Int.MAX_VALUE / 2)
    }
    // on tablets the conversation keeps a readable column instead of stretching edge to edge
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
    Column(Modifier.widthIn(max = 780.dp).fillMaxSize()) {
        Box(Modifier.weight(1f).fillMaxWidth()) {
            // sky design: the first turn opens with a full-screen mascot while the agent starts
            val firstTurnWorking = state.running && shown.size == 1 && shown.first() is ChatItem.User && state.sessionTokens == 0L
            if (firstTurnWorking) {
                SkyCanvas(Modifier.fillMaxSize())
                SkyWorkingOverlay(stringResource(R.string.thinking), Modifier.padding(top = topInset))
            } else if (shown.isEmpty()) {
                // sky design: the welcome floats over the animated sky canvas
                SkyCanvas(Modifier.fillMaxSize())
                Box(Modifier.fillMaxSize().padding(top = topInset), contentAlignment = Alignment.Center) {
                    if (state.ready) ChatWelcome(onPick = onInput)
                    else EmptyState(
                        title = stringResource(R.string.no_provider_title),
                        body = stringResource(R.string.no_provider),
                        action = { SaqrButton(stringResource(R.string.open_settings), onManageProviders, icon = Lucide.KeyRound) },
                    )
                }
            } else {
                LazyColumn(
                    Modifier.fillMaxSize(), state = listState,
                    contentPadding = PaddingValues(start = Sp.lg, end = Sp.lg, top = topInset + Sp.sm + 52.dp, bottom = Sp.lg),
                ) {
                    itemsIndexed(shown, key = { _, it -> it.key }) { i, item ->
                        // a reply opens with the falcon + name, so a long turn reads as one speaker
                        val opensReply = item !is ChatItem.User && item !is ChatItem.Notice &&
                            shown.getOrNull(i - 1).let { it == null || it is ChatItem.User }
                        Column(Modifier.padding(vertical = spacingFor(item))) {
                            if (opensReply) AssistantHeader(Modifier.padding(top = Sp.xs))
                            // "Read aloud" sits under the reply that ends a turn
                            val endsTurn = item is ChatItem.Assistant && !item.streaming &&
                                shown.getOrNull(i + 1).let { it == null || it is ChatItem.User || it is ChatItem.Notice } &&
                                !(state.running && i == shown.lastIndex)
                            ChatRow(item, onDecide, onAnswer, onDecidePlan, onRestore = if (state.running) null else onRestore,
                                onSpeak = if (endsTurn) onSpeak else null, speaking = item.key == state.speakingKey,
                                showActions = endsTurn, sources = if (endsTurn) Sources.forTurn(shown, i) else emptyList(),
                                onResumeTask = if (state.running) null else onResumeTask, workspaceDir = workspaceDir,
                                onRegenerate = if (state.running || i != lastAssistantIdx) null else onRegenerate,
                                onEditResend = if (state.running) null else onEditResend,
                                onSwitchBranch = if (state.running) null else onSwitchBranch)
                        }
                    }
                    val showWorking = state.running && when (last) {
                        is ChatItem.Assistant -> !last.streaming
                        is ChatItem.Tool -> last.result != null
                        is ChatItem.Approval -> last.decision != null
                        is ChatItem.AskUser -> last.status != ChatItem.AskUser.Status.PENDING
                        is ChatItem.PlanReview -> last.status != ChatItem.PlanReview.Status.PENDING
                        else -> true
                    }
                    if (showWorking) item(key = "working") {
                        WorkingRow(Modifier.padding(vertical = Sp.sm))
                    }
                    item(key = "end") { Spacer(Modifier.height(1.dp)) }
                }
            }
            if (shown.isNotEmpty()) ChatSearchOverlay(shown, listState, stringResource(R.string.app_name), Modifier.align(Alignment.TopEnd).padding(top = topInset))
            // sky design: mascot + model pill header while chatting, and the edge agent-switcher tab
            if (shown.isNotEmpty()) ChatSkyHeader(state, onPickModel, onManageProviders, Modifier.align(Alignment.TopStart).padding(top = topInset))
            AgentSwitchTab(state, onPickModel, onManageProviders, Modifier.align(Alignment.CenterEnd))
            // soft fade above the composer
            Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(16.dp)
                .background(Brush.verticalGradient(listOf(Color.Transparent, c.bg))))
            val scope = rememberCoroutineScope()
            val atEnd by remember(listState) { derivedStateOf { !listState.canScrollForward } }
            ScrollToBottomButton(
                visible = shown.isNotEmpty() && !atEnd,
                onClick = { scope.launch { listState.animateScrollToItem((listState.layoutInfo.totalItemsCount - 1).coerceAtLeast(0)) } },
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = Sp.md),
            )
        }
        agentStatus?.invoke()
        if (shown.isNotEmpty() || state.sessionTokens > 0) StepMeter(state, onMeter)
        if (state.voice.listening) ListeningBar(state.voice)
        if (state.budgetLevel == Budget.Level.WARN || state.budgetLevel == Budget.Level.OVER ||
            state.dailyBudgetLevel == Budget.Level.WARN || state.dailyBudgetLevel == Budget.Level.OVER) BudgetBanner(state, onMeter)
        // v0.13.5 desert mode: the composer names the state before the user wonders why a send does nothing.
        if (com.ctodrs.saqrcode.core.agent.DesertState.active) DesertBanner()
        val slash = remember(input, state.customCommands) { SlashCommands.suggestions(input, state.customCommands) }
        val replyText = if (!state.running) (last as? ChatItem.Assistant)?.takeIf { !it.streaming }?.text else null
        val quick = remember(replyText) { replyText?.let { QuickReplies.detect(it) }.orEmpty() }
        if (slash.isNotEmpty()) SlashPopup(slash) { cmd ->
            if (cmd.action == SlashCommand.Action.MODEL) { onInput(""); modelMenu = true } else onInput("/" + cmd.name + " ")
        }
        else if (quick.isNotEmpty() && state.ready) QuickReplyChips(quick) { onInput(it) }
        else if (state.ready && input.isBlank()) {
            val kinds = remember(state.items.size, lastLen, state.running, last) { FollowUps.suggest(shown, state.running) }
            if (kinds.isNotEmpty()) {
                val chips = kinds.map { k ->
                    when (k) {
                        FollowUps.Kind.FIX_ERROR -> R.string.followup_label_fix to R.string.followup_fix
                        FollowUps.Kind.RUN_TESTS -> R.string.followup_label_tests to R.string.followup_tests
                        FollowUps.Kind.REVIEW -> R.string.followup_label_review to R.string.followup_review
                        FollowUps.Kind.COMMIT -> R.string.followup_label_commit to R.string.followup_commit
                        FollowUps.Kind.SUMMARIZE -> R.string.followup_label_summarize to R.string.followup_summarize
                        FollowUps.Kind.NEXT_STEPS -> R.string.followup_label_next to R.string.followup_next
                    }
                }.map { (l, t) -> stringResource(l) to stringResource(t) }
                ReplyChips(chips) { onInput(it) }
            }
        }
        val send = {
            if (SlashCommands.parse(input, state.customCommands)?.command?.action == SlashCommand.Action.MODEL) { onInput(""); modelMenu = true }
            else onSend()
        }
        Composer(state, input, onInput, send, onStop, onPickModel, onManageProviders, modelMenu, { modelMenu = it }, onImageAction, onRemoveImage,
            onMic, onMicLongPress, onQueue)
    }
    }
}
private fun spacingFor(item: ChatItem) = when (item) {
    is ChatItem.Tool -> 0.dp
    is ChatItem.Approval -> if (item.decision == null) 8.dp else 0.dp
    is ChatItem.AskUser -> if (item.status == ChatItem.AskUser.Status.PENDING) 8.dp else 4.dp
    is ChatItem.PlanReview -> 8.dp
    is ChatItem.User -> 10.dp
    is ChatItem.Notice -> 8.dp
    is ChatItem.Review -> 8.dp
    is ChatItem.Assistant -> 6.dp
}
