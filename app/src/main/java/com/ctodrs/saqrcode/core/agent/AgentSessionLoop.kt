package com.ctodrs.saqrcode.core.agent

import com.ctodrs.saqrcode.core.agent.AgentSession.Companion.SYSTEM_PROMPT_TOKENS
import com.ctodrs.saqrcode.core.agent.memory.Lessons
import com.ctodrs.saqrcode.services.ai.Msg
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// The single-agent loop (classic and team mode) and the v0.15 completion gate.
// Extension functions over [AgentSession]: the session owns the state, this file owns the behaviour.

internal suspend fun AgentSession.loop(): RunOutcome {
    var (llm, model) = client()
    // v0.17 spend caps: a run never starts (or continues) past the user's daily/monthly cap
    loadCapBase()
    if (spendCapHit() != SpendCap.Hit.NONE) return capStop(NotifText.summary(""))
    // v0.17 smart router: the coder stays the user's model unless it lacks what this turn needs (images, context size)
    if (settings.smartRouter) {
        val needsVision = (history.lastOrNull { it is Msg.User } as Msg.User?)?.images?.isNotEmpty() == true
        val ctx = (history.sumOf { size(it) } / 3.6).toInt() + SYSTEM_PROMPT_TOKENS
        val d = smartRoute(ModelTier.STRONG, "coder", needsVision, ctx)
        if (d.routed) { llm = clientFor(d.target.model); model = d.target.model }
    }
    // v0.18: installed skills named by the user (or, opt-in, the most relevant ones) join this run
    attachSkills(currentUser?.text.orEmpty())
    // v0.2.12: a question or small talk is answered, not planned, staffed or acted on
    val answer = answerOnly
    // v0.1.9 plan mode: show the plan and wait for the user's edit/approval before any work
    if (settings.planFirst && stepBase == 0 && !answer && !planReview(model)) {
        items += ChatItem.Notice("⏹", kind = ChatItem.Notice.Kind.STOPPED)
        return RunOutcome(RunOutcome.Kind.STOPPED)
    }
    // v0.16 Chief mode: the Chief staffs the request with the minimum set of roles
    if (settings.agentMode == "team" && settings.chiefMode && !chiefSolo && !answer) return chiefLoop(llm, model)
    val team = settings.agentMode == "team" && !chiefSolo && !answer
    var lastText = ""
    // v0.8 team mode: plan first (cheap model), then code; MCP tools connect once per turn
    if (team && stepBase == 0) runPlanner()
    refreshMcpTools()
    // v0.15 budgets: steps (default 40 = the old MAX_STEPS), optional active minutes and priced cost
    val limits = settings.budgets()
    val maxSteps = Budgets.clampSteps(limits.maxSteps)
    var stepIdx = stepBase
    while (true) {
        if (spendCapHit() != SpendCap.Hit.NONE) return capStop(NotifText.summary(lastText))
        val hit = Budgets.check(limits, stepIdx, activeMs(), runCost())
        when (hit) {
            Budgets.Hit.STEPS -> {
                items += ChatItem.Notice("Step limit reached ($maxSteps). Send a message to continue.", kind = ChatItem.Notice.Kind.STEP_LIMIT)
                return RunOutcome(RunOutcome.Kind.STEP_LIMIT, NotifText.summary(lastText), verification)
            }
            Budgets.Hit.TIME, Budgets.Hit.COST -> {
                val which = if (hit == Budgets.Hit.TIME) "time" else "cost"
                items += ChatItem.Notice(which, kind = ChatItem.Notice.Kind.BUDGET)
                return RunOutcome(RunOutcome.Kind.BUDGET, NotifText.summary(lastText), verification)
            }
            Budgets.Hit.NONE -> {}
        }
        if (!costWarned && Budgets.costUnenforceable(limits, runCost(), runTokens().total)) {
            costWarned = true
            items += ChatItem.Notice("The cost limit can't be enforced: no price is known for ${turnUsage.keys.joinToString(", ")}. Add one in Usage & budget.",
                kind = ChatItem.Notice.Kind.WARNING)
        }
        trimHistory()
        this.step = stepIdx + 1
        stepIdx++
        runSteps = stepIdx
        persistTask(TaskState.Status.RUNNING)
        hooks.onActivity(projectName, step, RunActivity.THINKING)
        val bubble = ChatItem.Assistant()
        items += bubble
        val sys = withContext(Dispatchers.IO) {
            SystemPrompt.build(projectDir, touched, linux.ready, team, mcpSpecs.map { it.name },
                memory = memoryBlock(), untrusted = settings.untrustedMarking, riskyApproval = settings.confirmRiskyCommands,
                skills = skillSection(null), learning = settings.learningMode)
        }
        val inputChars = sys.length + history.sumOf { size(it) }
        contextTokens = (inputChars / 3.6).toInt()
        // only the newest image turns carry their pixels; older ones say "[image omitted]"
        val (turn, usedModel) = completeStep(llm, model, sys, ImagePruner.prune(history), turnSpecs(), bubble)
        val used = turn.usage ?: UsageParser.estimate(inputChars, turn.text.length + turn.toolCalls.sumOf { it.argsJson.length + it.name.length })
        if (!used.estimated && used.input > 0) contextTokens = used.input.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
        recordUsage(usedModel, used)
        bubble.usage = used
        bubble.costUsd = PriceTable.cost(usedModel, used, settings.prices())
        // make sure the bubble shows the final text even if a delta launch is pending
        bubble.text = turn.text
        bubble.calls = turn.toolCalls
        bubble.streaming = false
        if (turn.text.isNotBlank()) lastText = turn.text
        history += Msg.Assistant(turn.text, turn.toolCalls)
        markDirty()
        if (turn.toolCalls.isEmpty()) {
            // v0.2.12: after the brake the summary is the end of the run (no completion-gate rounds)
            if (brakeEngaged) return RunOutcome(RunOutcome.Kind.STOPPED, NotifText.summary(lastText), verification)
            // v0.15 completion gate: a run that changed files is checked before it may finish
            if (completionGate()) continue
            return RunOutcome(RunOutcome.Kind.DONE, NotifText.summary(lastText), verification)
        }
        executeTools(turn.toolCalls, bubble)

        // v0.2.12 escalation brake: repeated command failures end the run after one tool-less summary step
        if (brakeEngaged) {
            if (brakeStep()) continue
            return RunOutcome(RunOutcome.Kind.STOPPED, NotifText.summary(lastText), verification)
        }

        // v0.7: loop guard — nudge once, then stop before burning tokens in circles
        // v0.15: + cycles, repeated identical failures and no-progress streaks (smartLoopGuard)
        loopPrints += LoopDetector.fingerprint(turn.toolCalls)
        if (loopPrints.size > LoopDetector.WINDOW) loopPrints.removeAt(0)
        val loop = LoopDetector.detect(loopPrints, failPrints, stepOk, settings.smartLoopGuard)
        if (loop != null) {
            if (!loopNudged) {
                loopNudged = true
                history += Msg.User(LoopDetector.nudge(loop))
                // the nudge gets a fair chance: v2 evidence starts over
                if (loop == LoopDetector.Kind.REPEATED_FAILURE || loop == LoopDetector.Kind.NO_PROGRESS) { failPrints.clear(); stepOk.clear() }
            } else {
                items += ChatItem.Notice(loop.name, kind = ChatItem.Notice.Kind.LOOP)
                return RunOutcome(RunOutcome.Kind.STOPPED, NotifText.summary(lastText), verification)
            }
        }

        // v0.7: team mode — a reviewer pass over the applied batch
        if (team) runReview()
        // v0.7: summarise old context when the history grows past the threshold —
        // v0.13.2: on the router's cheaper model when one is provably capable
        // (v0.17: the compaction model is only picked — and the router decision logged — when compaction is due)
        if (settings.autoCompact && ContextCompactor.needsCompact(history.sumOf { size(it) }.toLong(), history.size)) {
            val (cl, cm, cr) = compactClient(llm, model)
            maybeCompact(cl, cm, cr)
        }
    }
}

/**
 * v0.15 completion gate. Returns true when the coder must continue (checks failed and
 * rounds remain); false when the run may finish — with [verification] set honestly.
 */
internal suspend fun AgentSession.completionGate(feed: (String) -> Unit = { history += Msg.User(it) }): Boolean {
    if (!CompletionGate.shouldVerify(settings.verifyBeforeDone, settings.agentMode == "team", turnTouched.isNotEmpty())) return false
    hooks.onActivity(projectName, step, RunActivity.forTool("verify", ""))
    var lint: String? = null
    var tests: String? = null
    if (linux.ready) {
        lint = runCatching { lintProject() }.getOrNull()?.takeIf { it.isNotBlank() }
        tests = runCatching { runProjectTests(timeoutSec = 300) }.getOrNull()?.takeIf { it.isNotBlank() && !it.contains("No test runner detected") }
    }
    val status = CompletionGate.status(lint, tests)
    verification = status
    // v0.17 lessons: remember the first failure of this run; a later PASS turns it into an error → solution lesson
    if (status == CompletionGate.Status.FAILED && gateFail == null) { gateFail = lint to tests; fixFiles.clear() }
    if (status == CompletionGate.Status.PASSED && gateFail != null) { captureLesson(); gateFail = null }
    return when (CompletionGate.next(status, gateRounds)) {
        CompletionGate.Next.RETRY -> {
            gateRounds++
            items += ChatItem.Notice("", kind = ChatItem.Notice.Kind.VERIFY, count = ChatItem.Notice.VERIFY_RETRY)
            val lessons = if (settings.memoryLessons) Lessons.section(Lessons.matching(memory, listOfNotNull(tests, lint).joinToString("\n"))) else ""
            feed(CompletionGate.feedback(lint, tests, gateRounds) + lessons)
            markDirty()
            true
        }
        CompletionGate.Next.FINISH -> {
            items += ChatItem.Notice("", kind = ChatItem.Notice.Kind.VERIFY, count = status.ordinal)
            markDirty()
            false
        }
    }
}
