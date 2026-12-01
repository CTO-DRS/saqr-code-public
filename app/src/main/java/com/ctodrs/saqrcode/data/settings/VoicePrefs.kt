package com.ctodrs.saqrcode.data.settings

import android.content.SharedPreferences

/** Voice and hands-free (features/chat ai/voice). Storage keys unchanged; implemented by [com.ctodrs.saqrcode.data.SettingsStore]. */
interface VoicePrefs : SettingsGroup {
    private val prefs: SharedPreferences get() = handle.prefs
    private fun bump() = handle.bump()

    /** v0.6 voice: send the message as soon as dictation ends. */
    var voiceAutoSend: Boolean
        get() = prefs.getBoolean("voice_auto_send", false)
        set(v) { prefs.edit().putBoolean("voice_auto_send", v).apply(); bump() }

    /** Dictation language: "" follows the app language, else "ar-SA" / "en-US" (long-press on the mic toggles). */
    var voiceLang: String
        get() = prefs.getString("voice_lang", "") ?: ""
        set(v) { prefs.edit().putString("voice_lang", v).apply(); bump() }

    /** v0.13.4 hands-free: Dictation.Mode.key — "" off, "on" continuous typing, "wake" «يا صقر» commands. */
    var dictation: String
        get() = prefs.getString("dictation_mode", "") ?: ""
        set(v) { prefs.edit().putString("dictation_mode", v).apply(); bump() }
}
