package com.ctodrs.saqrcode.core.agent.delegation

/**
 * The central task log screen's logic (pure, tested in TaskLogTest): which ledger entries a filter
 * shows, the counts on the filter chips, and a free-text search over project, goal, result and error.
 * Reads the same [TaskLedger] list the parent chat cards use — no new store.
 */
object TaskLog {
    enum class Filter { ATTENTION, ACTIVE, DONE, ALL }

    private val ATTENTION = setOf(Delegation.Status.FAILED, Delegation.Status.INTERRUPTED, Delegation.Status.WAITING_APPROVAL, Delegation.Status.PAUSED)
    private val ACTIVE = setOf(Delegation.Status.QUEUED, Delegation.Status.RUNNING)
    private val DONE = setOf(Delegation.Status.COMPLETED, Delegation.Status.CANCELLED)

    fun matches(d: Delegation, f: Filter): Boolean = when (f) {
        Filter.ATTENTION -> d.status in ATTENTION
        Filter.ACTIVE -> d.status in ACTIVE
        Filter.DONE -> d.status in DONE
        Filter.ALL -> true
    }

    fun counts(all: List<Delegation>): Map<Filter, Int> = Filter.entries.associateWith { f -> all.count { matches(it, f) } }

    /** The filter to open on: what needs the user first, then what runs, then everything. */
    fun defaultFilter(all: List<Delegation>): Filter = when {
        all.any { matches(it, Filter.ATTENTION) } -> Filter.ATTENTION
        all.any { matches(it, Filter.ACTIVE) } -> Filter.ACTIVE
        else -> Filter.ALL
    }

    fun query(all: List<Delegation>, f: Filter, text: String = "", limit: Int = 100): List<Delegation> {
        val q = norm(text)
        return all.asSequence()
            .filter { matches(it, f) }
            .filter { q.isEmpty() || listOf(it.project, it.goal, it.result, it.error, it.intent).any { s -> norm(s).contains(q) } }
            .sortedByDescending { it.updatedAt }
            .take(limit).toList()
    }

    private fun norm(s: String) = s.lowercase()
        .replace(Regex("[\\u064B-\\u0652\\u0640]"), "")
        .replace('أ', 'ا').replace('إ', 'ا').replace('آ', 'ا').replace('ى', 'ي').replace('ة', 'ه')
        .replace(Regex("\\s+"), " ").trim()
}
