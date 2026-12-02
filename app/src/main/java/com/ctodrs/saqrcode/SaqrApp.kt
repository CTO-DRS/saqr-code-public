package com.ctodrs.saqrcode

import android.app.Application
import com.ctodrs.saqrcode.data.ProjectRepository
import com.ctodrs.saqrcode.data.SecureStore
import com.ctodrs.saqrcode.data.SettingsStore
import com.ctodrs.saqrcode.services.terminal.LinuxEnv
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Tiny manual DI container. */
class SaqrApp : Application() {
    lateinit var secure: SecureStore; private set
    lateinit var settings: SettingsStore; private set
    lateinit var projects: ProjectRepository; private set
    lateinit var linux: LinuxEnv; private set
    /** v0.12: last on-device build result per project, for the live home cards. */
    lateinit var builds: com.ctodrs.saqrcode.data.BuildHistory; private set
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        instance = this
        // v0.1.92: lets make_document draw a whole page (not just the visible part) into a PDF.
        runCatching { android.webkit.WebView.enableSlowWholeDocumentDraw() }
        secure = SecureStore(this)
        settings = SettingsStore(this, secure)
        projects = ProjectRepository(this)
        linux = LinuxEnv(this)
        builds = com.ctodrs.saqrcode.data.BuildHistory(this)
        // v0.13.5 desert mode: the stored mode seeds the gate, then the network watcher keeps it honest.
        com.ctodrs.saqrcode.core.agent.DesertState.mode =
            com.ctodrs.saqrcode.core.agent.DesertMode.Mode.from(settings.desert)
        com.ctodrs.saqrcode.data.CrashLog.install(this, BuildConfig.VERSION_NAME)
        registerConnectivityWatcher()
        // v0.1.92: scheduled agent tasks survive app updates (alarms are re-booked on every start).
        appScope.launch { runCatching { com.ctodrs.saqrcode.service.ScheduleReceiver.rearmAll(this@SaqrApp) } }
        // v0.1.67: zero-setup Free AI. Switch an unconfigured install to it, then fetch its token in the background.
        if (settings.adoptFreeAiIfNothingReady() || settings.activeProvider == com.ctodrs.saqrcode.services.ai.FreeAi.PROVIDER_ID) {
            appScope.launch {
                if (settings.apiKey(com.ctodrs.saqrcode.services.ai.FreeAi.PROVIDER_ID) == null) {
                    com.ctodrs.saqrcode.services.ai.FreeAi.register(settings.cloudProxyUrl, settings.freeAiInstallId)?.let { settings.freeAiToken = it }
                }
            }
        }
        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityStarted(a: android.app.Activity) { com.ctodrs.saqrcode.service.AgentRuntime.visibleActivities++ }
            override fun onActivityStopped(a: android.app.Activity) {
                com.ctodrs.saqrcode.service.AgentRuntime.visibleActivities = (com.ctodrs.saqrcode.service.AgentRuntime.visibleActivities - 1).coerceAtLeast(0)
            }
            override fun onActivityCreated(a: android.app.Activity, b: android.os.Bundle?) {}
            override fun onActivityResumed(a: android.app.Activity) {}
            override fun onActivityPaused(a: android.app.Activity) {}
            override fun onActivitySaveInstanceState(a: android.app.Activity, b: android.os.Bundle) {}
            override fun onActivityDestroyed(a: android.app.Activity) {}
        })
    }

    companion object {
        lateinit var instance: SaqrApp; private set
    }

    /**
     * v0.13.5 desert mode: one default-network callback feeds [DesertState.online].
     * "Usable internet" means a network that both has the INTERNET capability and was
     * validated by the system (captive portals stay desert until they let traffic through).
     */
    private fun registerConnectivityWatcher() {
        val cm = getSystemService(android.net.ConnectivityManager::class.java) ?: return
        fun usable(n: android.net.Network?): Boolean {
            val caps = n?.let { cm.getNetworkCapabilities(it) } ?: return false
            return caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        }
        com.ctodrs.saqrcode.core.agent.DesertState.online = usable(cm.activeNetwork)
        runCatching {
            cm.registerDefaultNetworkCallback(object : android.net.ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: android.net.Network) { com.ctodrs.saqrcode.core.agent.DesertState.online = usable(cm.activeNetwork) || usable(network) }
                override fun onCapabilitiesChanged(network: android.net.Network, caps: android.net.NetworkCapabilities) {
                    com.ctodrs.saqrcode.core.agent.DesertState.online = caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                        caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_VALIDATED)
                }
                override fun onLost(network: android.net.Network) { com.ctodrs.saqrcode.core.agent.DesertState.online = usable(cm.activeNetwork) }
            })
        }
    }
}
