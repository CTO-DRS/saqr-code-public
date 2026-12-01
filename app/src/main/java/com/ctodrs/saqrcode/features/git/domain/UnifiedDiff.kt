package com.ctodrs.saqrcode.features.git.domain

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

/** Parses `git diff` output into displayable lines with old/new numbers. */
object UnifiedDiff {
    enum class Kind { FILE, HUNK, ADD, DEL, CONTEXT, META }
    data class Line(val kind: Kind, val text: String, val oldNo: Int? = null, val newNo: Int? = null)

    private val hunk = Regex("""^@@ -(\d+)(?:,\d+)? \+(\d+)(?:,\d+)? @@(.*)$""")

    fun parse(diff: String): List<Line> {
        val out = ArrayList<Line>()
        var o = 0; var n = 0
        for (raw in diff.split('\n')) {
            when {
                raw.startsWith("diff --git ") -> out += Line(Kind.FILE, raw.removePrefix("diff --git ").substringAfter(" b/").ifBlank { raw })
                raw.startsWith("+++") || raw.startsWith("---") || raw.startsWith("index ") || raw.startsWith("new file") ||
                    raw.startsWith("deleted file") || raw.startsWith("similarity") || raw.startsWith("rename ") || raw.startsWith("old mode") || raw.startsWith("new mode") -> {}
                raw.startsWith("@@") -> {
                    val m = hunk.find(raw)
                    if (m != null) { o = m.groupValues[1].toInt(); n = m.groupValues[2].toInt() }
                    out += Line(Kind.HUNK, raw)
                }
                raw.startsWith("+") -> out += Line(Kind.ADD, raw.drop(1), newNo = n++)
                raw.startsWith("-") -> out += Line(Kind.DEL, raw.drop(1), oldNo = o++)
                raw.startsWith(" ") -> out += Line(Kind.CONTEXT, raw.drop(1), o++, n++)
                raw.startsWith("\\") -> out += Line(Kind.META, raw)
                raw.isNotEmpty() -> out += Line(Kind.META, raw)
            }
        }
        return out
    }
}


// ------------------------------------------------------------------ v0.1.11: pull requests
