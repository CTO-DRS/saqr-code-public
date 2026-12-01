package com.ctodrs.saqrcode.features.chat.ui.settings.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.designsystem.components.Group
import com.ctodrs.saqrcode.designsystem.components.ListRow
import com.ctodrs.saqrcode.designsystem.components.RowDivider
import com.ctodrs.saqrcode.designsystem.components.SectionLabel
import com.ctodrs.saqrcode.designsystem.components.SettingsPage
import com.ctodrs.saqrcode.designsystem.components.Tag
import com.ctodrs.saqrcode.designsystem.icons.Lucide
import com.ctodrs.saqrcode.designsystem.icons.SIcon
import com.ctodrs.saqrcode.designsystem.theme.Saqr
import com.ctodrs.saqrcode.designsystem.theme.Sp
import com.ctodrs.saqrcode.features.chat.presentation.AgentSettingsUi
import com.ctodrs.saqrcode.features.chat.ui.settings.rememberAgentSettingsUi
import com.ctodrs.saqrcode.features.chat.ui.settings.sections.GallerySection
import com.ctodrs.saqrcode.features.chat.ui.settings.sections.McpSettings
import com.ctodrs.saqrcode.features.chat.ui.settings.sections.McpStdioSettings
import com.ctodrs.saqrcode.features.chat.ui.settings.sections.McpToolsBrowser
import com.ctodrs.saqrcode.features.chat.ui.settings.sections.SaqrPacksCard
import com.ctodrs.saqrcode.features.chat.ui.settings.sections.SkillsSection
import com.ctodrs.saqrcode.designsystem.components.PaywallDialog

/** Tools & skills (route `settings:ai/tools`): MCP servers (HTTP + stdio), skill packs, the gallery and installed skills. */
@Composable
fun ToolsSettingsScreen(onBack: () -> Unit, onPaywall: () -> Unit) {
    var gate by remember { mutableStateOf(false) }
    val ui = rememberAgentSettingsUi(onGate = { gate = true })
    PaywallDialog(show = gate, onDismiss = { gate = false }, onOpenPaywall = onPaywall)
    ToolsSettingsContent(ui, onBack)
}

@Composable
fun ToolsSettingsContent(ui: AgentSettingsUi, onBack: () -> Unit) {
    val c = Saqr.colors
    SettingsPage(stringResource(R.string.cat_tools), onBack) {
        // ---- v0.8/v0.9 MCP servers
        SectionLabel(stringResource(R.string.mcp_section), Modifier.padding(top = Sp.xs))
        var browsingServer by remember { mutableStateOf<com.ctodrs.saqrcode.services.mcp.Mcp.Server?>(null) }
        if (ui.mcpServers.isNotEmpty()) {
            Group {
                Column {
                    ui.mcpServers.forEachIndexed { i, s ->
                        if (i > 0) RowDivider()
                        ListRow(
                            title = s.name, subtitle = s.url,
                            icon = Lucide.Plug,
                            onClick = { browsingServer = s },
                            trailing = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Tag(stringResource(R.string.mcp_browse), color = c.accentText, dot = false)
                                    Spacer(Modifier.width(Sp.xs))
                                    Box(Modifier.minimumInteractiveComponentSize().size(44.dp).clip(CircleShape).clickable(role = Role.Button) { ui.onMcpRemove(s.name) }, contentAlignment = Alignment.Center) {
                                        SIcon(Lucide.Trash2, size = 18.dp, tint = Saqr.colors.danger, contentDescription = stringResource(R.string.delete))
                                    }
                                }
                            },
                        )
                    }
                }
            }
        }
        Group { McpSettings(ui) }
        // ---- v0.11: stdio MCP servers (run inside the terminal env)
        if (ui.mcpStdioServers.isNotEmpty()) {
            Group {
                Column {
                    ui.mcpStdioServers.forEachIndexed { i, s ->
                        if (i > 0) RowDivider()
                        ListRow(
                            title = s.name, subtitle = s.command,
                            icon = Lucide.SquareTerminal,
                            trailing = {
                                Box(Modifier.minimumInteractiveComponentSize().size(44.dp).clip(CircleShape).clickable(role = Role.Button) { ui.onMcpStdioRemove(s.name) }, contentAlignment = Alignment.Center) {
                                    SIcon(Lucide.Trash2, size = 18.dp, tint = Saqr.colors.danger, contentDescription = stringResource(R.string.delete))
                                }
                            },
                        )
                    }
                }
            }
        }
        Group { McpStdioSettings(ui) }
        browsingServer?.let { server ->
            McpToolsBrowser(
                server = server,
                auth = ui.mcpAuthFor(server.name),
                disabledFor = { raw -> ui.mcpToolDisabled(server.name, raw) },
                onToggleTool = { raw, d -> ui.onMcpToolDisabled(server.name, raw, d) },
                oauthCfg = ui.mcpOAuthConfigFor(server.name),
                oauthTokens = ui.mcpTokensFor(server.name),
                onSaveOAuth = { ui.onMcpOAuthSave(server.name, it) },
                onRemoveOAuth = { ui.onMcpOAuthRemove(server.name) },
                onStartOAuth = { ui.onMcpOAuthPending(it) },
                onDismiss = { browsingServer = null },
            )
        }

        // ---- v0.14 skill packs: one-tap .saqrpack install
        SectionLabel(stringResource(R.string.pack_section), Modifier.padding(top = Sp.md))
        Group { SaqrPacksCard(ui) }

        // ---- v0.14.3 community gallery: browse + one-tap install from the public repo
        SectionLabel(stringResource(R.string.gallery_section), Modifier.padding(top = Sp.md))
        Group { GallerySection(ui) }

        // ---- v0.18 agent skills: switches + the skills manager (list, search, details, update, export)
        SectionLabel(stringResource(R.string.skills_section), Modifier.padding(top = Sp.md))
        Group { SkillsSection(ui.skills) }
    }
}
