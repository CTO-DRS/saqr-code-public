package com.ctodrs.saqrcode.core.agent.orchestra

/*
 * SAQR AI · phase 1 · what the unified chat shows: the events folded into one board.
 * Pure reducer (no Android), so every transition is unit-tested.
 */

/** One agent working on a task. [agent] is a role id, or "" for Saqr itself (a classic run). */
data class AgentView(
    val agent: String,
    val state: AgentState,
    val title: String = "",
    val step: Int = 0,
    val label: String = "",
)

data class TaskView(
    val project: String,
    val taskId: String,
    val goal: String = "",
    val state: AgentState = AgentState.THINKING,
    val agents: Map<String, AgentView> = emptyMap(),
    val steps: List<PlanStep> = emptyList(),
    /** 0..100 from the task graph; -1 = no graph (a classic run). */
    val progress: Int = -1,
    val approval: String? = null,
    val cloud: String? = null,
    val delegationId: String? = null,
    val resumed: Boolean = false,
    val result: String = "",
    val updatedAt: Long = 0,
) {
    /** The agent the user should look at: the one waiting for their yes, else the newest busy one, else the last one. */
    val current: AgentView? get() = agents.values.lastOrNull { it.state == AgentState.WAITING_APPROVAL }
        ?: agents.values.lastOrNull { it.state.busy } ?: agents.values.lastOrNull { it.state.waiting } ?: agents.values.lastOrNull()
    val active get() = !state.finished && state != AgentState.PAUSED
}

data class Board(val tasks: Map<String, TaskView> = emptyMap()) {
    /** The newest task of a project (live first). */
    fun forProject(project: String): TaskView? =
        tasks.values.filter { it.project == project }.let { l -> l.lastOrNull { it.active } ?: l.lastOrNull() }
    val active: List<TaskView> get() = tasks.values.filter { it.active }
}

object AgentBoard {
    /** Finished tasks kept for the "what just happened" card; live ones are never dropped. */
    const val KEEP_FINISHED = 12
    private const val CAP = 160

    fun reduce(b: Board, e: SaqrEvent): Board {
        val t0 = b.tasks[e.taskId] ?: TaskView(e.project, e.taskId, delegationId = e.delegationId, updatedAt = e.at)
        val t = when (e) {
            is SaqrEvent.TaskStarted -> t0.copy(goal = e.goal.take(CAP), resumed = e.resumed, approval = null, result = "",
                state = if (e.resumed) AgentState.RECOVERING else AgentState.THINKING,
                agents = t0.agents.ifEmpty { mapOf("" to AgentView("", if (e.resumed) AgentState.RECOVERING else AgentState.THINKING)) })
            is SaqrEvent.AgentAssigned -> t0.copy(state = AgentState.WORKING,
                // a team took over: Saqr's own placeholder row gives way to the roles
                agents = (if (e.agent.isNotEmpty()) t0.agents - "" else t0.agents) + (e.agent to AgentView(e.agent, AgentState.WORKING, e.title.take(CAP))))
            is SaqrEvent.StepUpdated -> {
                val prev = t0.agents[e.agent] ?: AgentView(e.agent, e.state)
                t0.copy(state = e.state, approval = if (e.state.waiting) t0.approval else null,
                    agents = t0.agents + (e.agent to prev.copy(state = e.state, step = e.step, label = e.label.take(CAP))))
            }
            is SaqrEvent.PlanUpdated -> {
                // agents mirror the graph: each role takes the state of its live (else last) subtask
                val byAgent = e.steps.groupBy { it.agent }.mapValues { (a, s) ->
                    val pick = s.lastOrNull { it.state.busy } ?: s.lastOrNull { it.state.waiting } ?: s.last()
                    (t0.agents[a] ?: AgentView(a, pick.state)).copy(state = pick.state, title = pick.title.take(CAP))
                }
                t0.copy(steps = e.steps, progress = e.progress.coerceIn(0, 100), agents = t0.agents + byAgent)
            }
            is SaqrEvent.ApprovalRequired -> t0.copy(state = AgentState.WAITING_APPROVAL, approval = e.detail.take(CAP),
                agents = t0.agents.mapValues { (_, a) -> if (a.state.busy) a.copy(state = AgentState.WAITING_APPROVAL) else a })
            is SaqrEvent.CloudStateChanged -> t0.copy(cloud = (e.state + if (e.detail.isBlank()) "" else " · " + e.detail).take(CAP))
            is SaqrEvent.TaskPaused -> t0.copy(state = AgentState.PAUSED, approval = null, result = e.reason.take(CAP),
                agents = t0.agents.mapValues { (_, a) -> if (a.state.finished) a else a.copy(state = AgentState.PAUSED) })
            is SaqrEvent.TaskResumed -> t0.copy(state = AgentState.THINKING, approval = null,
                agents = t0.agents.mapValues { (_, a) -> if (a.state == AgentState.WAITING_APPROVAL || a.state == AgentState.PAUSED) a.copy(state = AgentState.THINKING) else a })
            is SaqrEvent.TaskCompleted -> t0.copy(state = AgentState.COMPLETED, approval = null, result = e.summary.take(CAP),
                progress = if (t0.progress >= 0) 100 else -1,
                agents = t0.agents.mapValues { (_, a) -> if (a.state.finished) a else a.copy(state = AgentState.COMPLETED) })
            is SaqrEvent.TaskFailed -> t0.copy(state = AgentState.FAILED, approval = null, result = e.error.take(CAP),
                agents = t0.agents.mapValues { (_, a) -> if (a.state.finished) a else a.copy(state = AgentState.FAILED) })
        }.copy(updatedAt = e.at, delegationId = e.delegationId ?: t0.delegationId)
        return Board(prune(LinkedHashMap(b.tasks).apply { remove(e.taskId); put(e.taskId, t) }))
    }

    fun fold(events: List<SaqrEvent>, from: Board = Board()): Board = events.fold(from, ::reduce)

    private fun prune(m: LinkedHashMap<String, TaskView>): Map<String, TaskView> {
        val finished = m.values.filter { !it.active }
        if (finished.size <= KEEP_FINISHED) return m
        finished.take(finished.size - KEEP_FINISHED).forEach { m.remove(it.taskId) }
        return m
    }
}
