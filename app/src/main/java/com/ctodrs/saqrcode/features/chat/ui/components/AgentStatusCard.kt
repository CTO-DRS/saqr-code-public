package com.ctodrs.saqrcode.features.chat.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.ctodrs.saqrcode.core.agent.NotifText
import com.ctodrs.saqrcode.core.agent.RunInfo
import com.ctodrs.saqrcode.core.agent.orchestra.AgentState
import com.ctodrs.saqrcode.core.agent.orchestra.AgentStates
import com.ctodrs.saqrcode.core.agent.orchestra.TaskView
import com.ctodrs.saqrcode.designsystem.components.ProgressLine
import com.ctodrs.saqrcode.designsystem.components.SaqrCard
import com.ctodrs.saqrcode.designsystem.theme.Radius
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.Sp

/*
 * SAQR AI phase 1 · who is working, in what state, on which step — inside the chat, no other screen.
 * Reads only the board and the live RunInfo (both fed by the event layer); it never touches an agent.
 * Collapsed: one line (agent · state · step). Expanded: the task graph as a step chart.
 */

@Composable
internal fun stateColor(s: AgentState): Color {
    val c = Saqr.colors
    return when (s) {
        AgentState.COMPLETED -> c.success
        AgentState.FAILED -> c.danger
        AgentState.WAITING_APPROVAL -> c.warning
        AgentState.WAITING_AGENT, AgentState.PAUSED, AgentState.IDLE -> c.text3
        AgentState.RECOVERING -> c.info
        else -> c.accentText
    }
}

@Composable
internal fun StateDot(s: AgentState, modifier: Modifier = Modifier) {
    Box(modifier.size(8.dp).clip(CircleShape).background(stateColor(s)))
}

/** The live agent card above the composer. [run] is the project's live RunInfo (null when nothing runs). */
@Composable
fun AgentStatusCard(task: TaskView?, run: RunInfo?, modifier: Modifier = Modifier) {
    if (task == null && run == null) return
    // only while something is happening or just ended; a finished task folds away once a new turn starts
    if (run == null && task != null && task.state != AgentState.FAILED && task.state != AgentState.PAUSED) return
    val c = Saqr.colors
    val arabic = LocalLayoutDirection.current == LayoutDirection.Rtl
    val lang = if (arabic) "ar" else "en"
    val state = run?.state ?: task?.state ?: AgentState.IDLE
    val agentId = run?.agent ?: task?.current?.agent.orEmpty()
    val name = AgentStates.agentName(agentId, arabic)
    val wait = run?.wait
    val stepText = when {
        wait != null -> wait.detail.ifBlank { state.label(arabic) }
        run != null -> (if (run.stepTitle.isNotBlank()) run.stepTitle + " · " else "") + NotifText.activity(run.activity, lang)
        else -> task?.result.orEmpty()
    }
    val steps = task?.steps.orEmpty()
    var open by rememberSaveable(task?.taskId) { mutableStateOf(false) }
    val desc = "$name · ${state.label(arabic)} · $stepText"
    SaqrCard(
        modifier.fillMaxWidth().padding(horizontal = Sp.lg, vertical = Sp.xs).animateContentSize()
            .semantics { contentDescription = desc },
        radius = Radius.md, padding = PaddingValues(horizontal = Sp.md, vertical = Sp.sm),
        onClick = if (steps.isNotEmpty()) ({ open = !open }) else null,
    ) {
        Column {
            Row(Modifier.fillMaxWidth().heightIn(min = 32.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(28.dp).clip(CircleShape).background(c.accentSoft), contentAlignment = Alignment.Center) {
                    Text(name.removePrefix("ال").take(1), style = Saqr.type.label, color = c.accentText)
                }
                Spacer(Modifier.width(Sp.sm))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(name, style = Saqr.type.label, color = c.text1, maxLines = 1)
                        Spacer(Modifier.width(Sp.xs))
                        StateDot(state)
                        Spacer(Modifier.width(4.dp))
                        Text(state.label(arabic), style = Saqr.type.micro, color = stateColor(state), maxLines = 1)
                    }
                    if (stepText.isNotBlank()) Text(stepText, style = Saqr.type.caption, color = c.text2, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (run != null && run.step > 0) Text(NotifText.step(run.step, lang), style = Saqr.type.micro, color = c.text3, maxLines = 1)
            }
            val progress = run?.progress?.takeIf { it >= 0 } ?: task?.progress?.takeIf { it >= 0 }
            if (progress != null) ProgressLine(progress / 100f, Modifier.fillMaxWidth().padding(top = Sp.xs))
            if (open && steps.isNotEmpty()) {
                Column(Modifier.padding(top = Sp.sm), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    steps.forEachIndexed { i, s ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("${i + 1}", style = Saqr.type.monoMicro, color = c.text3, modifier = Modifier.width(18.dp))
                            StateDot(s.state)
                            Spacer(Modifier.width(Sp.xs))
                            Text(AgentStates.agentName(s.agent, arabic), style = Saqr.type.micro, color = c.accentText, maxLines = 1)
                            Spacer(Modifier.width(Sp.xs))
                            Text(s.title, style = Saqr.type.caption, color = if (s.state.finished) c.text3 else c.text1, maxLines = 1,
                                overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            Text(s.state.label(arabic), style = Saqr.type.micro, color = stateColor(s.state), maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}
