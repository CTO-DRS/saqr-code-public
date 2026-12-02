package com.ctodrs.saqrcode.features.chat.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.ctodrs.saqrcode.core.agent.cloud.CloudControl
import com.ctodrs.saqrcode.core.agent.cloud.CloudHub
import com.ctodrs.saqrcode.core.agent.orchestra.AgentState
import com.ctodrs.saqrcode.core.agent.orchestra.AgentStates
import com.ctodrs.saqrcode.designsystem.components.SaqrCard
import com.ctodrs.saqrcode.designsystem.components.SaqrField
import com.ctodrs.saqrcode.designsystem.components.buttons.ButtonSize
import com.ctodrs.saqrcode.designsystem.components.buttons.ButtonVariant
import com.ctodrs.saqrcode.designsystem.components.buttons.SaqrButton
import com.ctodrs.saqrcode.designsystem.theme.Radius
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.Sp
import kotlinx.coroutines.delay

/*
 * SAQR AI phase 5 · the shared cloud computer in the chat and in «كمبيوتر صقر»: status, who holds
 * control (the user or an agent in its role), the current command and how long it has run, the live
 * output tail and the last desktop look, with Take control / Hand back / Stop and — while the user
 * holds control — a command line of their own.
 */

/** Pure labels for a [CloudHub.View] (tested in SaqrAiPhase5Test). */
object CloudHubLabels {
    fun status(v: CloudHub.View, arabic: Boolean): String = when {
        v.status == CloudHub.Status.CLOSED -> if (arabic) "مغلق" else "Closed"
        v.running -> if (arabic) "يعمل" else "Running"
        v.userHasControl -> if (arabic) "بتحكّمك" else "You're in control"
        else -> if (arabic) "جاهز" else "Ready"
    }

    fun controller(v: CloudHub.View, arabic: Boolean): String = when (v.controllerKind) {
        null -> if (arabic) "لا أحد يتحكّم" else "Nobody in control"
        CloudControl.Kind.USER -> if (arabic) "المتحكّم: أنت" else "In control: you"
        CloudControl.Kind.AGENT -> (if (arabic) "المتحكّم: " else "In control: ") +
            (if (v.role == "saqr" || v.role.isBlank()) (if (arabic) "صقر" else "Saqr") else AgentStates.agentName(v.role, arabic))
    }

    fun elapsed(startedAt: Long, now: Long): String {
        val s = ((now - startedAt) / 1000).coerceAtLeast(0)
        return if (s >= 3600) String.format(java.util.Locale.US, "%d:%02d:%02d", s / 3600, s / 60 % 60, s % 60) else String.format(java.util.Locale.US, "%d:%02d", s / 60, s % 60)
    }

    fun state(v: CloudHub.View): AgentState = when {
        v.status == CloudHub.Status.CLOSED -> AgentState.IDLE
        v.running -> AgentState.WORKING
        v.userHasControl -> AgentState.PAUSED
        else -> AgentState.COMPLETED
    }
}

@Composable
fun CloudHubCards(
    views: List<CloudHub.View>,
    onTake: (String) -> Unit,
    onHandBack: (String) -> Unit,
    onStop: (String) -> Unit,
    onRun: (String, String) -> Unit,
    modifier: Modifier = Modifier,
    inset: Boolean = true,
) {
    if (views.isEmpty()) return
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Sp.xs)) {
        views.forEach { CloudHubCard(it, onTake, onHandBack, onStop, onRun, inset) }
    }
}

@Composable
private fun CloudHubCard(
    v: CloudHub.View, onTake: (String) -> Unit, onHandBack: (String) -> Unit, onStop: (String) -> Unit,
    onRun: (String, String) -> Unit, inset: Boolean,
) {
    val c = Saqr.colors
    val arabic = LocalLayoutDirection.current == LayoutDirection.Rtl
    val state = CloudHubLabels.state(v)
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    if (v.running) LaunchedEffect(v.startedAt) { while (true) { now = System.currentTimeMillis(); delay(1000) } }
    var cmd by remember(v.resource) { mutableStateOf("") }
    SaqrCard(
        Modifier.fillMaxWidth().then(if (inset) Modifier.padding(horizontal = Sp.lg) else Modifier).animateContentSize()
            .semantics { contentDescription = "${v.resource} · ${CloudHubLabels.status(v, arabic)}" },
        radius = Radius.md, padding = PaddingValues(horizontal = Sp.md, vertical = Sp.sm),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text((if (arabic) "كمبيوتر صقر · " else "Saqr computer · ") + v.resource, style = Saqr.type.label, color = c.text1,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                Spacer(Modifier.width(Sp.xs))
                StateDot(state)
                Spacer(Modifier.width(4.dp))
                Text(CloudHubLabels.status(v, arabic), style = Saqr.type.micro, color = stateColor(state), maxLines = 1)
            }
            Text(CloudHubLabels.controller(v, arabic), style = Saqr.type.caption, color = c.text2, maxLines = 1)
            if (v.running && v.command.isNotBlank()) {
                Text("$ " + v.command + "  ·  " + CloudHubLabels.elapsed(v.startedAt, now), style = Saqr.type.monoMicro.copy(textDirection = TextDirection.Ltr),
                    color = c.text2, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            val shown = v.output.ifBlank { if (!v.running) v.lastResult else "" }
            if (shown.isNotBlank()) {
                Text(shown.lines().takeLast(14).joinToString("\n"), style = Saqr.type.monoMicro.copy(textDirection = TextDirection.Ltr), color = c.text3,
                    modifier = Modifier.fillMaxWidth().heightIn(max = 180.dp).verticalScroll(rememberScrollState(), reverseScrolling = true))
            }
            if (v.desktop.isNotBlank()) {
                Text((if (arabic) "سطح المكتب: " else "Desktop: ") + v.desktop, style = Saqr.type.micro, color = c.text3, maxLines = 4, overflow = TextOverflow.Ellipsis)
            }
            if (v.userHasControl && !v.running) {
                SaqrField(cmd, { cmd = it }, Modifier.fillMaxWidth().padding(top = Sp.xs), placeholder = if (arabic) "أمر على الكمبيوتر السحابي" else "Command on the cloud computer", mono = true)
            }
            if (v.status != CloudHub.Status.CLOSED) Row(Modifier.padding(top = Sp.xs), horizontalArrangement = Arrangement.spacedBy(Sp.xs)) {
                if (v.userHasControl) {
                    if (!v.running) SaqrButton(if (arabic) "شغّل" else "Run", { onRun(v.resource, cmd); cmd = "" }, variant = ButtonVariant.Primary, size = ButtonSize.Small, enabled = cmd.isNotBlank())
                    SaqrButton(if (arabic) "أعِد التحكم" else "Hand back", { onHandBack(v.resource) }, variant = ButtonVariant.Text, size = ButtonSize.Small)
                } else {
                    SaqrButton(if (arabic) "استلم التحكم" else "Take control", { onTake(v.resource) }, variant = ButtonVariant.Primary, size = ButtonSize.Small)
                }
                if (v.running) SaqrButton(if (arabic) "أوقف" else "Stop", { onStop(v.resource) }, variant = ButtonVariant.Text, size = ButtonSize.Small)
            }
        }
    }
}
