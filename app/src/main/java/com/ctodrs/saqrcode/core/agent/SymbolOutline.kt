package com.ctodrs.saqrcode.core.agent

/**
 * v0.1.88 · A cheap symbol map for big source files. When read_file truncates, the agent gets the
 * file's declarations with line numbers so it can jump straight to the right range with
 * start_line/end_line instead of guessing. Regex-based on purpose: no parser, no dependency,
 * works on any checkout and costs microseconds.
 */
object SymbolOutline {
    private val kotlinJava = Regex(
        """^\s*(?:@[\w.()=," ]+\s*)*(?:(?:public|private|internal|protected|open|abstract|sealed|data|enum|inner|annotation|companion|suspend|inline|tailrec|operator|infix|override|static|final|value)\s+)*(class|interface|object|fun)\s+(?:<[\w, ]+>\s*)?([A-Za-z_]\w*)"""
    )
    private val python = Regex("""^\s*(?:async\s+)?(def|class)\s+([A-Za-z_]\w*)""")
    private val jsTs = Regex(
        """^\s*(?:export\s+)?(?:default\s+)?(?:async\s+)?(function|class)\s+([A-Za-z_$][\w$]*)""" +
            """|^\s*(?:export\s+)?(const|let|var)\s+([A-Za-z_$][\w$]*)\s*=\s*(?:async\s*)?[({]"""
    )

    /**
     * One "line| kind name" entry per declaration, in file order, capped at [max] entries with a
     * "… (N more symbols)" tail. Empty for file types we do not map (markdown, json, xml, ...).
     */
    fun outline(path: String, lines: List<String>, max: Int = 40): List<String> {
        val re = when (path.substringAfterLast('.', "").lowercase()) {
            "kt", "kts", "java" -> kotlinJava
            "py" -> python
            "js", "jsx", "ts", "tsx", "mjs", "cjs" -> jsTs
            else -> return emptyList()
        }
        val out = ArrayList<String>()
        lines.forEachIndexed { i, l ->
            val m = re.find(l) ?: return@forEachIndexed
            val kind = m.groupValues.getOrElse(1) { "" }.ifEmpty { m.groupValues.getOrElse(3) { "" } }
            val name = m.groupValues.getOrElse(2) { "" }.ifEmpty { m.groupValues.getOrElse(4) { "" } }
            if (name.isNotEmpty()) out += "%5d| %s %s".format(i + 1, kind, name)
        }
        return if (out.size <= max) out else out.take(max) + "… (${out.size - max} more symbols)"
    }

    /** Renders the outline block appended to a truncated read_file result; empty when there is nothing to say. */
    fun render(path: String, lines: List<String>): String {
        val o = outline(path, lines)
        return if (o.isEmpty()) "" else "\nSymbols (line| declaration):\n" + o.joinToString("\n")
    }
}
