package com.ctodrs.saqrcode.navigation

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.ctodrs.saqrcode.data.SettingsStore
import com.ctodrs.saqrcode.designsystem.layout.Capped
import com.ctodrs.saqrcode.features.accounts.ui.screens.AccountsScreen
import com.ctodrs.saqrcode.features.billing.ui.screens.PaywallScreen
import com.ctodrs.saqrcode.features.billing.ui.settings.screens.BillingSettingsScreen
import com.ctodrs.saqrcode.features.build.ui.settings.screens.BuildSettingsScreen
import com.ctodrs.saqrcode.features.chat.ui.settings.screens.AgentBehaviorSettingsScreen
import com.ctodrs.saqrcode.features.chat.ui.settings.screens.AiSettingsScreen
import com.ctodrs.saqrcode.features.chat.ui.settings.screens.CloudDeviceSettingsScreen
import com.ctodrs.saqrcode.features.chat.ui.settings.screens.ModelsSettingsScreen
import com.ctodrs.saqrcode.features.chat.ui.settings.screens.ToolsSettingsScreen
import com.ctodrs.saqrcode.features.chat.ui.settings.screens.VoiceSettingsScreen
import com.ctodrs.saqrcode.features.editor.ui.settings.screens.EditorSettingsScreen
import com.ctodrs.saqrcode.features.git.ui.settings.screens.GitSettingsScreen
import com.ctodrs.saqrcode.features.home.ui.screens.HomeScreen
import com.ctodrs.saqrcode.features.home.ui.screens.MainShell
import com.ctodrs.saqrcode.features.ide.presentation.Pane
import com.ctodrs.saqrcode.features.ide.presentation.Workspace
import com.ctodrs.saqrcode.features.ide.ui.screens.IdeScreen
import com.ctodrs.saqrcode.features.onboarding.ui.screens.OnboardingScreen
import com.ctodrs.saqrcode.features.settings.ui.screens.AboutSettingsScreen
import com.ctodrs.saqrcode.features.settings.ui.screens.AppearanceSettingsScreen
import com.ctodrs.saqrcode.features.settings.ui.screens.SettingsScreen
import com.ctodrs.saqrcode.service.Notifs
import com.ctodrs.saqrcode.services.billing.PlayBilling
import com.ctodrs.saqrcode.features.settings.ui.screens.LanguageSettingsScreen
import com.ctodrs.saqrcode.features.settings.ui.screens.PrivacySettingsScreen
import com.ctodrs.saqrcode.features.terminal.ui.settings.screens.TerminalSettingsScreen
import com.ctodrs.saqrcode.shared.settings.SettingsKeys

/**
 * The app's top-level navigation: onboarding, home, settings (plus each feature's own settings pages), accounts,
 * paywall and one IDE per project.
 *
 * [openRequest] is a project to open from a notification ("name" or "name\u0000resume");
 * [onOpenRequestHandled] clears it once consumed.
 */
@Composable
fun SaqrNavHost(
    context: Context,
    settings: SettingsStore,
    openRequest: String?,
    onOpenRequestHandled: () -> Unit,
) {
    var screen by rememberSaveable { mutableStateOf(if (settings.onboarded) Routes.HOME else Routes.ONBOARDING) }
    var returnTo by rememberSaveable { mutableStateOf(Routes.HOME) }
    var accountsReturn by rememberSaveable { mutableStateOf(Routes.SETTINGS) }
    // Where the paywall returns to (kept apart from [returnTo], which belongs to the Settings home).
    var paywallReturn by rememberSaveable { mutableStateOf(Routes.HOME) }
    // Back stack of the feature settings pages (`settings:<key>`): the routes they were opened from.
    var settingsStack by rememberSaveable { mutableStateOf("") }
    fun openSettingsPage(key: String) {
        settingsStack = Routes.push(settingsStack, screen)
        screen = Routes.settingsPage(key)
    }
    fun closeSettingsPage() {
        val (top, rest) = Routes.pop(settingsStack)
        settingsStack = rest
        screen = top ?: Routes.HOME
    }
    fun openPaywall(from: String) { paywallReturn = from; screen = Routes.PAYWALL }
    fun openAccounts(from: String) { accountsReturn = from; screen = Routes.ACCOUNTS }
    LaunchedEffect(openRequest) {
        if (openRequest != null) {
            val name = openRequest.substringBefore('\u0000')
            val ws = Workspace.get(name)
            if (ws != null) {
                if (!settings.onboarded) settings.onboarded = true
                ws.tab = Pane.AGENT
                screen = Routes.project(name)
                if (openRequest.endsWith("\u0000resume")) {
                    Notifs.cancelResumeOffer(context)
                    ws.agent.resumeInterrupted()
                }
            }
            onOpenRequestHandled()
        }
    }
    // v0.1.94: the agent's app_control tool asks for a screen; consume and clear each request.
    val navRequest by AppNav.requests.collectAsState()
    LaunchedEffect(navRequest) {
        val r = navRequest ?: return@LaunchedEffect
        AppNav.requests.value = null
        if (!settings.onboarded) settings.onboarded = true
        when {
            r == Routes.HOME -> screen = Routes.HOME
            r.startsWith("tab:") -> {
                when (r.removePrefix("tab:")) { // v0.2.8: code / projects open the command room
                    "code" -> AppNav.openRoom(AppNav.ROOM_PROJECTS)
                    "projects" -> AppNav.openRoom(AppNav.ROOM_SHOWCASE)
                    "computer" -> { AppNav.room = AppNav.ROOM_CLOSED; AppNav.tab = AppNav.TAB_COMPUTER }
                    else -> { AppNav.room = AppNav.ROOM_CLOSED; AppNav.tab = AppNav.TAB_CHAT }
                }
                screen = Routes.HOME
            }
            r == Routes.SETTINGS -> { if (screen != Routes.SETTINGS) returnTo = screen; screen = Routes.SETTINGS }
            r == Routes.ACCOUNTS -> openAccounts(screen)
            r == Routes.PAYWALL -> openPaywall(screen)
            Routes.isProject(r) -> Workspace.get(Routes.projectName(r))?.let { ws -> ws.tab = Pane.AGENT; screen = r }
            else -> openSettingsPage(r)
        }
    }
    BackHandler(enabled = screen != Routes.HOME && screen != Routes.ONBOARDING) {
        if (Routes.isSettingsPage(screen)) closeSettingsPage()
        else screen = Routes.back(screen, if (screen == Routes.PAYWALL) paywallReturn else returnTo, accountsReturn)
    }
    // v0.11: one Play Billing client for the whole app; the paywall drives it.
    val play = remember { PlayBilling(context, settings) }
    DisposableEffect(Unit) {
        play.connect()
        onDispose { play.close() }
    }
    // v0.2.13: the cloud computer's popup window and full screen float over every screen (not only the home shell)
    androidx.compose.foundation.layout.Box(androidx.compose.ui.Modifier.fillMaxSize()) {
    AnimatedContent(screen, transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(160)) }, label = "nav") { s ->
        when {
            s == Routes.ONBOARDING -> Capped { OnboardingScreen(onDone = { openSettings ->
                settings.onboarded = true
                returnTo = Routes.HOME
                screen = if (openSettings && !settings.activeReady()) Routes.SETTINGS else Routes.HOME
            }) }
            s == Routes.SETTINGS -> Capped { SettingsScreen(onBack = { screen = returnTo }, onAccounts = { openAccounts(Routes.SETTINGS) }, onOpen = { openSettingsPage(it) }) }
            Routes.isSettingsPage(s) -> Capped {
                FeatureSettingsPage(
                    key = Routes.settingsKey(s),
                    onBack = { closeSettingsPage() },
                    onOpen = { openSettingsPage(it) },
                    onAccounts = { openAccounts(s) },
                    onPaywall = { openPaywall(s) },
                )
            }
            s == Routes.ACCOUNTS -> Capped { AccountsScreen(onBack = { screen = accountsReturn }) }
            s == Routes.PAYWALL -> Capped { PaywallScreen(onBack = { screen = paywallReturn }, settings = settings, play = play) }
            Routes.isProject(s) -> IdeScreen(
                projectName = Routes.projectName(s),
                onBack = { screen = Routes.HOME },
                onSettings = { returnTo = s; screen = Routes.SETTINGS },
                onAccounts = { openAccounts(s) },
                onPaywall = { openPaywall(s) },
                onFeatureSettings = { openSettingsPage(it) },
            )
            // v0.1.96: home is the three-room shell (Saqr Chat · Saqr Code · Saqr Projects)
            else -> MainShell(
                onOpenProject = { screen = Routes.project(it) },
                onSettings = { returnTo = Routes.HOME; screen = Routes.SETTINGS },
                onPaywall = { openPaywall(Routes.HOME) },
                onAccounts = { openAccounts(Routes.HOME) },
                onFeatureSettings = { openSettingsPage(it) },
            )
        }
    }
    if (screen != Routes.ONBOARDING && !AppNav.pip) {
        AppNav.windowFloat?.let { com.ctodrs.saqrcode.features.home.ui.screens.CloudPopupWindow(it) }
        AppNav.windowFull?.let { com.ctodrs.saqrcode.features.home.ui.screens.FullCloudWindow(it) }
        // v0.2.14: session replay, one sheet for the whole app (opened from the window's ⋮, tools row or start card)
        com.ctodrs.saqrcode.features.home.ui.screens.ReplaySheet()
    }
    com.ctodrs.saqrcode.features.home.ui.screens.CloudAutoOpen { screen == Routes.HOME && AppNav.tab == AppNav.TAB_COMPUTER }
    }
}

/** One feature's own settings screen for a [SettingsKeys] value; an unknown key falls back to the AI hub. */
@Composable
private fun FeatureSettingsPage(key: String, onBack: () -> Unit, onOpen: (String) -> Unit, onAccounts: () -> Unit, onPaywall: () -> Unit) {
    when (key) {
        SettingsKeys.AI_MODELS -> ModelsSettingsScreen(onBack)
        SettingsKeys.AI_AGENT -> AgentBehaviorSettingsScreen(onBack, onPaywall)
        SettingsKeys.AI_TOOLS -> ToolsSettingsScreen(onBack, onPaywall)
        SettingsKeys.AI_VOICE -> VoiceSettingsScreen(onBack)
        SettingsKeys.AI_CLOUD -> CloudDeviceSettingsScreen(onBack)
        SettingsKeys.EDITOR -> EditorSettingsScreen(onBack)
        SettingsKeys.TERMINAL -> TerminalSettingsScreen(onBack)
        SettingsKeys.BUILD -> BuildSettingsScreen(onBack)
        SettingsKeys.GIT -> GitSettingsScreen(onBack, onAccounts)
        SettingsKeys.BILLING -> BillingSettingsScreen(onBack, onPaywall)
        SettingsKeys.APPEARANCE -> AppearanceSettingsScreen(onBack)
        SettingsKeys.LANGUAGE -> LanguageSettingsScreen(onBack)
        SettingsKeys.PRIVACY -> PrivacySettingsScreen(onBack)
        SettingsKeys.ABOUT -> AboutSettingsScreen(onBack)
        "tasks" -> com.ctodrs.saqrcode.features.tasks.ui.TaskLogScreen(onBack) // the central task log (SAQR AI)
        else -> AiSettingsScreen(onBack, onOpen)
    }
}
