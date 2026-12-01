package com.ctodrs.saqrcode.core.agent

import com.ctodrs.saqrcode.services.ai.Msg
import com.ctodrs.saqrcode.services.ai.StreamListener

// Planning: plan-first review and the team-mode planner pass.
// Extension functions over [AgentSession]: the session owns the state, this file owns the behaviour.

/** v0.1.9 plan mode. Returns false when the user cancelled. A planner failure lets the run continue unplanned. */
internal suspend fun AgentSession.planReview(coderModel: String): Boolean {
    val user = currentUser ?: return true
    if (!Planner.worthPlanning(user.text)) return true
    val model = stageModel(FalconRouter.Stage.PLANNER, settings.plannerModel).first.ifBlank { coderModel }
    if (model.isBlank()) return true
    hooks.onActivity(projectName, 0, RunActivity.forTool("planner", ""))
    val req = Planner.buildRequest(user.text)
    val turn = runCatching {
        clientFor(model).complete(Planner.SYSTEM, listOf(Msg.User(req)), emptyList(), object : StreamListener {
            override fun onText(delta: String) {}
        })
    }.getOrNull() ?: return true
    recordUsage(model, turn.usage ?: UsageParser.estimate(req.length, turn.text.length))
    val parsed = Planner.parse(turn.text) ?: return true
    val card = ChatItem.PlanReview(parsed.tasks)
    items += card
    saveNow()
    hooks.onWaiting(projectName, RunWait(RunWait.Kind.ASK, parsed.tasks.joinToString(" · ").take(200)))
    persistTask(TaskState.Status.WAITING_APPROVAL)
    val t0 = System.currentTimeMillis()
    val ok = card.deferred.await()
    waitMs += System.currentTimeMillis() - t0
    persistTask(TaskState.Status.RUNNING)
    if (!ok) return false
    val edited = Planner.fromEdited(card.tasks.toList()) ?: return true
    plan.clear(); plan.addAll(Planner.toPlanItems(edited))
    items += ChatItem.Notice("", kind = ChatItem.Notice.Kind.PLANNED, count = edited.tasks.size)
    history += Msg.User(Planner.planMessage(edited).replace("Suggested task plan", "Task plan approved by the user"))
    markDirty()
    return true
}

/**
 * v0.8 team mode: an explicit planning pass before the coder loop. A cheap model (or the
 * coder's own model) turns the request into a task list that fills the progress pill and
 * is handed to the coder. Silent on failure — the coder can work without a plan.
 */
internal suspend fun AgentSession.runPlanner() {
    val user = currentUser ?: return
    if (!Planner.worthPlanning(user.text)) return
    val (model, routed) = stageModel(FalconRouter.Stage.PLANNER, settings.plannerModel)
    if (model.isBlank()) return
    hooks.onActivity(projectName, 0, RunActivity.forTool("planner", ""))
    val req = Planner.buildRequest(user.text)
    val out = runCatching {
        val pl = clientFor(model)
        pl.complete(Planner.SYSTEM, listOf(Msg.User(req)), emptyList(), object : StreamListener {
            override fun onText(delta: String) {}
        })
    }
    out.onSuccess { turn ->
        val used = turn.usage ?: UsageParser.estimate(req.length, turn.text.length)
        recordUsage(model, used)
        plannerUsage[model] = (plannerUsage[model] ?: Usage.ZERO) + used
        if (routed) recordSavings(model, used)
        val parsed = Planner.parse(turn.text) ?: return
        plan.clear(); plan.addAll(Planner.toPlanItems(parsed))
        items += ChatItem.Notice("", kind = ChatItem.Notice.Kind.PLANNED, count = parsed.tasks.size)
        history += Msg.User(Planner.planMessage(parsed))
        markDirty()
    }
}
