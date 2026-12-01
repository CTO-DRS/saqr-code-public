package com.ctodrs.saqrcode.features.chat.ui.settings.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.designsystem.components.Group
import com.ctodrs.saqrcode.designsystem.components.LabeledIcon
import com.ctodrs.saqrcode.designsystem.components.ListRow
import com.ctodrs.saqrcode.designsystem.components.RowDivider
import com.ctodrs.saqrcode.designsystem.components.SaqrSwitch
import com.ctodrs.saqrcode.designsystem.components.SectionLabel
import com.ctodrs.saqrcode.designsystem.components.Segmented
import com.ctodrs.saqrcode.designsystem.components.SettingsPage
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.designsystem.icons.SIcon
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.Sp
import com.ctodrs.saqrcode.features.chat.presentation.AgentSettingsUi
import com.ctodrs.saqrcode.features.chat.ui.settings.rememberAgentSettingsUi
import com.ctodrs.saqrcode.features.chat.ui.settings.sections.AutonomySection
import com.ctodrs.saqrcode.features.chat.ui.settings.sections.MemoryRouterSection
import com.ctodrs.saqrcode.features.chat.ui.settings.sections.PlannerModelEditor
import com.ctodrs.saqrcode.features.chat.ui.settings.sections.ReviewModelEditor
import com.ctodrs.saqrcode.features.chat.ui.settings.sections.SlashCommandsEditor
import com.ctodrs.saqrcode.features.chat.ui.settings.sections.TeamSection
import com.ctodrs.saqrcode.features.chat.ui.settings.sections.VisionEditor
import com.ctodrs.saqrcode.designsystem.components.PaywallDialog

/** Agent behaviour (route `settings:ai/agent`): approvals, team, router, autonomy, memory, desert mode, slash commands. */
@Composable
fun AgentBehaviorSettingsScreen(onBack: () -> Unit, onPaywall: () -> Unit) {
    var gate by remember { mutableStateOf(false) }
    val ui = rememberAgentSettingsUi(onGate = { gate = true })
    PaywallDialog(show = gate, onDismiss = { gate = false }, onOpenPaywall = onPaywall)
    AgentBehaviorSettingsContent(ui, onBack)
}

@Composable
fun AgentBehaviorSettingsContent(ui: AgentSettingsUi, onBack: () -> Unit) {
    SettingsPage(stringResource(R.string.cat_agent), onBack) {
        // ---- agent
        SectionLabel(stringResource(R.string.agent_section), Modifier.padding(top = Sp.xs))
        Group {
            ListRow(
                title = stringResource(R.string.approval_mode), subtitle = stringResource(R.string.approval_mode_desc), icon = Lucide.ListChecks,
                trailing = { SaqrSwitch(ui.approveAll, ui.onApproveAll) },
            )
        }
        Group {
            Column {
                ListRow(
                    title = stringResource(R.string.team_mode), subtitle = stringResource(R.string.team_mode_desc), icon = Lucide.Users,
                    trailing = { SaqrSwitch(ui.teamMode, ui.onTeamMode) },
                )
                RowDivider()
                ListRow(
                    title = stringResource(R.string.auto_compact), subtitle = stringResource(R.string.auto_compact_desc), icon = Lucide.RefreshCw,
                    trailing = { SaqrSwitch(ui.autoCompact, ui.onAutoCompact) },
                )
            }
        }
        if (ui.teamMode) {
            Group { ReviewModelEditor(ui) }
            Group { PlannerModelEditor(ui) }
            Group {
                ListRow(
                    title = stringResource(R.string.review_auto_tests), subtitle = stringResource(R.string.review_auto_tests_desc), icon = Lucide.CircleCheck,
                    trailing = { SaqrSwitch(ui.reviewAutoTests, ui.onReviewAutoTests) },
                )
            }
            // ---- v0.16 Agent team (Chief mode) — a team-mode option, so it sits under the team gate
            TeamSection(ui.team)
        }
        // v0.13.2 Falcon Router — works in solo mode too (compaction), so it sits outside the team gate
        Group {
            ListRow(
                title = stringResource(R.string.falcon_router), subtitle = stringResource(R.string.falcon_router_desc), icon = Lucide.Route,
                trailing = { SaqrSwitch(ui.falconRouter, ui.onFalconRouter) },
            )
        }
        if (ui.activeModel.isNotBlank()) Group { VisionEditor(ui) }
        // ---- v0.15 Autonomous Core
        AutonomySection(ui.autonomy, ui.teamMode)
        // ---- v0.17 Memory engine & smart router
        MemoryRouterSection(ui.memoryRouter)

        // ---- desert mode (v0.13.5): offline-first rationing with a live status line
        SectionLabel(stringResource(R.string.desert_section), Modifier.padding(top = Sp.md))
        Group {
            Column(Modifier.padding(Sp.lg), verticalArrangement = Arrangement.spacedBy(Sp.md)) {
                LabeledIcon(Lucide.WifiOff, stringResource(R.string.desert_title))
                val modes = com.ctodrs.saqrcode.core.agent.DesertMode.Mode.entries
                val cur = modes.indexOfFirst { it.key == ui.desert }.coerceAtLeast(0)
                Segmented(
                    listOf(stringResource(R.string.desert_off), stringResource(R.string.desert_auto), stringResource(R.string.desert_always)),
                    cur, { ui.onDesert(modes[it].key) },
                )
                Text(stringResource(R.string.desert_hint), style = Saqr.type.caption, color = Saqr.colors.text3)
                val activeNow = com.ctodrs.saqrcode.core.agent.DesertState.active
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Sp.xs)) {
                    SIcon(if (activeNow) Lucide.WifiOff else Lucide.CircleCheck, size = 14.dp,
                        tint = if (activeNow) Saqr.colors.warning else Saqr.colors.success)
                    Text(
                        stringResource(if (activeNow) R.string.desert_status_active else R.string.desert_status_idle),
                        style = Saqr.type.caption, color = Saqr.colors.text3,
                    )
                }
            }
        }

        // ---- slash commands
        SectionLabel(stringResource(R.string.slash_section), Modifier.padding(top = Sp.md))
        Group { SlashCommandsEditor(ui) }
    }
}
