package com.ctodrs.saqrcode.features.home.ui.screens

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.SaqrApp
import com.ctodrs.saqrcode.designsystem.components.SaqrCard
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.designsystem.icons.SIcon
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.Sp
import com.ctodrs.saqrcode.features.chat.ui.settings.rememberAgentSettingsUi
import com.ctodrs.saqrcode.features.chat.ui.settings.sections.CloudSection
import com.ctodrs.saqrcode.features.chat.ui.settings.sections.DeviceControlSection
import com.ctodrs.saqrcode.features.home.domain.ChatSpace
import com.ctodrs.saqrcode.navigation.AppNav
import com.ctodrs.saqrcode.services.cloud.CloudLedger
import com.ctodrs.saqrcode.services.cloud.CloudLimits
import java.io.File

/**
 * v0.1.98 · «كمبيوتر صقر» — the fourth room: the agent's cloud computer at a glance (live status
 * light, the box it runs on, today's minutes), one-tap jobs that hand a ready request to Saqr Chat,
 * and the cloud + device controls that used to live only in settings.
 */
@Composable
fun SaqrComputer() {
    val c = Saqr.colors
    val app = SaqrApp.instance
    val ui = rememberAgentSettingsUi(onGate = {})
    val a = ui.autonomy
    val ready = a.cloudEnabled && a.cloudTokenSet
    val daily = app.settings.cloudDailyMinutes
    val usedSec = remember(a.cloudEnabled) { runCatching { CloudLedger(File(app.filesDir, "usage/cloud_usage.json")).usedSecondsToday() }.getOrDefault(0L) }
    LazyColumn(
        Modifier.fillMaxSize().background(c.bg).statusBarsPadding(),
        contentPadding = PaddingValues(start = Sp.lg, end = Sp.lg, top = Sp.lg, bottom = Sp.lg + LocalShellBarSpace.current),
        verticalArrangement = Arrangement.spacedBy(Sp.md),
    ) {
        item {
            Text(stringResource(R.string.shell_computer), style = Saqr.type.display, color = c.text1)
            Text(stringResource(R.string.computer_sub), style = Saqr.type.bodySmall, color = c.text2)
        }
        // v0.2.13: while a machine is open the status card folds into one line, so the live window sits higher
        item {
            val views by com.ctodrs.saqrcode.service.AgentRuntime.cloudHub.views.collectAsState()
            val anyOpen = views.values.any { it.status != com.ctodrs.saqrcode.core.agent.cloud.CloudHub.Status.CLOSED }
            androidx.compose.animation.AnimatedContent(anyOpen, label = "computerHero") { open ->
                if (open) ComputerStrip(ready, a.cloudTokenSet, usedSec, daily) else ComputerHero(ready, a.cloudTokenSet, usedSec, daily)
            }
        }
        // SAQR AI phase 5: the machines the CloudHub has open, who controls them, live output and controls
        // v0.2.9 «النافذة»: each open machine's live desktop you can touch
        item { androidx.compose.foundation.layout.Column(verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(com.ctodrs.saqrcode.designsystem.theme.Sp.md)) { CloudWindowCards() } }
        item { com.ctodrs.saqrcode.features.ide.ui.sections.CloudHubPane(null, inset = false) }
        // the central task log: every delegation in the ledger, its timeline and controls
        item {
            val tasks by com.ctodrs.saqrcode.service.AgentRuntime.delegations.collectAsState()
            val need = tasks.count { com.ctodrs.saqrcode.core.agent.delegation.TaskLog.matches(it, com.ctodrs.saqrcode.core.agent.delegation.TaskLog.Filter.ATTENTION) }
            com.ctodrs.saqrcode.designsystem.components.SaqrCard {
                com.ctodrs.saqrcode.designsystem.components.ListRow(
                    title = stringResource(R.string.tasks_title),
                    subtitle = if (need > 0) stringResource(R.string.tasks_need_n, need) else stringResource(R.string.tasks_count_n, tasks.size),
                    icon = Lucide.ListChecks,
                    onClick = { com.ctodrs.saqrcode.navigation.AppNav.go("tasks") },
                )
            }
        }
        item { Text(stringResource(R.string.computer_jobs), style = Saqr.type.label.copy(fontWeight = FontWeight.SemiBold), color = c.text2) }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(Sp.sm)) {
                Row(horizontalArrangement = Arrangement.spacedBy(Sp.sm)) {
                    JobTile(Lucide.Cpu, R.string.computer_job_specs, R.string.computer_job_specs_ask, ready, Modifier.weight(1f))
                    JobTile(Lucide.Image, R.string.computer_job_desktop, R.string.computer_job_desktop_ask, ready, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(Sp.sm)) {
                    JobTile(Lucide.Package, R.string.computer_job_setup, R.string.computer_job_setup_ask, ready, Modifier.weight(1f))
                    JobTile(Lucide.Zap, R.string.computer_job_speed, R.string.computer_job_speed_ask, ready, Modifier.weight(1f))
                }
            }
        }
        item { Text(stringResource(R.string.cat_cloud), style = Saqr.type.label.copy(fontWeight = FontWeight.SemiBold), color = c.text2) }
        item { Column(verticalArrangement = Arrangement.spacedBy(Sp.md)) { CloudSection(a) } }
        item { Text(stringResource(R.string.cat_device), style = Saqr.type.label.copy(fontWeight = FontWeight.SemiBold), color = c.text2) }
        item { Column(verticalArrangement = Arrangement.spacedBy(Sp.md)) { DeviceControlSection() } }
    }
}

@Composable
private fun ComputerHero(ready: Boolean, tokenSet: Boolean, usedSec: Long, dailyMin: Int) {
    val c = Saqr.colors
    val light = when { ready -> c.success; tokenSet -> c.warning; else -> c.text3 }
    val pulse = rememberInfiniteTransition(label = "pcPulse")
    val glow by pulse.animateFloat(0.35f, 1f, infiniteRepeatable(tween(1100), RepeatMode.Reverse), label = "pcGlow")
    val frac = if (dailyMin <= 0) 0f else (usedSec / 60f / dailyMin).coerceIn(0f, 1f)
    val bar by animateFloatAsState(frac, tween(700), label = "pcUsage")
    SaqrCard(Modifier.fillMaxWidth(), padding = PaddingValues(Sp.lg)) {
        Column(verticalArrangement = Arrangement.spacedBy(Sp.md)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // the "screen": a little monitor with a glowing status light
                Box(
                    Modifier.size(64.dp).clip(RoundedCornerShape(18.dp))
                        .background(Brush.linearGradient(listOf(c.accent.copy(alpha = 0.30f), c.accentSoft)))
                        .border(1.dp, c.accent.copy(alpha = 0.35f), RoundedCornerShape(18.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    SIcon(Lucide.SquareTerminal, size = 30.dp, tint = c.accentText)
                    Box(
                        Modifier.align(Alignment.TopEnd).padding(7.dp).size(10.dp)
                            .graphicsLayer { alpha = if (ready) glow else 1f }
                            .clip(CircleShape).background(light),
                    )
                }
                Spacer(Modifier.width(Sp.md))
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        stringResource(if (ready) R.string.cloud_status_ready else if (tokenSet) R.string.cloud_status_off else R.string.cloud_status_needs_token),
                        style = Saqr.type.body.copy(fontWeight = FontWeight.SemiBold), color = c.text1,
                    )
                    Text(stringResource(R.string.computer_specs), style = Saqr.type.caption, color = c.text2)
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row {
                    Text(stringResource(R.string.computer_today), style = Saqr.type.caption, color = c.text2, modifier = Modifier.weight(1f))
                    Text(stringResource(R.string.computer_minutes, (usedSec / 60).toInt(), dailyMin), style = Saqr.type.caption.copy(fontWeight = FontWeight.SemiBold), color = c.text1)
                }
                Box(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)).background(c.surface3)) {
                    Box(
                        Modifier.fillMaxWidth(bar).height(6.dp).clip(RoundedCornerShape(3.dp))
                            .background(Brush.horizontalGradient(listOf(c.accent, if (frac > 0.85f) c.warning else c.accentText))),
                    )
                }
                Text("≈ $" + "%.2f".format(CloudLimits.costUsd(usedSec)), style = Saqr.type.micro, color = c.text3)
            }
        }
    }
}

/** A one-tap job: hands a ready request to Saqr Chat, which runs it on the cloud computer. */
@Composable
private fun JobTile(icon: ImageVector, title: Int, ask: Int, ready: Boolean, modifier: Modifier) {
    val c = Saqr.colors
    val request = stringResource(ask)
    SaqrCard(
        modifier.graphicsLayer { alpha = if (ready) 1f else 0.55f },
        padding = PaddingValues(Sp.md),
        onClick = if (ready) ({ AppNav.queuePrompt(ChatSpace.NAME, request); AppNav.tab = AppNav.TAB_CHAT }) else null,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(Sp.sm)) {
            Box(Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(c.accentSoft), contentAlignment = Alignment.Center) {
                SIcon(icon, size = 18.dp, tint = c.accentText)
            }
            Text(stringResource(title), style = Saqr.type.label.copy(fontWeight = FontWeight.SemiBold), color = if (ready) c.text1 else c.text3, maxLines = 2)
        }
    }
}


/** v0.2.13 · the status card folded to one line: light, status, today's minutes and a thin bar. */
@Composable
private fun ComputerStrip(ready: Boolean, tokenSet: Boolean, usedSec: Long, dailyMin: Int) {
    val c = Saqr.colors
    val light = when { ready -> c.success; tokenSet -> c.warning; else -> c.text3 }
    val frac = if (dailyMin <= 0) 0f else (usedSec / 60f / dailyMin).coerceIn(0f, 1f)
    SaqrCard(Modifier.fillMaxWidth(), padding = PaddingValues(horizontal = Sp.md, vertical = Sp.sm)) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(9.dp).clip(CircleShape).background(light))
                Spacer(Modifier.width(Sp.sm))
                Text(
                    stringResource(if (ready) R.string.cloud_status_ready else if (tokenSet) R.string.cloud_status_off else R.string.cloud_status_needs_token),
                    style = Saqr.type.caption, color = c.text1, maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(Sp.sm))
                Text(stringResource(R.string.computer_minutes, (usedSec / 60).toInt(), dailyMin), style = Saqr.type.caption.copy(fontWeight = FontWeight.SemiBold), color = c.text1, maxLines = 1)
            }
            Box(Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp)).background(c.surface3)) {
                Box(Modifier.fillMaxWidth(frac).height(3.dp).clip(RoundedCornerShape(2.dp)).background(if (frac >= 0.8f) c.warning else c.accent))
            }
        }
    }
}
