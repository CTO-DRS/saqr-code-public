package com.ctodrs.saqrcode.data.settings

import android.content.SharedPreferences

/** Saqr Coach progress. Storage keys unchanged; implemented by [com.ctodrs.saqrcode.data.SettingsStore]. */
interface CoachPrefs : SettingsGroup {
    private val prefs: SharedPreferences get() = handle.prefs
    private fun bump() = handle.bump()

    /** v0.13.3: epoch ms of the first command the agent received (0 = none yet). */
    var coachFirstMessageAt: Long
        get() = prefs.getLong("coach_first_msg", 0L)
        set(v) { prefs.edit().putLong("coach_first_msg", v).apply(); bump() }

    /** v0.13.3: the coach card was hidden by the user (re-openable from settings). */
    var coachDismissed: Boolean
        get() = prefs.getBoolean("coach_dismissed", false)
        set(v) { prefs.edit().putBoolean("coach_dismissed", v).apply(); bump() }

    /** v0.13.3: step → epoch ms first observed done (codec in [com.ctodrs.saqrcode.core.agent.CoachProgressCodec]). */
    var coachProgressJson: String
        get() = prefs.getString("coach_progress", "") ?: ""
        set(v) { prefs.edit().putString("coach_progress", v).apply(); bump() }

    fun coachProgress(): Map<String, Long> =
        com.ctodrs.saqrcode.core.agent.CoachProgressCodec.decode(coachProgressJson)
}
