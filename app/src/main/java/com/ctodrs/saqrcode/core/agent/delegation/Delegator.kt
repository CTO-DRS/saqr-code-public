package com.ctodrs.saqrcode.core.agent.delegation

/*
 * SAQR AI · phase 3 · the parent chat hands work to a project session and follows it.
 *
 * Pure Kotlin over two seams: [TaskLedger] (durable state) and [ChildPort] (the real project
 * AgentSession on the phone, a fake in tests). The project's run is the ordinary one — same
 * approvals, same Chief/team, same TaskState and chat — the delegator only starts it with a
 * focused brief (never the parent's whole conversation), binds that one turn to the delegation,
 * and mirrors its waits, progress and outcome back.
 *
 * Guarantees (tested in SaqrAiPhase3Test):
 *  - one request is never run twice: duplicates return the existing delegation; an attempt only
 *    starts from a non-live state; reports from an older attempt (epoch) are ignored;
 *  - a project runs one delegation at a time, the rest wait QUEUED and start in order;
 *  - after a restart, live delegations become INTERRUPTED and resume only when asked;
 *  - a turn the user started in the project themselves is never mistaken for a delegation.
 */

/** The child side: a project's AgentSession. All calls happen on the session's (main) thread. */
interface ChildPort {
    fun projectExists(project: String): Boolean
    /** A turn is running (or waiting for the user) in [project]. */
    fun busy(project: String): Boolean
    /** Start a new turn with [prompt]; false when it did not start (offline, refused). */
    fun start(project: String, prompt: String): Boolean
    /** Continue the project's interrupted turn; false when there is none. */
    fun resume(project: String): Boolean
    fun stop(project: String)
}

class Delegator(
    val ledger: TaskLedger,
    private val port: ChildPort,
    /** Called after every change with the whole ledger (the UI's state). */
    private val onChange: (List<Delegation>) -> Unit = {},
) {
    sealed class Outcome {
        abstract val delegation: Delegation?
        data class Started(override val delegation: Delegation) : Outcome()
        /** The same request is already running/queued, or just finished: nothing new was started. */
        data class Duplicate(override val delegation: Delegation) : Outcome()
        /** The project is busy: it starts when the current turn ends. */
        data class Queued(override val delegation: Delegation) : Outcome()
        data class Refused(val reason: String, override val delegation: Delegation? = null) : Outcome()
    }

    /** project → (delegation id, epoch) of the turn the delegator itself started. */
    private val expecting = HashMap<String, Pair<String, Int>>()
    private val bound = HashMap<String, Pair<String, Int>>()

    /** Call once at process start (before any delegation of this process exists). */
    fun recover(): List<Delegation> = ledger.recoverAfterRestart().also { publish() }

    fun delegate(
        project: String, goal: String, requirements: List<String> = emptyList(), constraints: List<String> = emptyList(),
        intent: String = "", roles: List<String> = emptyList(),
    ): Outcome {
        if (goal.isBlank()) return Outcome.Refused("empty goal")
        if (project.isBlank() || project == ParentChat.NAME || project.startsWith(".")) return Outcome.Refused("not a project: $project")
        if (!port.projectExists(project)) return Outcome.Refused("no project named $project")
        val opened = ledger.open(project, goal, requirements, constraints, intent, roles)
        if (opened.duplicate) return Outcome.Duplicate(opened.delegation)
        val d = opened.delegation
        if (port.busy(project) || ledger.liveFor(project) != null || ledger.nextQueued(project)?.id != d.id) {
            publish(); return Outcome.Queued(d)
        }
        return begin(d)
    }

    private fun begin(d: Delegation, resume: Boolean = false): Outcome {
        val n = ledger.beginAttempt(d.id) ?: return Outcome.Refused("cannot start ${d.id} (${d.status.id})", d)
        expecting[n.project] = n.id to n.epoch
        val ok = if (resume) port.resume(n.project) || port.start(n.project, Briefs.prompt(n, continuing = true)) else port.start(n.project, Briefs.prompt(n))
        if (!ok) {
            expecting.remove(n.project)
            val f = ledger.update(n.id, Delegation.Status.FAILED, n.epoch) { it.copy(error = "the project session did not start (offline or busy)") }
            publish(); return Outcome.Refused("did not start", f ?: n)
        }
        publish()
        return Outcome.Started(ledger.get(n.id) ?: n)
    }

    // ---------------------------------------------------------------- the child's run, as reported by RunHooks

    /** A turn started in [project]; returns the delegation it serves (null = the user's own turn). */
    fun onTurnStart(project: String): Delegation? {
        val e = expecting.remove(project) ?: return null
        bound[project] = e
        return ledger.get(e.first)?.takeIf { it.epoch == e.second && it.status.live }
    }

    fun onTask(project: String, taskId: String) {
        val (id, epoch) = bound[project] ?: return
        ledger.update(id, epoch = epoch) { it.copy(childTaskId = taskId) }
        publish()
    }

    fun onProgress(project: String, agent: String, step: String, progress: Int) {
        val (id, epoch) = bound[project] ?: return
        ledger.update(id, epoch = epoch) { it.copy(agent = agent, step = step.take(DelegationCodec.LINE_CAP), progress = progress) }
        publish()
    }

    fun onWaiting(project: String, kind: String, detail: String, now: Long) {
        val (id, epoch) = bound[project] ?: return
        ledger.update(id, Delegation.Status.WAITING_APPROVAL, epoch) {
            it.copy(approvals = (it.approvals + ApprovalRecord(kind, detail.take(DelegationCodec.LINE_CAP), now)).takeLast(DelegationCodec.MAX_APPROVALS))
        }
        publish()
    }

    fun onResumed(project: String, now: Long) {
        val (id, epoch) = bound[project] ?: return
        ledger.update(id, Delegation.Status.RUNNING, epoch) { d -> d.copy(approvals = d.approvals.map { if (it.pending) it.copy(resolvedAt = now) else it }) }
        publish()
    }

    /**
     * The bound turn ended. [kind] is RunOutcome.Kind's name. DONE → COMPLETED; ERROR → FAILED
     * (retryable); STOPPED/STEP_LIMIT/BUDGET → PAUSED (resumable). A cancelled delegation stays
     * cancelled. Then the next queued delegation of the project starts.
     */
    fun onTurnEnd(project: String, kind: String, summary: String, now: Long) {
        expecting.remove(project)?.let { (id, epoch) ->
            // started but never reached onTurnStart (refused before the loop): not a silent hang
            ledger.update(id, Delegation.Status.FAILED, epoch) { it.copy(error = "the turn did not start") }
        }
        val b = bound.remove(project)
        if (b != null) {
            val (id, epoch) = b
            val to = when (kind) {
                "DONE" -> Delegation.Status.COMPLETED
                "ERROR" -> Delegation.Status.FAILED
                else -> Delegation.Status.PAUSED
            }
            ledger.update(id, to, epoch) { d ->
                d.copy(result = if (to == Delegation.Status.COMPLETED) summary.take(DelegationCodec.RESULT_CAP) else d.result,
                    error = when (to) { Delegation.Status.FAILED -> summary.ifBlank { "error" }; Delegation.Status.PAUSED -> kind.lowercase(); else -> "" }.take(DelegationCodec.LINE_CAP),
                    progress = if (to == Delegation.Status.COMPLETED) 100 else d.progress,
                    approvals = d.approvals.map { if (it.pending) it.copy(resolvedAt = now) else it })
            }
        }
        publish()
        ledger.nextQueued(project)?.let { if (!port.busy(project)) begin(it) }
    }

    // ---------------------------------------------------------------- the user's controls (parent card)

    /** Stop the live turn; the run's end report pauses the delegation (it can be resumed). */
    fun pause(id: String): Boolean {
        val d = ledger.get(id) ?: return false
        if (!d.status.live) return false
        port.stop(d.project)
        return true
    }

    fun resume(id: String): Outcome {
        val d = ledger.get(id) ?: return Outcome.Refused("unknown $id")
        if (d.status != Delegation.Status.PAUSED && d.status != Delegation.Status.INTERRUPTED) return Outcome.Refused("not paused (${d.status.id})", d)
        if (port.busy(d.project)) {
            val q = ledger.update(id, Delegation.Status.QUEUED) ?: d
            publish(); return Outcome.Queued(q)
        }
        return begin(d, resume = true)
    }

    fun retry(id: String): Outcome {
        val d = ledger.get(id) ?: return Outcome.Refused("unknown $id")
        if (d.status != Delegation.Status.FAILED) return Outcome.Refused("only a failed delegation is retried (${d.status.id})", d)
        val q = ledger.update(id, Delegation.Status.QUEUED) ?: return Outcome.Refused("cannot retry", d)
        if (port.busy(d.project) || ledger.liveFor(d.project) != null) { publish(); return Outcome.Queued(q) }
        return begin(q)
    }

    fun cancel(id: String): Boolean {
        val d = ledger.get(id) ?: return false
        if (d.status.terminal) return false
        val live = d.status.live
        ledger.update(id, Delegation.Status.CANCELLED) ?: return false
        if (live) { bound.remove(d.project); expecting.remove(d.project); port.stop(d.project) }
        publish()
        return true
    }

    private fun publish() = onChange(ledger.all())
}

/** The brief a project session receives: the goal and its frame only, never the parent's history. */
object Briefs {
    private fun arabic(s: String) = s.any { it in '\u0600'..'\u06FF' }

    fun prompt(d: Delegation, continuing: Boolean = false): String {
        val ar = arabic(d.goal)
        return buildString {
            append(if (ar) "[SAQR AI · تفويض ${d.id}]\n" else "[SAQR AI · delegation ${d.id}]\n")
            if (continuing) append(if (ar) "تابع هذه المهمة من حيث توقفت.\n" else "Continue this task from where it stopped.\n")
            append(d.goal.trim()).append('\n')
            if (d.requirements.isNotEmpty()) {
                append(if (ar) "\nالمتطلبات:\n" else "\nRequirements:\n")
                d.requirements.forEach { append("- ").append(it).append('\n') }
            }
            if (d.constraints.isNotEmpty()) {
                append(if (ar) "\nالقيود:\n" else "\nConstraints:\n")
                d.constraints.forEach { append("- ").append(it).append('\n') }
            }
            append(if (ar) "\nأُرسلت من محادثة SAQR AI: اعمل داخل هذا المشروع فقط، واختم بملخص قصير لما تغيّر."
                else "\nSent from the SAQR AI chat: work inside this project only, and end with a short summary of what changed.")
        }
    }

    /** What the parent model is told about finished work (once, on its next turn). */
    fun report(done: List<Delegation>): String? {
        if (done.isEmpty()) return null
        return "SAQR AI delegations finished since your last turn (tell the user briefly):\n" + done.joinToString("\n") { d ->
            "- ${d.id} in project '${d.project}' — ${d.status.id}" +
                when {
                    d.result.isNotBlank() -> ": " + d.result.take(300)
                    d.error.isNotBlank() -> ": " + d.error.take(200)
                    else -> ""
                }
        }
    }
}
