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
        val r = hub.userDesktop(NAME, "start", org.json.JSONObject())
        // v0.2.14: files kept by «أطفئ واحفظ الملفات» go back onto the fresh machine
        if (!r.startsWith("Error") && parked().exists()) restore()
        return r
    }

    suspend fun shutDown() = AgentRuntime.cloudHub.close(NAME, "user")

    // ---------------------------------------------------------------- v0.2.14: turn off and keep files

    /** The home folder's files from the last «turn off, keep files», on the phone (app storage). */
    fun parked(): File = File(SaqrApp.instance.filesDir, "cloud-park/$NAME.tgz")

    /**
     * The closest real thing to pausing the machine itself (today's proxy has no stop/start route, so a machine
     * cannot be suspended and resumed): pack the home folder's visible files (≤ 25 MB), bring them to the phone
     * with a checksum, then turn the machine off. The next «شغّل» puts them back. Open windows and running apps
     * are not kept, only files. Returns "ok", or the reason it did not turn off ("too_big", "failed", "closed").
     */
    suspend fun park(onProgress: (com.ctodrs.saqrcode.core.agent.cloud.CloudTransfer.Progress) -> Unit = {}): String {
        val hub = AgentRuntime.cloudHub
        val ws = hub.workspace(NAME) ?: return "closed"
        val size = ws.onMachine { a, _ -> a.pack(com.ctodrs.saqrcode.core.agent.cloud.CloudTransfer.MAX_DOWN_BYTES) } ?: return "too_big_or_failed"
        if (size <= 0) return "failed"
        val tmp = File(parked().parentFile, "$NAME.part").apply { parentFile?.mkdirs() }
        val r = tmp.outputStream().use { out -> com.ctodrs.saqrcode.services.cloud.CloudFiles(ws).download(".saqr/park.tgz", out, onProgress) }
        if (r !is com.ctodrs.saqrcode.services.cloud.CloudFiles.Result.Ok) { tmp.delete(); return "failed" }
        if (!tmp.renameTo(parked())) { tmp.delete(); return "failed" }
        hub.close(NAME, "parked")
        return "ok"
    }

    /** Puts parked files back on the open machine; the phone's copy is deleted once they are unpacked. */
    private suspend fun restore(): Boolean {
        val ws = AgentRuntime.cloudHub.workspace(NAME) ?: return false
        val f = parked()
        val up = com.ctodrs.saqrcode.services.cloud.CloudFiles(ws).upload({ f.inputStream() }, "park-in.tgz", f.length(), ".saqr")
        if (up !is com.ctodrs.saqrcode.services.cloud.CloudFiles.Result.Ok) return false
        val ok = ws.onMachine { a, _ -> a.unpack() } == true
        if (ok) f.delete()
        return ok
    }
}
