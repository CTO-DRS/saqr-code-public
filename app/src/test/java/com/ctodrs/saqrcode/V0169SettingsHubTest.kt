package com.ctodrs.saqrcode

import com.ctodrs.saqrcode.features.ide.presentation.Pane
import com.ctodrs.saqrcode.features.ide.presentation.paneSettingsKey
import com.ctodrs.saqrcode.features.settings.presentation.DEST_ACCOUNTS
import com.ctodrs.saqrcode.features.settings.presentation.DEST_COACH
import com.ctodrs.saqrcode.features.settings.presentation.SETTINGS_SECTIONS
import com.ctodrs.saqrcode.features.settings.presentation.settingsDestOf
import com.ctodrs.saqrcode.navigation.Routes
import com.ctodrs.saqrcode.shared.settings.SettingsKeys
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * v0.1.69 → settings by feature: every old settings section still exists and now lives in
 * exactly one feature-owned settings screen (or Accounts / the Coach).
 */
class V0169SettingsHubTest {
    private val allKeys = listOf(
        "appearance", "editor_section", "providers", "agent_section", "mcp_section", "build_section", "voice_section",
        "desert_section", "slash_section", "pack_section", "gallery_section", "skills_section", "sync_section",
        "usage_section", "cloud_section", "device_section", "accounts", "billing_section", "coach_title", "guide_section", "about", "about_developer",
        "language_section", "privacy_section", "terminal_section",
    )

    @Test fun everyOldSectionHasExactlyOneOwner() {
        assertEquals(allKeys.toSet(), SETTINGS_SECTIONS.map { it.key }.toSet())
        assertEquals(SETTINGS_SECTIONS.size, SETTINGS_SECTIONS.map { it.key }.toSet().size)
        val valid = SettingsKeys.all.toSet() + DEST_ACCOUNTS + DEST_COACH
        allKeys.forEach { assertTrue(it, settingsDestOf(it) in valid) }
    }

    @Test fun sectionsLiveInTheirFeature() {
        assertEquals(SettingsKeys.AI_MODELS, settingsDestOf("providers"))
        assertEquals(SettingsKeys.AI_MODELS, settingsDestOf("usage_section"))
        assertEquals(SettingsKeys.AI_TOOLS, settingsDestOf("mcp_section"))
        assertEquals(SettingsKeys.AI_CLOUD, settingsDestOf("cloud_section"))
        assertEquals(SettingsKeys.GIT, settingsDestOf("sync_section"))
        assertEquals(SettingsKeys.EDITOR, settingsDestOf("editor_section"))
        assertEquals(SettingsKeys.BUILD, settingsDestOf("build_section"))
        assertEquals(SettingsKeys.BILLING, settingsDestOf("billing_section"))
        assertEquals(SettingsKeys.APPEARANCE, settingsDestOf("appearance"))
        assertEquals(SettingsKeys.LANGUAGE, settingsDestOf("language_section"))
        assertEquals(SettingsKeys.PRIVACY, settingsDestOf("privacy_section"))
        assertEquals(SettingsKeys.TERMINAL, settingsDestOf("terminal_section"))
        assertNull(settingsDestOf("nope"))
    }

    @Test fun everyFeatureSettingsScreenIsReachable() {
        val reached = SETTINGS_SECTIONS.map { it.dest }.toSet() + SettingsKeys.AI
        SettingsKeys.all.forEach { assertTrue(it, it in reached) }
    }

    @Test fun panesOpenTheirOwnSettings() {
        assertEquals(SettingsKeys.AI, paneSettingsKey(Pane.AGENT))
        assertEquals(SettingsKeys.EDITOR, paneSettingsKey(Pane.FILES))
        assertEquals(SettingsKeys.GIT, paneSettingsKey(Pane.GIT))
        assertEquals(SettingsKeys.BUILD, paneSettingsKey(Pane.BUILD))
        assertEquals(SettingsKeys.TERMINAL, paneSettingsKey(Pane.TERMINAL))
        assertNull(paneSettingsKey(Pane.PREVIEW))
    }

    @Test fun paletteSettingsOpenTheirFeaturePage() {
        val entries = com.ctodrs.saqrcode.features.ide.domain.PaletteLogic.settingsEntries
        entries.filter { it.key.isNotBlank() }.forEach { assertTrue(it.title, it.key in SettingsKeys.all) }
        assertEquals(SettingsKeys.LANGUAGE, entries.first { it.title == "اللغة" }.key)
        assertEquals(SettingsKeys.AI_TOOLS, entries.first { it.title == "خوادم MCP" }.key)
        assertEquals(SettingsKeys.TERMINAL, entries.first { it.title == "إعدادات الطرفية" }.key)
    }

    @Test fun languageIndexFollowsTheLocaleTag() {
        assertEquals(0, com.ctodrs.saqrcode.features.settings.ui.screens.languageIndex(""))
        assertEquals(1, com.ctodrs.saqrcode.features.settings.ui.screens.languageIndex("ar-SA"))
        assertEquals(2, com.ctodrs.saqrcode.features.settings.ui.screens.languageIndex("en"))
    }

    @Test fun settingsPageRoutesRoundTripAndStack() {
        val r = Routes.settingsPage(SettingsKeys.AI_TOOLS)
        assertEquals("settings:ai/tools", r)
        assertTrue(Routes.isSettingsPage(r))
        assertEquals(SettingsKeys.AI_TOOLS, Routes.settingsKey(r))
        assertTrue(!Routes.isSettingsPage(Routes.SETTINGS))
        var stack = Routes.push("", Routes.project("demo"))
        stack = Routes.push(stack, Routes.settingsPage(SettingsKeys.AI))
        val (top, rest) = Routes.pop(stack)
        assertEquals(Routes.settingsPage(SettingsKeys.AI), top)
        assertEquals(Routes.project("demo") to "", Routes.pop(rest))
        assertEquals(null to "", Routes.pop(""))
    }
}

class V0169PairTest {
    @Test fun parsesPairLink() {
        assertEquals("p1.1795863257000.Ab_-9", com.ctodrs.saqrcode.services.ai.FreeAi.parsePairCode("saqr://pair?code=p1.1795863257000.Ab_-9"))
        assertEquals("p1.17.x", com.ctodrs.saqrcode.services.ai.FreeAi.parsePairCode("saqr://pair?a=b&code=p1.17.x"))
    }

    @Test fun rejectsOtherLinks() {
        assertEquals(null, com.ctodrs.saqrcode.services.ai.FreeAi.parsePairCode("saqr://oauth/callback?code=abc"))
        assertEquals(null, com.ctodrs.saqrcode.services.ai.FreeAi.parsePairCode("saqr://pair?code=i1.abc.def"))
        assertEquals(null, com.ctodrs.saqrcode.services.ai.FreeAi.parsePairCode("https://evil.example/pair?code=p1.1.a"))
    }
}

class V0170FreeAiBusyTest {
    @Test fun allProvidersBusyIsARateLimitNotAServerFault() {
        val k = com.ctodrs.saqrcode.core.agent.ErrorExplainer.classify(RuntimeException("HTTP 503: all providers busy"))
        assertEquals(com.ctodrs.saqrcode.core.agent.ErrorExplainer.Kind.RATE_LIMIT, k)
    }

    @Test fun noTestRunnerCountsAsFailure() {
        assertTrue(com.ctodrs.saqrcode.core.agent.LoopDetector.isFailure("No test runner detected (no package.json test script)."))
    }
}
