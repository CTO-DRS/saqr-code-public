package com.ctodrs.saqrcode.core.agent

import com.ctodrs.saqrcode.services.ai.Providers
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// Per-run bookkeeping: task journal, run stats/cost/tokens, audit log, usage and savings ledgers.
// Extension functions over [AgentSession]: the session owns the state, this file owns the behaviour.

/** A new task for this run — or, on resume, the cut-off task with its plan, step and spend. */
internal fun AgentSession.beginTask(resume: Boolean) {
    failPrints.clear(); stepOk.clear(); turnTouched.clear(); gateRounds = 0; verification = null
    turnUsage.clear(); costWarned = false; waitMs = 0L; runCommands = 0
    roleUsage.clear(); teamGraph = null; chiefSolo = false; currentRole = null; roleChanges = null; runSkills = null
    gateFail = null; fixFiles.clear(); capHit = SpendCap.Hit.NONE; routeProviders.clear(); lastRouteNotice = ""
    // v0.2.12: classify the request once per run; the brake and the language retry start over
    turnIntent = currentUser?.let { com.ctodrs.saqrcode.core.agent.routing.TurnIntent.classify(it.text, it.images.isNotEmpty()) }
        ?: com.ctodrs.saqrcode.core.agent.routing.TurnIntent.Kind.TASK
    failedRuns = 0; brakeEngaged = false; brakeNoted = false; linuxNoticeShown = false; askLangRetried = false
    val now = System.currentTimeMillis()
    runStartedAt = now
    val restored = if (resume && settings.taskJournal) runCatching { tasks.latestResumable(sessionId) }.getOrNull() else null
    if (restored != null) {
        task = restored.copy(status = TaskState.Status.RUNNING, updatedAt = now)
        if (plan.isEmpty() && restored.plan.isNotEmpty()) plan.addAll(restored.plan)
        activeBefore = restored.activeMs
        stepBase = restored.step.coerceAtLeast(0)
        tokensBefore = Usage(restored.tokensIn, restored.tokensOut)
        costBefore = restored.costUsd
        teamGraph = restored.team
    } else {
        task = TaskState(TaskStateCodec.newId(now), sessionId, goal = currentUser?.text.orEmpty().take(2000), startedAt = now)
        activeBefore = 0L; stepBase = 0; tokensBefore = Usage.ZERO; costBefore = null
    }
    runSteps = stepBase
    persistTask(TaskState.Status.RUNNING)
}

/** Active run time: this segment minus the time spent waiting on the user, plus earlier segments. */
internal fun AgentSession.activeMs(): Long = activeBefore + (System.currentTimeMillis() - runStartedAt - waitMs).coerceAtLeast(0)

/** v0.1.10: the completion-report numbers of this run (earlier resume segments included). */
internal fun AgentSession.runStats(): RunStats {
    val u = runTokens()
    return RunStats(activeMs(), runSteps, turnTouched.size, runCommands, u.total, u.estimated, runCost())
}

/** Priced spend of this run (earlier segments included); null when no price is known. */
internal fun AgentSession.runCost(): Double? {
    val now: Double? = if (turnUsage.isEmpty()) 0.0 else PriceTable.cost(turnUsage.toMap(), settings.prices())
    return if (now == null) costBefore else (costBefore ?: 0.0) + now
}

internal fun AgentSession.runTokens(): Usage = turnUsage.values.fold(tokensBefore) { a, u -> a + u }

/** Writes the task file (off the main thread, in order). Silent on failure — it never blocks a run. */
internal fun AgentSession.persistTask(status: TaskState.Status, note: String? = null) {
    if (!settings.taskJournal) return
    val cur = task ?: return
    val tok = runTokens()
    val next = cur.copy(
        plan = plan.toList(), step = step.coerceAtLeast(cur.step), updatedAt = System.currentTimeMillis(),
        activeMs = activeMs(), tokensIn = tok.input, tokensOut = tok.output, costUsd = runCost(),
        status = status, note = note ?: cur.note, team = teamGraph ?: cur.team,
    )
    task = next
    scope.launch { withContext(io) { runCatching { tasks.save(next) } } }
}

internal fun AgentSession.endTask(outcome: RunOutcome) {
    val status = when (outcome.kind) {
        RunOutcome.Kind.DONE -> TaskState.Status.DONE
        RunOutcome.Kind.ERROR -> TaskState.Status.FAILED
        RunOutcome.Kind.STOPPED, RunOutcome.Kind.STEP_LIMIT, RunOutcome.Kind.BUDGET -> TaskState.Status.STOPPED
    }
    val note = listOfNotNull(
        outcome.kind.name.lowercase(),
        outcome.verification?.let { CompletionGate.summaryLine(it) },
    ).joinToString(" · ")
    persistTask(status, note)
}

/** One audit line per tool call (redacted; rotated at 1 MB). */
internal fun AgentSession.audit(tool: String, risk: Risk, decision: AuditEntry.Decision, ok: Boolean, ms: Long, summary: String, role: String? = currentRole?.id) {
    if (!settings.auditLog) return
    val e = AuditEntry(System.currentTimeMillis(), tool, risk, decision, ok, ms, summary, role)
    val secrets = arrayOf(settings.githubToken, settings.apiKey(settings.activeProvider))
    scope.launch { withContext(io) { runCatching { AuditLog.append(auditFile, e, *secrets) } } }
}

/** Record one model call's usage in this session and in the persistent ledger. */
internal suspend fun AgentSession.recordUsage(model: String, u: Usage, role: AgentRole? = currentRole) {
    turnUsage[model] = (turnUsage[model] ?: Usage.ZERO) + u
    // v0.16: per-role spend in Chief mode
    if (role != null) roleUsage.getOrPut(role) { HashMap() }.let { it[model] = (it[model] ?: Usage.ZERO) + u }
    sessionUsage[model] = (sessionUsage[model] ?: Usage.ZERO) + u
    withContext(Dispatchers.IO) { runCatching { ledger.record(model, u) } }
    usageVersion++
}

/** v0.13.2: price one routed call at its model (actual) and at the coder's price (baseline). */
internal suspend fun AgentSession.recordSavings(model: String, u: Usage) {
    val def = Providers.byId(settings.activeProvider)
    val coderModel = settings.config(def.id).model
    val m = FalconRouter.meter(listOf(FalconRouter.RoutedCall(model, u)), coderModel, settings.prices()) ?: return
    withContext(Dispatchers.IO) { runCatching { savings.record(m.first, m.second) } }
}
