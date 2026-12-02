package com.ctodrs.saqrcode.navigation

import kotlinx.coroutines.flow.MutableStateFlow

/**
 * v0.1.94 · Navigation requests from outside the UI (the agent's `app_control` tool). [SaqrNavHost]
 * consumes each request and clears it. Values: "home", "settings", "accounts", "paywall",
 * a settings page key (e.g. "ai/models"), or "project:<name>".
 */
object AppNav {
    val requests = MutableStateFlow<String?>(null)
    fun go(route: String) { requests.value = route }
}
