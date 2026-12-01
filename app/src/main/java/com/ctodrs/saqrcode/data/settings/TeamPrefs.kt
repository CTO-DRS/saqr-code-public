package com.ctodrs.saqrcode.data.settings

import android.content.SharedPreferences

/** Agent team / Chief mode. Storage keys unchanged; implemented by [com.ctodrs.saqrcode.data.SettingsStore]. */
interface TeamPrefs : SettingsGroup {
    private val prefs: SharedPreferences get() = handle.prefs
    private fun bump() = handle.bump()

    /** v0.16: Chief mode — in team mode the Chief classifies each request and staffs it with the minimum set of roles. Off = the classic Planner → Coder → Reviewer team. */
    var chiefMode: Boolean
        get() = prefs.getBoolean("chief_mode", false)
        set(v) { prefs.edit().putBoolean("chief_mode", v).apply(); bump() }

    /** v0.16: how many independent read-only roles (Research, reviews) may run side by side: 1 (sequential) or 2. */
    var teamMaxConcurrent: Int
        get() = prefs.getInt("team_max_concurrent", 1).coerceIn(1, 2)
        set(v) { prefs.edit().putInt("team_max_concurrent", v.coerceIn(1, 2)).apply(); bump() }

    /** v0.16: show a rough cost estimate (plan size × role price) before a Chief-mode run starts. */
    var teamCostEstimate: Boolean
        get() = prefs.getBoolean("team_cost_estimate", true)
        set(v) { prefs.edit().putBoolean("team_cost_estimate", v).apply(); bump() }

    /** v0.16: role ids the user switched off (Chief and Developer cannot be switched off). */
    var teamDisabledRoles: Set<String>
        get() = prefs.getStringSet("team_disabled_roles", emptySet())?.toSet() ?: emptySet()
        set(v) { prefs.edit().putStringSet("team_disabled_roles", v.toSet()).apply(); bump() }

    fun teamEnabledRoles(): Set<com.ctodrs.saqrcode.core.agent.AgentRole> = com.ctodrs.saqrcode.core.agent.AgentRoles.enabled(teamDisabledRoles)
}
