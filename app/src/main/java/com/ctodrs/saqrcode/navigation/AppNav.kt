package com.ctodrs.saqrcode.navigation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.flow.MutableStateFlow
import java.util.concurrent.ConcurrentHashMap

/**
 * v0.1.94 · Navigation requests from outside the UI (the agent's `app_control` tool). [SaqrNavHost]
 * consumes each request and clears it. Values: "home", "settings", "accounts", "paywall",
 * a settings page key (e.g. "ai/models"), "project:<name>" or (v0.1.96) "tab:chat|code|projects".
 */
object AppNav {
    val requests = MutableStateFlow<String?>(null)
    fun go(route: String) { requests.value = route }

    /** v0.1.96: the main shell's tab (0 = Saqr Chat, 1 = Saqr Code, 2 = Saqr Projects); survives navigation. */
    const val TAB_CHAT = 0
    const val TAB_CODE = 1
    const val TAB_PROJECTS = 2
    const val TAB_COMPUTER = 3 // v0.1.98 «كمبيوتر صقر»
    var tab by mutableIntStateOf(TAB_CHAT)

    /** v0.1.96: a request waiting for a project's chat to open (hand-off from Saqr Chat or the showcase). */
    private val prompts = ConcurrentHashMap<String, String>()
    fun queuePrompt(project: String, text: String) { prompts[project] = text }
    fun takePrompt(project: String): String? = prompts.remove(project)
}
