package com.ctodrs.saqrcode.features.git.presentation

/** The Git & GitHub settings: the linked account (repository sync reads its own stores). */
class GitSettingsUi(
    val githubUser: String,
    val githubTokenSet: Boolean,
    val onAccounts: () -> Unit = {},
)
