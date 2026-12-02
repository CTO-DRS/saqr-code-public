package com.ctodrs.saqrcode.service

import android.os.Handler
import android.os.Looper
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import com.ctodrs.saqrcode.SaqrApp
import com.ctodrs.saqrcode.core.agent.AppControl
import com.ctodrs.saqrcode.core.agent.DesertMode
import com.ctodrs.saqrcode.core.agent.DesertState
import com.ctodrs.saqrcode.designsystem.theme.ThemePack
import com.ctodrs.saqrcode.navigation.AppNav
import com.ctodrs.saqrcode.navigation.Routes
import com.ctodrs.saqrcode.shared.settings.SettingsKeys

/** v0.1.94 · The app side of [AppControl]: real settings, the app language and [AppNav]. Same storage keys as Settings. */
class AppControlTarget(private val app: SaqrApp) : AppControl.Target {
    private val s get() = app.settings
    private val main = Handler(Looper.getMainLooper())

    override fun get(key: String): String? = when (key) {
        "theme" -> s.themeMode
        "language" -> AppCompatDelegate.getApplicationLocales()[0]?.language ?: "system"
        "editor_font_size" -> s.editorFontSize.toString()
        "editor_wrap" -> s.editorWrap.toString()
        "terminal_font_size" -> s.terminalFontSize.toString()
        "voice_auto_send" -> s.voiceAutoSend.toString()
        "voice_lang" -> s.voiceLang.ifBlank { "default" }
        "daily_digest" -> s.sentinelDigest.toString()
        "keep_in_background" -> s.keepInBackground.toString()
        "team_mode" -> s.chiefMode.toString()
        "falcon_router" -> s.falconRouter.toString()
        "auto_compact" -> s.autoCompact.toString()
        "plan_first" -> s.planFirst.toString()
        "learning_mode" -> s.learningMode.toString()
        "parallel_tools" -> s.parallelTools.toString()
        "session_summary" -> s.sessionSummary.toString()
        "skills_enabled" -> s.skillsEnabled.toString()
        "desert" -> s.desert.ifBlank { "off" }
        "git_name" -> s.gitName
        "git_email" -> s.gitEmail
        else -> null
    }

    override fun set(key: String, value: String) {
        val b = value == "true"
        when (key) {
            "theme" -> s.themeMode = value
            "theme_pack" -> ThemePack.fromJson(value)?.let { s.customThemeJson = it.toJson(); s.themeMode = "custom" }
            "language" -> main.post {
                AppCompatDelegate.setApplicationLocales(if (value == "system") LocaleListCompat.getEmptyLocaleList() else LocaleListCompat.forLanguageTags(value))
            }
            "editor_font_size" -> s.editorFontSize = value.toInt()
            "editor_wrap" -> s.editorWrap = b
            "terminal_font_size" -> s.terminalFontSize = value.toInt()
            "voice_auto_send" -> s.voiceAutoSend = b
            "voice_lang" -> s.voiceLang = value
            "daily_digest" -> { s.sentinelDigest = b; SentinelReceiver.schedule(app, b) }
            "keep_in_background" -> s.keepInBackground = b
            "team_mode" -> s.chiefMode = b
            "falcon_router" -> s.falconRouter = b
            "auto_compact" -> s.autoCompact = b
            "plan_first" -> s.planFirst = b
            "learning_mode" -> s.learningMode = b
            "parallel_tools" -> s.parallelTools = b
            "session_summary" -> s.sessionSummary = b
            "skills_enabled" -> s.skillsEnabled = b
            "desert" -> { s.desert = if (value == "off") "" else value; DesertState.mode = DesertMode.Mode.from(s.desert) }
            "git_name" -> s.gitName = value
            "git_email" -> s.gitEmail = value
        }
    }

    override fun open(screen: String): Boolean {
        val route = when (screen) {
            "home" -> Routes.HOME
            "settings" -> Routes.SETTINGS
            "accounts" -> Routes.ACCOUNTS
            "billing" -> SettingsKeys.BILLING
            "appearance" -> SettingsKeys.APPEARANCE
            "language" -> SettingsKeys.LANGUAGE
            "privacy" -> SettingsKeys.PRIVACY
            "editor" -> SettingsKeys.EDITOR
            "terminal" -> SettingsKeys.TERMINAL
            "models" -> SettingsKeys.AI_MODELS
            "agent" -> SettingsKeys.AI_AGENT
            "tools" -> SettingsKeys.AI_TOOLS
            "voice" -> SettingsKeys.AI_VOICE
            "cloud" -> SettingsKeys.AI_CLOUD
            "build" -> SettingsKeys.BUILD
            "git" -> SettingsKeys.GIT
            "about" -> SettingsKeys.ABOUT
            else -> if (screen.startsWith("project:") && app.projects.get(screen.removePrefix("project:")) != null) screen else return false
        }
        AppNav.go(route)
        return true
    }

    override fun projects(): List<String> = app.projects.list().map { it.name }
}
