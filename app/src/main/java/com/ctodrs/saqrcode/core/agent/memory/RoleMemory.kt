package com.ctodrs.saqrcode.core.agent.memory

import com.ctodrs.saqrcode.core.agent.AgentRole
import com.ctodrs.saqrcode.core.agent.MemoryBank
import java.io.File

/**
 * SAQR AI phase 6 (v0.2.4) · the third memory layer: one private namespace per team role.
 *
 * Layers: (1) the user's global memory (the parent chat and every project, when switched on),
 * (2) the project's shared `.saqr/memory.json` (unchanged, same format, every role reads it as
 * before), (3) the role's own `.saqr/roles/<role>.json` — the same [MemoryBank] class and file
 * format, no new store. A role sees only its own namespace: it is never put into another role's
 * prompt, the Chief's, or the report other roles read.
 *
 * A role writes its namespace without any new tool or permission: up to [MAX_NOTES] lines
 * `ROLE_NOTE: key — lesson` at the end of its final report are stored for that role and removed
 * from the report before the Chief (and the next roles) see it. Secrets are refused by the bank and
 * scrubbed against the user's real keys first. Read-only roles can keep notes too: the note is about
 * how the role works, and the project files never change. Pure Kotlin; tested in SaqrAiPhase6Test.
 */
object RoleMemory {
    const val DIR = ".saqr/roles"
    const val MAX_NOTES = 2
    const val PROMPT_BUDGET = 1_500
    private val NOTE = Regex("""^\s*[-*]?\s*(ROLE_NOTE|ملاحظة الدور|ملاحظة_الدور)\s*[:：]\s*(.+)$""", RegexOption.IGNORE_CASE)
    private val SPLIT = Regex("""\s+[—–-]\s+|\s*[:：]\s+""")

    /** Planning roles run once per request and keep nothing. */
    fun hasNamespace(role: AgentRole): Boolean = role != AgentRole.CHIEF && role != AgentRole.PLANNER

    /** Only the owner reads a namespace automatically. */
    fun canRead(reader: AgentRole?, owner: AgentRole): Boolean = reader == owner && hasNamespace(owner)

    fun file(projectDir: File, role: AgentRole): File = File(File(projectDir, DIR), role.id + ".json")

    fun bank(projectDir: File, role: AgentRole): MemoryBank? =
        if (!hasNamespace(role)) null else MemoryBank.shared(File(projectDir, DIR), role.id + ".json", MemoryBank.Layer.PROJECT)

    /** The role's own block for its system prompt ("" when empty). */
    fun block(role: AgentRole, bank: MemoryBank?, maxChars: Int = PROMPT_BUDGET): String {
        val body = bank?.render(maxChars).orEmpty()
        if (body.isBlank()) return ""
        return "# YOUR ROLE MEMORY (${role.nameEn} only — other roles never see it)\n$body"
    }

    /** The instruction line added to a role's system section. */
    fun promptLine(): String =
        "To remember a lesson for future runs of YOUR role only, end your report with at most $MAX_NOTES lines `ROLE_NOTE: <short key> — <one-line lesson>`. " +
            "They are stored privately and removed from the report. Never put secrets, tokens or personal data in a note."

    data class Captured(val report: String, val notes: List<Pair<String, String>>)

    /** Splits [report] into the text the Chief sees and the notes for the role (max [MAX_NOTES]). */
    fun parse(report: String): Captured {
        val notes = ArrayList<Pair<String, String>>()
        val kept = ArrayList<String>()
        for (line in report.lines()) {
            val m = NOTE.find(line)
            if (m == null) { kept += line; continue }
            if (notes.size >= MAX_NOTES) continue
            val body = m.groupValues[2].trim()
            val parts = body.split(SPLIT, limit = 2)
            val (k, v) = if (parts.size == 2 && parts[0].isNotBlank() && parts[1].isNotBlank()) parts[0].trim() to parts[1].trim()
                else body.take(40).trim() to body
            if (k.isNotBlank() && v.isNotBlank()) notes += k.take(MemoryBank.MAX_KEY_LEN) to v.take(MemoryBank.MAX_VALUE_LEN)
        }
        return Captured(kept.joinToString("\n").trimEnd(), notes)
    }

    /** Stores the notes of [report] in [bank]; returns the cleaned report and how many were kept. */
    fun capture(bank: MemoryBank?, report: String, vararg secrets: String?): Pair<String, Int> {
        val c = parse(report)
        if (bank == null) return c.report to 0
        var saved = 0
        for ((k, v) in c.notes) {
            if (!MemorySafety.allowed(k, *secrets) || !MemorySafety.allowed(v, *secrets)) continue
            if (bank.save(k, v, MemoryBank.Kind.FACT, MemoryBank.Type.NOTE, "role").startsWith("Remembered")) saved++
        }
        return c.report.ifBlank { "(no report)" } to saved
    }
}
