package com.ctodrs.saqrcode.data.settings

import android.content.SharedPreferences

/** Code editor (features/editor). Storage keys unchanged; implemented by [com.ctodrs.saqrcode.data.SettingsStore]. */
interface EditorPrefs : SettingsGroup {
    private val prefs: SharedPreferences get() = handle.prefs
    private fun bump() = handle.bump()

    /** v0.12: editor font size in sp. */
    var editorFontSize: Int
        get() = prefs.getInt("editor_font", 13)
        set(v) { prefs.edit().putInt("editor_font", v.coerceIn(12, 20)).apply(); bump() }

    /** v0.12: wrap long lines in the code editor instead of horizontal scrolling. */
    var editorWrap: Boolean
        get() = prefs.getBoolean("editor_wrap", false)
        set(v) { prefs.edit().putBoolean("editor_wrap", v).apply(); bump() }
}
