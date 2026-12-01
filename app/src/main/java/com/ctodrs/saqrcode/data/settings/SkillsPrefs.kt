package com.ctodrs.saqrcode.data.settings

import android.content.SharedPreferences

/** Installed skills, skill packs and the community gallery. Storage keys unchanged; implemented by [com.ctodrs.saqrcode.data.SettingsStore]. */
interface SkillsPrefs : SettingsGroup {
    private val prefs: SharedPreferences get() = handle.prefs
    private fun bump() = handle.bump()

    /** v0.18: installed skills (JSON, [com.ctodrs.saqrcode.core.agent.skills.SkillManager.encode]) with their local state. */
    var skillsJson: String
        get() = prefs.getString("saqr_skills", null) ?: ""
        set(v) { prefs.edit().putString("saqr_skills", v).apply(); bump() }

    var installedSkills: List<com.ctodrs.saqrcode.core.agent.skills.InstalledSkill>
        get() = com.ctodrs.saqrcode.core.agent.skills.SkillManager.decode(skillsJson)
        set(v) { skillsJson = com.ctodrs.saqrcode.core.agent.skills.SkillManager.encode(v) }

    /** v0.18: installed skills may be used — by naming them as `$id` in a message (on by default; nothing is attached unless named). */
    var skillsEnabled: Boolean
        get() = prefs.getBoolean("skills_enabled", true)
        set(v) { prefs.edit().putBoolean("skills_enabled", v).apply(); bump() }

    /** v0.18: attach the most relevant enabled skills automatically (BM25 on the request). Off by default. */
    var autoAttachSkills: Boolean
        get() = prefs.getBoolean("auto_attach_skills", false)
        set(v) { prefs.edit().putBoolean("auto_attach_skills", v).apply(); bump() }

    /** v0.18: how many skills auto-attach may add per run (1–4, default 2). */
    var skillsTopN: Int
        get() = prefs.getInt("skills_top_n", com.ctodrs.saqrcode.core.agent.skills.SkillRuntime.DEFAULT_TOP_N)
            .coerceIn(com.ctodrs.saqrcode.core.agent.skills.SkillRuntime.MIN_TOP_N, com.ctodrs.saqrcode.core.agent.skills.SkillRuntime.MAX_TOP_N)
        set(v) { prefs.edit().putInt("skills_top_n", v.coerceIn(com.ctodrs.saqrcode.core.agent.skills.SkillRuntime.MIN_TOP_N, com.ctodrs.saqrcode.core.agent.skills.SkillRuntime.MAX_TOP_N)).apply(); bump() }

    /** v0.14 skill packs: the installed .saqrpack bundles (template + commands + rules + tools). */
    var packsJson: String
        get() = prefs.getString("saqr_packs", null) ?: ""
        set(v) { prefs.edit().putString("saqr_packs", v).apply(); bump() }

    /** v0.14.3 community gallery: the last good raw index JSON (offline fallback) + fetch stamp. */
    var galleryCache: String
        get() = prefs.getString("gallery_cache", null) ?: ""
        set(v) { prefs.edit().putString("gallery_cache", v).apply(); bump() }

    /** v0.14.3 community gallery: wall-clock ms of the last successful fetch (0 = never). */
    var galleryFetchedAt: Long
        get() = prefs.getLong("gallery_fetched_at", 0L)
        set(v) { prefs.edit().putLong("gallery_fetched_at", v).apply(); bump() }
}
