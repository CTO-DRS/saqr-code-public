package com.ctodrs.saqrcode.core.agent

import com.ctodrs.saqrcode.core.agent.memory.Lessons
import com.ctodrs.saqrcode.services.ai.Msg
import com.ctodrs.saqrcode.services.ai.StreamListener
import com.ctodrs.saqrcode.services.git.Redact
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject

// Chief mode role runners: worker loop, read-only reader loop, verdict (review) call.
// Extension functions over [AgentSession]: the session owns the state, this file owns the behaviour.

/**
 * A WORKER role: the regular agent loop on a scoped history (goal + subtask + dependency
 * reports), with the role's tool subset, its step cap and its own loop guard. Approvals,
 * checkpoints, the command policy and the audit log work exactly as in a classic run.
 */
internal suspend fun AgentSession.workerLoop(t: Subtask, context: String, arabic: Boolean): WorkResult {
    val role = t.role
    val (rl, rm, routed) = roleClient(role)
    val saved = ArrayList(history)
    // v0.17: the Debugger sees lessons from earlier fixes that match the error it was handed
    val lessons = if (role == AgentRole.DEBUGGER && settings.memoryLessons) Lessons.section(Lessons.matching(memory, context)) else ""
    history.clear(); history += Msg.User(context + lessons)
    val prevRole = currentRole
    currentRole = role
    val changes = ArrayList<FileChange>()
    roleChanges = changes
    // LoopDetector per role: every role starts with fresh evidence
    loopPrints.clear(); failPrints.clear(); stepOk.clear(); loopNudged = false
    var last = ""
    var steps = 0
    try {
        while (true) {
            if (budgetHit() != Budgets.Hit.NONE) return WorkResult(false, last, changes.toList(), "budget", stop = true)
            if (steps >= role.maxSteps) return WorkResult(false, last, changes.toList(), "reached the ${role.nameEn} step cap (${role.maxSteps})")
            trimHistory()
            steps++; runSteps++
            this.step = runSteps
            persistTask(TaskState.Status.RUNNING)
            hooks.onActivity(projectName, step, RunActivity.THINKING)
            val bubble = ChatItem.Assistant()
            items += bubble
            val roleMcp = if (role.mcp) mcpSpecs else emptyList()
            val sys = withContext(Dispatchers.IO) {
                SystemPrompt.build(projectDir, touched, linux.ready, false, roleMcp.map { it.name },
                    memory = memoryBlock(context) + roleMemoryBlock(role).let { if (it.isEmpty()) "" else "\n\n$it" }, untrusted = settings.untrustedMarking, riskyApproval = settings.confirmRiskyCommands,
                    skills = skillSection(role), learning = settings.learningMode) +
                    AgentRoles.systemSection(role, arabic)
            }
            val inputChars = sys.length + history.sumOf { size(it) }
            contextTokens = (inputChars / 3.6).toInt()
            val (turn, usedModel) = completeStep(rl, rm, sys, ImagePruner.prune(history), AgentRoles.specs(role, mcpSpecs), bubble)
            val used = turn.usage ?: UsageParser.estimate(inputChars, turn.text.length + turn.toolCalls.sumOf { it.argsJson.length + it.name.length })
            recordUsage(usedModel, used, role)
            if (routed && usedModel == rm) recordSavings(usedModel, used)
            bubble.text = turn.text
            bubble.calls = turn.toolCalls
            bubble.streaming = false
            if (turn.text.isNotBlank()) last = turn.text
            history += Msg.Assistant(turn.text, turn.toolCalls)
            markDirty()
            if (turn.toolCalls.isEmpty()) return WorkResult(true, captureRoleNotes(role, last.ifBlank { "(no report)" }), changes.toList())
            executeTools(turn.toolCalls, bubble)
            // v0.2.12 escalation brake: a role whose commands keep failing hands back instead of escalating
            if (brakeEngaged) {
                if (!brakeNoted) { brakeNoted = true; items += ChatItem.Notice("", kind = ChatItem.Notice.Kind.GUARD, count = ChatItem.Notice.GUARD_BRAKE) }
                return WorkResult(false, last, changes.toList(), "stopped after repeated command failures", stop = true)
            }
            loopPrints += LoopDetector.fingerprint(turn.toolCalls)
            if (loopPrints.size > LoopDetector.WINDOW) loopPrints.removeAt(0)
            val loop = LoopDetector.detect(loopPrints, failPrints, stepOk, settings.smartLoopGuard)
            if (loop != null) {
                if (!loopNudged) {
                    loopNudged = true
                    history += Msg.User(LoopDetector.nudge(loop))
                    if (loop == LoopDetector.Kind.REPEATED_FAILURE || loop == LoopDetector.Kind.NO_PROGRESS) { failPrints.clear(); stepOk.clear() }
                } else {
                    items += ChatItem.Notice(loop.name, kind = ChatItem.Notice.Kind.LOOP)
                    return WorkResult(false, last, changes.toList(), "loop guard stopped the ${role.nameEn} (${loop.name.lowercase()})")
                }
            }
        }
    } finally {
        history.clear(); history.addAll(saved)
        currentRole = prevRole
        roleChanges = null
    }
}

/**
 * A READER role (Research, Architect): an isolated read-only loop on its own small history.
 * Only read-only SAFE tools ever run, so two readers may share the phone side by side
 * (teamMaxConcurrent = 2). Its own loop guard; at its step cap it is asked for its report.
 */
internal suspend fun AgentSession.readerLoop(t: Subtask, context: String, arabic: Boolean): WorkResult {
    val role = t.role
    val (rl, rm, routed) = roleClient(role)
    val h = arrayListOf<Msg>(Msg.User(context))
    val specs = ToolRegistry.specs(emptyList()).filter { AgentRoles.readerAllows(role, it.name) }
    val prints = ArrayList<String>(); val fails = ArrayList<String>(); val oks = ArrayList<Boolean>()
    var nudged = false
    var last = ""
    var steps = 0
    while (true) {
        if (budgetHit() != Budgets.Hit.NONE) return WorkResult(false, last, failure = "budget", stop = true)
        val finalCall = steps >= role.maxSteps
        if (finalCall) h += Msg.User("Step limit reached: write your report to the Chief now, without tools.")
        steps++; runSteps++
        this.step = runSteps
        persistTask(TaskState.Status.RUNNING)
        hooks.onActivity(projectName, step, RunActivity.THINKING)
        val bubble = ChatItem.Assistant()
        items += bubble
        val sys = withContext(Dispatchers.IO) {
            SystemPrompt.build(projectDir, touched, linux.ready, false, emptyList(), memory = memoryBlock(context) + roleMemoryBlock(role).let { if (it.isEmpty()) "" else "\n\n$it" },
                untrusted = settings.untrustedMarking, riskyApproval = false, skills = skillSection(role)) + AgentRoles.systemSection(role, arabic)
        }
        val (turn, usedModel) = completeStep(rl, rm, sys, h, if (finalCall) emptyList() else specs, bubble)
        val used = turn.usage ?: UsageParser.estimate(sys.length + h.sumOf { size(it) }, turn.text.length + turn.toolCalls.sumOf { it.argsJson.length })
        recordUsage(usedModel, used, role)
        if (routed && usedModel == rm) recordSavings(usedModel, used)
        bubble.text = turn.text; bubble.calls = turn.toolCalls; bubble.streaming = false
        if (turn.text.isNotBlank()) last = turn.text
        h += Msg.Assistant(turn.text, turn.toolCalls)
        markDirty()
        if (turn.toolCalls.isEmpty() || finalCall) {
            return if (last.isNotBlank()) WorkResult(true, captureRoleNotes(role, last)) else WorkResult(false, last, failure = "no report from the ${role.nameEn}")
        }
        val results = object : HashMap<String, String>() {
            override fun put(key: String, value: String): String? { bubble.results[key] = value; return super.put(key, value) }
        }
        val allowed = turn.toolCalls.filter { AgentRoles.readerAllows(role, it.name) }
        turn.toolCalls.filter { it !in allowed }.forEach { c ->
            results[c.id] = AgentRoles.refusal(role, c.name)
            audit(c.name, ToolRegistry.riskOf(c.name, mcpSpecs) ?: Risk.HIGH, AuditEntry.Decision.BLOCKED, false, 0, "not allowed for role ${role.id}", role.id)
        }
        if (allowed.isNotEmpty()) {
            val parsed = allowed.map { c -> c to (runCatching { JSONObject(c.argsJson) }.getOrNull() ?: JSONObject()) }
            val rows = parsed.map { (c, a) -> ChatItem.Tool(c.name, Tools.summarizeArgs(c.name, a), c.id).also { items += it } }
            val outs = ParallelPlan.mapBounded(parsed) { (c, a) ->
                try { timedReadOnly(c.name, a, ToolRegistry.get(c.name)!!) }
                catch (e: CancellationException) { throw e }
                catch (e: Exception) { "Error: " + Redact.text(e.message ?: e.toString(), settings.githubToken) }
            }
            parsed.forEachIndexed { i, (c, a) -> finishRow(rows[i], c, a, outs[i], Risk.SAFE, AuditEntry.Decision.AUTO, results, role.id) }
        }
        for (c in turn.toolCalls) h += Msg.ToolResult(c.id, c.name, results[c.id] ?: "Error: not executed")
        // the reader's own loop guard
        oks += turn.toolCalls.any { c -> results[c.id]?.let { !LoopDetector.isFailure(it) } == true }
        while (oks.size > LoopDetector.FAILURE_WINDOW) oks.removeAt(0)
        turn.toolCalls.forEach { c -> results[c.id]?.takeIf { LoopDetector.isFailure(it) }?.let { fails += LoopDetector.failurePrint(c, it) } }
        while (fails.size > LoopDetector.FAILURE_WINDOW) fails.removeAt(0)
        prints += LoopDetector.fingerprint(turn.toolCalls)
        if (prints.size > LoopDetector.WINDOW) prints.removeAt(0)
        val loop = LoopDetector.detect(prints, fails, oks, settings.smartLoopGuard)
        if (loop != null) {
            if (!nudged) { nudged = true; h += Msg.User(LoopDetector.nudge(loop)); fails.clear(); oks.clear() }
            else {
                items += ChatItem.Notice(loop.name, kind = ChatItem.Notice.Kind.LOOP)
                return WorkResult(false, last, failure = "loop guard stopped the ${role.nameEn} (${loop.name.lowercase()})")
            }
        }
    }
}

/** A VERDICT role (Reviewer, Security): one strict-JSON review of the team's diff, on the review tier's model. */
internal suspend fun AgentSession.verdictCall(t: Subtask, context: String, diff: String): Reviewer.Report? {
    val role = t.role
    val (rl, m, routed) = roleClient(role)
    hooks.onActivity(projectName, step, RunActivity.forTool("review", role.id))
    val card = ChatItem.Review(m)
    items += card
    markDirty()
    val checks = if (role == AgentRole.REVIEWER && settings.reviewAutoTests) collectChecks() else null
    val sys = Reviewer.SYSTEM + "\n\n# Your focus as the ${role.nameEn} (${role.nameAr})\n" + role.prompt + skillSection(role)
    val req = Reviewer.buildRequest(currentUser?.text ?: "", diff, checks) + "\n\n## Team context\n" + context.take(3_000)
    val out = runCatching {
        rl.complete(sys, listOf(Msg.User(req)), emptyList(), object : StreamListener { override fun onText(delta: String) {} })
    }
    val turn = out.getOrNull()
    if (turn == null) {
        val e = out.exceptionOrNull()
        if (e is CancellationException) throw e
        card.finish(null); markDirty()
        return null
    }
    val used = turn.usage ?: UsageParser.estimate(req.length + sys.length, turn.text.length)
    recordUsage(m, used, role)
    reviewUsage[m] = (reviewUsage[m] ?: Usage.ZERO) + used
    if (routed) recordSavings(m, used)
    val report = Reviewer.parse(turn.text)
    card.finish(report)
    markDirty()
    return report
}
