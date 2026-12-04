package com.ctodrs.saqrcode.core.agent

import com.ctodrs.saqrcode.core.agent.routing.PhoneIntent
import com.ctodrs.saqrcode.core.agent.routing.TurnIntent
import com.ctodrs.saqrcode.services.ai.Msg
import com.ctodrs.saqrcode.services.ai.ToolCall
import com.ctodrs.saqrcode.services.ai.ToolSpec
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

// v0.2.12 assistant manners: question turns stay read-only, existing files are read before they change,
// cards follow the user's language, and failing commands stop instead of escalating.
// Extension functions over [AgentSession]: the session owns the state, this file owns the behaviour.

/** Read-only, SAFE built-ins: what a question turn may use (look things up, never change anything). */
internal val QUESTION_TOOLS: Set<String> = ToolRegistry.builtins.filter { it.readOnly && it.risk == Risk.SAFE }.map { it.name }.toSet()

/** True when this run answers a question or small talk (no plan-first, team, Chief or delegation; read-only tools). */
internal val AgentSession.answerOnly: Boolean get() = turnIntent != TurnIntent.Kind.TASK

/** The tool list for this step: none for small talk or after the brake, read-only for a question, everything otherwise. */
internal fun AgentSession.turnSpecs(): List<ToolSpec> = when {
    brakeEngaged || turnIntent == TurnIntent.Kind.SMALL_TALK -> emptyList()
    turnIntent == TurnIntent.Kind.QUESTION -> ToolRegistry.builtins.filter { it.name in QUESTION_TOOLS }.map { it.spec }
    else -> specs()
}

/** Why [c] may not run this turn, or null. Covers calls the model makes for tools it was not given. */
internal fun AgentSession.guardRefusal(c: ToolCall): String? {
    val asked = currentUser?.text.orEmpty()
    return when {
        brakeEngaged -> RunBrake.STOPPED
        answerOnly && c.name !in QUESTION_TOOLS -> TurnIntent.REFUSAL
        // phone_do and Android pages are for a phone action the user asked for, never for setting up an environment
        c.name == Tools.PHONE_DO && !PhoneIntent.userAsked(asked) -> PhoneIntent.REFUSAL
        c.name == Tools.APP && appSystemPage(c) && !PhoneIntent.userAsked(asked) -> PhoneIntent.REFUSAL
        else -> null
    }
}

private fun appSystemPage(c: ToolCall): Boolean =
    runCatching { JSONObject(c.argsJson).optString("action").trim().lowercase() == "system" }.getOrDefault(false)

/** The language of the user's newest message that has letters. */
internal fun AgentSession.userLang(): UserLanguage.Lang =
    UserLanguage.latest(items.filterIsInstance<ChatItem.User>().map { it.text })

/** An ask_user card in the wrong language goes back to the model once; the second attempt is shown as is. */
internal fun AgentSession.askLanguageProblem(a: JSONObject?): String? {
    if (askLangRetried) return null
    val req = AskUserTool.parse(a) ?: return null
    return AskUserTool.languageProblem(req, userLang())?.also { askLangRetried = true }
}

/** Remember a successful read_file so the file may be edited this session. */
internal fun AgentSession.noteRead(path: String?, out: String) {
    if (out.startsWith("File not found") || out.startsWith("Error") || out.startsWith("File too large")) return
    runCatching { Tools.rel(projectDir, Tools.resolve(projectDir, path)) }.getOrNull()?.let { knownFiles += it }
}

/** Written files are known; deleted ones are not. An applied change is progress: the brake's failure count starts over. */
internal fun AgentSession.noteApplied(changes: Collection<FileChange>) {
    for (ch in changes) if (ch.after == null) knownFiles -= ch.path else knownFiles += ch.path
    if (changes.isNotEmpty()) failedRuns = 0
}

/**
 * run_command behind the brake: browser JS under node and Linux-only programs without Linux are refused
 * (the latter with one localized notice); every result feeds the consecutive-failure count.
 */
internal suspend fun AgentSession.guardedRun(a: JSONObject): Pair<String, AuditEntry.Decision> {
    val cmd = a.optString("command")
    val target = RunBrake.nodeTarget(cmd)
    if (target != null && withContext(Dispatchers.IO) { browserJsFile(target) }) return RunBrake.browserJs(target) to AuditEntry.Decision.BLOCKED
    if (!linux.ready) {
        val program = RunBrake.needsLinux(cmd)
        if (program != null) {
            if (!linuxNoticeShown) {
                linuxNoticeShown = true
                items += ChatItem.Notice(program, kind = ChatItem.Notice.Kind.GUARD, count = ChatItem.Notice.GUARD_LINUX)
            }
            return countRun(RunBrake.linuxMissing(program, settings.cloudEnabled)) to AuditEntry.Decision.BLOCKED
        }
    }
    val (out, d) = runCommandGated(a)
    if (d != AuditEntry.Decision.REJECTED) countRun(out)
    return out to d
}

/** Count a run/install command result (run_command, cloud_run, device_run) toward the brake. Returns [out] unchanged. */
internal fun AgentSession.countRun(out: String): String {
    if (RunBrake.isFailedRun(out)) {
        failedRuns++
        if (failedRuns >= RunBrake.MAX_FAILED_RUNS) brakeEngaged = true
    } else failedRuns = 0
    return out
}

/** Is [path] (relative to the project) browser JavaScript? Missing files are not: the command runs and fails normally. */
internal fun AgentSession.browserJsFile(path: String): Boolean {
    val f = runCatching { Tools.resolve(projectDir, path) }.getOrNull() ?: return false
    if (!f.isFile || f.length() > 1_000_000) return false
    val html = projectDir.walkTopDown().maxDepth(4)
        .onEnter { it.name != "node_modules" && it.name != ".git" && it.name != ".saqr" }
        .filter { it.isFile && (it.extension == "html" || it.extension == "htm") && it.length() < 500_000 }
        .take(40).map { runCatching { it.readText() }.getOrDefault("") }
    return RunBrake.isBrowserJs(runCatching { f.readText() }.getOrDefault(""), RunBrake.loadedBy(f.name, html))
}

/** After the brake engaged: ask once for a tool-less summary (true = take that step), or end the run (false). */
internal fun AgentSession.brakeStep(): Boolean {
    if (brakeNoted) return false
    brakeNoted = true
    items += ChatItem.Notice("", kind = ChatItem.Notice.Kind.GUARD, count = ChatItem.Notice.GUARD_BRAKE)
    history += Msg.User(RunBrake.STOP_NOTE)
    markDirty()
    return true
}
