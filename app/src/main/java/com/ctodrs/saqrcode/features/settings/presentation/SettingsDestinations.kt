package com.ctodrs.saqrcode.features.settings.presentation

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.ctodrs.saqrcode.R
import com.ctodrs.saqrcode.features.settings.domain.SettingsSearch
import com.ctodrs.saqrcode.features.settings.ui.sections.GUIDE_STRINGS
import com.ctodrs.saqrcode.shared.settings.SettingsKeys

/**
 * Where every settings section lives now that settings are owned by their features.
 * [dest] is a [SettingsKeys] value, or [DEST_ACCOUNTS] / [DEST_COACH] for the two
 * destinations that are not settings pages.
 */
internal class SettingsSection(val key: String, val dest: String, val title: Int, val rows: List<Int>)

internal const val DEST_ACCOUNTS = "accounts"
internal const val DEST_COACH = "coach"

internal val SETTINGS_SECTIONS: List<SettingsSection> = listOf(
    SettingsSection("appearance", SettingsKeys.APPEARANCE, R.string.appearance, listOf(R.string.theme)),
    SettingsSection("language_section", SettingsKeys.LANGUAGE, R.string.language, listOf(R.string.lang_ar, R.string.lang_en)),
    SettingsSection("privacy_section", SettingsKeys.PRIVACY, R.string.privacy_section, listOf(R.string.crash_title, R.string.secrets_plain_title, R.string.privacy_policy)),
    SettingsSection("editor_section", SettingsKeys.EDITOR, R.string.editor_section, listOf(R.string.editor_font, R.string.editor_wrap)),
    SettingsSection("terminal_section", SettingsKeys.TERMINAL, R.string.tab_terminal, listOf(R.string.terminal_font)),
    SettingsSection("providers", SettingsKeys.AI_MODELS, R.string.providers, listOf(R.string.keys_secure_note)),
    SettingsSection("cloud_section", SettingsKeys.AI_CLOUD, R.string.cat_cloud, listOf(R.string.cloud_workspace, R.string.cloud_token)),
    SettingsSection("device_section", SettingsKeys.AI_CLOUD, R.string.cat_device, listOf(R.string.device_engine_shizuku, R.string.device_engine_root)),
    SettingsSection("agent_section", SettingsKeys.AI_AGENT, R.string.agent_section,
        listOf(R.string.approval_mode, R.string.team_mode, R.string.auto_compact, R.string.review_auto_tests, R.string.falcon_router)),
    SettingsSection("mcp_section", SettingsKeys.AI_TOOLS, R.string.mcp_section, emptyList()),
    SettingsSection("build_section", SettingsKeys.BUILD, R.string.build_section, listOf(R.string.keep_last_apk, R.string.keep_background, R.string.battery_title)),
    SettingsSection("voice_section", SettingsKeys.AI_VOICE, R.string.voice_section, listOf(R.string.hands_free, R.string.voice_auto_send, R.string.voice_language)),
    SettingsSection("desert_section", SettingsKeys.AI_AGENT, R.string.desert_section, listOf(R.string.desert_title)),
    SettingsSection("slash_section", SettingsKeys.AI_AGENT, R.string.slash_section, emptyList()),
    SettingsSection("pack_section", SettingsKeys.AI_TOOLS, R.string.pack_section, emptyList()),
    SettingsSection("gallery_section", SettingsKeys.AI_TOOLS, R.string.gallery_section, emptyList()),
    SettingsSection("skills_section", SettingsKeys.AI_TOOLS, R.string.skills_section, emptyList()),
    SettingsSection("sync_section", SettingsKeys.GIT, R.string.sync_section, emptyList()),
    SettingsSection("usage_section", SettingsKeys.AI_MODELS, R.string.usage_section, emptyList()),
    SettingsSection("accounts", DEST_ACCOUNTS, R.string.accounts, listOf(R.string.github)),
    SettingsSection("billing_section", SettingsKeys.BILLING, R.string.billing_section, emptyList()),
    SettingsSection("coach_title", DEST_COACH, R.string.coach_title, listOf(R.string.coach_row_title)),
    SettingsSection("guide_section", SettingsKeys.ABOUT, R.string.guide_section, GUIDE_STRINGS.flatMap { listOf(it.first, it.second) }),
    SettingsSection("about", SettingsKeys.ABOUT, R.string.about, emptyList()),
    SettingsSection("about_developer", SettingsKeys.ABOUT, R.string.about_developer, emptyList()),
)

/** The destination that owns the old settings section [key] (null when unknown). */
internal fun settingsDestOf(key: String): String? = SETTINGS_SECTIONS.firstOrNull { it.key == key }?.dest

/** One search entry per section: its label plus the row titles inside it, in the current language. */
@Composable
internal fun settingsSectionIndex(): List<SettingsSearch.Entry> =
    SETTINGS_SECTIONS.map { s -> SettingsSearch.Entry(s.key, stringResource(s.title), s.rows.map { stringResource(it) }) }
