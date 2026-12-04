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

    // v0.2.13 · the cloud computer's window. New keys (nothing renamed); written without bump() so dragging the
    // popup or switching a preset does not recompose the whole app.

    /** Where the popup window sits (CloudPopup.encode), "" = not placed yet. */
    var cloudWindowPlace: String
        get() = prefs.getString("cloud_window_place", "") ?: ""
        set(v) { prefs.edit().putString("cloud_window_place", v).apply() }

    /** Frame-rate preset id (CloudVitals.Preset): auto · smooth · balanced · saver. */
    var cloudWindowPreset: String
        get() = prefs.getString("cloud_window_preset", "auto") ?: "auto"
        set(v) { prefs.edit().putString("cloud_window_preset", v).apply() }

    /** Minutes without activity before the window pauses its frames; 0 = never. */
    var cloudWindowIdleMin: Int
        get() = prefs.getInt("cloud_window_idle_min", 5).coerceIn(0, 60)
        set(v) { prefs.edit().putInt("cloud_window_idle_min", v.coerceIn(0, 60)).apply() }

    /** v0.2.15: show the machine as live video (noVNC) when the proxy offers it; false = picture frames. */
    var cloudWindowLive: Boolean
        get() = prefs.getBoolean("cloud_window_live", true)
        set(v) { prefs.edit().putBoolean("cloud_window_live", v).apply() }

    /** Input mode id (CloudInput.Mode): touch · trackpad. */
    var cloudWindowInput: String
        get() = prefs.getString("cloud_window_input", "touch") ?: "touch"
        set(v) { prefs.edit().putString("cloud_window_input", v).apply() }

    // v0.2.14 · new keys (nothing renamed), written without bump() like the 0.2.13 window keys.

    /** Picture quality id (CloudScreen.Quality): auto · sharp · balanced · saver · png. */
    var cloudWindowQuality: String
        get() = prefs.getString("cloud_window_quality", "auto") ?: "auto"
        set(v) { prefs.edit().putString("cloud_window_quality", v).apply() }

    /** Desktop resolution id (CloudScreen.Res): auto · native · landscape · portrait. */
    var cloudWindowRes: String
        get() = prefs.getString("cloud_window_res", "native") ?: "native"
        set(v) { prefs.edit().putString("cloud_window_res", v).apply() }

    /** Session replay storage cap in MB; 0 = replay off. */
    var cloudReplayCapMb: Int
        get() = prefs.getInt("cloud_replay_cap_mb", 40).coerceIn(0, 500)
        set(v) { prefs.edit().putInt("cloud_replay_cap_mb", v.coerceIn(0, 500)).apply() }
}
