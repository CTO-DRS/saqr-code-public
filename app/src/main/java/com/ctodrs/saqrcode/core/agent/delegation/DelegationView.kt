package com.ctodrs.saqrcode.core.agent.delegation

/** SAQR AI phase 3 · what the parent chat's delegation cards show and offer (pure, tested). */
object DelegationView {
    enum class Action { APPROVE, REJECT, OPEN, STOP, RESUME, RETRY, CANCEL }

    const val RECENT_MS = 30 * 60_000L
    const val MAX_CARDS = 4

    /** Unfinished ones always; finished ones for [RECENT_MS]; newest first, at most [MAX_CARDS]. */
    fun visible(all: List<Delegation>, now: Long): List<Delegation> =
        all.filter { !it.status.terminal || now - it.updatedAt < RECENT_MS }.sortedByDescending { it.updatedAt }.take(MAX_CARDS)

    /** [inlineApproval] = the child has an approval card the parent can decide directly. */
    fun actions(d: Delegation, inlineApproval: Boolean): List<Action> = when (d.status) {
        Delegation.Status.WAITING_APPROVAL -> (if (inlineApproval) listOf(Action.APPROVE, Action.REJECT) else emptyList()) + Action.OPEN
        Delegation.Status.RUNNING -> listOf(Action.OPEN, Action.STOP)
        Delegation.Status.QUEUED -> listOf(Action.CANCEL)
        Delegation.Status.PAUSED, Delegation.Status.INTERRUPTED -> listOf(Action.RESUME, Action.CANCEL)
        Delegation.Status.FAILED -> listOf(Action.RETRY, Action.OPEN)
        Delegation.Status.COMPLETED, Delegation.Status.CANCELLED -> listOf(Action.OPEN)
    }

    fun statusLabel(s: Delegation.Status, arabic: Boolean): String = when (s) {
        Delegation.Status.QUEUED -> if (arabic) "في الانتظار" else "Queued"
        Delegation.Status.RUNNING -> if (arabic) "يعمل" else "Working"
        Delegation.Status.WAITING_APPROVAL -> if (arabic) "ينتظر موافقتك" else "Needs your approval"
        Delegation.Status.PAUSED -> if (arabic) "متوقف مؤقتاً" else "Paused"
        Delegation.Status.INTERRUPTED -> if (arabic) "انقطع · قابل للاستئناف" else "Interrupted · can resume"
        Delegation.Status.COMPLETED -> if (arabic) "اكتمل" else "Completed"
        Delegation.Status.FAILED -> if (arabic) "فشل" else "Failed"
        Delegation.Status.CANCELLED -> if (arabic) "أُلغي" else "Cancelled"
    }

    fun actionLabel(a: Action, arabic: Boolean): String = when (a) {
        Action.APPROVE -> if (arabic) "وافق" else "Approve"
        Action.REJECT -> if (arabic) "ارفض" else "Reject"
        Action.OPEN -> if (arabic) "افتح المشروع" else "Open project"
        Action.STOP -> if (arabic) "أوقف" else "Stop"
        Action.RESUME -> if (arabic) "استأنف" else "Resume"
        Action.RETRY -> if (arabic) "أعد المحاولة" else "Retry"
        Action.CANCEL -> if (arabic) "ألغِ" else "Cancel"
    }
}
