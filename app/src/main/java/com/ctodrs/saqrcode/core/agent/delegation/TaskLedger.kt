package com.ctodrs.saqrcode.core.agent.delegation

import java.io.File
import org.json.JSONArray
import org.json.JSONObject

/*
 * SAQR AI · phase 3 · the minimal durable task ledger (one JSON file, app-private).
 *
 * Every delegation and each change to it is written to disk before the call returns (temp file +
 * rename, so a crash never leaves half a file). The ledger is what makes a delegation survive the
 * app being killed, what refuses to run the same request twice, and what keeps approvals and
 * results. Phase 6 grows it into the central task log; its file format is versioned for that.
 */
class TaskLedger(
    private val file: File,
    private val clock: () -> Long = System::currentTimeMillis,
    private val newId: () -> String = { "d" + java.lang.Long.toString(System.currentTimeMillis(), 36) + (1000..9999).random() },
) {
    private val items = LinkedHashMap<String, Delegation>()
    private var loaded = false

    data class Opened(val delegation: Delegation, val duplicate: Boolean)

    @Synchronized fun all(): List<Delegation> { load(); return items.values.toList() }
    @Synchronized fun get(id: String): Delegation? { load(); return items[id] }

    /** The newest unfinished delegation of [project] (queued, live, paused or interrupted). */
    @Synchronized fun activeFor(project: String): Delegation? { load(); return items.values.lastOrNull { it.project == project && !it.status.terminal } }

    /** The newest live (bound to a turn) delegation of [project]. */
    @Synchronized fun liveFor(project: String): Delegation? { load(); return items.values.lastOrNull { it.project == project && it.status.live } }

    /** The oldest queued delegation of [project] (they run one at a time, in order). */
    @Synchronized fun nextQueued(project: String): Delegation? { load(); return items.values.firstOrNull { it.project == project && it.status == Delegation.Status.QUEUED } }

    /**
     * Record a new delegation, unless the same request (project + normalised goal) is still
     * unfinished, or finished successfully less than [DEDUPE_WINDOW_MS] ago: then the existing one
     * is returned with duplicate = true and nothing new is created.
     */
    @Synchronized fun open(
        project: String, goal: String, requirements: List<String> = emptyList(), constraints: List<String> = emptyList(),
        intent: String = "", roles: List<String> = emptyList(), parent: String = ParentChat.NAME,
    ): Opened {
        load()
        val key = dedupeKey(project, goal)
        val now = clock()
        items.values.lastOrNull { it.dedupeKey == key && (!it.status.terminal || (it.status == Delegation.Status.COMPLETED && now - it.updatedAt < DEDUPE_WINDOW_MS)) }
            ?.let { return Opened(it, true) }
        var id = newId()
        while (id in items) id = newId()
        val d = Delegation(id = id, parent = parent, project = project, goal = goal.trim(), requirements = requirements, constraints = constraints,
            intent = intent, roles = roles, dedupeKey = key, createdAt = now, timeline = listOf(Mark(now, Timeline.CREATED, intent)))
        items[id] = d
        prune()
        save()
        return Opened(d, false)
    }

    /**
     * Move [id] to [to] (and apply [change]) only when the move is legal and, when [epoch] is
     * given, the report comes from the current attempt. Returns the stored result, or null when
     * the update was refused (unknown id, stale attempt, illegal move).
     */
    @Synchronized fun update(id: String, to: Delegation.Status? = null, epoch: Int? = null, change: (Delegation) -> Delegation = { it }): Delegation? {
        load()
        val d = items[id] ?: return null
        if (epoch != null && epoch != d.epoch) return null
        if (to != null && !DelegationMachine.allowed(d.status, to)) return null
        val now = clock()
        val c = change(d).copy(id = d.id, status = to ?: d.status, epoch = d.epoch, updatedAt = now)
        val n = c.copy(timeline = Timeline.append(c.timeline, Timeline.diff(d, c, now)))
        items[id] = n
        save()
        return n
    }

    /**
     * Start a new attempt: a fresh epoch, one more attempt, RUNNING. Refused while the delegation
     * is already live or finished — this is the guard that stops one request running twice.
     */
    @Synchronized fun beginAttempt(id: String): Delegation? {
        load()
        val d = items[id] ?: return null
        if (d.status.live || d.status == Delegation.Status.COMPLETED || d.status == Delegation.Status.CANCELLED) return null
        if (d.attempts >= MAX_ATTEMPTS) return null
        val now = clock()
        val n = d.copy(status = Delegation.Status.RUNNING, epoch = d.epoch + 1, attempts = d.attempts + 1, error = "", childTaskId = "", updatedAt = now,
            timeline = Timeline.append(d.timeline, listOf(Mark(now, Timeline.ATTEMPT, (d.attempts + 1).toString()))))
        items[id] = n
        save()
        return n
    }

    /** After a restart nothing is bound to a turn any more: every live delegation becomes INTERRUPTED. */
    @Synchronized fun recoverAfterRestart(): List<Delegation> {
        load()
        val now = clock()
        val hit = items.values.filter { it.status.live }
        hit.forEach { items[it.id] = it.copy(status = Delegation.Status.INTERRUPTED, updatedAt = now,
            approvals = it.approvals.map { a -> if (a.pending) a.copy(resolvedAt = now) else a },
            timeline = Timeline.append(it.timeline, listOf(Mark(now, Timeline.INTERRUPTED, "app restarted")))) }
        if (hit.isNotEmpty()) save()
        return hit.map { items[it.id]!! }
    }

    /** Finished delegations the parent chat has not been told about yet; marks them told. */
    @Synchronized fun takeUnreported(): List<Delegation> {
        load()
        val out = items.values.filter { (it.status.terminal || it.status == Delegation.Status.INTERRUPTED) && !it.reported }
        if (out.isEmpty()) return out
        out.forEach { items[it.id] = it.copy(reported = true) }
        save()
        return out
    }

    /** SAQR AI phase 6: the central log — [project]'s tasks newest first (every project when null). */
    @Synchronized fun history(project: String? = null, limit: Int = 50): List<Delegation> {
        load(); return items.values.filter { project == null || it.project == project }.sortedByDescending { it.updatedAt }.take(limit)
    }

    /** SAQR AI phase 6: tasks that need the user (failed, interrupted, waiting, paused), newest first. */
    @Synchronized fun needsAttention(): List<Delegation> {
        load()
        return items.values.filter {
            it.status == Delegation.Status.FAILED || it.status == Delegation.Status.INTERRUPTED ||
                it.status == Delegation.Status.WAITING_APPROVAL || it.status == Delegation.Status.PAUSED
        }.sortedByDescending { it.updatedAt }
    }

    // ---------------------------------------------------------------- storage

    private fun load() {
        if (loaded) return
        loaded = true
        if (!file.isFile) return
        val parsed = runCatching { JSONObject(file.readText()) }.getOrNull()
        if (parsed == null) {
            // never crash on a broken ledger: keep it aside for inspection and start clean
            runCatching { file.copyTo(File(file.path + ".bad"), overwrite = true) }
            return
        }
        val arr = parsed.optJSONArray("items") ?: JSONArray()
        for (i in 0 until arr.length()) arr.optJSONObject(i)?.let(DelegationCodec::decode)?.let { items[it.id] = it }
    }

    private fun save() {
        val o = JSONObject().put("v", DelegationCodec.VERSION).put("items", JSONArray().apply { items.values.forEach { put(DelegationCodec.encode(it)) } })
        file.parentFile?.mkdirs()
        val tmp = File(file.path + ".tmp")
        tmp.writeText(o.toString())
        if (!tmp.renameTo(file)) { file.writeText(o.toString()); tmp.delete() }
    }

    /** Keep at most [MAX_ITEMS]: the oldest finished entries go first; unfinished ones are never dropped. */
    private fun prune() {
        if (items.size <= MAX_ITEMS) return
        val drop = items.values.filter { it.status.terminal }.sortedBy { it.updatedAt }.take(items.size - MAX_ITEMS)
        drop.forEach { items.remove(it.id) }
    }

    companion object {
        const val MAX_ITEMS = 200
        const val MAX_ATTEMPTS = 5
        const val DEDUPE_WINDOW_MS = 10 * 60_000L

        /** project + the goal with case, spacing, tashkeel and alef forms ignored. */
        fun dedupeKey(project: String, goal: String): String {
            val g = goal.lowercase()
                .replace(Regex("[\\u064B-\\u0652\\u0640]"), "")
                .replace('أ', 'ا').replace('إ', 'ا').replace('آ', 'ا').replace('ى', 'ي').replace('ة', 'ه')
                .replace(Regex("[\\p{Punct}،؟]+"), " ").replace(Regex("\\s+"), " ").trim()
            return project.lowercase() + "|" + g
        }
    }
}
