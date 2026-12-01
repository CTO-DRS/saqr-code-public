package com.ctodrs.saqrcode.features.chat.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.ctodrs.saqrcode.SaqrApp
import com.ctodrs.saqrcode.core.agent.SlashCommand
import com.ctodrs.saqrcode.core.agent.SlashCommands
import com.ctodrs.saqrcode.features.chat.presentation.AgentSettingsUi
import com.ctodrs.saqrcode.features.chat.ui.settings.sections.AutonomyUi
import com.ctodrs.saqrcode.features.chat.ui.settings.sections.McpSettings
import com.ctodrs.saqrcode.features.chat.ui.settings.sections.McpStdioSettings
import com.ctodrs.saqrcode.features.chat.ui.settings.sections.MemoryRouterUi
import com.ctodrs.saqrcode.features.chat.ui.settings.sections.SkillsUi
import com.ctodrs.saqrcode.features.chat.ui.settings.sections.TeamUi
import com.ctodrs.saqrcode.services.ai.LlmClient
import com.ctodrs.saqrcode.services.ai.Providers

/**
 * The AI & agent settings wired to the real stores (re-read on every settings change).
 * [onGate] opens the paid-plan gate (team agents, extra MCP servers).
 */
@Composable
internal fun rememberAgentSettingsUi(onGate: () -> Unit): AgentSettingsUi {
    val settings = SaqrApp.instance.settings
    val version by settings.version.collectAsState()
    version
    return AgentSettingsUi(
        providers = Providers.all.map { it to settings.config(it.id) },
        activeProvider = settings.activeProvider,
        approveAll = settings.approveAll,
        onActivate = { settings.activeProvider = it },
        onSaveProvider = { id, b, m, k -> settings.saveProvider(id, b, m, k) },
        fetchModels = { def, b, m, k -> runCatching { LlmClient(def, b, m, k ?: settings.apiKey(def.id)).listModels() } },
        onApproveAll = { settings.approveAll = it },
        onClearKey = { settings.clearKey(it) },
        customCommands = settings.customCommands,
        onAddCommand = { n, t ->
            val existing = settings.customCommands
            SlashCommands.validate(n, t, existing).also { err ->
                if (err == null) settings.customCommands = existing + SlashCommand(n.trim().removePrefix("/"), t.trim())
            }
        },
        onDeleteCommand = { n -> settings.customCommands = settings.customCommands.filter { it.name != n } },
        monthlyBudget = settings.monthlyBudget,
        onBudget = { settings.monthlyBudget = it },
        dailyBudget = settings.dailyBudget,
        onDailyBudget = { settings.dailyBudget = it },
        prices = settings.prices(),
        onPrice = { settings.setPrice(it) },
        activeModel = settings.config(settings.activeProvider).model,
        visionMode = settings.visionMode(settings.config(settings.activeProvider).model),
        onVisionMode = { settings.setVisionMode(settings.config(settings.activeProvider).model, it) },
        voiceAutoSend = settings.voiceAutoSend,
        onVoiceAutoSend = { settings.voiceAutoSend = it },
        voiceLang = settings.voiceLang,
        onVoiceLang = { settings.voiceLang = it },
        dictation = settings.dictation,
        onDictation = { settings.dictation = it },
        desert = settings.desert,
        onDesert = {
            settings.desert = it
            com.ctodrs.saqrcode.core.agent.DesertState.mode = com.ctodrs.saqrcode.core.agent.DesertMode.Mode.from(it)
        },
        teamMode = settings.agentMode == "team",
        onTeamMode = {
            // v0.11: team agents are a paid-tier feature — free users get the paywall gate.
            if (it && !settings.limits().teamAgents) onGate()
            else settings.agentMode = if (it) "team" else "single"
        },
        reviewModel = settings.reviewModel,
        onReviewModel = { settings.reviewModel = it },
        autoCompact = settings.autoCompact,
        onAutoCompact = { settings.autoCompact = it },
        plannerModel = settings.plannerModel,
        onPlannerModel = { settings.plannerModel = it },
        reviewAutoTests = settings.reviewAutoTests,
        onReviewAutoTests = { settings.reviewAutoTests = it },
        falconRouter = settings.falconRouter,
        onFalconRouter = { settings.falconRouter = it },
        autonomy = AutonomyUi.from(settings),
        memoryRouter = MemoryRouterUi.from(settings),
        team = TeamUi.from(settings),
        mcpServers = settings.mcpServers,
        onMcpAdd = { name, url, auth ->
            val err = McpSettings.validate(name, url, settings.mcpServers)
            if (err == null) {
                // v0.11: HTTP + stdio servers share the plan's MCP budget.
                if (settings.mcpServers.size + settings.mcpStdioServers.size >= settings.limits().maxMcpServers) {
                    onGate()
                    "Free plan: only 1 MCP server — upgrade to Pro for more."
                } else {
                    settings.mcpServers = settings.mcpServers + com.ctodrs.saqrcode.services.mcp.Mcp.Server(name, url)
                    settings.setMcpAuth(name, auth.ifBlank { null })
                    null
                }
            } else err
        },
        onMcpRemove = { name ->
            settings.mcpServers = settings.mcpServers.filter { it.name != name }
            settings.setMcpAuth(name, null)
            settings.setMcpOAuthConfig(name, null)
            settings.setMcpTokens(name, null)
        },
        mcpAuthFor = { name -> settings.mcpAuthHeader(name) },
        mcpOAuthConfigFor = { name -> settings.mcpOAuthConfig(name) },
        mcpTokensFor = { name -> settings.mcpTokens(name) },
        onMcpOAuthSave = { name, cfg -> settings.setMcpOAuthConfig(name, cfg) },
        onMcpOAuthRemove = { name ->
            settings.setMcpOAuthConfig(name, null)
            settings.setMcpTokens(name, null)
        },
        onMcpOAuthPending = { settings.setMcpOAuthPending(it) },
        mcpToolDisabled = { s, t -> settings.mcpToolDisabled(s, t) },
        onMcpToolDisabled = { s, t, d -> settings.setMcpToolDisabled(s, t, d) },
        suggestedModels = com.ctodrs.saqrcode.services.ai.Providers.byId(settings.activeProvider).suggestedModels,
        mcpStdioServers = settings.mcpStdioServers,
        onMcpStdioAdd = { name, command, env ->
            val err = McpStdioSettings.validate(name, command, settings.mcpStdioServers)
            if (err == null) {
                if (settings.mcpServers.size + settings.mcpStdioServers.size >= settings.limits().maxMcpServers) {
                    onGate()
                    "Free plan: only 1 MCP server — upgrade to Pro for more."
                } else {
                    settings.mcpStdioServers = settings.mcpStdioServers + com.ctodrs.saqrcode.services.mcp.McpStdio.StdioServer(name, command, env)
                    null
                }
            } else err
        },
        onMcpStdioRemove = { name -> settings.mcpStdioServers = settings.mcpStdioServers.filter { it.name != name } },
        packs = com.ctodrs.saqrcode.data.SaqrPackCodec.decodePacks(settings.packsJson),
        // v0.18: every pack (with or without skills) goes through the one skill-aware pipeline;
        // a v0.14 pack ends exactly as before (commands merged, pack upserted for the home screen)
        onInstallPack = { raw ->
            when (val plan = com.ctodrs.saqrcode.core.agent.skills.SkillManager.plan(raw, com.ctodrs.saqrcode.core.agent.skills.SkillSource.PASTE, settings.installedSkills)) {
                is com.ctodrs.saqrcode.core.agent.skills.InstallPlan.Refused -> plan.reasons.firstOrNull()?.code ?: "json"
                is com.ctodrs.saqrcode.core.agent.skills.InstallPlan.Ready -> { SkillsUi.applyPlan(settings, plan); null }
            }
        },
        onInstallFlask = {
            val (cmds, packs) = com.ctodrs.saqrcode.data.SaqrPackCodec.install(
                settings.customCommands,
                com.ctodrs.saqrcode.data.SaqrPackCodec.decodePacks(settings.packsJson),
                com.ctodrs.saqrcode.data.SaqrPackCodec.flaskSample(), System.currentTimeMillis(),
            )
            settings.customCommands = cmds
            settings.packsJson = com.ctodrs.saqrcode.data.SaqrPackCodec.encodePacks(packs)
        },
        onRemovePack = { id ->
            settings.packsJson = com.ctodrs.saqrcode.data.SaqrPackCodec.encodePacks(
                com.ctodrs.saqrcode.data.SaqrPackCodec.remove(
                    com.ctodrs.saqrcode.data.SaqrPackCodec.decodePacks(settings.packsJson), id))
        },
        skills = SkillsUi.from(settings),
    )
}
