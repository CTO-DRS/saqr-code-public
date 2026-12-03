package com.ctodrs.saqrcode.core.agent.delegation

/**
 * SAQR AI phase 6 (v0.2.4) · the task timeline kept in the [TaskLedger].
 *
 * Every ledger update compares the old and new record and appends what changed: the status, the
 * role that took over, a new step, an approval asked or answered, the final result or error. The
 * timeline is capped ([MAX], oldest dropped first) and stored inside the same ledger.json — no new
 * store. Pure Kotlin; tested in SaqrAiPhase6Test.
 */
object Timeline {
    const val CREATED = "created"
    const val ATTEMPT = "attempt"
    const val STATUS = "status"
    const val AGENT = "agent"
    const val STEP = "step"
    const val APPROVAL_ASKED = "approval_asked"
    const val APPROVAL_DONE = "approval_done"
    const val RESULT = "result"
    const val ERROR = "error"
    const val INTERRUPTED = "interrupted"

    const val MAX = 40
    const val DETAIL_CAP = 160

    fun append(old: List<Mark>, add: List<Mark>): List<Mark> =
        if (add.isEmpty()) old else (old + add.map { it.copy(detail = it.detail.take(DETAIL_CAP)) }).takeLast(MAX)

    /** What moved between [a] and [b], as marks at [now]. */
    fun diff(a: Delegation, b: Delegation, now: Long): List<Mark> {
        val out = ArrayList<Mark>()
        if (a.status != b.status) out += Mark(now, STATUS, b.status.id)
        if (b.agent.isNotBlank() && a.agent != b.agent) out += Mark(now, AGENT, b.agent)
        if (b.step.isNotBlank() && a.step != b.step) out += Mark(now, STEP, b.step)
        val asked = b.approvals.count { it.askedAt > 0 } - a.approvals.count { it.askedAt > 0 }
        if (asked > 0) b.approvals.takeLast(asked).forEach { out += Mark(now, APPROVAL_ASKED, it.kind + ": " + it.detail) }
        val resolved = b.approvals.count { !it.pending } - a.approvals.count { !it.pending }
        if (resolved > 0) out += Mark(now, APPROVAL_DONE, "")
        if (b.result.isNotBlank() && a.result != b.result) out += Mark(now, RESULT, b.result.lineSequence().first())
        if (b.error.isNotBlank() && a.error != b.error) out += Mark(now, ERROR, b.error.lineSequence().first())
        return out
    }

    /** A one-line label for the card (Arabic or English). */
    fun label(m: Mark, arabic: Boolean): String {
        val what = when (m.kind) {
            CREATED -> if (arabic) "أُنشئت المهمة" else "Created"
            ATTEMPT -> (if (arabic) "محاولة " else "Attempt ") + m.detail
            STATUS -> (if (arabic) "الحالة: " else "Status: ") + Delegation.Status.from(m.detail).let { DelegationView.statusLabel(it, arabic) }
            AGENT -> (if (arabic) "الدور: " else "Role: ") + com.ctodrs.saqrcode.core.agent.orchestra.AgentStates.agentName(m.detail, arabic)
            STEP -> m.detail
            APPROVAL_ASKED -> (if (arabic) "طلب موافقة: " else "Approval asked: ") + m.detail
            APPROVAL_DONE -> if (arabic) "حُسمت الموافقة" else "Approval answered"
            RESULT -> (if (arabic) "النتيجة: " else "Result: ") + m.detail
            ERROR -> (if (arabic) "خطأ: " else "Error: ") + m.detail
            INTERRUPTED -> if (arabic) "توقفت بإغلاق التطبيق" else "Interrupted by an app restart"
            else -> m.kind + if (m.detail.isBlank()) "" else ": " + m.detail
        }
        return what.take(DETAIL_CAP)
    }
}
