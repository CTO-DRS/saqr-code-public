package com.ctodrs.saqrcode.core.agent

import com.ctodrs.saqrcode.core.agent.memory.MemoryEngine
import com.ctodrs.saqrcode.services.ai.ToolSpec
import com.ctodrs.saqrcode.services.mcp.Mcp
import com.ctodrs.saqrcode.services.web.WebTools
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject

// Tool execution: read-only tools with timeouts, the general tool runner, plan updates, gated commands, lint and tests.
// Extension functions over [AgentSession]: the session owns the state, this file owns the behaviour.

/**
 * v0.15: a read-only SAFE tool under its registry timeout (retried on timeout when the
 * registry allows). Local file/search/git reads are interruptible; web tools also keep
 * their own network timeouts.
 */
internal suspend fun AgentSession.timedReadOnly(name: String, a: JSONObject, def: ToolDef): String {
    var attempt = 0
    while (true) {
        val out = withTimeoutOrNull(def.timeoutSec * 1000L) { readOnlyTool(name, a) }
        if (out != null) return out
        if (attempt >= def.maxRetries) return "Error: $name timed out after ${def.timeoutSec}s."
        attempt++
    }
}

internal suspend fun AgentSession.readOnlyTool(name: String, a: JSONObject): String {
    DesertMode.cloudTool(name)?.let { f -> if (DesertState.active) return DesertMode.toolMessage(f) }
    return when (name) {
        Tools.WEB_SEARCH -> WebTools.search(a.optString("query"), a.optInt("max_results", 6))
        Tools.WEB_FETCH -> WebTools.fetch(a.optString("url"), a.optInt("max_chars", 8_000))
        else -> runInterruptible(Dispatchers.IO) { readLocal(name, a) }
    }
}

/** The blocking local read-only tools (files, search, symbol index, git status/diff/log). */
internal fun AgentSession.readLocal(name: String, a: JSONObject): String = when (name) {
    Tools.LIST -> Tools.listFiles(projectDir, a.optString("path", "."), a.optBoolean("recursive", true))
    Tools.READ -> Tools.readFile(projectDir, a.optString("path"),
        a.optInt("start_line", 0).takeIf { it > 0 }, a.optInt("end_line", 0).takeIf { it > 0 }).also { noteRead(a.optString("path"), it) }
    Tools.SEARCH -> Tools.search(projectDir, a.optString("query"), a.optBoolean("regex"), a.optString("path", "."))
    Tools.PROJECT_SEARCH -> projectIndex.render(a.optString("query"))
    in Tools.GIT -> GitTools.run(name, a, projectDir, git, settings.gitName, settings.gitEmail)
    else -> ToolRegistry.unknownToolMessage(name)
}

/**
 * v0.15 tiered command policy: the SafetyPolicy blocklist still refuses outright (inside
 * [runTool]); a HIGH-risk command waits for the user's yes on an approval card when
 * `confirmRiskyCommands` is on. Only the user's tap completes that card — the model has
 * no tool that can approve anything.
 */
/** v0.1.96: app_control with an approval card for anything that changes the app or leaves it. */
internal suspend fun AgentSession.appControlGated(a: JSONObject): String {
    val target = hooks.appTarget ?: return "Error: app control is not available here."
    if (AppControl.needsApproval(a)) {
        val ar = java.util.Locale.getDefault().language == "ar"
        val desc = AppControl.describe(a, ar)
        val card = ChatItem.Approval(emptyList(), action = desc, actionKind = ChatItem.Approval.ActionKind.APP)
        items += card
        if (!awaitApproval(card, RunWait.Kind.COMMAND, desc)) return "The user REJECTED this app change. Nothing was changed; do not retry it. Ask what they would like instead."
    }
    return withContext(Dispatchers.IO) { AppControl.handle(a, target) }
}

internal suspend fun AgentSession.runCommandGated(a: JSONObject): Pair<String, AuditEntry.Decision> {
    val cmd = a.optString("command")
    OwnerGuard.checkCommand(projectDir, cmd, settings.githubUser)?.let { return it to AuditEntry.Decision.BLOCKED }
    if (settings.confirmRiskyCommands) {
        val risk = CommandPolicy.assess(cmd)
        if (risk.needsApproval) {
            val card = ChatItem.Approval(emptyList(), action = CommandPolicy.describe(cmd, risk), actionKind = ChatItem.Approval.ActionKind.COMMAND)
            items += card
            val ok = awaitApproval(card, RunWait.Kind.COMMAND, cmd.lineSequence().firstOrNull().orEmpty())
            if (!ok) return ("The user REJECTED this high-risk command (" + risk.reasons.joinToString("; ") + "). Nothing was run. " +
                "Do not retry it or an equivalent command; explain what you need or ask the user.") to AuditEntry.Decision.REJECTED
            return runTool(Tools.RUN, a) to AuditEntry.Decision.APPROVED
        }
    }
    return runTool(Tools.RUN, a) to AuditEntry.Decision.AUTO
}

internal suspend fun AgentSession.runTool(name: String, a: JSONObject): String = withContext(Dispatchers.IO) {
    // v0.13.5 desert mode: cloud-bound tools refuse clearly mid-turn (the turn may have started online);
    // local tools — files, terminal, memory, index, local git, lint/tests — keep working untouched.
    DesertMode.cloudTool(name)?.let { f -> if (DesertState.active) return@withContext DesertMode.toolMessage(f) }
    // v0.15: only registered tools (built-ins + this turn's MCP tools) ever run
    if (ToolRegistry.resolve(name, mcpSpecs) == null) return@withContext ToolRegistry.unknownToolMessage(name)
    when {
        name.startsWith(Mcp.PREFIX) -> runMcpTool(name, a)
        name in Tools.GIT -> GitTools.run(name, a, projectDir, git, settings.gitName, settings.gitEmail)
        name == Tools.LIST -> Tools.listFiles(projectDir, a.optString("path", "."), a.optBoolean("recursive", true))
        name == Tools.READ -> Tools.readFile(projectDir, a.optString("path"),
            a.optInt("start_line", 0).takeIf { it > 0 }, a.optInt("end_line", 0).takeIf { it > 0 }).also { noteRead(a.optString("path"), it) }
        name == Tools.SEARCH -> Tools.search(projectDir, a.optString("query"), a.optBoolean("regex"), a.optString("path", "."))
        name == Tools.PROJECT_SEARCH -> projectIndex.render(a.optString("query"))
        name == Tools.RUN -> {
            val cmd = a.optString("command")
            val v = SafetyPolicy.check(cmd)
            if (!v.allowed) "Blocked by safety policy: ${v.reason}. Do not retry this command."
            else {
                val r = linux.exec(projectDir, cmd, a.optLong("timeout_sec", 120).coerceIn(5, 600))
                buildString {
                    append(if (r.timedOut) "[timed out]\n" else "[exit ${r.exitCode}]\n")
                    append(r.output.ifBlank { "(no output)" })
                }
            }
        }
        name == Tools.WEB_SEARCH -> WebTools.search(a.optString("query"), a.optInt("max_results", 6))
        name == Tools.WEB_FETCH -> WebTools.fetch(a.optString("url"), a.optInt("max_chars", 8_000))
        name == Tools.LINT -> lintProject()
        name == Tools.TESTS -> runProjectTests()
        name == Tools.RELEASE_CHECK -> {
            val gradle = listOf("app/build.gradle.kts", "build.gradle.kts").map { File(projectDir, it) }.firstOrNull { it.isFile }?.readText().orEmpty()
            val log = File(projectDir, "CHANGELOG.md").takeIf { it.isFile }?.readText()
            val secrets = projectDir.walkTopDown().maxDepth(4).filter { it.isFile && ReleaseCheck.looksSecret(it.name) }.map { it.relativeTo(projectDir).path }.take(10).toList()
            ReleaseCheck.describe(ReleaseCheck.check(gradle, log, null, secrets))
        }
        // v0.17: typed entries, file refs and the (opt-in) global layer; every layer refuses secrets
        name == Tools.MEMORY_SAVE -> MemoryEngine.save(a, memory, globalBank, settings.globalMemory, *memorySecrets())
        name == Tools.MEMORY_FORGET -> MemoryEngine.forget(a, memory, globalBank, settings.globalMemory)
        // v0.1.94: the agent controls the app itself (safe settings + navigation)
        name == Tools.APP -> hooks.appTarget?.let { AppControl.handle(a, it) } ?: "Error: app control is not available here."
        // v0.1.92: finished documents (HTML page or A4 PDF) from Markdown
        name == Tools.DOCUMENT -> makeDocument(a)
        // v0.1.92: the agent's real browser (a headless WebView owned by the app)
        name == Tools.BROWSER -> hooks.browse(a) ?: "Error: the browser is not available here."
        // v0.1.92: scheduled tasks run later in this project's chat
        name == Tools.SCHEDULE -> hooks.schedules?.let { Schedules.handle(a, projectName, it, System.currentTimeMillis(), hooks::armSchedule) }
            ?: "Error: scheduling is not available here."
        else -> "Error: unknown tool $name"
    }
}

/** The tool list the model sees: built-ins plus the MCP tools discovered this turn (v0.15: via the registry, same content). */
internal fun AgentSession.specs(): List<ToolSpec> = ToolRegistry.specs(mcpSpecs)

internal fun AgentSession.updatePlan(a: JSONObject?): String {
    val arr = a?.optJSONArray("items") ?: return "Error: `items` array is required."
    val next = (0 until arr.length()).mapNotNull { i ->
        val o = arr.optJSONObject(i) ?: return@mapNotNull null
        val title = o.optString("title").trim().ifEmpty { return@mapNotNull null }
        val st = o.optString("status", "pending").let { if (it in setOf("pending", "in_progress", "done")) it else "pending" }
        PlanItem(title.take(160), st)
    }.take(20)
    plan.clear(); plan.addAll(next)
    markDirty()
    return "Plan updated (${next.count { it.done }}/${next.size} done)."
}

/** v0.7: terminal lint checks + pure JSON/HTML checks, formatted as one report. */
internal suspend fun AgentSession.lintProject(): String {
    val cmds = ProjectChecks.lintCommands(projectDir)
    val outputs = ArrayList<Pair<String, String>>()
    for ((kind, cmd) in cmds) {
        val r = linux.exec(projectDir, cmd, 240)
        var out = r.output
        if (Regex("""(not found|command not found)""").containsMatchIn(out)) {
            // v0.2.12: without Linux there is nothing to install into — say so instead of suggesting apk
            out += if (linux.ready) "\nHint: install the tool first (e.g. `apk add nodejs` or `apk add python3`)."
                else "\nHint: the Linux environment is not installed, so this check cannot run. Do not try to install anything; tell the user they can install Linux from the Terminal tab."
        }
        outputs += kind to out
    }
    val pure = ProjectChecks.jsonIssues(projectDir) + ProjectChecks.htmlIssues(projectDir)
    return ProjectChecks.formatLint(outputs, pure)
}

/** v0.7: detect and run the project's tests (npm test / pytest / unittest). */
internal suspend fun AgentSession.runProjectTests(timeoutSec: Long = 300): String {
    val runners = ProjectChecks.detectTests(projectDir)
    if (runners.isEmpty()) {
        return "No test runner detected (no package.json test script, no pytest layout, no *_test.py files). Offer to write tests for this project."
    }
    val r = runners.first()
    val res = linux.exec(projectDir, r.command, timeoutSec)
    return buildString {
        appendLine("Runner: ${r.label} (${r.command})")
        append(if (res.timedOut) "[timed out]\n" else "[exit ${res.exitCode}]\n")
        append(res.output.ifBlank { "(no output)" })
    }
}

/** v0.1.92 `make_document`: Markdown → styled HTML, or that page printed to an A4 PDF. */
internal suspend fun AgentSession.makeDocument(a: JSONObject): String {
    val path = a.optString("path").trim()
    val ext = path.substringAfterLast('.', "").lowercase()
    if (ext != "html" && ext != "htm" && ext != "pdf") return "Error: path must end with .html or .pdf."
    val out = runCatching { Tools.resolve(projectDir, path) }.getOrElse { return "Error: " + it.message }
    if (out.exists() && !a.optBoolean("overwrite")) return "Error: ${Tools.rel(projectDir, out)} already exists; pass overwrite=true to replace it."
    val content = a.optString("content")
    if (content.isBlank()) return "Error: content is empty."
    val html = com.ctodrs.saqrcode.services.web.DocRender.page(a.optString("title").ifBlank { out.nameWithoutExtension }, content)
    return if (ext == "pdf") {
        hooks.printPdf(html, out) ?: "Error: PDF printing is not available here; make an .html page instead."
    } else {
        out.parentFile?.mkdirs(); out.writeText(html)
        "Wrote ${Tools.rel(projectDir, out)} (${html.length / 1024 + 1} KB). The user can open it in the web preview."
    }
}
