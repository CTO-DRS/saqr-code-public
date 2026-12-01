package com.ctodrs.saqrcode.data.settings

import android.content.SharedPreferences

/** On-device build and background running (features/build). Storage keys unchanged; implemented by [com.ctodrs.saqrcode.data.SettingsStore]. */
interface BuildPrefs : SettingsGroup {
    private val prefs: SharedPreferences get() = handle.prefs
    private fun bump() = handle.bump()

    /** v0.10: after a successful build, delete old APKs in dist/ and the build intermediates. */
    var keepLastApk: Boolean
        get() = prefs.getBoolean("keep_last_apk", false)
        set(v) { prefs.edit().putBoolean("keep_last_apk", v).apply(); bump() }

    /** v0.8: direct aapt2 download URL (mirror). Blank/auto = the built-in lookup; a preset id or a direct URL in v0.9. */
    var aapt2Mirror: String
        get() = prefs.getString("aapt2_mirror", "") ?: ""
        set(v) { prefs.edit().putString("aapt2_mirror", v.trim()).apply(); bump() }

    /** v0.9 signed release: keystore path inside the project (non-secret). Passwords are not stored. */
    var releaseKeystorePath: String
        get() = prefs.getString("release_ks_path", "keystore/release.jks") ?: "keystore/release.jks"
        set(v) { prefs.edit().putString("release_ks_path", v.trim()).apply(); bump() }

    /** v0.9 signed release: the key alias inside the keystore (non-secret). */
    var releaseKeyAlias: String
        get() = prefs.getString("release_ks_alias", "") ?: ""
        set(v) { prefs.edit().putString("release_ks_alias", v.trim()).apply(); bump() }

    /** v0.6: keep agent turns running in a foreground service when the app is in the background. */
    var keepInBackground: Boolean
        get() = prefs.getBoolean("keep_background", true)
        set(v) { prefs.edit().putBoolean("keep_background", v).apply(); bump() }

    /** The one-time battery-optimization explanation was shown. */
    var batteryTipShown: Boolean
        get() = prefs.getBoolean("battery_tip_shown", false)
        set(v) { prefs.edit().putBoolean("battery_tip_shown", v).apply() }
}
