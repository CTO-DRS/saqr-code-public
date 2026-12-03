package com.ctodrs.saqrcode.core.agent

import com.ctodrs.saqrcode.core.agent.memory.Lessons
import com.ctodrs.saqrcode.core.agent.memory.MemoryEngine
import com.ctodrs.saqrcode.core.agent.memory.MemorySafety
import com.ctodrs.saqrcode.core.agent.memory.SessionMemory
import com.ctodrs.saqrcode.services.ai.Msg
import com.ctodrs.saqrcode.services.ai.Providers
import com.ctodrs.saqrcode.services.ai.StreamListener

// Memory integration: rolling session summary, memory block and recall, lessons, secret scrubbing.
// Extension functions over [AgentSession]: the session owns the state, this file owns the behaviour.

/**
 * After a finished turn: when the verbatim part of a long session is over the threshold,
 * fold its old turns (plus the previous summary) into a new rolling summary on the cheap
 * compaction model. Any failure leaves the session exactly as it was.
 */
internal suspend fun AgentSession.rollSessionSummary() {
    if (!settings.sessionSummary) return
    val roll = SessionMemory.planRoll(items.toList(), sessionSummary) ?: return
    val (model, routed) = stageModel(FalconRouter.Stage.COMPACTOR, "")
    if (model.isBlank()) return
    val out = runCatching {
        clientFor(model).complete(ContextCompactor.SUMMARY_SYSTEM, listOf(Msg.User(roll.rendered)), emptyList(), object : StreamListener {
            override fun onText(delta: String) {}
        })
    }.getOrNull() ?: return
    val used = out.usage ?: UsageParser.estimate(roll.rendered.length, out.text.length)
    recordUsage(model, used)
    if (routed) recordSavings(model, used)
    val text = MemorySafety.scrub(out.text, *memorySecrets())
    val next = SessionMemory.apply(roll, text) ?: return
    sessionSummary = next
    markDirty()
}

/** Error text for the chat, the model and the audit log, with the user's keys and tokens scrubbed. */
internal fun AgentSession.safeMsg(s: String): String = AuditLog.redact(s, *memorySecrets())

/** The user's configured secrets the memory guard checks every layer against (never stored, never logged). */
internal fun AgentSession.memorySecrets(): Array<String?> =
    (listOf(settings.githubToken) + Providers.all.map { settings.apiKey(it.id) }).toTypedArray()

/** What the relevance retrieval searches with: the request, plus recent error output, plus a role's subtask. */
internal fun AgentSession.recallQuery(extra: String): String = buildString {
    append(currentUser?.text.orEmpty().take(2_000))
    history.asReversed().asSequence().filterIsInstance<Msg.ToolResult>().take(6)
        .filter { LoopDetector.isFailure(it.content) }.forEach { append('\n').append(it.content.take(600)) }
    if (extra.isNotBlank()) append('\n').append(extra.take(2_000))
}

/** The `# MEMORY` block: the whole bank (relevance off, as before) or pinned preferences + top-K; the global layer only when on. */
internal fun AgentSession.memoryBlock(extra: String = ""): String {
    val cfg = MemoryEngine.Config(settings.memoryRelevance, settings.memoryTopK, settings.globalMemory)
    return MemoryEngine.block(memory, globalBank, cfg, if (cfg.relevance) recallQuery(extra) else "")
}

/** SAQR AI phase 6: the running role's private memory block ("" outside the team or when empty). */
internal fun AgentSession.roleMemoryBlock(role: AgentRole): String =
    runCatching { com.ctodrs.saqrcode.core.agent.memory.RoleMemory.block(role, com.ctodrs.saqrcode.core.agent.memory.RoleMemory.bank(projectDir, role)) }.getOrDefault("")

/** SAQR AI phase 6: store the role's ROLE_NOTE lines in its namespace and return the report without them. */
internal fun AgentSession.captureRoleNotes(role: AgentRole, report: String): String =
    runCatching { com.ctodrs.saqrcode.core.agent.memory.RoleMemory.capture(com.ctodrs.saqrcode.core.agent.memory.RoleMemory.bank(projectDir, role), report, *memorySecrets()).first }
        .getOrDefault(report)

/** v0.17: the gate went FAILED → PASSED in this run — store (or reinforce) the error → solution lesson. */
internal fun AgentSession.captureLesson() {
    if (!settings.memoryLessons) return
    val (lint, tests) = gateFail ?: return
    val secrets = memorySecrets()
    val sig = Lessons.signature(lint?.let { MemorySafety.scrub(it, *secrets) }, tests?.let { MemorySafety.scrub(it, *secrets) }) ?: return
    val last = (items.lastOrNull { it is ChatItem.Assistant && it.text.isNotBlank() } as ChatItem.Assistant?)?.text.orEmpty()
    val solution = MemorySafety.scrub(Lessons.solution(fixFiles, last), *secrets)
    if (solution.isBlank()) return
    val (res, dedup) = memory.saveLesson(sig, solution, fixFiles.toList())
    if (res.startsWith("Remembered") || res.startsWith("Lesson")) {
        items += ChatItem.Notice(sig, kind = ChatItem.Notice.Kind.LESSON, count = if (dedup) 1 else 0)
        markDirty()
    }
}
