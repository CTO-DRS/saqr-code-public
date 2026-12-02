package com.ctodrs.saqrcode.core.agent.orchestra

/*
 * SAQR AI · phase 1 · the unified event layer.
 *
 * Every event names the project, the task (the id of its TaskState file, or a run key when the
 * task journal is off) and, from phase 3, the delegation it belongs to. The UI folds events into
 * an [AgentBoard]; it never reaches into an agent's loop. Events carry no secrets: texts are
 * labels and short details only (callers pass already-redacted, capped strings).
 */
sealed class SaqrEvent {
    abstract val project: String
    abstract val taskId: String
    abstract val at: Long
    open val delegationId: String? get() = null

    data class TaskStarted(
        override val project: String, override val taskId: String, val goal: String, val resumed: Boolean,
        override val at: Long, override val delegationId: String? = null,
    ) : SaqrEvent()

    /** A role (or Saqr itself, agent = "") took a subtask. */
    data class AgentAssigned(
        override val project: String, override val taskId: String, val agent: String, val subtaskId: String, val title: String,
        override val at: Long, override val delegationId: String? = null,
    ) : SaqrEvent()

    /** The current step moved: [label] is a short, already-capped description. */
    data class StepUpdated(
        override val project: String, override val taskId: String, val agent: String, val step: Int, val label: String,
        val state: AgentState, override val at: Long, override val delegationId: String? = null,
    ) : SaqrEvent()

    /** The task graph changed (team mode). [progress] 0..100. */
    data class PlanUpdated(
        override val project: String, override val taskId: String, val steps: List<PlanStep>, val progress: Int,
        override val at: Long, override val delegationId: String? = null,
    ) : SaqrEvent()

    data class ApprovalRequired(
        override val project: String, override val taskId: String, val kind: String, val detail: String,
        override val at: Long, override val delegationId: String? = null,
    ) : SaqrEvent()

    /** Phase 5 (CloudHub) emits this; defined now so the board and the UI already speak it. */
    data class CloudStateChanged(
        override val project: String, override val taskId: String, val state: String, val detail: String,
        override val at: Long, override val delegationId: String? = null,
    ) : SaqrEvent()

    data class TaskPaused(
        override val project: String, override val taskId: String, val reason: String,
        override val at: Long, override val delegationId: String? = null,
    ) : SaqrEvent()

    data class TaskResumed(
        override val project: String, override val taskId: String,
        override val at: Long, override val delegationId: String? = null,
    ) : SaqrEvent()

    data class TaskCompleted(
        override val project: String, override val taskId: String, val summary: String,
        override val at: Long, override val delegationId: String? = null,
    ) : SaqrEvent()

    data class TaskFailed(
        override val project: String, override val taskId: String, val error: String,
        override val at: Long, override val delegationId: String? = null,
    ) : SaqrEvent()
}

/** One node of the task graph as the chat shows it. */
data class PlanStep(val id: String, val title: String, val agent: String, val state: AgentState, val dependsOn: List<String> = emptyList())

/** An event with its place in the log: [seq] rises by one per append, so a reader can resume with [SaqrEventLog.since]. */
data class Stamped(val seq: Long, val event: SaqrEvent)

/**
 * The in-process event log: bounded (oldest dropped), ordered, thread-safe, with listeners.
 * Durable history is the task journal (TaskState) and, from phase 3, the TaskLedger; this log
 * only feeds the live UI, so losing it on a process death loses nothing that matters.
 */
class SaqrEventLog(private val capacity: Int = 400) {
    private val buf = ArrayDeque<Stamped>()
    private var next = 1L
    private val listeners = LinkedHashSet<(Stamped) -> Unit>()

    fun append(e: SaqrEvent): Stamped {
        val s: Stamped
        val ls: List<(Stamped) -> Unit>
        synchronized(this) {
            s = Stamped(next++, e)
            buf.addLast(s)
            while (buf.size > capacity) buf.removeFirst()
            ls = listeners.toList()
        }
        ls.forEach { runCatching { it(s) } } // a broken listener never breaks the engine
        return s
    }

    fun snapshot(): List<Stamped> = synchronized(this) { buf.toList() }
    fun since(seq: Long): List<Stamped> = synchronized(this) { buf.filter { it.seq > seq } }
    val lastSeq: Long get() = synchronized(this) { next - 1 }

    /** Returns the unsubscribe call. */
    fun subscribe(l: (Stamped) -> Unit): () -> Unit {
        synchronized(this) { listeners += l }
        return { synchronized(this) { listeners -= l } }
    }
}
