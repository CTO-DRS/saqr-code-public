package com.ctodrs.saqrcode.core.agent

/**
 * v0.2.12 · Guards on changing files that already exist.
 *
 * - An existing file must be read (or written) in this session before the agent edits or rewrites it, so it
 *   never overwrites code it has not seen.
 * - A change that removes or rewrites a large share of an existing file (more than [LARGE_SHARE] of its lines in
 *   a file of [MIN_LINES]+ lines), or deletes a non-empty file, always goes through the approval card, even when
 *   it is the only file in the batch.
 *
 * Pure Kotlin; tested in V0212Test.
 */
object EditGuard {
    /** Share of an existing file's lines that, removed or rewritten, needs the user's approval. */
    const val LARGE_SHARE = 0.30
    /** Files shorter than this can be rewritten without the large-change card (a delete still asks). */
    const val MIN_LINES = 5

    /** The refusal for changing an existing file the agent has not read this session, or null when it may go ahead. */
    fun unreadProblem(tool: String, rel: String, exists: Boolean, known: Boolean): String? {
        if (!exists || known) return null
        if (tool != Tools.WRITE && tool != Tools.EDIT && tool != Tools.MULTI_EDIT) return null
        return "Error: $rel already exists and you have not read it in this session. Read it first with read_file, " +
            "then change only what the user's request needs. Never overwrite an existing file you have not seen."
    }

    /** Lines of [before] removed or replaced by [after] (null [after] = the file is deleted). */
    fun removedLines(before: String, after: String?): Int {
        if (after == null) return lineCount(before)
        return Diff.stats(Diff.lines(before, after)).second
    }

    fun lineCount(s: String): Int = if (s.isEmpty()) 0 else s.trimEnd('\n').split('\n').size

    /** True when the change removes or rewrites a large share of an existing file, or deletes a non-empty one. */
    fun isLarge(before: String?, after: String?): Boolean {
        if (before == null || before.isBlank()) return false
        if (after == null) return true
        val total = lineCount(before)
        if (total < MIN_LINES) return false
        return removedLines(before, after).toDouble() / total > LARGE_SHARE
    }

    fun needsApproval(changes: Collection<FileChange>): Boolean = changes.any { isLarge(it.before, it.after) }
}
