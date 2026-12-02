package com.ctodrs.saqrcode.data.settings

import android.content.SharedPreferences

/** Terminal (features/terminal). Storage keys unchanged; implemented by [com.ctodrs.saqrcode.data.SettingsStore]. */
interface TerminalPrefs : SettingsGroup {
    private val prefs: SharedPreferences get() = handle.prefs
    private fun bump() = handle.bump()

    /** Terminal font size in sp. */
    var terminalFontSize: Int
        get() = prefs.getInt("term_font", 12)
        set(v) { prefs.edit().putInt("term_font", v.coerceIn(8, 22)).apply(); bump() }
}
