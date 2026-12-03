package com.ctodrs.saqrcode.core.agent.delegation

import org.json.JSONArray
import org.json.JSONObject

/*
 * SAQR AI · phase 3 «الدمج والتفويض» · one delegation from the parent chat to a project session.
 *
 * Pure data + the only legal status moves ([DelegationMachine]). The durable copy lives in
 * [TaskLedger]; the project's own run keeps its TaskState/chat as before (nothing migrates).
 */

/** The parent conversation every delegation starts from (same name as features/home ChatSpace.NAME). */
object ParentChat { const val NAME = ".saqr-chat" }

/** SAQR AI phase 6 · one point on a task's timeline: [kind] is a [Timeline] constant, [detail] a short label. */
data class Mark(val at: Long, val kind: String, val detail: String = "")

data class ApprovalRecord(
    /** RunWait kind: approval, ask, command, plan… (lowercase). */
    val kind: String,
    val detail: String,
    val askedAt: Long,
    /** When the child moved on (the user answered there or on the parent card); 0 = still pending. */
    val resolvedAt: Long = 0,
) {
    val pending get() = resolvedAt == 0L
}

data class Delegation(
    val id: String,
    val parent: String = ParentChat.NAME,
    /** The target project (the child session is that project's chat). */
    val project: String,
    val goal: String,
    val requirements: List<String> = emptyList(),
    val constraints: List<String> = emptyList(),
    /** Chief intent id from the router ("edit", "bug_fix"…), "" when unknown. */
    val intent: String = "",
    /** Role ids the router staffed (the child's Chief may refine them). */
    val roles: List<String> = emptyList(),
    val status: Status = Status.QUEUED,
    /** Live agent / step / progress, mirrored from the child's run. */
    val agent: String = "",
    val step: String = "",
    val progress: Int = -1,
    val approvals: List<ApprovalRecord> = emptyList(),
    /** The child's final answer (DONE) or the stop reason. */
    val result: String = "",
    val error: String = "",
    /** The child's TaskState id of the current attempt ("" until it starts). */
    val childTaskId: String = "",
    /** Starts so far, and the current attempt's number: a report from an older attempt is ignored. */
    val attempts: Int = 0,
    val epoch: Int = 0,
    /** Same goal + project → same key: an identical request is not run twice. */
    val dedupeKey: String,
    val createdAt: Long,
    val updatedAt: Long = createdAt,
    /** The parent chat has been told the outcome (so it is told once, even across restarts). */
    val reported: Boolean = false,
    /** SAQR AI phase 6: what happened to this task, oldest first (capped; entries from before 0.2.4 have none). */
    val timeline: List<Mark> = emptyList(),
) {
    enum class Status(val id: String) {
        QUEUED("queued"), RUNNING("running"), WAITING_APPROVAL("waiting_approval"), PAUSED("paused"),
        /** The app died mid-run: nothing runs it now; the user resumes or cancels. */
        INTERRUPTED("interrupted"),
        COMPLETED("completed"), FAILED("failed"), CANCELLED("cancelled");

        val terminal get() = this == COMPLETED || this == FAILED || this == CANCELLED
        /** Bound to a live child turn. */
        val live get() = this == RUNNING || this == WAITING_APPROVAL

        companion object { fun from(id: String?) = entries.firstOrNull { it.id == id } ?: INTERRUPTED }
    }

    val pendingApproval: ApprovalRecord? get() = approvals.lastOrNull { it.pending }
}

/** The legal status moves. Anything else is refused (a late or duplicate report changes nothing). */
object DelegationMachine {
    private val moves: Map<Delegation.Status, Set<Delegation.Status>> = run {
        val q = Delegation.Status.QUEUED; val r = Delegation.Status.RUNNING; val w = Delegation.Status.WAITING_APPROVAL
        val p = Delegation.Status.PAUSED; val i = Delegation.Status.INTERRUPTED; val c = Delegation.Status.COMPLETED
        val f = Delegation.Status.FAILED; val x = Delegation.Status.CANCELLED
        mapOf(
            q to setOf(r, f, x),
            r to setOf(w, p, i, c, f, x),
            w to setOf(r, p, i, c, f, x),
            p to setOf(q, r, f, x),
            i to setOf(q, r, f, x),
            f to setOf(q),          // retry
            c to emptySet(),
            x to emptySet(),
        )
    }

    fun allowed(from: Delegation.Status, to: Delegation.Status) = from == to || to in moves[from].orEmpty()
}

object DelegationCodec {
    /** 2 = phase 6 (timeline); version-1 files read unchanged (no timeline). */
    const val VERSION = 2

    private fun list(a: JSONArray?) = (0 until (a?.length() ?: 0)).map { a!!.optString(it) }.filter { it.isNotEmpty() }

    fun encode(d: Delegation): JSONObject = JSONObject()
        .put("id", d.id).put("parent", d.parent).put("project", d.project)
        .put("goal", d.goal.take(GOAL_CAP))
        .put("requirements", JSONArray(d.requirements.map { it.take(LINE_CAP) }))
        .put("constraints", JSONArray(d.constraints.map { it.take(LINE_CAP) }))
        .put("intent", d.intent).put("roles", JSONArray(d.roles))
        .put("status", d.status.id).put("agent", d.agent).put("step", d.step.take(LINE_CAP)).put("progress", d.progress)
        .put("approvals", JSONArray().apply {
            d.approvals.takeLast(MAX_APPROVALS).forEach {
                put(JSONObject().put("kind", it.kind).put("detail", it.detail.take(LINE_CAP)).put("askedAt", it.askedAt).put("resolvedAt", it.resolvedAt))
            }
        })
        .put("result", d.result.take(RESULT_CAP)).put("error", d.error.take(LINE_CAP))
        .put("childTaskId", d.childTaskId).put("attempts", d.attempts).put("epoch", d.epoch)
        .put("dedupe", d.dedupeKey).put("createdAt", d.createdAt).put("updatedAt", d.updatedAt).put("reported", d.reported)
        .put("timeline", JSONArray().apply {
            d.timeline.takeLast(Timeline.MAX).forEach { put(JSONObject().put("at", it.at).put("kind", it.kind).put("detail", it.detail.take(Timeline.DETAIL_CAP))) }
        })

    /** Null for an entry too broken to trust (it is dropped, never guessed). */
    fun decode(o: JSONObject): Delegation? {
        val id = o.optString("id"); val project = o.optString("project"); val created = o.optLong("createdAt", 0)
        if (id.isEmpty() || project.isEmpty() || created <= 0) return null
        val ap = o.optJSONArray("approvals")
        return Delegation(
            id = id, parent = o.optString("parent", ParentChat.NAME), project = project, goal = o.optString("goal"),
            requirements = list(o.optJSONArray("requirements")), constraints = list(o.optJSONArray("constraints")),
            intent = o.optString("intent"), roles = list(o.optJSONArray("roles")),
            status = Delegation.Status.from(o.optString("status")), agent = o.optString("agent"), step = o.optString("step"),
            progress = o.optInt("progress", -1),
            approvals = (0 until (ap?.length() ?: 0)).mapNotNull { i ->
                ap!!.optJSONObject(i)?.let { ApprovalRecord(it.optString("kind"), it.optString("detail"), it.optLong("askedAt"), it.optLong("resolvedAt")) }
            },
            result = o.optString("result"), error = o.optString("error"), childTaskId = o.optString("childTaskId"),
            attempts = o.optInt("attempts"), epoch = o.optInt("epoch"),
            dedupeKey = o.optString("dedupe").ifEmpty { TaskLedger.dedupeKey(project, o.optString("goal")) },
            createdAt = created, updatedAt = o.optLong("updatedAt", created), reported = o.optBoolean("reported"),
            timeline = o.optJSONArray("timeline").let { tl ->
                (0 until (tl?.length() ?: 0)).mapNotNull { i -> tl!!.optJSONObject(i)?.let { Mark(it.optLong("at"), it.optString("kind"), it.optString("detail")) } }
                    .filter { it.at > 0 && it.kind.isNotEmpty() }
            },
        )
    }

    const val GOAL_CAP = 4000
    const val LINE_CAP = 400
    const val RESULT_CAP = 2000
    const val MAX_APPROVALS = 20
}
