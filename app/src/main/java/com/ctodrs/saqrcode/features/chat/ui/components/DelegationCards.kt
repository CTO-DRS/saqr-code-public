package com.ctodrs.saqrcode.features.chat.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.clickable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.ctodrs.saqrcode.core.agent.delegation.Delegation
import com.ctodrs.saqrcode.core.agent.delegation.DelegationView
import com.ctodrs.saqrcode.core.agent.delegation.Timeline
import com.ctodrs.saqrcode.core.agent.orchestra.AgentState
import com.ctodrs.saqrcode.core.agent.orchestra.AgentStates
import com.ctodrs.saqrcode.designsystem.components.ProgressLine
import com.ctodrs.saqrcode.designsystem.components.SaqrCard
import com.ctodrs.saqrcode.designsystem.components.buttons.ButtonSize
import com.ctodrs.saqrcode.designsystem.components.buttons.ButtonVariant
import com.ctodrs.saqrcode.designsystem.components.buttons.SaqrButton
import com.ctodrs.saqrcode.designsystem.theme.Radius
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.Sp

/*
 * SAQR AI phase 3 · the parent chat's delegation cards: which project is working on what, its live
 * step and progress, an approval it waits for (decided right here when it is a plain approval card),
 * and the controls the state allows (stop, resume, retry, cancel, open the project).
 */

private fun Delegation.Status.asAgentState() = when (this) {
    Delegation.Status.QUEUED -> AgentState.WAITING_AGENT
    Delegation.Status.RUNNING -> AgentState.WORKING
    Delegation.Status.WAITING_APPROVAL -> AgentState.WAITING_APPROVAL
    Delegation.Status.PAUSED -> AgentState.PAUSED
    Delegation.Status.INTERRUPTED -> AgentState.RECOVERING
    Delegation.Status.COMPLETED -> AgentState.COMPLETED
    Delegation.Status.FAILED -> AgentState.FAILED
    Delegation.Status.CANCELLED -> AgentState.IDLE
}

@Composable
fun DelegationCards(
    items: List<Delegation>,
    inlineApproval: (Delegation) -> Boolean,
    onAction: (Delegation, DelegationView.Action) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) return
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Sp.xs)) {
        items.forEach { DelegationCard(it, inlineApproval(it), onAction) }
    }
}

@Composable
private fun DelegationCard(d: Delegation, inline: Boolean, onAction: (Delegation, DelegationView.Action) -> Unit) {
    val c = Saqr.colors
    val arabic = LocalLayoutDirection.current == LayoutDirection.Rtl
    val state = d.status.asAgentState()
    val label = DelegationView.statusLabel(d.status, arabic)
    val detail = when (d.status) {
        Delegation.Status.WAITING_APPROVAL -> d.pendingApproval?.detail.orEmpty()
        Delegation.Status.COMPLETED -> d.result
        Delegation.Status.FAILED, Delegation.Status.PAUSED -> d.error
        else -> listOf(if (d.agent.isNotBlank()) AgentStates.agentName(d.agent, arabic) else "", d.step).filter { it.isNotBlank() }.joinToString(" · ")
    }
    SaqrCard(
        Modifier.fillMaxWidth().padding(horizontal = Sp.lg).animateContentSize()
            .semantics { contentDescription = "${d.project} · $label · ${d.goal.take(80)}" },
        radius = Radius.md, padding = PaddingValues(horizontal = Sp.md, vertical = Sp.sm),
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text((if (arabic) "تفويض · " else "Delegation · ") + d.project, style = Saqr.type.label, color = c.text1, maxLines = 1,
                    overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                Spacer(Modifier.width(Sp.xs))
                StateDot(state)
                Spacer(Modifier.width(4.dp))
                Text(label, style = Saqr.type.micro, color = stateColor(state), maxLines = 1)
            }
            Text(d.goal, style = Saqr.type.caption, color = c.text2, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (detail.isNotBlank()) Text(detail, style = Saqr.type.micro, color = c.text3, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (d.progress >= 0 && !d.status.terminal) ProgressLine(d.progress / 100f, Modifier.fillMaxWidth().padding(top = Sp.xs))
            // SAQR AI phase 6: the task's timeline from the ledger, folded by default
            if (d.timeline.isNotEmpty()) {
                var open by remember(d.id) { mutableStateOf(false) }
                Text((if (arabic) "الخط الزمني (" else "Timeline (") + d.timeline.size + ")" + if (open) " ▴" else " ▾",
                    style = Saqr.type.micro, color = c.accentText, modifier = Modifier.padding(top = Sp.xs).clickable { open = !open })
                if (open) d.timeline.takeLast(8).forEach { m ->
                    Text(timeOf(m.at) + "  " + Timeline.label(m, arabic), style = Saqr.type.micro, color = c.text3, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
            val actions = DelegationView.actions(d, inline)
            if (actions.isNotEmpty()) Row(Modifier.padding(top = Sp.xs), horizontalArrangement = Arrangement.spacedBy(Sp.xs)) {
                actions.forEach { a ->
                    SaqrButton(DelegationView.actionLabel(a, arabic), { onAction(d, a) },
                        variant = if (a == DelegationView.Action.APPROVE || a == DelegationView.Action.RESUME || a == DelegationView.Action.RETRY) ButtonVariant.Primary else ButtonVariant.Text,
                        size = ButtonSize.Small)
                }
            }
        }
    }
}

private fun timeOf(at: Long): String = java.text.SimpleDateFormat("HH:mm", java.util.Locale.US).format(java.util.Date(at))
