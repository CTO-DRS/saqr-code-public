package com.ctodrs.saqrcode.core.agent.orchestra

import com.ctodrs.saqrcode.core.agent.AgentRoles
import com.ctodrs.saqrcode.core.agent.RunActivity
import com.ctodrs.saqrcode.core.agent.RunOutcome
import com.ctodrs.saqrcode.core.agent.RunWait
import com.ctodrs.saqrcode.core.agent.SubtaskStatus

/*
 * SAQR AI · phase 1 «الرؤية والمتابعة» · one vocabulary for what an agent is doing.
 *
 * Nothing here drives execution: the states are *derived* from what the engine already
 * reports ([RunActivity], [RunWait], [SubtaskStatus], [RunOutcome]). The unified chat, the
 * notification and later the delegation cards all read the same words. Pure Kotlin, unit-tested.
 */
enum class AgentState(val id: String) {
    IDLE("idle"),
    THINKING("thinking"),
    PLANNING("planning"),
    WORKING("working"),
    WAITING_APPROVAL("waiting_approval"),
    WAITING_AGENT("waiting_agent"),
    PAUSED("paused"),
    COMPLETED("completed"),
    FAILED("failed"),
    RECOVERING("recovering");

    /** Doing something right now (a spinner is honest). */
    val busy get() = this == THINKING || this == PLANNING || this == WORKING || this == RECOVERING
    val waiting get() = this == WAITING_APPROVAL || this == WAITING_AGENT
    val finished get() = this == COMPLETED || this == FAILED

    fun label(arabic: Boolean): String = when (this) {
        IDLE -> if (arabic) "خامل" else "Idle"
        THINKING -> if (arabic) "يفكّر" else "Thinking"
        PLANNING -> if (arabic) "يخطّط" else "Planning"
        WORKING -> if (arabic) "يعمل" else "Working"
        WAITING_APPROVAL -> if (arabic) "بانتظار موافقتك" else "Needs your approval"
        WAITING_AGENT -> if (arabic) "بانتظار وكيل آخر" else "Waiting on another agent"
        PAUSED -> if (arabic) "متوقف مؤقتاً" else "Paused"
        COMPLETED -> if (arabic) "اكتمل" else "Completed"
        FAILED -> if (arabic) "فشل" else "Failed"
        RECOVERING -> if (arabic) "يستأنف" else "Recovering"
    }

    companion object { fun from(id: String?) = entries.firstOrNull { it.id == id } }
}

object AgentStates {
    /** Activity targets the engine uses for its own planning phases (see AgentSessionTeam / Planning). */
    private val planningTargets = setOf("planner", "chief")

    /** A live run: a wait wins, then recovery, then what the activity says. */
    fun of(activity: RunActivity, wait: RunWait?, recovering: Boolean = false): AgentState = when {
        wait != null -> AgentState.WAITING_APPROVAL
        recovering -> AgentState.RECOVERING
        activity.kind == RunActivity.Kind.THINKING -> AgentState.THINKING
        activity.kind == RunActivity.Kind.PLAN -> AgentState.PLANNING
        activity.kind == RunActivity.Kind.OTHER && activity.target in planningTargets -> AgentState.PLANNING
        else -> AgentState.WORKING
    }

    /** A subtask of the team graph. A pending subtask whose dependencies are not done waits on another agent. */
    fun of(status: SubtaskStatus, depsDone: Boolean): AgentState = when (status) {
        SubtaskStatus.PENDING -> if (depsDone) AgentState.IDLE else AgentState.WAITING_AGENT
        SubtaskStatus.RUNNING -> AgentState.WORKING
        SubtaskStatus.BLOCKED -> AgentState.PAUSED
        SubtaskStatus.DONE -> AgentState.COMPLETED
        SubtaskStatus.FAILED -> AgentState.FAILED
    }

    /** How a turn ended. A stop, a budget or a step limit leaves the task resumable: paused, not failed. */
    fun of(outcome: RunOutcome.Kind): AgentState = when (outcome) {
        RunOutcome.Kind.DONE -> AgentState.COMPLETED
        RunOutcome.Kind.ERROR -> AgentState.FAILED
        RunOutcome.Kind.STOPPED, RunOutcome.Kind.BUDGET, RunOutcome.Kind.STEP_LIMIT -> AgentState.PAUSED
    }

    /** The agent's display name: the role's name, or Saqr itself for a classic (single-agent) run. */
    fun agentName(agentId: String, arabic: Boolean): String =
        AgentRoles.byId(agentId)?.displayName(arabic) ?: if (arabic) "صقر" else "Saqr"
}
