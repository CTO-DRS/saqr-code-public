package com.ctodrs.saqrcode.core.agent

import com.ctodrs.saqrcode.core.agent.AgentSession.Companion.SYSTEM_PROMPT_TOKENS
import com.ctodrs.saqrcode.services.ai.ModelClient
import com.ctodrs.saqrcode.services.ai.Msg
import com.ctodrs.saqrcode.services.ai.StreamListener

// Chief mode orchestration: classify, staff, plan and run the team graph, then merge its result.
// Extension functions over [AgentSession]: the session owns the state, this file owns the behaviour.

internal fun AgentSession.showGraph(g: TaskGraph, arabic: Boolean) {
    plan.clear(); plan.addAll(g.toPlanItems(arabic))
    markDirty()
    hooks.onGraph(projectName, g) // SAQR AI phase 1: the unified chat's step chart
}

internal fun AgentSession.teamNotice(subtype: Int, text: String) {
    items += ChatItem.Notice(text, kind = ChatItem.Notice.Kind.TEAM, count = subtype)
    markDirty()
}

internal fun AgentSession.roleCosts(): List<TeamCost.RoleCost> = TeamCost.aggregate(roleUsage, settings.prices())

/**
 * v0.16 Chief mode. The Chief classifies the request (rules; the cheap model only when they
 * are unsure), picks the minimum roles, builds the task graph (the Planner's JSON when the
 * Planner was picked) and runs it through [ChiefRunner]. Each role gets only the context it
 * needs; budgets, the completion gate, the audit log and the loop guard apply as in a
 * classic run. A restart resumes the saved graph instead of starting over.
 */
internal suspend fun AgentSession.chiefLoop(llm: ModelClient, model: String): RunOutcome {
    chiefCoderLlm = llm; chiefCoderModel = model
    loadCapBase()
    if (spendCapHit() != SpendCap.Hit.NONE) return capStop("")
    val goal = currentUser?.text.orEmpty()
    val arabic = TeamLang.isArabic(goal)
    val enabled = settings.teamEnabledRoles()
    var graph = teamGraph?.resetRunning()?.takeIf { !it.isEmpty }
    if (graph == null) {
        hooks.onActivity(projectName, 0, RunActivity.forTool("chief", ""))
        var cls = Chief.classify(goal)
        if (cls.ambiguous) cls = classifyWithModel(goal) ?: cls
        // SAQR AI phase 4: design / analysis requests get the Designer / Analyst
        val sel = Chief.select(com.ctodrs.saqrcode.core.agent.routing.CapabilityRouter.teamIntent(cls, goal), goal, enabled)
        teamNotice(ChatItem.Notice.TEAM_SELECTED, sel.roles.joinToString(",") { it.id })
        if (sel.noTeam) {
            // a question: no team — the classic single loop answers it
            chiefSolo = true
            return loop()
        }
        graph = (if (AgentRole.PLANNER in sel.roles) planTeam(goal, sel, arabic) else null) ?: Chief.defaultGraph(sel, arabic)
        if (settings.teamCostEstimate) {
            if (settings.smartRouter) {
                // v0.17: real per-model prices from the current context size, as a low–high range
                val ctx = (history.sumOf { size(it) } / 3.6).toLong() + SYSTEM_PROMPT_TOKENS
                val r = CostEstimate.range(graph.tasks.map { roleModel(it.role, log = false).first to TeamCost.expectedSteps(it.role) }, ctx, settings.prices())
                teamNotice(ChatItem.Notice.TEAM_ESTIMATE, r?.let { "${TeamCost.usd(it.low)}–${TeamCost.usd(it.high)}" } ?: "")
            } else {
                val est = TeamCost.estimate(graph.tasks.map { it.role }, { roleModel(it).first }, settings.prices())
                teamNotice(ChatItem.Notice.TEAM_ESTIMATE, est?.let { TeamCost.usd(it) } ?: "")
            }
        }
    }
    teamGraph = graph
    showGraph(graph, arabic)
    persistTask(TaskState.Status.RUNNING)
    // MCP tools connect once per run, only once a team is needed (a question goes to the classic loop, which connects them itself)
    refreshMcpTools()
    val port = object : TeamPort {
        override suspend fun work(task: Subtask, context: String): WorkResult {
            teamNotice(ChatItem.Notice.TEAM_STARTED, "${task.role.id}|${task.title}")
            hooks.onAgent(projectName, task.role.id, task.id, task.title) // SAQR AI phase 1
            return if (task.role.kind == AgentRole.Kind.READER) readerLoop(task, context, arabic) else workerLoop(task, context, arabic)
        }
        override suspend fun review(task: Subtask, context: String, diff: String): Reviewer.Report? = verdictCall(task, context, diff)
        override suspend fun ask(conflict: TeamConflict): Boolean =
            Chief.askContinue(askUser(Chief.askArgs(conflict, arabic), "chief-" + System.currentTimeMillis().toString(36)))
        override fun budgetStop(): Boolean = budgetHit() != Budgets.Hit.NONE
        override fun onGraph(graph: TaskGraph) {
            teamGraph = graph
            showGraph(graph, arabic)
            persistTask(TaskState.Status.RUNNING)
        }
        override fun onEvent(event: TeamEvent) = when (event) {
            is TeamEvent.Reassigned -> teamNotice(ChatItem.Notice.TEAM_REASSIGNED, "${event.to.id}|${event.task.title}")
            is TeamEvent.Conflict -> teamNotice(ChatItem.Notice.TEAM_CONFLICT, event.conflict.detail)
            is TeamEvent.Failed -> teamNotice(ChatItem.Notice.TEAM_FAILED, "${event.task.role.id}|${event.task.title}|${event.task.note.take(160)}")
            is TeamEvent.Rework -> teamNotice(ChatItem.Notice.TEAM_REWORK, "${event.task.role.id}|${event.task.title}")
        }
    }
    val runner = ChiefRunner(goal, graph, port, enabled, settings.teamMaxConcurrent, touched.toList().takeLast(20))
    var g = runner.run()
    teamGraph = g
    showGraph(g, arabic)

    // budgets: the whole team run stops cleanly, exactly like a classic run
    val hit = budgetHit()
    if (runner.stopped && hit != Budgets.Hit.NONE) return teamEnd(g, arabic, stopKind(hit))
    if (runner.stopped) return teamEnd(g, arabic, RunOutcome.Kind.STOPPED)

    // v0.15 completion gate over everything the team changed; failures go to the Debugger
    var feedback: String? = null
    while (completionGate { feedback = it }) {
        val h = budgetHit()
        if (h != Budgets.Hit.NONE) return teamEnd(g, arabic, stopKind(h))
        val fixer = if (AgentRole.DEBUGGER in enabled) AgentRole.DEBUGGER else AgentRole.DEVELOPER
        val fix = Subtask("verify$gateRounds", if (arabic) "أصلح الفحوص الفاشلة" else "Fix the failing checks", fixer, status = SubtaskStatus.RUNNING)
        g = g.add(fix); teamGraph = g; showGraph(g, arabic)
        val r = port.work(fix, RoleContext.build(goal, fix, emptyList(), turnTouched.toList(), feedback))
        g = g.update(fix.id) { it.copy(status = if (r.ok) SubtaskStatus.DONE else SubtaskStatus.FAILED, output = r.output.take(TaskGraphCodec.OUTPUT_KEEP),
            files = r.changes.map { c -> c.path }.distinct(), note = r.failure.orEmpty()) }
        teamGraph = g; showGraph(g, arabic)
        if (r.stop) {
            val h2 = budgetHit()
            return teamEnd(g, arabic, if (h2 != Budgets.Hit.NONE) stopKind(h2) else RunOutcome.Kind.STOPPED)
        }
    }
    return teamEnd(g, arabic, RunOutcome.Kind.DONE)
}

/** The team's merged result as the final answer, the per-role cost line, and the outcome. */
internal fun AgentSession.teamEnd(g: TaskGraph, arabic: Boolean, kind: RunOutcome.Kind): RunOutcome {
    val text = TeamResult.merge(g, arabic)
    val bubble = ChatItem.Assistant()
    bubble.text = text; bubble.streaming = false
    items += bubble
    history += Msg.Assistant(text, emptyList())
    val costs = roleCosts()
    if (costs.isNotEmpty()) teamNotice(ChatItem.Notice.TEAM_COST, TeamCost.encode(costs))
    markDirty()
    return RunOutcome(kind, NotifText.summary(text), verification, costs)
}

/** The cheap model's one-word intent, only when the rules were unsure. Null on any failure. */
internal suspend fun AgentSession.classifyWithModel(goal: String): Chief.Classification? {
    val (cl, m, routed) = roleClient(AgentRole.CHIEF)
    val req = goal.take(1_500)
    val out = runCatching {
        cl.complete(Chief.CLASSIFY_SYSTEM, listOf(Msg.User(req)), emptyList(), object : StreamListener { override fun onText(delta: String) {} })
    }.getOrNull() ?: return null
    val used = out.usage ?: UsageParser.estimate(req.length + Chief.CLASSIFY_SYSTEM.length, out.text.length)
    recordUsage(m, used, AgentRole.CHIEF)
    if (routed) recordSavings(m, used)
    val intent = Chief.parseIntent(out.text) ?: return null
    return Chief.Classification(intent, false, "model")
}

/** The Planner role: the team JSON plan (roles + dependencies) turned into a safe graph; null = use the default graph. */
internal suspend fun AgentSession.planTeam(goal: String, sel: Chief.Selection, arabic: Boolean): TaskGraph? {
    val (pl, m, routed) = roleClient(AgentRole.PLANNER)
    hooks.onActivity(projectName, 0, RunActivity.forTool("planner", ""))
    val req = Planner.buildRequest(goal)
    val sys = Planner.teamSystem(sel.roles)
    val out = runCatching {
        pl.complete(sys, listOf(Msg.User(req)), emptyList(), object : StreamListener { override fun onText(delta: String) {} })
    }.getOrNull() ?: return null
    val used = out.usage ?: UsageParser.estimate(req.length + sys.length, out.text.length)
    recordUsage(m, used, AgentRole.PLANNER)
    plannerUsage[m] = (plannerUsage[m] ?: Usage.ZERO) + used
    if (routed) recordSavings(m, used)
    val parsed = Planner.parse(out.text) ?: return null
    val g = Chief.graphFromPlan(parsed, sel, arabic)
    if (g == null) { teamNotice(ChatItem.Notice.TEAM_GRAPH_FALLBACK, ""); return null }
    items += ChatItem.Notice("", kind = ChatItem.Notice.Kind.PLANNED, count = g.tasks.size)
    return g
}
