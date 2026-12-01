package com.ctodrs.saqrcode.features.ide.presentation

import com.ctodrs.saqrcode.shared.settings.SettingsKeys

/** The settings screen a pane's top-bar «settings» button opens (null = the pane has no settings of its own). */
fun paneSettingsKey(pane: Int): String? = when (pane) {
    Pane.AGENT -> SettingsKeys.AI
    Pane.FILES -> SettingsKeys.EDITOR
    Pane.TERMINAL -> SettingsKeys.TERMINAL
    Pane.GIT -> SettingsKeys.GIT
    Pane.BUILD -> SettingsKeys.BUILD
    else -> null
}
