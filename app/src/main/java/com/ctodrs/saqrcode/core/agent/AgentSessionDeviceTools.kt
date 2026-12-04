package com.ctodrs.saqrcode.core.agent

import com.ctodrs.saqrcode.services.git.Redact
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

// Cloud workspace and on-device tools (phone actions, screen read, device commands).
// Extension functions over [AgentSession]: the session owns the state, this file owns the behaviour.

internal fun AgentSession.cloudSecrets(): Map<String, String> = runCatching { com.ctodrs.saqrcode.services.cloud.ProjectSecretStore(com.ctodrs.saqrcode.SaqrApp.instance.secure).all() }.getOrDefault(emptyMap())

/** v0.1.65: cloud_run / cloud_test / cloud_sync. Off by default; the first use in a chat needs the user's OK. */
internal suspend fun AgentSession.runCloud(name: String, a: JSONObject): String {
    DesertMode.cloudTool(name)?.let { f -> if (DesertState.active) return DesertMode.toolMessage(f) }
    if (!settings.cloudEnabled) return "Error: the cloud workspace is off. You can turn it on with app_control (set cloud_enabled=true) if the user wants the cloud; otherwise continue with run_command and run_tests on the phone."
    val limits = com.ctodrs.saqrcode.services.cloud.CloudLimits(dailyMinutes = settings.cloudDailyMinutes)
    val create: () -> com.ctodrs.saqrcode.services.cloud.CloudWorkspace? = {
        com.ctodrs.saqrcode.services.cloud.CloudProviders.token = settings.cloudToken
        val provider = com.ctodrs.saqrcode.services.cloud.CloudProviders.create(settings.cloudProxyUrl)
        if (provider == null) null else {
            val cloudLedger = com.ctodrs.saqrcode.services.cloud.CloudLedger(cloudUsageFile)
            com.ctodrs.saqrcode.services.cloud.CloudWorkspace(provider, cloudLedger, limits, projectDir, { com.ctodrs.saqrcode.services.cloud.ProjectSecrets.redact(Redact.text(it, settings.githubToken), cloudSecrets()) },
                env = { cloudSecrets() })
        }
    }
    // SAQR AI phase 5: one shared machine per project through the CloudHub (one controller at a time)
    val hub = hooks.cloudHub
    hub?.deniedFor(projectName, projectName, currentRole)?.let { return it }
    val ws = (if (hub != null) hub.attach(projectName, create) else cloud ?: create()?.also { cloud = it })
        ?: return "Error: the cloud workspace is turned on but not connected yet (no cloud service address or token set). Continue on the phone."
    val what = when (name) {
        Tools.CLOUD_RUN -> "cloud_run: " + a.optString("command").lineSequence().firstOrNull().orEmpty().take(120)
        Tools.CLOUD_TEST -> "cloud_test"
        // v0.2.13: the key too, so the window can caption Saqr's step («صقر يضغط ctrl+c»)
        Tools.CLOUD_DESKTOP -> "cloud_desktop: " + a.optString("action") + " " + a.optString("text").ifBlank { a.optString("key") }.take(60)
        else -> "cloud_sync"
    }
    if (!cloudApproved) {
        // v0.2.12: the explanation is the card's localized title and subtitle; the body is the action itself
        val card = ChatItem.Approval(emptyList(), action = "$what\n⏱ ${limits.dailyMinutes} min", actionKind = ChatItem.Approval.ActionKind.CLOUD)
        items += card
        val ok = awaitApproval(card, RunWait.Kind.COMMAND, what)
        if (!ok) return "The user REJECTED using the cloud workspace. Nothing was uploaded or run. Continue on the phone or ask what they prefer."
        cloudApproved = true
    }
    val exec: suspend (com.ctodrs.saqrcode.services.cloud.CloudWorkspace, (String) -> Unit) -> String = { w, onLine ->
        when (name) {
            Tools.CLOUD_RUN -> w.run(a.optString("command"), a.optInt("timeout_sec", 0).takeIf { it > 0 }, onLine)
            Tools.CLOUD_TEST -> w.test(a.optInt("timeout_sec", 0).takeIf { it > 0 }, onLine)
            Tools.CLOUD_DESKTOP -> w.desktop(a.optString("action"), a)
            else -> w.sync()
        }
    }
    return withContext(Dispatchers.IO) {
        val point = if (name == Tools.CLOUD_DESKTOP && a.optString("action") == "click" && a.has("x") && a.has("y")) a.optInt("x") to a.optInt("y") else null
        if (hub != null) hub.agentCall(projectName, projectName, currentRole, what, name == Tools.CLOUD_DESKTOP, point, exec)
        else exec(ws) {}
    }
}

/** v0.1.86: one fixed phone command, shown on an approval card first. */
internal suspend fun AgentSession.phoneDo(a: JSONObject): String {
    val plan = com.ctodrs.saqrcode.services.device.PhoneActions.plan(a)
    if (!plan.ok) return "Error: " + plan.error
    val card = ChatItem.Approval(emptyList(), action = plan.summary, actionKind = ChatItem.Approval.ActionKind.PHONE) // v0.2.12: localized title
    items += card
    if (!awaitApproval(card, RunWait.Kind.COMMAND, plan.summary.lineSequence().first())) return "The user REJECTED this phone action. Nothing was done."
    val ctx = com.ctodrs.saqrcode.SaqrApp.instance.applicationContext
    return withContext(Dispatchers.Main) { com.ctodrs.saqrcode.services.device.PhoneIntents.start(ctx, a) }
}

/** v0.1.86: read the visible screen text through the device engine (approval comes from the engine). */
internal suspend fun AgentSession.screenRead(): String {
    val raw = runDevice(JSONObject().put("command", com.ctodrs.saqrcode.services.device.ScreenReader.COMMAND).put("timeout_sec", 30))
    if (raw.startsWith("The user REJECTED")) return raw
    return com.ctodrs.saqrcode.services.device.ScreenReader.parse(raw)
}

/** v0.1.75: device_run. SAFE commands run at once; the rest need the user's tap, asked fresh every time. */
internal suspend fun AgentSession.runDevice(a: JSONObject): String {
    val cmd = a.optString("command").trim()
    if (cmd.isEmpty()) return "Error: command is empty."
    val ctx = com.ctodrs.saqrcode.SaqrApp.instance.applicationContext
    val audit = com.ctodrs.saqrcode.services.device.DeviceAuditLog(File(ctx.filesDir, "device-audit.jsonl"))
    val engine = com.ctodrs.saqrcode.services.device.CommandEngine(
        listOf(com.ctodrs.saqrcode.services.device.ShizukuEngine(ctx), com.ctodrs.saqrcode.services.device.LocalShellEngine()), audit,
    ) { command, verdict ->
        val card = ChatItem.Approval(emptyList(),
            action = "$ " + command.take(300) + "\n⚠ " + verdict.risk.name.lowercase() + (if (verdict.reasons.isEmpty()) "" else " · " + verdict.reasons.joinToString(" · ")),
            actionKind = ChatItem.Approval.ActionKind.DEVICE) // v0.2.12: localized title
        items += card
        awaitApproval(card, RunWait.Kind.COMMAND, command.lineSequence().firstOrNull().orEmpty())
    }
    val r = withContext(Dispatchers.IO) { engine.run(cmd, null, a.optLong("timeout_sec", 30).coerceIn(1, 120) * 1000) }
    r.refused?.let { return "The user REJECTED or the engine refused this command: $it. Nothing was run. Do not retry an equivalent command; explain what you need." }
    val body = Redact.text((r.output + (if (r.error.isNotEmpty()) "\n" + r.error else "")).trim(), settings.githubToken).takeLast(8000)
    return "[" + r.engine + " exit " + r.exitCode + (if (r.timedOut) " timed out" else "") + "]\n" + body
}
