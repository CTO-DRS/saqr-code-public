package com.ctodrs.saqrcode.features.chat.presentation

import com.ctodrs.saqrcode.core.agent.ModelPrice
import com.ctodrs.saqrcode.core.agent.PriceTable
import com.ctodrs.saqrcode.core.agent.SlashCommand
import com.ctodrs.saqrcode.data.ProviderConfig
import com.ctodrs.saqrcode.features.chat.ui.settings.sections.AutonomyUi
import com.ctodrs.saqrcode.features.chat.ui.settings.sections.MemoryRouterUi
import com.ctodrs.saqrcode.features.chat.ui.settings.sections.SkillsUi
import com.ctodrs.saqrcode.features.chat.ui.settings.sections.TeamUi
import com.ctodrs.saqrcode.services.ai.ProviderDef

/** What the AI, agent, tools and voice settings screens need from storage; [rememberAgentSettingsUi] wires it to the real stores. */
class AgentSettingsUi(
    val providers: List<Pair<ProviderDef, ProviderConfig>>,
    val activeProvider: String,
    val approveAll: Boolean,
    val onActivate: (String) -> Unit,
    val onSaveProvider: (id: String, baseUrl: String, model: String, key: String?) -> Unit,
    val fetchModels: suspend (def: ProviderDef, baseUrl: String, model: String, key: String?) -> Result<List<String>>,
    val onApproveAll: (Boolean) -> Unit,
    /** v0.19.1: remove a provider's stored API key (was in SettingsStore.clearKey with no UI). */
    val onClearKey: (id: String) -> Unit = {},
    val customCommands: List<SlashCommand> = emptyList(),
    /** Returns an error key from [SlashCommands.validate], or null when added. */
    val onAddCommand: (name: String, template: String) -> String? = { _, _ -> null },
    val onDeleteCommand: (String) -> Unit = {},
    val monthlyBudget: Double? = null,
    val onBudget: (Double?) -> Unit = {},
    val dailyBudget: Double? = null,
    val onDailyBudget: (Double?) -> Unit = {},
    val prices: List<ModelPrice> = PriceTable.seeds,
    val onPrice: (ModelPrice) -> Unit = {},
    /** Active model and its vision setting (Vision.AUTO / ON / OFF). */
    val activeModel: String = "",
    val visionMode: String = com.ctodrs.saqrcode.core.agent.Vision.AUTO,
    val onVisionMode: (String) -> Unit = {},
    /** v0.6 voice + background. */
    val voiceAutoSend: Boolean = false,
    val onVoiceAutoSend: (Boolean) -> Unit = {},
    val voiceLang: String = "",
    val onVoiceLang: (String) -> Unit = {},
    /** v0.13.4 hands-free: Dictation.Mode.key (""/"on"/"wake"). */
    val dictation: String = "",
    val onDictation: (String) -> Unit = {},
    /** v0.13.5 desert mode: DesertMode.Mode.key (""/"auto"/"always"). */
    val desert: String = "",
    val onDesert: (String) -> Unit = {},
    /** v0.7 team mode + context compaction. */
    val teamMode: Boolean = false,
    val onTeamMode: (Boolean) -> Unit = {},
    val reviewModel: String = "",
    val onReviewModel: (String) -> Unit = {},
    val autoCompact: Boolean = true,
    val onAutoCompact: (Boolean) -> Unit = {},
    /** v0.8 team mode: planner stage + automatic checks fed to the reviewer. */
    val plannerModel: String = "",
    val onPlannerModel: (String) -> Unit = {},
    val reviewAutoTests: Boolean = true,
    val onReviewAutoTests: (Boolean) -> Unit = {},
    /** v0.13.2 Falcon Router: route the light stages to the cheapest capable model. */
    val falconRouter: Boolean = true,
    val onFalconRouter: (Boolean) -> Unit = {},
    /** v0.15 Autonomous Core switches, fallback model and run budgets. */
    val autonomy: AutonomyUi = AutonomyUi(),
    /** v0.17 memory engine & smart router. */
    val memoryRouter: MemoryRouterUi = MemoryRouterUi(),
    /** v0.16 Agent team (Chief mode) settings. */
    val team: TeamUi = TeamUi(),
    /** v0.8 MCP servers (add returns an error message, or null on success). */
    val mcpServers: List<com.ctodrs.saqrcode.services.mcp.Mcp.Server> = emptyList(),
    val onMcpAdd: (String, String, String) -> String? = { _, _, _ -> null },
    val onMcpRemove: (String) -> Unit = {},
    /** v0.9: the decrypted auth header of an MCP server (for the tools browser). */
    val mcpAuthFor: (String) -> String? = { null },
    /** v0.14.1 MCP OAuth: per-server config + tokens + the PKCE flow callbacks. */
    val mcpOAuthConfigFor: (String) -> com.ctodrs.saqrcode.services.mcp.McpOAuth.Config? = { null },
    val mcpTokensFor: (String) -> com.ctodrs.saqrcode.services.mcp.McpOAuth.Tokens? = { null },
    val onMcpOAuthSave: (String, com.ctodrs.saqrcode.services.mcp.McpOAuth.Config) -> Unit = { _, _ -> },
    val onMcpOAuthRemove: (String) -> Unit = {},
    val onMcpOAuthPending: (com.ctodrs.saqrcode.services.mcp.McpOAuth.Pending) -> Unit = {},
    /** v0.10: per-server MCP tool allow/deny — is (server, rawTool) hidden from the agent. */
    val mcpToolDisabled: (server: String, rawTool: String) -> Boolean = { _, _ -> false },
    val onMcpToolDisabled: (server: String, rawTool: String, disabled: Boolean) -> Unit = { _, _, _ -> },
    /** v0.9: models suggested for the active provider (review/planner pickers). */
    val suggestedModels: List<String> = emptyList(),
    /** v0.11: MCP servers speaking stdio through the terminal env. */
    val mcpStdioServers: List<com.ctodrs.saqrcode.services.mcp.McpStdio.StdioServer> = emptyList(),
    val onMcpStdioAdd: (name: String, command: String, env: String) -> String? = { _, _, _ -> null },
    val onMcpStdioRemove: (String) -> Unit = {},
    /** v0.14 skill packs: installed .saqrpack bundles + install/remove callbacks. */
    val packs: List<com.ctodrs.saqrcode.data.SaqrPack> = emptyList(),
    /** Raw pack JSON → an error key, or null when installed. */
    val onInstallPack: (String) -> String? = { null },
    val onInstallFlask: () -> Unit = {},
    val onRemovePack: (String) -> Unit = {},
    /** v0.18 agent skills: switches, installed skills and the shared install pipeline. */
    val skills: SkillsUi = SkillsUi(),
)
