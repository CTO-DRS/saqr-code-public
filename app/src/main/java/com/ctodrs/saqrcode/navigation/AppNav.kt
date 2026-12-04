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

    /**
     * v0.2.8 «الأفق»: the bar shows only Saqr Chat and Saqr Computer. Saqr Code and Saqr Projects live
     * in the command room pulled down from the chat's horizon; `tab:code` / `tab:projects` open it there.
     */
    const val ROOM_CLOSED = -1
    const val ROOM_PROJECTS = 0
    const val ROOM_SHOWCASE = 1
    const val ROOM_TASKS = 2
    const val ROOM_SCHEDULES = 3
    var room by mutableIntStateOf(ROOM_CLOSED)
    fun openRoom(section: Int) { tab = TAB_CHAT; room = section }

    /** v0.2.8: the project the user pinned on the horizon (null = Saqr picks from the message). */
    /** v0.2.9 «النافذة»: the machine shown in the floating mini window / full screen (null = none). */
    var windowFloat by androidx.compose.runtime.mutableStateOf<String?>(null)
    var windowFull by androidx.compose.runtime.mutableStateOf<String?>(null)
    /** v0.2.13: the popup window's state (mini window or bubble), a pulse counter for the bubble, the machines whose
     *  popup the user closed this session (it then never opens by itself again until the app restarts), and whether
     *  the activity is in Android Picture-in-Picture. */
    var windowMode by androidx.compose.runtime.mutableStateOf(com.ctodrs.saqrcode.core.agent.cloud.CloudPopup.Mode.MINI)
    var windowPulse by mutableIntStateOf(0)
    val windowDismissed: MutableSet<String> = java.util.Collections.synchronizedSet(HashSet())
    var pip by androidx.compose.runtime.mutableStateOf(false)

    /** Pops [resource] out into the floating window (the user asked: the session's "closed" note is cleared). */
    fun popOut(resource: String) { windowDismissed.remove(resource); windowMode = com.ctodrs.saqrcode.core.agent.cloud.CloudPopup.Mode.MINI; windowFloat = resource }

    /** Closes the floating window; [dismiss] = the user closed it, so it does not open by itself again this session. */
    fun closePopup(dismiss: Boolean) { windowFloat?.let { if (dismiss) windowDismissed += it }; windowFloat = null }

    var focus by androidx.compose.runtime.mutableStateOf<String?>(null)

    /** v0.1.96: a request waiting for a project's chat to open (hand-off from Saqr Chat or the showcase). */
    private val prompts = ConcurrentHashMap<String, String>()
    /** v0.2.11: bumps on every queued prompt so an already-open chat takes it too. */
    var promptTick by mutableIntStateOf(0)
    fun queuePrompt(project: String, text: String) { prompts[project] = text; promptTick++ }
    fun takePrompt(project: String): String? = prompts.remove(project)
}
