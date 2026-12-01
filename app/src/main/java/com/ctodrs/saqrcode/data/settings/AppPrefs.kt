package com.ctodrs.saqrcode.data.settings

import android.content.SharedPreferences

/** App-wide prefs: theme, Theme Studio packs, onboarding and notification flags. Storage keys unchanged; implemented by [com.ctodrs.saqrcode.data.SettingsStore]. */
interface AppPrefs : SettingsGroup {
    private val prefs: SharedPreferences get() = handle.prefs
    private fun bump() = handle.bump()

    /** "dark" (default) | "light" | "system" | "oled" | "custom" (Theme Studio pack) */
    var themeMode: String
        get() = prefs.getString("theme_mode", "dark") ?: "dark"
        set(v) { prefs.edit().putString("theme_mode", v).apply(); bump() }

    /** v0.12: the applied Theme Studio pack JSON (active while themeMode == "custom"). */
    var customThemeJson: String
        get() = prefs.getString("custom_theme", "") ?: ""
        set(v) { prefs.edit().putString("custom_theme", v).apply(); bump() }

    /** v0.12: user-saved Theme Studio packs (JSON array of [com.ctodrs.saqrcode.designsystem.theme.ThemePack]). */
    var savedThemesJson: String
        get() = prefs.getString("saved_themes", "") ?: ""
        set(v) { prefs.edit().putString("saved_themes", v).apply(); bump() }

    /** First-run welcome has been seen. */
    var onboarded: Boolean
        get() = prefs.getBoolean("onboarded", false)
        set(v) { prefs.edit().putBoolean("onboarded", v).apply(); bump() }

    /** POST_NOTIFICATIONS was requested once (Android 13+). */
    var notificationsAsked: Boolean
        get() = prefs.getBoolean("notif_asked", false)
        set(v) { prefs.edit().putBoolean("notif_asked", v).apply() }

    /** v0.1.22 Sentinel: a daily 08:00 local digest notification (uncommitted work and spend). Off by default. */
    var sentinelDigest: Boolean
        get() = prefs.getBoolean("sentinel_digest", false)
        set(v) { prefs.edit().putBoolean("sentinel_digest", v).apply(); bump() }
}
