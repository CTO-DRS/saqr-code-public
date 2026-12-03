package com.ctodrs.saqrcode.service

import com.ctodrs.saqrcode.SaqrApp
import com.ctodrs.saqrcode.services.cloud.CloudLedger
import com.ctodrs.saqrcode.services.cloud.CloudLimits
import com.ctodrs.saqrcode.services.cloud.CloudProviders
import com.ctodrs.saqrcode.services.cloud.CloudWorkspace
import com.ctodrs.saqrcode.services.cloud.ProjectSecretStore
import com.ctodrs.saqrcode.services.cloud.ProjectSecrets
import java.io.File

/**
 * v0.2.11: the user's own cloud computer, opened from «كمبيوتر صقر» without asking an agent.
 * It lives in the CloudHub under [NAME] with the user in control from the start; its work folder is an
 * empty app folder, so nothing from a project is uploaded. Same daily limit and idle close as every machine.
 */
object MyComputer {
    const val NAME = "my-computer"

    /** Why it cannot open now ("off" / "no_token"), or null when it can. */
    fun blocked(): String? {
        val s = SaqrApp.instance.settings
        return when { !s.cloudEnabled -> "off"; s.cloudToken.isBlank() -> "no_token"; else -> null }
    }

    private fun create(): CloudWorkspace? {
        val app = SaqrApp.instance
        val s = app.settings
        CloudProviders.token = s.cloudToken
        val provider = CloudProviders.create(s.cloudProxyUrl) ?: return null
        val home = File(app.filesDir, "cloud-home").apply { mkdirs() }
        val secrets = { runCatching { ProjectSecretStore(app.secure).all() }.getOrDefault(emptyMap()) }
        return CloudWorkspace(
            provider, CloudLedger(File(app.filesDir, "usage/cloud_usage.json")), CloudLimits(dailyMinutes = s.cloudDailyMinutes), home,
            { ProjectSecrets.redact(it, secrets()) }, env = secrets,
        )
    }

    /** Opens (or reuses) the machine, takes the wheel and starts its desktop. Returns the desktop's answer or an error. */
    suspend fun open(): String {
        blocked()?.let { return "Error: $it" }
        val hub = AgentRuntime.cloudHub
        hub.attach(NAME) { create() } ?: return "Error: no_service"
        hub.userTake(NAME)
        return hub.userDesktop(NAME, "start", org.json.JSONObject())
    }

    suspend fun shutDown() = AgentRuntime.cloudHub.close(NAME, "user")
}
