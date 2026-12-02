package com.ctodrs.saqrcode.data.settings

import android.content.SharedPreferences

/** Memory engine and smart router. Storage keys unchanged; implemented by [com.ctodrs.saqrcode.data.SettingsStore]. */
interface MemoryRouterPrefs : SettingsGroup {
    private val prefs: SharedPreferences get() = handle.prefs
    private fun bump() = handle.bump()

    /** v0.17: inject only the top-K memories relevant to the request (BM25, on-device). Off = the whole bank, as before. */
    var memoryRelevance: Boolean
        get() = prefs.getBoolean("memory_relevance", false)
        set(v) { prefs.edit().putBoolean("memory_relevance", v).apply(); bump() }

    /** v0.17: how many relevant memories to inject (pinned preferences ride along). */
    var memoryTopK: Int
        get() = prefs.getInt("memory_top_k", com.ctodrs.saqrcode.core.agent.memory.MemoryRecall.DEFAULT_K)
            .coerceIn(com.ctodrs.saqrcode.core.agent.memory.MemoryRecall.MIN_K, com.ctodrs.saqrcode.core.agent.memory.MemoryRecall.MAX_K)
        set(v) { prefs.edit().putInt("memory_top_k", v.coerceIn(com.ctodrs.saqrcode.core.agent.memory.MemoryRecall.MIN_K, com.ctodrs.saqrcode.core.agent.memory.MemoryRecall.MAX_K)).apply(); bump() }

    /** v0.17: roll a long session's old turns into a summary stored with the session (sent instead of the old turns). */
    var sessionSummary: Boolean
        get() = prefs.getBoolean("session_summary", false)
        set(v) { prefs.edit().putBoolean("session_summary", v).apply(); bump() }

    /** v0.17: capture error → solution lessons when a run turns failing checks green, and show matching ones to the Debugger. */
    var memoryLessons: Boolean
        get() = prefs.getBoolean("memory_lessons", true)
        set(v) { prefs.edit().putBoolean("memory_lessons", v).apply(); bump() }

    /** v0.17: the long-term, cross-project preference store (app-private). Off by default; nothing is saved there while off. */
    var globalMemory: Boolean
        get() = prefs.getBoolean("global_memory", false)
        set(v) { prefs.edit().putBoolean("global_memory", v).apply(); bump() }

    /** v0.17: the smart router (capabilities, tiers, independent reviewer, failover chain). Off = Falcon Router exactly as before. */
    var smartRouter: Boolean
        get() = prefs.getBoolean("smart_router", false)
        set(v) { prefs.edit().putBoolean("smart_router", v).apply(); bump() }
}
