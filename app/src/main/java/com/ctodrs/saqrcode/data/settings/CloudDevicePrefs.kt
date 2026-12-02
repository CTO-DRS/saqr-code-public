package com.ctodrs.saqrcode.data.settings

import android.content.SharedPreferences

/** Cloud workspace (features/chat ai/cloud). Storage keys unchanged; implemented by [com.ctodrs.saqrcode.data.SettingsStore]. */
interface CloudDevicePrefs : SettingsGroup, ProviderPrefs {
    private val prefs: SharedPreferences get() = handle.prefs
    private fun bump() = handle.bump()

    /** v0.1.65 cloud workspace: off by default; the proxy URL is ours, never a vendor key. */
    var cloudEnabled: Boolean
        get() = prefs.getBoolean("cloud_enabled", cloudToken.isNotBlank())
        set(v) { prefs.edit().putBoolean("cloud_enabled", v).apply(); bump() }

    var cloudProxyUrl: String
        get() = prefs.getString("cloud_proxy_url", "https://saqr-cloud.nexus-link.workers.dev") ?: ""
        set(v) { prefs.edit().putString("cloud_proxy_url", v.trim()).apply(); bump() }

    /** v0.1.79: the token the cloud actually uses. An owner-paired or pasted token wins; otherwise the per-install Free AI token, which the proxy limits per install and per day. */
    val cloudToken: String get() = cloudProxyToken.ifBlank { freeAiToken }

    var cloudDailyMinutes: Int
        get() = prefs.getInt("cloud_daily_minutes", 20).coerceIn(1, 240)
        set(v) { prefs.edit().putInt("cloud_daily_minutes", v.coerceIn(1, 240)).apply(); bump() }
}
