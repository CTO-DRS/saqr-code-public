package com.ctodrs.saqrcode.features.tasks.ui

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.core.agent.ChatItem
import com.ctodrs.saqrcode.core.agent.delegation.Delegation
import com.ctodrs.saqrcode.core.agent.delegation.DelegationView
import com.ctodrs.saqrcode.core.agent.delegation.TaskLog
import com.ctodrs.saqrcode.designsystem.components.SaqrField
import com.ctodrs.saqrcode.designsystem.components.Segmented
import com.ctodrs.saqrcode.designsystem.components.SettingsPage
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.features.chat.ui.components.DelegationCards
import com.ctodrs.saqrcode.navigation.AppNav
import com.ctodrs.saqrcode.navigation.Routes
import com.ctodrs.saqrcode.service.AgentRuntime
import com.ctodrs.saqrcode.features.ide.presentation.Workspace

/**
 * The central task log (route `settings:tasks`, app_control screen "tasks"): every delegation the
 * ledger keeps, filtered (needs you / running / done / all) and searchable, each with its timeline
 * and the same controls as the parent chat cards (approve, open, stop, resume, retry, cancel).
 */
@Composable
fun TaskLogScreen(onBack: () -> Unit) {
    SettingsPage(stringResource(R.string.tasks_title), onBack) { TaskLogBody() }
}

/** The log itself (also the «المهام» section of the command room, v0.2.8). */
@Composable
fun TaskLogBody() {
    val rt = AgentRuntime
    val all by rt.delegations.collectAsState()
    LaunchedEffect(Unit) { rt.delegator } // first sight: load the ledger (and recover after a restart)
    var filter by rememberSaveable { mutableStateOf<TaskLog.Filter?>(null) }
    var text by rememberSaveable { mutableStateOf("") }
    val f = filter ?: TaskLog.defaultFilter(all)
    val counts = remember(all) { TaskLog.counts(all) }
    val shown = remember(all, f, text) { TaskLog.query(all, f, text) }
    val order = TaskLog.Filter.entries
    val names = listOf(R.string.tasks_attention, R.string.tasks_active, R.string.tasks_done, R.string.tasks_all)
    androidx.compose.foundation.layout.Column(verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(com.ctodrs.saqrcode.designsystem.theme.Sp.sm)) {
        Text(stringResource(R.string.tasks_sub), style = Saqr.type.bodySmall, color = Saqr.colors.text2)
        Segmented(order.mapIndexed { i, o -> stringResource(names[i]) + " " + (counts[o] ?: 0) }, order.indexOf(f), { filter = order[it] })
        SaqrField(text, { text = it }, placeholder = stringResource(R.string.tasks_search))
        if (shown.isEmpty()) {
            Text(stringResource(if (all.isEmpty()) R.string.tasks_empty else R.string.tasks_none), style = Saqr.type.bodySmall, color = Saqr.colors.text3)
        }
        DelegationCards(
            shown,
            inlineApproval = { it.status == Delegation.Status.WAITING_APPROVAL && pendingApproval(it.project) != null },
            onAction = { d, a -> act(d, a) },
        )
    }
}

private fun pendingApproval(project: String): ChatItem.Approval? =
    Workspace.peek(project)?.agent?.items?.lastOrNull { it is ChatItem.Approval && it.decision == null } as ChatItem.Approval?

private fun act(d: Delegation, a: DelegationView.Action) {
    val dl = AgentRuntime.delegator
    when (a) {
        DelegationView.Action.APPROVE -> pendingApproval(d.project)?.let { Workspace.peek(d.project)?.agent?.decide(it, true) }
        DelegationView.Action.REJECT -> pendingApproval(d.project)?.let { Workspace.peek(d.project)?.agent?.decide(it, false) }
        DelegationView.Action.OPEN -> AppNav.go(Routes.project(d.project))
        DelegationView.Action.STOP -> dl.pause(d.id)
        DelegationView.Action.RESUME -> dl.resume(d.id)
        DelegationView.Action.RETRY -> dl.retry(d.id)
        DelegationView.Action.CANCEL -> dl.cancel(d.id)
    }
}
