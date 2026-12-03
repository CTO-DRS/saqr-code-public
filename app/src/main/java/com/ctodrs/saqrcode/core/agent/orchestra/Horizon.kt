package com.ctodrs.saqrcode.core.agent.orchestra

import com.ctodrs.saqrcode.core.agent.RunInfo
import com.ctodrs.saqrcode.core.agent.delegation.Delegation

/**
 * v0.2.8 «الأفق» · The live project rings at the top of Saqr Chat (pure, tested in HorizonTest).
 * One ring per project: what its agent is doing now (from the live runs) or how its last delegated
 * task ended (from the ledger), ordered so what needs the user comes first.
 */
object Horizon {
    enum class Kind { WAITING, FAILED, WORKING, DONE, IDLE }

    data class Ring(val project: String, val kind: Kind, val progress: Int = -1, val focused: Boolean = false)

    const val MAX = 12
    /** A finished task keeps its green ring this long. */
    const val DONE_MS = 6 * 3_600_000L

    fun rings(
        projects: List<String>,
        runs: List<RunInfo>,
        delegations: List<Delegation>,
        focus: String?,
        now: Long,
    ): List<Ring> {
        val last = delegations.groupBy { it.project }.mapValues { (_, v) -> v.maxBy { it.updatedAt } }
        val byRun = runs.associateBy { it.project }
        val list = projects.map { p ->
            val r = byRun[p]
            val d = last[p]
            val kind = when {
                r != null && r.waiting -> Kind.WAITING
                r != null -> Kind.WORKING
                d == null -> Kind.IDLE
                d.status == Delegation.Status.WAITING_APPROVAL -> Kind.WAITING
                d.status == Delegation.Status.FAILED || d.status == Delegation.Status.INTERRUPTED -> Kind.FAILED
                d.status == Delegation.Status.RUNNING || d.status == Delegation.Status.QUEUED -> Kind.WORKING
                d.status == Delegation.Status.COMPLETED && now - d.updatedAt < DONE_MS -> Kind.DONE
                else -> Kind.IDLE
            }
            val progress = (r?.progress?.takeIf { it >= 0 } ?: d?.progress?.takeIf { kind == Kind.WORKING && it >= 0 }) ?: -1
            Ring(p, kind, progress.coerceIn(-1, 100), focused = p == focus)
        }
        // keeps the incoming order (most recently modified first) inside each group
        return list.sortedWith(compareBy({ !it.focused }, { it.kind.ordinal })).take(MAX)
    }

    /** The parent chat's hint when the user pinned a project on the horizon (null = automatic). */
    fun focusLine(focus: String?, projects: List<String>): String? =
        focus?.takeIf { it in projects }?.let { "The user pinned project \"$it\" in the horizon bar: work on it unless the message names another project." }

    /** The command room's greeting and one-line summary, by the hour and what the rings show. */
    fun headline(hour: Int, rings: List<Ring>, arabic: Boolean): Pair<String, String> {
        val greet = when (hour) {
            in 5..11 -> if (arabic) "صباح الخير" else "Good morning"
            in 12..16 -> if (arabic) "طاب يومك" else "Good afternoon"
            in 17..21 -> if (arabic) "مساء الخير" else "Good evening"
            else -> if (arabic) "ليلة هادئة" else "Quiet night"
        }
        val w = rings.count { it.kind == Kind.WAITING }
        val f = rings.count { it.kind == Kind.FAILED }
        val r = rings.count { it.kind == Kind.WORKING }
        val parts = buildList {
            if (w > 0) add(if (arabic) "$w تحتاجك" else "$w need you")
            if (f > 0) add(if (arabic) "$f تعثّرت" else "$f stalled")
            if (r > 0) add(if (arabic) "$r تعمل الآن" else "$r working")
        }
        val sub = if (parts.isEmpty()) (if (arabic) "كل شيء هادئ. ماذا نبني اليوم؟" else "All quiet. What shall we build?") else parts.joinToString(" · ")
        return greet to sub
    }

    /** The small word under a ring. */
    fun badge(r: Ring, arabic: Boolean): String = when (r.kind) {
        Kind.WAITING -> if (arabic) "تحتاجك" else "needs you"
        Kind.FAILED -> if (arabic) "تعثّر" else "stalled"
        Kind.WORKING -> if (r.progress >= 0) "${r.progress}%" else if (arabic) "يعمل" else "working"
        Kind.DONE -> if (arabic) "تم" else "done"
        Kind.IDLE -> ""
    }
}
