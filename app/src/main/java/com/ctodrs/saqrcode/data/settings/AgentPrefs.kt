package com.ctodrs.saqrcode.data.settings

import com.ctodrs.saqrcode.core.agent.SlashCommand
import com.ctodrs.saqrcode.core.agent.SlashCommands
import android.content.SharedPreferences

/** Agent behaviour and autonomy: modes, review, guards, budgets per run, custom slash commands. Storage keys unchanged; implemented by [com.ctodrs.saqrcode.data.SettingsStore]. */
interface AgentPrefs : SettingsGroup {
    private val prefs: SharedPreferences get() = handle.prefs
    private fun bump() = handle.bump()

    var approveAll: Boolean
        get() = prefs.getBoolean("approve_all", false)
        set(v) { prefs.edit().putBoolean("approve_all", v).apply(); bump() }

    /** Agent mode: "single" (one agent) or "team" (planner → coder → reviewer). */
    var agentMode: String
        get() = prefs.getString("agent_mode", "single") ?: "single"
        set(v) { prefs.edit().putString("agent_mode", v).apply(); bump() }

    /** v0.7 team mode: the reviewer model id. Blank = the same model as the coder. */
    var reviewModel: String
        get() = prefs.getString("review_model", "") ?: ""
        set(v) { prefs.edit().putString("review_model", v.trim()).apply(); bump() }

    /** v0.8 team mode: run lint/tests after each batch and feed the output to the reviewer. */
    var reviewAutoTests: Boolean
        get() = prefs.getBoolean("review_auto_tests", true)
        set(v) { prefs.edit().putBoolean("review_auto_tests", v).apply(); bump() }

    /** v0.8 team mode: the planner model id. Blank = the same model as the coder. */
    var plannerModel: String
        get() = prefs.getString("planner_model", "") ?: ""
        set(v) { prefs.edit().putString("planner_model", v.trim()).apply(); bump() }

    /**
     * v0.13.2 Falcon Router: route planner / review / compaction to the cheapest capable
     * model of the active provider (only when the price table proves it saves money).
     * Explicit per-stage picks still win over the router; the coder is never routed.
     */
    var falconRouter: Boolean
        get() = prefs.getBoolean("falcon_router", true)
        set(v) { prefs.edit().putBoolean("falcon_router", v).apply(); bump() }

    /** v0.15: run consecutive read-only SAFE tool calls side by side (max 3, per-tool timeout). */
    var parallelTools: Boolean
        get() = prefs.getBoolean("parallel_tools", true)
        set(v) { prefs.edit().putBoolean("parallel_tools", v).apply(); bump() }

    /** v0.1.17: learning mode: the agent explains every change line by line. */
    var learningMode: Boolean
        get() = prefs.getBoolean("learning_mode", false)
        set(v) { prefs.edit().putBoolean("learning_mode", v).apply(); bump() }

    /** v0.15: HIGH-risk terminal commands (rm -r, curl|sh, writes outside /workspace…) wait for the user's yes. */
    var confirmRiskyCommands: Boolean
        get() = prefs.getBoolean("confirm_risky_commands", true)
        set(v) { prefs.edit().putBoolean("confirm_risky_commands", v).apply(); bump() }

    /** v0.15: loop guard v2 — cycles, repeated identical failures and no-progress streaks (the triple repeat always runs). */
    var smartLoopGuard: Boolean
        get() = prefs.getBoolean("smart_loop_guard", true)
        set(v) { prefs.edit().putBoolean("smart_loop_guard", v).apply(); bump() }

    /** v0.15: completion gate — in team mode, run lint/tests before a turn that changed files may finish. */
    var verifyBeforeDone: Boolean
        get() = prefs.getBoolean("verify_before_done", true)
        set(v) { prefs.edit().putBoolean("verify_before_done", v).apply(); bump() }

    /** v0.15: retry a transient model failure (429/5xx/timeout/network) once with backoff. */
    var retryLlm: Boolean
        get() = prefs.getBoolean("retry_llm", true)
        set(v) { prefs.edit().putBoolean("retry_llm", v).apply(); bump() }

    /** v0.15: keep a task file per run in .saqr/tasks (goal, plan, step, spend, status) so resume restores it. */
    var taskJournal: Boolean
        get() = prefs.getBoolean("task_journal", true)
        set(v) { prefs.edit().putBoolean("task_journal", v).apply(); bump() }

    /** v0.15: append every tool call to .saqr/audit.jsonl (redacted, rotated at 1 MB). */
    var auditLog: Boolean
        get() = prefs.getBoolean("audit_log", true)
        set(v) { prefs.edit().putBoolean("audit_log", v).apply(); bump() }

    /** v0.15: wrap web and MCP results in an UNTRUSTED CONTENT envelope (prompt-injection hygiene). */
    var untrustedMarking: Boolean
        get() = prefs.getBoolean("untrusted_marking", true)
        set(v) { prefs.edit().putBoolean("untrusted_marking", v).apply(); bump() }

    /** v0.15: model steps per run (default 40 = the old fixed MAX_STEPS). */
    var maxSteps: Int
        get() = com.ctodrs.saqrcode.core.agent.Budgets.clampSteps(prefs.getInt("max_steps", com.ctodrs.saqrcode.core.agent.Budgets.DEFAULT_STEPS))
        set(v) { prefs.edit().putInt("max_steps", com.ctodrs.saqrcode.core.agent.Budgets.clampSteps(v)).apply(); bump() }

    /** v0.15: active minutes per run; 0 = no time limit. */
    var maxMinutes: Int
        get() = prefs.getInt("max_minutes", 0).coerceIn(0, 600)
        set(v) { prefs.edit().putInt("max_minutes", v.coerceIn(0, 600)).apply(); bump() }

    /** v0.15: priced spend per run in USD (Usage price table); 0 = no cost limit. */
    var maxCostUsd: Double
        get() = prefs.getString("max_cost_usd", null)?.toDoubleOrNull()?.takeIf { it > 0.0 } ?: 0.0
        set(v) { prefs.edit().putString("max_cost_usd", v.takeIf { it > 0.0 }?.toString()).apply(); bump() }

    fun budgets() = com.ctodrs.saqrcode.core.agent.Budgets.Limits(maxSteps, maxMinutes, maxCostUsd)

    /** v0.1.9 plan mode: show the agent's plan for editing/approval before it starts working. */
    var planFirst: Boolean
        get() = prefs.getBoolean("plan_first", false)
        set(v) { prefs.edit().putBoolean("plan_first", v).apply(); bump() }

    /** v0.7: summarise the oldest context when it grows past the threshold (keeps the meter honest on small models). */
    var autoCompact: Boolean
        get() = prefs.getBoolean("auto_compact", true)
        set(v) { prefs.edit().putBoolean("auto_compact", v).apply(); bump() }

    /** v0.13.5 desert mode: DesertMode.Mode.key — "" off, "auto" follow the network, "always" forced. */
    var desert: String
        get() = prefs.getString("desert_mode", "") ?: ""
        set(v) { prefs.edit().putString("desert_mode", v).apply(); bump() }

    /** User-defined slash commands (name + prompt template). */
    var customCommands: List<SlashCommand>
        get() = SlashCommands.decode(prefs.getString("slash_custom", null))
        set(v) { prefs.edit().putString("slash_custom", SlashCommands.encode(v)).apply(); bump() }
}
