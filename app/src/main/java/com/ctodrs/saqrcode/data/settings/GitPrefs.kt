package com.ctodrs.saqrcode.data.settings

import android.content.SharedPreferences

/** Git identity, GitHub client, repository sync and CI watch (features/git). Storage keys unchanged; implemented by [com.ctodrs.saqrcode.data.SettingsStore]. */
interface GitPrefs : SettingsGroup {
    private val prefs: SharedPreferences get() = handle.prefs
    private fun bump() = handle.bump()

    var githubUser: String
        get() = prefs.getString("github_user", "") ?: ""
        set(v) { prefs.edit().putString("github_user", v.trim()).apply(); bump() }

    /** Kept for the v0.2 Git pane code paths: the GitHub token, if linked. */
    val githubToken: String? get() = accounts.githubToken()

    /** Commit identity; defaults to the linked GitHub account. */
    var gitName: String
        get() = prefs.getString("git_name", null)?.takeIf { it.isNotBlank() } ?: accounts.github?.displayName ?: ""
        set(v) { prefs.edit().putString("git_name", v.trim()).apply(); bump() }

    var gitEmail: String
        get() = prefs.getString("git_email", null)?.takeIf { it.isNotBlank() } ?: accounts.github?.noreplyEmail ?: ""
        set(v) { prefs.edit().putString("git_email", v.trim()).apply(); bump() }

    /** Client ID of the user's own GitHub OAuth App (Device Flow). Public value, no secret needed. */
    var githubClientId: String
        get() = prefs.getString("gh_client_id", "") ?: ""
        set(v) { prefs.edit().putString("gh_client_id", v.trim()).apply(); bump() }

    /** v0.14.4 repository sync: the private repo — "owner/repo", a GitHub URL, or just a name. */
    var syncRepo: String
        get() = prefs.getString("sync_repo", com.ctodrs.saqrcode.data.SyncKit.DEFAULT_REPO) ?: com.ctodrs.saqrcode.data.SyncKit.DEFAULT_REPO
        set(v) { prefs.edit().putString("sync_repo", v.trim()).apply(); bump() }

    /** v0.14.4 repository sync: wall-clock ms of the last successful push/pull (0 = never). */
    var syncAt: Long
        get() = prefs.getLong("sync_at", 0L)
        set(v) { prefs.edit().putLong("sync_at", v).apply(); bump() }

    /** v0.1.77: "owner/repo" whose newest CI run is checked in the background. Empty = off. */
    var ciWatchRepo: String
        get() = prefs.getString("ci_watch_repo", "") ?: ""
        set(v) { prefs.edit().putString("ci_watch_repo", v.trim()).putString("ci_watch_state", "").apply(); bump() }

    var ciWatchState: String
        get() = prefs.getString("ci_watch_state", "") ?: ""
        set(v) { prefs.edit().putString("ci_watch_state", v).apply() }
}
